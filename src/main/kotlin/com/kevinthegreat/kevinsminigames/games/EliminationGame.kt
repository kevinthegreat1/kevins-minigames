package com.kevinthegreat.kevinsminigames.games

import net.minecraft.server.level.ServerPlayer

interface EliminationGame : Minigame {
    fun shouldEliminate(player: ServerPlayer): Boolean
    fun shouldEnd(alivePlayers: Collection<ServerPlayer>) = alivePlayers.size <= 1
}
