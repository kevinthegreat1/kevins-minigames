package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.games.EliminationGame
import com.kevinthegreat.kevinsminigames.games.GameWithMap
import com.kevinthegreat.kevinsminigames.games.GameWithOptions
import com.kevinthegreat.kevinsminigames.games.PvpGame
import com.kevinthegreat.kevinsminigames.managers.MapManager
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import com.kevinthegreat.kevinsminigames.shops.ScoreboardCurrency
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.utils.sendMessage
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import com.mojang.math.Transformation
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Display
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.Interaction
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.UUID
import kotlin.math.max

class Ctf(server: MinecraftServer) : GameWithOptions<Ctf.Companion>(Companion, server), GameWithMap, PvpGame, EliminationGame {
    override val map get() = options.selectedMap.map

    private val redTeam = addTeam("red", TeamColor.RED)
    private val blueTeam = addTeam("blue", TeamColor.BLUE)

    override val teams get() = options.selectedMap.let {
        mapOf(
            redTeam to PlayerOptions(spawn = SpawnOptions(it.redSpawn, it.spawnYaw(it.redSpawn), 0f)),
            blueTeam to PlayerOptions(spawn = SpawnOptions(it.blueSpawn, it.spawnYaw(it.blueSpawn), 0f)),
        )
    }

    override val defaultPlayerOptions get() = options.selectedMap.let {
        val center = BlockPos(
            (it.blueSpawn.x + it.redSpawn.x) / 2,
            maxOf(it.blueSpawn.y, it.redSpawn.y),
            (it.blueSpawn.z + it.redSpawn.z) / 2,
        )
        PlayerOptions(spawn = SpawnOptions(center))
    }

    private val coinsObjective = addObjective(
        "coins",
        ObjectiveCriteria.DUMMY,
        "Coins",
        displayAutoUpdate = true,
    )
    private val gemsObjective = addObjective(
        "gems",
        ObjectiveCriteria.DUMMY,
        "Gems",
        displayAutoUpdate = true,
    )
    private val killsObjective = addObjective("kills", ObjectiveCriteria.KILL_COUNT_PLAYERS, "Kills", displayAutoUpdate = true)
    internal val flagsStolenObjective = addObjective("flags_stolen", ObjectiveCriteria.DUMMY, "Flags Stolen", displayAutoUpdate = true)
    internal val flagsCapturedObjective = addObjective("flags_captured", ObjectiveCriteria.DUMMY, "Flags Captured", displayAutoUpdate = true)
    private val healthObjective = addObjective("health", ObjectiveCriteria.HEALTH, "Health")

    override val objectives = mapOf(
        coinsObjective to ObjectiveOptions(),
        gemsObjective to ObjectiveOptions(),
        killsObjective to ObjectiveOptions(),
        flagsStolenObjective to ObjectiveOptions(),
        flagsCapturedObjective to ObjectiveOptions(),
        healthObjective to ObjectiveOptions(DisplaySlot.BELOW_NAME),
    )

    internal val coins = ScoreboardCurrency(this, coinsObjective)
    internal val gems = ScoreboardCurrency(this, gemsObjective)

    override val shops: Map<Identifier, Shop> = mapOf(
        CtfShop.ID to Shop(CtfShop.ID, Component.literal("Capture the Flag Shop"), CtfShop.createOffers(this)),
    )

    internal val flags = CtfFlags(this)
    internal val combat = CtfCombat(this)
    internal val wizardMode = CtfWizardMode(this)
    internal val modifiers = CtfModifiers(this)
    internal val playerStates = CtfPlayerStates(this)
    internal val loadout = CtfLoadout(this)
    internal val rewards = CtfRewards(this)

    internal val players get() = playerManager.players
    internal val mapBounds get() = mapManager.boundingBox

    private val shopInteractions = mutableListOf<Pair<UUID, UUID>>()
    internal var winningSide: TeamSide? = null

    override fun removePlayer(player: ServerPlayer, preserveTeam: Boolean): Boolean {
        val removed = super.removePlayer(player, preserveTeam)
        if (removed) {
            if (started) flags.onPlayerRemoved(player)
            combat.onPlayerRemoved(player)
            playerStates.remove(player)
            wizardMode.removePlayer(player)
            loadout.resetAttackSpeed(player)
        }
        return removed
    }

    override fun onStart() {
        val title = Component.literal("Capture the Flag").withStyle(ChatFormatting.GOLD)
        sendTitle(playerManager.players, title, ::ClientboundSetTitleTextPacket)
        sendMessage(playerManager.players, Component.literal("Capture both enemy flags and bring them to your base!").withStyle(ChatFormatting.YELLOW))
        flags.spawnAll()
        spawnShops()
    }

    override fun onPlayerConfigure(player: ServerPlayer) {
        if (playerStates.contains(player)) return
        val state = playerStates.state(player)
        coins.deposit(player, 15)
        wizardMode.initialize(state)
    }

    override fun onPlayerSpawn(player: ServerPlayer) {
        clearSpawnArea(player.blockPosition())
        loadout.applyAttackSpeed(player)
        loadout.applyGear(player)
        if (!options.wizardBattle.value) loadout.giveItem(player, ItemStack(Items.ARROW, 12))
        loadout.giveItem(player, ItemStack(Items.BREAD, 8))
        loadout.giveItem(player, CtfItems.teamWoolStack(sideOf(player), 32))
        if (options.apocalypse.value) loadout.giveItem(player, CtfItems.flamethrowerStack(5))
        addEffect(player, MobEffects.RESISTANCE, 3 * 20, 17)
        addEffect(player, MobEffects.STRENGTH, 3 * 20, 1)
        addEffect(player, MobEffects.INSTANT_HEALTH, 20, 20)
        addEffect(player, MobEffects.FIRE_RESISTANCE, 5 * 20, 0)
        addEffect(player, MobEffects.REGENERATION, 4 * 20, 10)
    }

    override fun onDeath(victim: ServerPlayer, killer: ServerPlayer?, source: DamageSource) {
        if (!started) return
        sideOf(victim)?.let { side ->
            val selectedMap = options.selectedMap
            clearSpawnArea(if (side == TeamSide.BLUE) selectedMap.blueSpawn else selectedMap.redSpawn)
        }
        combat.onPlayerDeath(victim)
        flags.onDeath(victim)
        rewards.onDeath(victim, killer)
    }

    override fun tick() {
        checkOutOfBounds()
        playerStates.tick()
        flags.tick()
        combat.tick()
        modifiers.tick()
        flags.checkCaptures()
        flags.checkEliminationWin()
        wizardMode.tick()
        updateActionBars()
    }

    override fun onAttackEntity(player: ServerPlayer, entity: Entity, hand: InteractionHand): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        return flags.interactWithEntity(player, entity)
    }

    override fun onAttackBlock(player: ServerPlayer, pos: BlockPos, direction: Direction): InteractionResult {
        if (!hasPlayer(player)) return InteractionResult.PASS
        return if (onBlockBreak(player, pos, level.getBlockState(pos))) InteractionResult.PASS else InteractionResult.FAIL
    }

    override fun onBlockBreak(player: ServerPlayer, pos: BlockPos, state: BlockState): Boolean {
        if (!hasPlayer(player)) return true
        if (!started) return false
        return inBounds(pos) && isBreakableBlock(state)
    }

    override fun onUseEntity(player: ServerPlayer, entity: Entity, hand: InteractionHand): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        if (shopInteractions.any { it.first == entity.uuid }) {
            shopManager.openShop(player, CtfShop.ID)
            return InteractionResult.SUCCESS
        }
        return flags.interactWithEntity(player, entity)
    }

    override fun onUseBlock(player: ServerPlayer, pos: BlockPos, hand: InteractionHand, hitResult: BlockHitResult): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        val stack = player.getItemInHand(hand)
        if (CtfItems.isBuildBlock(stack)) {
            val context = BlockPlaceContext(player, hand, stack, hitResult)
            if (!inBounds(context.clickedPos)) return InteractionResult.FAIL
            return (stack.item as BlockItem).place(context)
        }
        val itemId = CtfItems.customItemId(stack)
        if (itemId != null) return CtfItems.handleUse(this, player, hand, stack, hitResult)
        if (stack.item is BlockItem) return InteractionResult.FAIL
        return InteractionResult.PASS
    }

    override fun onUseItem(player: ServerPlayer, hand: InteractionHand): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        val stack = player.getItemInHand(hand)
        if (CtfItems.isBuildBlock(stack)) return InteractionResult.FAIL
        val itemId = CtfItems.customItemId(stack)
        if (itemId != null) return CtfItems.handleUse(this, player, hand, stack)
        if (stack.item is BlockItem) return InteractionResult.FAIL
        return InteractionResult.PASS
    }

    override fun shouldEliminate(player: ServerPlayer): Boolean {
        if (!options.elimination.value) return false
        val side = sideOf(player) ?: return false
        return flags.capturedCount(side.opponent) >= 2
    }

    override fun shouldEnd(alivePlayers: Collection<ServerPlayer>): Boolean {
        if (!started) return false
        return alivePlayers.none { sideOf(it) == TeamSide.RED } || alivePlayers.none { sideOf(it) == TeamSide.BLUE }
    }

    override fun onEnd() {
        cleanupWorldEntities()
        flags.clearCarriedOnEnd()
        val blueCaptured = flags.capturedCount(TeamSide.BLUE)
        val redCaptured = flags.capturedCount(TeamSide.RED)
        val winner = winningSide ?: when {
            blueCaptured > redCaptured -> TeamSide.BLUE
            redCaptured > blueCaptured -> TeamSide.RED
            else -> null
        }
        when (winner) {
            TeamSide.RED -> {
                sendTitle(playerManager.players, Component.literal("RED WINS").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), ::ClientboundSetTitleTextPacket)
                sendMessage(playerManager.players, Component.literal("Red team wins!").withStyle(ChatFormatting.RED))
            }
            TeamSide.BLUE -> {
                sendTitle(playerManager.players, Component.literal("BLUE WINS").withStyle(ChatFormatting.BLUE, ChatFormatting.BOLD), ::ClientboundSetTitleTextPacket)
                sendMessage(playerManager.players, Component.literal("Blue team wins!").withStyle(ChatFormatting.BLUE))
            }
            null -> {
                sendTitle(playerManager.players, Component.literal("- DRAW -").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD), ::ClientboundSetTitleTextPacket)
                sendMessage(playerManager.players, Component.literal("The game ended in a draw.").withStyle(ChatFormatting.GRAY))
            }
        }
        scoreboardManager.showResults(playerManager.players)
    }

    override fun onMapReset(mapManager: MapManager) = resetGame()

    override fun onCleanUp() = resetGame(resetPlayers = true)

    private fun resetGame(resetPlayers: Boolean = false) {
        cleanupWorldEntities()
        flags.reset()
        modifiers.reset()
        wizardMode.reset()
        if (resetPlayers) {
            playerManager.players.forEach(loadout::resetAttackSpeed)
        }
        playerStates.clear()
        winningSide = null
    }

    internal fun sideOf(player: ServerPlayer) = when (player.team) {
        redTeam -> TeamSide.RED
        blueTeam -> TeamSide.BLUE
        else -> null
    }

    internal fun playSound(pos: BlockPos, sound: Holder<SoundEvent>, volume: Float = 1.0f, pitch: Float = 1.0f) {
        playSound(pos, sound.value(), volume, pitch)
    }

    internal fun playSound(pos: BlockPos, sound: SoundEvent, volume: Float = 1.0f, pitch: Float = 1.0f) {
        level.playSound(null, pos.x + 0.5, pos.y + 0.5, pos.z + 0.5, sound, SoundSource.PLAYERS, volume, pitch)
    }

    internal fun addEffect(player: ServerPlayer, effect: Holder<MobEffect>, duration: Int, amplifier: Int) {
        player.addEffect(MobEffectInstance(effect, duration, amplifier, false, false))
    }

    internal fun addScore(player: ServerPlayer, objective: Objective, delta: Int) {
        val score = server.scoreboard.getOrCreatePlayerScore(player, objective, true)
        score.set(score.get() + delta)
    }

    internal fun inBounds(pos: BlockPos): Boolean {
        val bounds = mapManager.boundingBox ?: return false
        return pos.x in bounds.minX()..bounds.maxX() &&
            pos.y in bounds.minY()..bounds.maxY() &&
            pos.z in bounds.minZ()..bounds.maxZ()
    }

    private fun checkOutOfBounds() {
        val deathPlaneY = options.selectedMap.deathPlaneY
        for (player in playerManager.players.toList()) {
            if (player.isSpectator || player.isDeadOrDying) continue
            if (player.y < deathPlaneY || player.y >= OUT_OF_BOUNDS_Y) player.kill(level)
        }
    }

    private fun clearSpawnArea(center: BlockPos) {
        for (x in center.x - 1..center.x + 1) {
            for (y in center.y..center.y + 2) {
                for (z in center.z - 1..center.z + 1) {
                    val pos = BlockPos(x, y, z)
                    val state = level.getBlockState(pos)
                    if (state.`is`(BlockTags.WOOL) || state.block == Blocks.WARPED_PLANKS || state.block == Blocks.CRIMSON_PLANKS) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)
                    }
                }
            }
        }
    }

    private fun updateActionBars() {
        if (!started) return
        val remainingTicks = max(0, type.timeLimit - (tick + 1))
        val timeText = if (remainingTicks >= 1200) {
            "${remainingTicks / 1200}m ${(remainingTicks % 1200) / 20}s"
        } else {
            "${(remainingTicks + 19) / 20}s"
        }
        for (player in playerManager.players.toList()) {
            if (player.isSpectator) continue
            val message = if (flags.isActionBarPaused(player)) {
                Component.literal("You got a flag! Bring it back to your base!").withStyle(ChatFormatting.YELLOW)
            } else {
                val side = sideOf(player)
                val captured = side?.let(flags::capturedCount) ?: 0
                val carried = flags.isCarrying(player)
                Component.empty()
                    .append(Component.literal("Coins: ").withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(coins.balance(player).toString()).withStyle(ChatFormatting.GOLD))
                    .append(Component.literal(" | Gems: ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(gems.balance(player).toString()).withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(" | Flags: ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("$captured/2").withStyle(if (captured >= 2) ChatFormatting.GREEN else ChatFormatting.WHITE))
                    .append(if (carried) Component.literal(" | CARRIER").withStyle(ChatFormatting.YELLOW) else Component.empty())
                    .append(Component.literal(" | Time: ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(timeText).withStyle(ChatFormatting.WHITE))
            }
            player.sendSystemMessage(message, true)
        }
    }

    private fun spawnShops() {
        for (pos in options.selectedMap.shops) {
            val display = Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level)
            display.blockState = Blocks.CHEST.defaultBlockState()
            display.setPos(pos.x, pos.y + 1.0, pos.z)
            display.setTransformation(Transformation(Vector3f(-0.5f, -0.5f, -0.5f), Quaternionf(), Vector3f(1.25f, 1.25f, 1.25f), Quaternionf()))
            level.addFreshEntity(display)
            val interaction = Interaction(EntityTypes.INTERACTION, level)
            interaction.width = 1.5f
            interaction.height = 2.0f
            interaction.setPos(pos.x, pos.y + 0.5, pos.z)
            interaction.customName = Component.literal("Shop").withStyle(ChatFormatting.GOLD)
            level.addFreshEntity(interaction)
            shopInteractions += interaction.uuid to display.uuid
        }
    }

    private fun cleanupWorldEntities() {
        flags.cleanup()
        shopInteractions.forEach { (interactionUuid, displayUuid) ->
            level.getEntity(interactionUuid)?.discard()
            level.getEntity(displayUuid)?.discard()
        }
        shopInteractions.clear()
        combat.cleanup()
    }

    companion object : MinigameType, MinigameOptions<CtfOptions> {
        override val id = KevinsMinigames.id("ctf")
        override val name = "Capture the Flag"
        override val minPlayers = 2
        override val dimension: ResourceKey<Level> = ResourceKey.create(Registries.DIMENSION, id)
        override val gameMode = GameType.ADVENTURE
        override val options = CtfOptions()
        override val timeLimit get() = options.timeLimit.value
        override val respawnDelay = 5 * 20
        internal const val OUT_OF_BOUNDS_Y = 150.0

        fun isTeamWool(state: BlockState) =
            state.block == Blocks.WOOL.red || state.block == Blocks.WOOL.blue

        fun isBreakableBlock(state: BlockState) =
            isTeamWool(state) || state.block == Blocks.WARPED_PLANKS || state.block == Blocks.CRIMSON_PLANKS

        override fun create(server: MinecraftServer) = Ctf(server)
    }
}
