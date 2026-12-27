package com.kevinthegreat.kevinsminigames.options

import net.minecraft.world.item.ItemStackTemplate

data class TeamOptions(
    val spawn: SpawnOptions = SpawnOptions(),
    val persistentItems: Map<Int, ItemStackTemplate> = emptyMap()
)
