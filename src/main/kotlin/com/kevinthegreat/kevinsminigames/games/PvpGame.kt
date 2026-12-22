package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import net.minecraft.server.MinecraftServer
import net.minecraft.world.scores.criteria.ObjectiveCriteria

class PvpGame(server: MinecraftServer) : Minigame(Companion, server) {
    override val objectives = mapOf(
        addObjective("kills", ObjectiveCriteria.KILL_COUNT_PLAYERS, "Kills")
    )

    companion object : MinigameType<PvpGame>() {
        override val id = KevinsMinigames.id("pvp")
        override val name = "PvP"
        override val minPlayers = 2

        override fun create(server: MinecraftServer) = PvpGame(server)
    }
}
