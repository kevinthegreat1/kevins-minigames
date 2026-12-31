package com.kevinthegreat.kevinsminigames.options

import net.minecraft.world.item.ItemStackTemplate

data class PlayerOptions(
    val spawn: SpawnOptions? = null,
    val persistentItems: Map<Int, ItemStackTemplate> = emptyMap(),
)
