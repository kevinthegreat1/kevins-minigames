package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.managers.EliminationManager
import com.kevinthegreat.kevinsminigames.managers.MapManager
import com.kevinthegreat.kevinsminigames.managers.PlayerManager
import com.kevinthegreat.kevinsminigames.managers.RespawnManager
import com.kevinthegreat.kevinsminigames.managers.ScoreboardManager
import com.kevinthegreat.kevinsminigames.managers.ShopManager
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.TeamOptions
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.utils.*
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.numbers.NumberFormat
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.level.GameType
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria

abstract class Minigame<out T : MinigameType>(val type: T, val server: MinecraftServer) {
    val level = server.getLevel(type.dimension) ?: throw IllegalStateException("Level ${type.dimension} not found")

    protected val mapManager = MapManager(this)
    protected val scoreboardManager = ScoreboardManager(this)
    protected val playerManager = PlayerManager(this, scoreboardManager)
    protected val eliminationManager = EliminationManager(this, playerManager)
    protected val respawnManager = RespawnManager(this, playerManager, eliminationManager)
    protected val shopManager = ShopManager(this)

    open val teams: Map<PlayerTeam, TeamOptions> = emptyMap()
    open val defaultTeamOptions = TeamOptions()
    open val objectives: Map<Objective, ObjectiveOptions> = emptyMap()
    open val shops: Map<Identifier, Shop> = emptyMap()

    internal var started = false
    protected var tick = -1
    private var endTick = -1

    protected fun addTeam(name: String, color: TeamColor) = scoreboardManager.addTeam(name, color)

    protected fun getTeamOptions(team: PlayerTeam?) = playerManager.getTeamOptions(team)

    protected fun addObjective(
        name: String,
        criteria: ObjectiveCriteria = ObjectiveCriteria.DUMMY,
        displayName: String,
        renderType: ObjectiveCriteria.RenderType = criteria.defaultRenderType,
        displayAutoUpdate: Boolean = false,
        numberFormat: NumberFormat? = null,
    ) = scoreboardManager.addObjective(name, criteria, displayName, renderType, displayAutoUpdate, numberFormat)

    internal fun addPlayer(player: ServerPlayer): Boolean {
        if (!started) mapManager.prepareLobby()
        return playerManager.addPlayer(player)
    }

    internal fun hasPlayer(player: ServerPlayer) = playerManager.hasPlayer(player)

    internal fun isEliminated(player: ServerPlayer) = eliminationManager.isEliminated(player)

    internal fun removePlayer(player: ServerPlayer): Boolean {
        if (!playerManager.removePlayer(player)) return false
        respawnManager.removePlayer(player)
        eliminationManager.checkEnd()
        return true
    }

    internal fun joinTeam(player: ServerPlayer, team: PlayerTeam) = playerManager.joinTeam(player, team)

    internal fun start(): MinigameStartResult {
        if (started || endTick >= 0) {
            return MinigameStartResult.ALREADY_STARTED
        }

        if (playerManager.players.size < type.minPlayers) {
            return MinigameStartResult.NOT_ENOUGH_PLAYERS
        }

        mapManager.prepareMap()
        started = true
        playerManager.assignTeams()
        playerManager.players.forEach(playerManager::configurePlayer)
        scoreboardManager.showObjectives()
        onStart()

        return MinigameStartResult.SUCCESS
    }

    protected open fun onStart() {
        sendTitle(playerManager.players, Component.literal("Starting ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    internal fun onDeath(victim: ServerPlayer, source: DamageSource) {
        if (!started || this !is PvpGame) return
        val killer = (source.entity as? ServerPlayer ?: victim.killCredit as? ServerPlayer)
            ?.takeIf { it != victim && hasPlayer(it) }
        onDeath(victim, killer, source)
    }

    internal fun onRespawn(oldPlayer: ServerPlayer, newPlayer: ServerPlayer, alive: Boolean) =
        respawnManager.onRespawn(oldPlayer, newPlayer, alive)

    internal fun tickInternal(): Boolean {
        if (!started && endTick < 0) return false

        tick++
        if (endTick >= 0) return tick >= endTick

        respawnManager.tick()
        tick()

        if (type.timeLimit in 0..tick) requestEnd()
        return endTick in 0..tick
    }

    protected open fun tick() {}

    internal fun requestEnd(force: Boolean = false): MinigameEndResult {
        if (!started && !force) return MinigameEndResult.NOT_STARTED

        started = false
        endTick = tick + type.endDelay

        respawnManager.clear()
        playerManager.players.forEach { it.setGameMode(GameType.SPECTATOR) }

        onEnd()

        return MinigameEndResult.SUCCESS
    }

    protected open fun onEnd() {
        sendTitle(playerManager.players, Component.literal("Ending ${type.name}"), ::ClientboundSetTitleTextPacket)
        scoreboardManager.showResults(playerManager.players)
    }

    internal fun finishEnding() = playerManager.players.toList().also { cleanUp() }

    private fun cleanUp() {
        scoreboardManager.cleanUp()
        playerManager.cleanUp()
        eliminationManager.clear()
        respawnManager.clear()
    }
}
