package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameJoinResult
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.PlayerTeam

class MinigameManager(val server: MinecraftServer) {
    private val games = mutableMapOf<MinigameType<*>, Minigame>()

    fun getMinigame(minigame: MinigameType<*>) = games[minigame]
    fun getMinigameOrCreate(minigame: MinigameType<*>) = games.getOrPut(minigame) { minigame.create(server) }
    fun getMinigameOf(player: ServerPlayer) = games.values.firstOrNull { it.hasPlayer(player) }

    fun addPlayer(minigame: MinigameType<*>, player: ServerPlayer): MinigameJoinResult {
        getMinigameOf(player)?.let { if (it.type != minigame) return MinigameJoinResult.IN_ANOTHER_GAME }
        return if (getMinigameOrCreate(minigame).addPlayer(player)) MinigameJoinResult.SUCCESS else MinigameJoinResult.ALREADY_JOINED
    }

    fun removePlayer(player: ServerPlayer) = games.values.filter { it.hasPlayer(player) }
        .map { it.removePlayer(player) }
        .any()

    fun joinTeam(minigame: Minigame, player: ServerPlayer, team: PlayerTeam): Boolean {
        if (minigame.teams.contains(team)) {
            server.scoreboard.addPlayerToTeam(player.scoreboardName, team)
            return true
        } else {
            return false
        }
    }

    fun start(minigame: MinigameType<*>) = getMinigameOrCreate(minigame).start()

    fun end(minigame: MinigameType<*>): MinigameEndResult {
        val endResult = getMinigame(minigame)?.end() ?: return MinigameEndResult.NOT_STARTED

        if (endResult == MinigameEndResult.SUCCESS) {
            games.remove(minigame)
        }

        return endResult
    }

    fun endAll() {
        games.values.forEach { it.end(true) }
    }
}
