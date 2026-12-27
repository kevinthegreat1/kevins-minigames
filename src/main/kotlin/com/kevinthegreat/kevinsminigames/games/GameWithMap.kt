package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.managers.MapManager
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import net.minecraft.world.level.block.Mirror
import net.minecraft.world.level.block.Rotation

interface GameWithMap : GameWithLobby {
    val mapTemplate: Identifier
    val mapOrigin: BlockPos get() = BlockPos.ZERO
    val mapRotation: Rotation get() = Rotation.NONE
    val mapMirror: Mirror get() = Mirror.NONE

    fun onMapReset(mapManager: MapManager) {}
}
