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
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import com.kevinthegreat.kevinsminigames.options.TeamOptions
import com.kevinthegreat.kevinsminigames.shops.ScoreboardCurrency
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import com.kevinthegreat.kevinsminigames.utils.sendMessage
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import com.mojang.math.Transformation
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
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
import net.minecraft.util.Prediction
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.*
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.*
import kotlin.math.max

class Ctf(server: MinecraftServer) : GameWithOptions<Ctf.Companion>(Companion, server), GameWithMap, PvpGame, EliminationGame {
    override val map get() = options.selectedMap.map

    private val redTeam = addTeam("red", TeamColor.RED)
    private val blueTeam = addTeam("blue", TeamColor.BLUE)

    override val teams get() = mapOf(
        redTeam to TeamOptions(spawn = SpawnOptions(options.selectedMap.redSpawn, 180f, 0f)),
        blueTeam to TeamOptions(spawn = SpawnOptions(options.selectedMap.blueSpawn, 0f, 0f)),
    )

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

    override val objectives = mapOf(
        coinsObjective to ObjectiveOptions(),
        gemsObjective to ObjectiveOptions(),
        killsObjective to ObjectiveOptions(),
        flagsStolenObjective to ObjectiveOptions(),
        flagsCapturedObjective to ObjectiveOptions(),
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

    private val playerStates = mutableMapOf<UUID, CtfPlayerState>()
    private val shopInteractions = mutableListOf<Pair<Interaction, Display.BlockDisplay>>()
    internal var winningSide: TeamSide? = null

    override fun removePlayer(player: ServerPlayer): Boolean {
        val removed = super.removePlayer(player)
        if (removed) {
            if (started) flags.onPlayerRemoved(player)
            playerStates.remove(player.uuid)
            wizardMode.removePlayer(player)
            player.getAttribute(Attributes.ATTACK_SPEED)?.baseValue = Attributes.DEFAULT_ATTACK_SPEED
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
        if (player.uuid in playerStates) return
        val state = CtfPlayerState()
        playerStates[player.uuid] = state
        coins.deposit(player, 15)
        wizardMode.initialize(state)
    }

    override fun onPlayerSpawn(player: ServerPlayer) {
        applyAttackSpeed(player)
        applyGear(player)
        if (!options.wizardBattle.value) giveItem(player, ItemStack(Items.ARROW, 12))
        giveItem(player, ItemStack(Items.BREAD, 8))
        giveItem(player, CtfItems.teamWoolStack(sideOf(player), 32))
        if (options.apocalypse.value) giveItem(player, CtfItems.flamethrowerStack(5))
    }

    override fun onDeath(victim: ServerPlayer, killer: ServerPlayer?, source: DamageSource) {
        if (!started) return
        flags.onDeath(victim)
        val killerSide = killer?.let(::sideOf)
        if (killer != null && killer != victim && killerSide != null && killerSide != sideOf(victim)) {
            val killerState = state(killer)
            killerState.kills++
            coins.deposit(killer, 12)
            val gemScore = gems.balance(victim)
            val stolen = if (gemScore > 0) max(1, gemScore / 4) else 0
            if (stolen > 0) {
                gems.withdraw(victim, stolen)
                victim.sendSystemMessage(Component.literal("You lost $stolen Gems!").withStyle(ChatFormatting.GRAY))
            }
            gems.deposit(killer, stolen + 6)
            modifiers.onKill(killer)
            killer.sendSystemMessage(Component.empty()
                .append(Component.literal("Killed ").withStyle(ChatFormatting.GRAY))
                .append(victim.displayName)
                .append(Component.literal(" (+12 Coins)").withStyle(ChatFormatting.GOLD)))
            if (killerState.kills == 3 || killerState.kills == 5 || killerState.kills == 10) {
                sendMessage(playerManager.players, Component.empty()
                    .append(killer.displayName)
                    .append(Component.literal(" is on a ${killerState.kills} kill streak!").withStyle(ChatFormatting.GOLD)))
            }
        }
    }

    override fun tick() {
        checkDeathPlane()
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

    override fun onBlockBreak(player: ServerPlayer, pos: BlockPos, state: BlockState): Boolean {
        if (!hasPlayer(player)) return true
        if (!started) return false
        val bounds = mapManager.boundingBox ?: return false
        if (pos.x !in bounds.minX()..bounds.maxX() || pos.y !in bounds.minY()..bounds.maxY() || pos.z !in bounds.minZ()..bounds.maxZ()) return false
        return state.block == Blocks.WOOL.red || state.block == Blocks.WOOL.blue ||
            state.block == Blocks.WARPED_PLANKS || state.block == Blocks.CRIMSON_PLANKS
    }

    override fun onUseEntity(player: ServerPlayer, entity: Entity, hand: InteractionHand): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        if (shopInteractions.any { it.first.id == entity.id }) {
            shopManager.openShop(player, CtfShop.ID)
            return InteractionResult.SUCCESS
        }
        return flags.interactWithEntity(player, entity)
    }

    override fun onUseBlock(player: ServerPlayer, pos: BlockPos, hand: InteractionHand, hitResult: BlockHitResult): InteractionResult {
        if (!started || !hasPlayer(player) || player.isSpectator) return InteractionResult.PASS
        val stack = player.getItemInHand(hand)
        if (CtfItems.isBuildBlock(stack)) {
            val target = BlockPlaceContext(player, hand, stack, hitResult).clickedPos
            val bounds = mapManager.boundingBox ?: return InteractionResult.FAIL
            if (target.x !in bounds.minX()..bounds.maxX() ||
                target.y !in bounds.minY()..bounds.maxY() ||
                target.z !in bounds.minZ()..bounds.maxZ()
            ) return InteractionResult.FAIL
            return InteractionResult.PASS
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
        if (!options.elimination.value || !started) return false
        if (flags.capturedCount(TeamSide.BLUE) >= 2 && alivePlayers.none { sideOf(it) == TeamSide.RED }) return true
        if (flags.capturedCount(TeamSide.RED) >= 2 && alivePlayers.none { sideOf(it) == TeamSide.BLUE }) return true
        return false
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

    override fun onMapReset(mapManager: MapManager) {
        cleanupWorldEntities()
        flags.reset()
        modifiers.reset()
        wizardMode.reset()
        playerStates.clear()
        winningSide = null
    }

    override fun onCleanUp() {
        cleanupWorldEntities()
        flags.reset()
        modifiers.reset()
        wizardMode.reset()
        playerManager.players.forEach { player ->
            player.getAttribute(Attributes.ATTACK_SPEED)?.baseValue = Attributes.DEFAULT_ATTACK_SPEED
        }
        playerStates.clear()
        winningSide = null
    }

    internal fun state(player: ServerPlayer) = playerStates.getOrPut(player.uuid, ::CtfPlayerState)

    internal fun sideOf(player: ServerPlayer) = when (player.team) {
        redTeam -> TeamSide.RED
        blueTeam -> TeamSide.BLUE
        else -> null
    }

    internal fun applyAttackSpeed(player: ServerPlayer) {
        player.getAttribute(Attributes.ATTACK_SPEED)?.baseValue = if (options.pvpVersion.value) 100000.0 else 4.0
    }

    internal fun applyGear(player: ServerPlayer) {
        val state = state(player)
        if (sideOf(player) == null) return
        applyArmor(player)
        if (options.wizardBattle.value) {
            wizardMode.giveScrolls(player, state)
        } else {
            player.inventory.setItem(0, CtfItems.swordStack(this, player))
            player.inventory.setItem(1, CtfItems.bowStack(this, player))
            player.inventory.setItem(2, if (state.hasShears) CtfItems.shearsStack(this) else ItemStack.EMPTY)
            player.inventory.setItem(3, if (state.hasAxe) CtfItems.axeStack(this) else ItemStack.EMPTY)
            onInventoryChanged(player)
        }
    }

    internal fun applyArmor(player: ServerPlayer) {
        if (sideOf(player) == null) return
        val carrying = flags.carryingFlagType(player)
        for (slot in listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            if (slot == EquipmentSlot.HEAD && carrying != null) {
                player.setItemSlot(slot, CtfItems.flagItemStack(carrying))
            } else {
                player.setItemSlot(slot, CtfItems.armorStack(this, player, slot))
            }
        }
        onInventoryChanged(player)
    }

    internal fun updateSword(player: ServerPlayer) {
        removeItems(player) { CtfItems.isMeleeItem(it) }
        giveItem(player, CtfItems.swordStack(this, player))
    }

    internal fun updateBow(player: ServerPlayer) {
        removeItems(player) { it.item == Items.BOW }
        giveItem(player, CtfItems.bowStack(this, player))
    }

    private fun removeItems(player: ServerPlayer, predicate: (ItemStack) -> Boolean) {
        player.inventory.clearOrCountMatchingItems(predicate, false, -1, player.inventoryMenu.getCraftSlots())
        onInventoryChanged(player)
    }

    internal fun giveItem(player: ServerPlayer, stack: ItemStack) {
        if (stack.isEmpty) return
        player.inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)
        onInventoryChanged(player)
    }

    internal fun countItem(player: ServerPlayer, id: String) =
        player.inventory.clearOrCountMatchingItems({ CtfItems.customItemId(it) == id }, true, Int.MAX_VALUE, player.inventoryMenu.getCraftSlots())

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

    private fun checkDeathPlane() {
        val deathPlaneY = options.selectedMap.deathPlaneY
        for (player in playerManager.players.toList()) {
            if (player.isSpectator || player.isDeadOrDying) continue
            if (player.y < deathPlaneY) player.kill(level)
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
                val captured = flags.capturedCount(side?.opponent ?: TeamSide.RED)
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
            shopInteractions += interaction to display
        }
    }

    private fun cleanupWorldEntities() {
        flags.cleanup()
        shopInteractions.forEach { (interaction, display) ->
            interaction.discard()
            display.discard()
        }
        shopInteractions.clear()
        combat.cleanup()
    }

    companion object : MinigameType, MinigameOptions<CtfOptions> {
        override val id = KevinsMinigames.id("ctf")
        override val name = "Capture the Flag"
        override val minPlayers = 2
        override val dimension: ResourceKey<Level> = ResourceKey.create(Registries.DIMENSION, id)
        override val gameMode = GameType.SURVIVAL
        override val options = CtfOptions()
        override val timeLimit get() = options.timeLimit.value
        override val respawnDelay = 5 * 20

        override fun create(server: MinecraftServer) = Ctf(server)
    }
}
