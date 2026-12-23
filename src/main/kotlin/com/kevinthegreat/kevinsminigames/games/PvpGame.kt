package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import net.minecraft.server.MinecraftServer
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.criteria.ObjectiveCriteria

class PvpGame(server: MinecraftServer) : TimedGame(Companion, server) {
    override val objectives = mapOf(
        addObjective(
            "kills",
            ObjectiveCriteria.KILL_COUNT_PLAYERS,
            "Kills"
        ) to ObjectiveOptions(DisplaySlot.SIDEBAR, showTop = 3)
    )

    companion object : MinigameType.Timed() {
        override val id = KevinsMinigames.id("pvp")
        override val name = "PvP"
        override val minPlayers = 2
        override val timeLimit = 10 * 60 * 20

        override fun create(server: MinecraftServer) = PvpGame(server)
    }
}
