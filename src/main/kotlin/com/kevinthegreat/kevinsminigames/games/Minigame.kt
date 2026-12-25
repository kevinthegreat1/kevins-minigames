package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.TeamOptions
import com.kevinthegreat.kevinsminigames.utils.*
import net.minecraft.core.GlobalPos
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.numbers.NumberFormat
import net.minecraft.network.chat.numbers.StyledFormat
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.ReadOnlyScoreInfo
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import java.util.*

abstract class Minigame<out T : MinigameType>(val type: T, val server: MinecraftServer) {
    val level = server.getLevel(type.dimension) ?: throw IllegalStateException("Level ${type.dimension} not found")
    protected val players = mutableSetOf<ServerPlayer>()
    open val teams: Map<PlayerTeam, TeamOptions> = emptyMap()
    open val defaultTeamOptions = TeamOptions()
    open val objectives: Map<Objective, ObjectiveOptions> = emptyMap()

    private var started = false
    protected var tick = -1
    private var endTick = -1

    private val respawnTimers = mutableMapOf<ServerPlayer, Int>()

    protected fun addTeam(name: String, color: TeamColor) =
        server.scoreboard.addPlayerTeam("${type.id.namespace}_${type.id.path}_$name")
            .also { it.setPlayerPrefix(Component.literal("[${type.name}] ")) }
            .also { it.color = Optional.of(color) }
            .also { it.setPlayerSuffix(Component.literal(" [$name]")) }

    protected fun getTeamOptions(team: PlayerTeam?) = teams[team] ?: defaultTeamOptions

    protected fun addObjective(
        name: String,
        criteria: ObjectiveCriteria = ObjectiveCriteria.DUMMY,
        displayName: String,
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
    )

    internal fun addPlayer(player: ServerPlayer): Boolean {
        if (!players.add(player)) return false

        if (started) configurePlayer(player)
        else configureLobby(player)

        return true
    }

    internal fun hasPlayer(player: ServerPlayer) = players.contains(player)

    internal fun removePlayer(player: ServerPlayer): Boolean {
        if (!players.remove(player)) return false

        if (player.team in teams.keys) {
            server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
        objectives.keys.forEach { server.scoreboard.resetSinglePlayerScore(player, it) }
        respawnTimers.remove(player)
        if (player.isSpectator) player.setGameMode(type.gameMode)

        return true
    }

    internal fun joinTeam(player: ServerPlayer, team: PlayerTeam) {
        server.scoreboard.addPlayerToTeam(player.scoreboardName, team)

        if (started) configurePlayer(player)
    }

    internal fun start(): MinigameStartResult {
        if (started || endTick >= 0) {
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
        objectives.forEach { (objective, options) -> options.displaySlot?.let { server.scoreboard.setDisplayObjective(it, objective) } }
        onStart()

        return MinigameStartResult.SUCCESS
    }

    private fun configureLobby(player: ServerPlayer) {
        teleportToSpawn(player, defaultTeamOptions)
        player.setGameMode(GameType.ADVENTURE)
    }

    private fun configurePlayer(player: ServerPlayer) {
        objectives.keys.forEach { server.scoreboard.getOrCreatePlayerScore(player, it, true).set(0) }

        configurePlayerOnSpawn(player)
    }

    internal fun onRespawn(oldPlayer: ServerPlayer, newPlayer: ServerPlayer, alive: Boolean) {
        if (!players.remove(oldPlayer)) return
        players.add(newPlayer)
        respawnTimers.remove(oldPlayer)

        if (!started) return
        if (!alive && type.respawnDelay > 0) {
            newPlayer.setGameMode(GameType.SPECTATOR)
            respawnTimers[newPlayer] = type.respawnDelay
        } else {
            configurePlayerOnSpawn(newPlayer)
        }
    }

    private fun configurePlayerOnSpawn(player: ServerPlayer, teamData: TeamOptions = getTeamOptions(player.team)) {
        clearInventory(player)
        teamData.persistentItems.forEach { (slot, stack) -> player.inventory.setItem(slot, stack.create()) }
        onInventoryChanged(player)

        player.removeAllEffects()
        player.setGameMode(type.gameMode)
        player.health = player.maxHealth
        teleportToSpawn(player, teamData)
    }

    private fun teleportToSpawn(player: ServerPlayer, teamData: TeamOptions) {
        val spawnPos = teamData.spawnPos ?: level.respawnData.pos()
        val yaw = teamData.spawnYaw ?: level.respawnData.yaw
        val pitch = teamData.spawnPitch ?: level.respawnData.pitch
        player.setRespawnPosition(ServerPlayer.RespawnConfig(LevelData.RespawnData(GlobalPos(level.dimension(), spawnPos), yaw, pitch), true), false)
        player.teleportTo(level, spawnPos.x.toDouble(), spawnPos.y.toDouble(), spawnPos.z.toDouble(), emptySet(), yaw, pitch, true)
    }

    protected open fun onStart() {
        sendTitle(players, Component.literal("Starting ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    internal fun tickInternal(): Boolean {
        if (!started && endTick < 0) return false

        tick++
        if (endTick >= 0) return tick >= endTick

        tickRespawns()
        tick()

        // Check endTick again as it might be set by tick()
        return endTick in 0..tick
    }

    private fun tickRespawns() {
        respawnTimers.keys.toList().forEach { player ->
            val remaining = (respawnTimers[player] ?: return@forEach) - 1
            if (remaining > 0) {
                respawnTimers[player] = remaining
            } else {
                respawnTimers.remove(player)
                if (player in players) configurePlayerOnSpawn(player)
            }
        }
    }

    protected open fun tick() {}

    internal fun requestEnd(force: Boolean = false): MinigameEndResult {
        if (!started && !force) return MinigameEndResult.NOT_STARTED

        started = false
        endTick = tick + type.endDelay

        respawnTimers.clear()
        players.forEach { it.setGameMode(GameType.SPECTATOR) }

        onEnd()

        return MinigameEndResult.SUCCESS
    }

    protected open fun onEnd() {
        sendTitle(players, Component.literal("Ending ${type.name}"), ::ClientboundSetTitleTextPacket)

        objectives.forEach { (objective, options) ->
            sendMessage(players, objective.displayName)

            val comparator = compareBy<Pair<Component, ReadOnlyScoreInfo>> { (_, score) -> score.value() }
                .let { if (options.sortAscending) it else it.reversed() }
            val numberFormat = objective.numberFormatOrDefault(StyledFormat.NO_STYLE)

            players.mapNotNull { player -> server.scoreboard.getPlayerScoreInfo(player, objective)?.let { player.displayName to it } }
                .sortedWith(comparator)
                .let { if (options.showTop >= 0) it.take(options.showTop) else it }
                .map { (player, score) -> Component.empty()
                    .append(player)
                    .append(": ")
                    .append(score.formatValue(numberFormat))
                }
                .forEach { sendMessage(players, it) }
        }
    }

    internal fun finishEnding() = players.toList().also { cleanUp() }

    private fun cleanUp() {
        teams.keys.forEach(server.scoreboard::removePlayerTeam)
        objectives.keys.forEach(server.scoreboard::removeObjective)
        players.forEach { if (it.isSpectator) it.setGameMode(type.gameMode) }
        players.clear()
        respawnTimers.clear()
    }
}
