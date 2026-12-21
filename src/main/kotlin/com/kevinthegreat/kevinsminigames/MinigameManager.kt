package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.PlayerTeam

class MinigameManager(val server: MinecraftServer) {
    private val games = mutableMapOf<MinigameType<*>, Minigame>()

    fun getMinigame(minigame: MinigameType<*>) = games.getOrPut(minigame) { minigame.create(server) }

    fun getMinigameOf(player: ServerPlayer) = games.values.firstOrNull { it.hasPlayer(player) }

    fun addPlayer(minigame: MinigameType<*>, player: ServerPlayer) = getMinigame(minigame).addPlayer(player)

    fun removePlayer(minigame: Minigame, player: ServerPlayer) = minigame.removePlayer(player)

    fun joinTeam(minigame: Minigame, player: ServerPlayer, team: PlayerTeam): Boolean {
        if (minigame.teams.contains(team)) {
            server.scoreboard.addPlayerToTeam(player.scoreboardName, team)
            return true
        } else {
            return false
        }
    }

    fun start(minigame: MinigameType<*>) = getMinigame(minigame).start()

    fun end(minigame: MinigameType<*>): MinigameEndResult {
        val endResult = getMinigame(minigame).end()

        if (endResult == MinigameEndResult.SUCCESS) {
            games.remove(minigame)
        }

        return endResult
    }

    fun endAll() {
        games.values.forEach { it.end(true) }
    }
}
