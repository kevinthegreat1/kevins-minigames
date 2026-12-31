package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.managers.MapManager
import com.kevinthegreat.kevinsminigames.options.MapOptions
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import net.minecraft.core.BlockPos

interface GameWithLobby : Minigame {
    val lobby get() = MapOptions(KevinsMinigames.id("lobby"), "Lobby", BlockPos(-1000, 0, -1000))
    val lobbySpawn get() = SpawnOptions(lobby.origin.offset(BlockPos(4, 1, 4)))

    fun onLobbyReset(mapManager: MapManager) {}
}
