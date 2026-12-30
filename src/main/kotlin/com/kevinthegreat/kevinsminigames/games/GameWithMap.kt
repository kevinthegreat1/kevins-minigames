package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.managers.MapManager
import com.kevinthegreat.kevinsminigames.options.MapOptions

interface GameWithMap : GameWithLobby {
    val map: MapOptions

    fun onMapReset(mapManager: MapManager) {}
}
