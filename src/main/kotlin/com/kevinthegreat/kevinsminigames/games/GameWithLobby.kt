package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.managers.MapManager
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import net.minecraft.core.BlockPos

interface GameWithLobby : Minigame {
    val lobbyTemplate get() = KevinsMinigames.id("lobby")
    val lobbyOrigin get() = BlockPos(-1000, 0, -1000)
    val lobbySpawn get() = SpawnOptions(BlockPos(4, 1, 4))

    fun onLobbyReset(mapManager: MapManager) {}
}
