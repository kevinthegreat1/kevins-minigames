package com.kevinthegreat.kevinsminigames.options

import net.minecraft.core.BlockPos
import net.minecraft.world.item.ItemStackTemplate

data class TeamOptions(
    val spawnPos: BlockPos? = null,
    val spawnYaw: Float? = null,
    val spawnPitch: Float? = null,
    val persistentItems: Map<Int, ItemStackTemplate> = emptyMap()
)
