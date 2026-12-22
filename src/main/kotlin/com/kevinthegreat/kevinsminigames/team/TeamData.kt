package com.kevinthegreat.kevinsminigames.team

import net.minecraft.core.BlockPos

data class TeamData(val spawnPos: BlockPos?, val spawnYaw: Float?, val spawnPitch: Float?) {
    constructor() : this(null, null, null)
}
