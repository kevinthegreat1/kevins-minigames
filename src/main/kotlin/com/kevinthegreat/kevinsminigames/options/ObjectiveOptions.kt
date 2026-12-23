package com.kevinthegreat.kevinsminigames.options

import net.minecraft.world.scores.DisplaySlot

data class ObjectiveOptions(val displaySlot: DisplaySlot? = null, val sortAscending: Boolean = false, val showTop: Int = -1)
