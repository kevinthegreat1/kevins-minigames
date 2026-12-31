package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.managers.*
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameStartResult
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.numbers.NumberFormat
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.level.GameType
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerTeam
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria

abstract class AbstractMinigame<out T : MinigameType>(
    override val type: T,
    override val server: MinecraftServer,
) : Minigame {
    override val level = server.getLevel(type.dimension) ?: throw IllegalStateException("Level ${type.dimension} not found")

    protected val mapManager = MapManager(this)
    protected val scoreboardManager = ScoreboardManager(this)
    protected val playerManager = PlayerManager(this, scoreboardManager, ::onPlayerConfigure, ::onPlayerSpawn)
    protected val eliminationManager = EliminationManager(this, playerManager)
    protected val respawnManager = RespawnManager(this, playerManager, eliminationManager)
    protected val shopManager = ShopManager(this)

    override val teams: Map<PlayerTeam, PlayerOptions> = emptyMap()
    override val defaultPlayerOptions = PlayerOptions()
    override val objectives: Map<Objective, ObjectiveOptions> = emptyMap()
    override val shops: Map<Identifier, Shop> = emptyMap()

    private var startedInternal = false
    override val started get() = startedInternal
    protected var tick = -1
    private var endTick = -1

    protected fun addTeam(name: String, color: TeamColor) = scoreboardManager.addTeam(name, color)

    protected fun addObjective(
        name: String,
        criteria: ObjectiveCriteria = ObjectiveCriteria.DUMMY,
        displayName: String,
        renderType: ObjectiveCriteria.RenderType = criteria.defaultRenderType,
        displayAutoUpdate: Boolean = false,
        numberFormat: NumberFormat? = null,
    ) = scoreboardManager.addObjective(name, criteria, displayName, renderType, displayAutoUpdate, numberFormat)

    override fun addPlayer(player: ServerPlayer): Boolean {
        if (!started) mapManager.prepareLobby()
        if (!playerManager.addPlayer(player)) return false
        scoreboardManager.onJoin(player)
        if (started) respawnManager.onJoin(player) else playerManager.configureLobby(player)
        return true
    }

    override fun hasPlayer(player: ServerPlayer) = playerManager.hasPlayer(player)

    override fun isEliminated(player: ServerPlayer) = eliminationManager.isEliminated(player)

    override fun removePlayer(player: ServerPlayer, preserveTeam: Boolean): Boolean {
        if (!playerManager.removePlayer(player)) return false
        scoreboardManager.removePlayer(player, preserveTeam)
        respawnManager.removePlayer(player)
        eliminationManager.checkEnd()
        return true
    }

    override fun joinTeam(player: ServerPlayer, team: PlayerTeam) = playerManager.joinTeam(player, team)

    internal fun start(): MinigameStartResult {
        if (started || endTick >= 0) {
            return MinigameStartResult.ALREADY_STARTED
        }

        if (playerManager.players.size < type.minPlayers) {
            return MinigameStartResult.NOT_ENOUGH_PLAYERS
        }

        mapManager.prepareMap()
        startedInternal = true
        playerManager.assignTeams()
        playerManager.players.forEach(playerManager::configurePlayer)
        scoreboardManager.showObjectives()
        onStart()

        return MinigameStartResult.SUCCESS
    }

    protected open fun onStart() {
        sendTitle(playerManager.players, Component.literal("Starting ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    protected open fun onPlayerConfigure(player: ServerPlayer) {}

    protected open fun onPlayerSpawn(player: ServerPlayer) {}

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

    open fun onAttackEntity(player: ServerPlayer, entity: Entity, hand: InteractionHand): InteractionResult = InteractionResult.PASS

    open fun onAttackBlock(player: ServerPlayer, pos: BlockPos, direction: Direction): InteractionResult = InteractionResult.PASS

    open fun onBlockBreak(player: ServerPlayer, pos: BlockPos, state: BlockState): Boolean = true

    open fun onUseEntity(player: ServerPlayer, entity: Entity, hand: InteractionHand): InteractionResult = InteractionResult.PASS

    open fun onUseBlock(player: ServerPlayer, pos: BlockPos, hand: InteractionHand, hitResult: BlockHitResult): InteractionResult = InteractionResult.PASS

    open fun onUseItem(player: ServerPlayer, hand: InteractionHand): InteractionResult = InteractionResult.PASS

    override fun requestEnd(force: Boolean): MinigameEndResult {
        if (!started && !force) return MinigameEndResult.NOT_STARTED

        startedInternal = false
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
        onCleanUp()
        scoreboardManager.cleanUp()
        playerManager.cleanUp()
        eliminationManager.clear()
        respawnManager.clear()
    }

    protected open fun onCleanUp() {}
}
