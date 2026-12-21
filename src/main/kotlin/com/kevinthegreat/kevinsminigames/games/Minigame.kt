package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameStartResult
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.TeamColor
import java.util.*

abstract class Minigame(val type: MinigameType<*>, val server: MinecraftServer) {
    protected val players = mutableSetOf<ServerPlayer>()
    abstract val teams: Set<PlayerTeam>
    private var started = false

    protected fun addTeam(name: String, color: TeamColor) =
        server.scoreboard.addPlayerTeam("${type.id.namespace}_${type.id.path}_$name")
            .also { it.setPlayerPrefix(Component.literal("[${type.name}] ")) }
            .also { it.color = Optional.of(color) }
            .also { it.setPlayerSuffix(Component.literal(" [$name]")) }

    fun addPlayer(player: ServerPlayer) = players.add(player)
    fun hasPlayer(player: ServerPlayer) = players.contains(player)
    fun removePlayer(player: ServerPlayer): Boolean {
        if (player.team in teams) {
            server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
        return players.remove(player)
    }

    fun start(): MinigameStartResult {
        if (started) {
            return MinigameStartResult.ALREADY_STARTED
        }

        if (players.size < type.minPlayers) {
            return MinigameStartResult.NOT_ENOUGH_PLAYERS
        }
        started = true

        if (type.assignUnassignedPlayers && teams.isNotEmpty()) {
            val shuffledTeams = teams.shuffled()
            players.filter { it.team !in teams }
                .shuffled()
                .forEach { player ->
                    val smallestTeam = shuffledTeams.minBy { it.players.size }
                    server.scoreboard.addPlayerToTeam(player.scoreboardName, smallestTeam)
                    player.sendSystemMessage(Component.literal("You have been assigned to team ${smallestTeam.name}"))
                }
        }

        onStart()

        return MinigameStartResult.SUCCESS
    }

    open fun onStart() {}

    fun end(force: Boolean = false): MinigameEndResult {
        if (!force && !started) {
            return MinigameEndResult.NOT_STARTED
        }
        started = false

        onEnd()
        cleanUp()

        return MinigameEndResult.SUCCESS
    }

    open fun onEnd() {}

    fun cleanUp() {
        teams.forEach { server.scoreboard.removePlayerTeam(it) }
        players.clear()
    }
}
