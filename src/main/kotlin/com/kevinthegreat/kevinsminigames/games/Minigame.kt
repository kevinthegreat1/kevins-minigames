package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.team.TeamData
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameStartResult
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import net.minecraft.core.GlobalPos
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.numbers.NumberFormat
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import java.util.*

abstract class Minigame(val type: MinigameType<*>, val server: MinecraftServer) {
    private val level = server.getLevel(type.dimension) ?: throw IllegalStateException("Level ${type.dimension} not found")
    protected val players = mutableSetOf<ServerPlayer>()
    open val teams: Map<PlayerTeam, TeamData> = emptyMap()
    open val objectives: Map<Objective, DisplaySlot?> = emptyMap()
    private var started = false

    protected fun addTeam(name: String, color: TeamColor) =
        server.scoreboard.addPlayerTeam("${type.id.namespace}_${type.id.path}_$name")
            .also { it.setPlayerPrefix(Component.literal("[${type.name}] ")) }
            .also { it.color = Optional.of(color) }
            .also { it.setPlayerSuffix(Component.literal(" [$name]")) }

    protected fun addObjective(
        name: String,
        criteria: ObjectiveCriteria = ObjectiveCriteria.DUMMY,
        displayName: String,
        displaySlot: DisplaySlot? = DisplaySlot.SIDEBAR,
        renderType: ObjectiveCriteria.RenderType = criteria.defaultRenderType,
        displayAutoUpdate: Boolean = false,
        numberFormat: NumberFormat? = null,
    ) = server.scoreboard.addObjective(
        "${type.id.namespace}_${type.id.path}_$name",
        criteria,
        Component.literal("[${type.name}] ").append(displayName),
        renderType,
        displayAutoUpdate,
        numberFormat,
    ) to displaySlot

    fun addPlayer(player: ServerPlayer): Boolean {
        if (!players.add(player)) return false

        if (started) configurePlayer(player)

        return true
    }

    fun hasPlayer(player: ServerPlayer) = players.contains(player)

    fun removePlayer(player: ServerPlayer): Boolean {
        if (!players.remove(player)) return false

        if (player.team in teams.keys) {
            server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
        objectives.keys.forEach { server.scoreboard.resetSinglePlayerScore(player, it) }

        return true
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
            val shuffledTeams = teams.keys.shuffled()
            players.filter { it.team !in teams.keys }
                .shuffled()
                .forEach { player ->
                    val smallestTeam = shuffledTeams.minBy { it.players.size }
                    server.scoreboard.addPlayerToTeam(player.scoreboardName, smallestTeam)
                    player.sendSystemMessage(Component.literal("You have been assigned to team ${smallestTeam.name}"))
                }
        }

        players.forEach(::configurePlayer)
        objectives.forEach { (objective, slot) -> slot?.let { server.scoreboard.setDisplayObjective(it, objective) } }
        onStart()

        return MinigameStartResult.SUCCESS
    }

    private fun configurePlayer(player: ServerPlayer) {
        objectives.keys.forEach { server.scoreboard.getOrCreatePlayerScore(player, it, true).set(0) }

        val teamData = teams[player.team]
        val spawnPos = teamData?.spawnPos ?: level.respawnData.pos()
        val yaw = teamData?.spawnYaw ?: level.respawnData.yaw
        val pitch = teamData?.spawnPitch ?: level.respawnData.pitch
        player.setRespawnPosition(ServerPlayer.RespawnConfig(LevelData.RespawnData(GlobalPos(level.dimension(), spawnPos), yaw, pitch), false), false)
        player.teleportTo(level, spawnPos.x.toDouble(), spawnPos.y.toDouble(), spawnPos.z.toDouble(), emptySet(), yaw, pitch, true)
    }

    open fun onStart() {
        sendTitle(players, Component.literal("Starting ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    fun end(force: Boolean = false): MinigameEndResult {
        if (!force && !started) {
            return MinigameEndResult.NOT_STARTED
        }
        started = false

        onEnd()
        cleanUp()

        return MinigameEndResult.SUCCESS
    }

    open fun onEnd() {
        sendTitle(players, Component.literal("Ending ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    fun cleanUp() {
        teams.keys.forEach(server.scoreboard::removePlayerTeam)
        objectives.keys.forEach(server.scoreboard::removeObjective)
        players.clear()
    }
}
