package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.GameWithLobby
import com.kevinthegreat.kevinsminigames.games.GameWithMap
import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.options.MapOptions
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.StructureBlockEntity
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.phys.AABB

class MapManager(private val minigame: Minigame) {
    var lobbyBoundingBox: BoundingBox? = null
        private set
    var boundingBox: BoundingBox? = null
        private set

    private var lobbyPrepared = false

    internal fun prepareLobby() {
        if (minigame !is GameWithLobby || lobbyPrepared) return
        lobbyBoundingBox = place(minigame.lobby, lobbyBoundingBox, "Lobby")
        lobbyPrepared = true
        minigame.onLobbyReset(this)
    }

    internal fun prepareMap() {
        if (minigame !is GameWithMap) return
        boundingBox = place(minigame.map, boundingBox, "Map")
        minigame.onMapReset(this)
    }

    private fun place(map: MapOptions, oldBounds: BoundingBox?, label: String): BoundingBox {
        val template = minigame.server.structureTemplateManager.get(map.template).orElse(null)
            ?: throw IllegalStateException("$label template ${map.template} for ${minigame.type.name} not found")
        check(template.size.x >= 1 && template.size.y >= 1 && template.size.z >= 1) { "$label template ${map.template} for ${minigame.type.name} is empty" }

        val settings = StructurePlaceSettings()
            .setRotation(map.rotation)
            .setMirror(map.mirror)
        val bounds = template.getBoundingBox(settings, map.origin)

        oldBounds?.takeIf { it != bounds }?.let(::clear)
        clear(bounds)

        val placed = template.placeInWorld(
            minigame.level,
            map.origin,
            map.origin,
            settings,
            StructureBlockEntity.createRandom(0),
            Block.UPDATE_CLIENTS,
        )
        check(placed) { "Failed to place $label template ${map.template} for ${minigame.type.name}" }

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
