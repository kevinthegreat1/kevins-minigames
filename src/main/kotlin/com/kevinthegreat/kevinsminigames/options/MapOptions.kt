package com.kevinthegreat.kevinsminigames.options

import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation

data class MapOptions(
    val template: Identifier,
    val name: String,
    val origin: BlockPos = BlockPos.ZERO,
    val rotation: Rotation = Rotation.NONE,
    val mirror: Mirror = Mirror.NONE,
)
