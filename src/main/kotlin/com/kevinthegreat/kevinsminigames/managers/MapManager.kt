package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.GameWithMap
import com.kevinthegreat.kevinsminigames.games.Minigame
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.StructureBlockEntity
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings
import net.minecraft.world.phys.AABB

class MapManager(private val minigame: Minigame<*>) {
    var boundingBox: BoundingBox? = null
        private set

    private var prepared = false

    internal fun prepare() {
        if (prepared) return
        reset()
    }

    internal fun reset() {
        if (minigame !is GameWithMap) return
        val template = minigame.server.structureTemplateManager.get(minigame.mapTemplate).orElse(null)
            ?: throw IllegalStateException("Map template ${minigame.mapTemplate} for ${minigame.type.name} not found")
        check(template.size.x >= 1 && template.size.y >= 1 && template.size.z >= 1) { "Map template ${minigame.mapTemplate} for ${minigame.type.name} is empty" }

        val settings = StructurePlaceSettings()
            .setRotation(minigame.mapRotation)
            .setMirror(minigame.mapMirror)
        val boundingBox = template.getBoundingBox(settings, minigame.mapOrigin)

        this.boundingBox?.takeIf { it != boundingBox }?.let(::clear)
        clear(boundingBox)

        val placed = template.placeInWorld(
            minigame.level,
            minigame.mapOrigin,
            minigame.mapOrigin,
            settings,
            StructureBlockEntity.createRandom(0),
            Block.UPDATE_CLIENTS,
        )
        check(placed) { "Failed to place map template ${minigame.mapTemplate} for ${minigame.type.name}" }

        this.boundingBox = boundingBox
        prepared = true
        minigame.onMapReset(this)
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
