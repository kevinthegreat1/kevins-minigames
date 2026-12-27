package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.GameWithLobby
import com.kevinthegreat.kevinsminigames.games.GameWithMap
import com.kevinthegreat.kevinsminigames.games.Minigame
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation
import net.minecraft.world.level.block.entity.StructureBlockEntity
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.phys.AABB

class MapManager(private val minigame: Minigame<*>) {
    var lobbyBoundingBox: BoundingBox? = null
        private set
    var boundingBox: BoundingBox? = null
        private set

    private var lobbyPrepared = false

    internal fun prepareLobby() {
        if (minigame !is GameWithLobby || lobbyPrepared) return
        lobbyBoundingBox = place(
            minigame.lobbyTemplate,
            minigame.lobbyOrigin,
            Rotation.NONE,
            Mirror.NONE,
            lobbyBoundingBox,
            "Lobby",
        )
        lobbyPrepared = true
        minigame.onLobbyReset(this)
    }

    internal fun prepareMap() {
        if (minigame !is GameWithMap) return
        boundingBox = place(
            minigame.mapTemplate,
            minigame.mapOrigin,
            minigame.mapRotation,
            minigame.mapMirror,
            boundingBox,
            "Map",
        )
        minigame.onMapReset(this)
    }

    private fun place(
        templateId: Identifier,
        origin: BlockPos,
        rotation: Rotation,
        mirror: Mirror,
        oldBounds: BoundingBox?,
        label: String,
    ): BoundingBox {
        val template = minigame.server.structureTemplateManager.get(templateId).orElse(null)
            ?: throw IllegalStateException("$label template $templateId for ${minigame.type.name} not found")
        check(template.size.x >= 1 && template.size.y >= 1 && template.size.z >= 1) { "$label template $templateId for ${minigame.type.name} is empty" }

        val settings = StructurePlaceSettings()
            .setRotation(rotation)
            .setMirror(mirror)
        val bounds = template.getBoundingBox(settings, origin)

        oldBounds?.takeIf { it != bounds }?.let(::clear)
        clear(bounds)

        val placed = template.placeInWorld(
            minigame.level,
            origin,
            origin,
            settings,
            StructureBlockEntity.createRandom(0),
            Block.UPDATE_CLIENTS,
        )
        check(placed) { "Failed to place $label template $templateId for ${minigame.type.name}" }

        return bounds
    }

    private fun clear(bounds: BoundingBox) {
        val air = Blocks.AIR.defaultBlockState()
        val updateFlags = Block.UPDATE_CLIENTS or Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS or Block.UPDATE_KNOWN_SHAPE
        for (x in bounds.minX()..bounds.maxX()) {
            for (z in bounds.minZ()..bounds.maxZ()) {
                for (y in bounds.minY()..bounds.maxY()) {
                    val pos = BlockPos(x, y, z)
                    if (!minigame.level.getBlockState(pos).isAir) {
                        minigame.level.setBlock(pos, air, updateFlags)
                    }
                }
            }
        }

        minigame.level.getEntitiesOfClass(Entity::class.java, AABB.of(bounds)) { it !is Player }
            .forEach(Entity::discard)
    }
}
