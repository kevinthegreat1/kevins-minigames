package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.utils.sendMessage
import com.mojang.math.Transformation
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Display
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.Interaction
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.UUID

internal enum class TeamSide(val displayName: String) {
    RED("Red"),
    BLUE("Blue"),
    ;

    val opponent get() = if (this == RED) BLUE else RED
}

internal enum class FlagType(
    val owner: TeamSide,
    val capturingTeam: TeamSide,
    val woolColor: DyeColor,
    val displayName: String,
    val color: ChatFormatting,
) {
    GREEN(TeamSide.BLUE, TeamSide.RED, DyeColor.LIME, "Green Flag", ChatFormatting.GREEN),
    AQUA(TeamSide.BLUE, TeamSide.RED, DyeColor.LIGHT_BLUE, "Aqua Flag", ChatFormatting.AQUA),
    LIGHT_PURPLE(TeamSide.RED, TeamSide.BLUE, DyeColor.MAGENTA, "Magenta Flag", ChatFormatting.LIGHT_PURPLE),
    YELLOW(TeamSide.RED, TeamSide.BLUE, DyeColor.YELLOW, "Yellow Flag", ChatFormatting.YELLOW),
    ;

    val woolBlock: Block get() = Blocks.WOOL.pick(woolColor)
    val woolItem: Item get() = Items.WOOL.pick(woolColor)
}

private enum class FlagStatus { HOME, CARRIED, DROPPED, CAPTURED }

private class FlagState(val type: FlagType) {
    var status = FlagStatus.HOME
    var holder: UUID? = null
    var dropTicks = 0
    var display: Display.BlockDisplay? = null
    var interaction: Interaction? = null
}

internal class CtfFlags(private val game: Ctf) {
    private val flags = FlagType.entries.associateWith { FlagState(it) }
    private val carryPause = mutableMapOf<UUID, Int>()

    fun reset() {
        flags.values.forEach {
            it.status = FlagStatus.HOME
            it.holder = null
            it.dropTicks = 0
        }
        carryPause.clear()
    }

    fun cleanup() {
        flags.values.forEach(::removeFlagEntities)
        carryPause.clear()
    }

    fun spawnAll() {
        flags.values.forEach(::spawnFlagAtHome)
    }

    fun clearCarriedOnEnd() {
        game.playerManager.players.forEach { player ->
            val flag = carryingFlag(player) ?: return@forEach
            flag.holder = null
            flag.status = FlagStatus.HOME
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY)
        }
    }

    fun onPlayerRemoved(player: ServerPlayer) {
        carryPause.remove(player.uuid)
        val carried = carryingFlag(player) ?: return
        carried.holder = null
        returnFlagHome(carried, announce = true)
    }

    fun carryingFlagType(player: ServerPlayer) = carryingFlag(player)?.type

    fun isCarrying(player: ServerPlayer) = carryingFlag(player) != null

    fun isActionBarPaused(player: ServerPlayer) = (carryPause[player.uuid] ?: 0) > 0

    fun interactWithEntity(player: ServerPlayer, entity: Entity): InteractionResult {
        val flag = flagForEntity(entity) ?: return InteractionResult.PASS
        return interactWithFlag(player, flag)
    }

    fun onDeath(victim: ServerPlayer) {
        carryingFlag(victim)?.let { dropFlag(it, victim) }
    }

    private fun carryingFlag(player: ServerPlayer) =
        flags.values.firstOrNull { it.status == FlagStatus.CARRIED && it.holder == player.uuid }

    private fun flagForEntity(entity: Entity) =
        flags.values.firstOrNull { it.interaction?.id == entity.id }

    private fun interactWithFlag(player: ServerPlayer, flag: FlagState): InteractionResult {
        val side = game.sideOf(player) ?: return InteractionResult.CONSUME
        if (carryingFlag(player) != null) {
            player.sendSystemMessage(Component.literal("You already have a flag!").withStyle(ChatFormatting.RED))
            return InteractionResult.SUCCESS
        }
        when (flag.status) {
            FlagStatus.HOME -> {
                if (side == flag.type.owner) {
                    player.sendSystemMessage(Component.literal("You can't grab your own flag!").withStyle(ChatFormatting.RED))
                } else {
                    pickupFlag(flag, player)
                }
            }
            FlagStatus.DROPPED -> {
                if (side == flag.type.owner) {
                    returnFlagHome(flag, announce = true)
                } else {
                    pickupFlag(flag, player)
                }
            }
            FlagStatus.CARRIED, FlagStatus.CAPTURED -> {}
        }
        return InteractionResult.SUCCESS
    }

    private fun dropFlag(flag: FlagState, player: ServerPlayer) {
        flag.holder = null
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY)
        if (player.y < Ctf.options.selectedMap.deathPlaneY || player.y >= Ctf.OUT_OF_BOUNDS_Y) {
            returnFlagHome(flag, announce = true)
            return
        }
        flag.status = FlagStatus.DROPPED
        val pos = player.position()
        flag.dropTicks = 0
        spawnFlagEntities(flag, pos.add(0.0, 1.0, 0.0), pos.add(0.0, 0.25, 0.0))
        sendMessage(
            game.playerManager.players, Component.empty()
            .append(player.displayName)
            .append(Component.literal(" has dropped the ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(flag.type.displayName).withStyle(flag.type.color, ChatFormatting.BOLD))
            .append(Component.literal("!").withStyle(ChatFormatting.GRAY)))
    }

    fun tick() {
        if (!game.started) return
        for (flag in flags.values) {
            if (flag.status == FlagStatus.DROPPED) {
                flag.dropTicks++
                if (flag.dropTicks >= 300) returnFlagHome(flag, announce = true)
            } else if (flag.status == FlagStatus.CARRIED) {
                val player = game.playerManager.players.firstOrNull { it.uuid == flag.holder }
                if (player == null) {
                    returnFlagHome(flag, announce = false)
                } else if (player.isAlive) {
                    game.addEffect(player, MobEffects.GLOWING, 20, 0)
                    if (player.getItemBySlot(EquipmentSlot.HEAD).item != flag.type.woolItem) {
                        player.setItemSlot(EquipmentSlot.HEAD, CtfItems.flagItemStack(game, flag.type))
                    }
                }
            }
        }
        carryPause.entries.forEach { it.setValue(it.value - 1) }
        carryPause.entries.removeIf { it.value <= 0 }
    }

    fun checkCaptures() {
        if (!game.started) return
        for (player in game.playerManager.players.toList()) {
            if (!game.started) break
            if (player.isSpectator) continue
            val side = game.sideOf(player) ?: continue
            val flag = carryingFlag(player) ?: continue
            if (flag.type.capturingTeam != side) continue
            val dropoff = if (side == TeamSide.BLUE) Ctf.options.selectedMap.blueDropoff else Ctf.options.selectedMap.redDropoff
            if (player.distanceToSqr(dropoff) <= 6.25) captureFlag(flag, player)
        }
    }

    fun capturedCount(side: TeamSide) =
        flags.values.count { it.status == FlagStatus.CAPTURED && it.type.capturingTeam == side }

    fun checkEliminationWin() {
        if (!game.started || !Ctf.options.elimination.value) return
        val winner = TeamSide.entries.firstOrNull { side ->
            capturedCount(side) >= 2 && game.playerManager.players.none { game.sideOf(it) == side.opponent && !game.isEliminated(it) }
        } ?: return
        game.winningSide = winner
        game.requestEnd()
    }

    private fun spawnFlagAtHome(flag: FlagState) {
        flag.status = FlagStatus.HOME
        flag.holder = null
        flag.dropTicks = 0
        val home = Ctf.options.selectedMap.homeOf(flag.type)
        val x = home.x + 0.5
        val z = home.z + 0.5
        spawnFlagEntities(flag, Vec3(x, home.y + 1.0, z), Vec3(x, home.y + 0.25, z))
    }

    private fun spawnFlagEntities(flag: FlagState, displayPos: Vec3, interactionPos: Vec3) {
        removeFlagEntities(flag)
        val display = Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, game.level)
        display.blockState = flag.type.woolBlock.defaultBlockState()
        display.setPos(displayPos.x, displayPos.y, displayPos.z)
        display.setTransformation(Transformation(Vector3f(-0.5f, -0.5f, -0.5f), Quaternionf(), Vector3f(1f, 1f, 1f), Quaternionf()))
        display.setGlowingTag(true)
        game.level.addFreshEntity(display)
        val interaction = Interaction(EntityTypes.INTERACTION, game.level)
        interaction.width = 1.5f
        interaction.height = 1.5f
        interaction.setPos(interactionPos.x, interactionPos.y, interactionPos.z)
        interaction.customName = Component.literal(flag.type.displayName).withStyle(flag.type.color)
        game.level.addFreshEntity(interaction)
        flag.display = display
        flag.interaction = interaction
    }

    private fun removeFlagEntities(flag: FlagState) {
        flag.display?.discard()
        flag.interaction?.discard()
        flag.display = null
        flag.interaction = null
    }

    private fun pickupFlag(flag: FlagState, player: ServerPlayer) {
        if (carryingFlag(player) != null) return
        flag.status = FlagStatus.CARRIED
        flag.holder = player.uuid
        flag.dropTicks = 0
        removeFlagEntities(flag)
        player.setItemSlot(EquipmentSlot.HEAD, CtfItems.flagItemStack(game, flag.type))
        game.addEffect(player, MobEffects.GLOWING, 40, 0)
        game.addScore(player, game.flagsStolenObjective, 1)
        game.coins.deposit(player, 20)
        game.gems.deposit(player, 8)
        carryPause[player.uuid] = 60
        sendMessage(
            game.playerManager.players, Component.empty()
            .append(player.displayName)
            .append(Component.literal(" has stolen the ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(flag.type.displayName).withStyle(flag.type.color, ChatFormatting.BOLD))
            .append(Component.literal("!").withStyle(ChatFormatting.GRAY)))
        game.playSound(player.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS[0], 3.0f, 1.0f)
    }

    private fun returnFlagHome(flag: FlagState, announce: Boolean) {
        spawnFlagAtHome(flag)
        if (announce) {
            sendMessage(
                game.playerManager.players, Component.empty()
                .append(Component.literal("The ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(flag.type.displayName).withStyle(flag.type.color, ChatFormatting.BOLD))
                .append(Component.literal(" has been returned!").withStyle(ChatFormatting.GRAY)))
        }
    }

    private fun captureFlag(flag: FlagState, player: ServerPlayer) {
        flag.status = FlagStatus.CAPTURED
        flag.holder = null
        removeFlagEntities(flag)
        player.setItemSlot(EquipmentSlot.HEAD, CtfItems.armorStack(game, player, EquipmentSlot.HEAD))
        game.addScore(player, game.flagsCapturedObjective, 1)
        game.coins.deposit(player, 80)
        game.gems.deposit(player, 30)
        val side = flag.type.capturingTeam
        val sideComponent = Component.literal("[${side.displayName.uppercase()}]").withStyle(
            if (side == TeamSide.RED) ChatFormatting.RED else ChatFormatting.BLUE
        )
        sendMessage(
            game.playerManager.players, Component.empty()
            .append(player.displayName)
            .append(Component.literal(" has captured the ").withStyle(ChatFormatting.GRAY))
            .append(Component.literal(flag.type.displayName).withStyle(flag.type.color, ChatFormatting.BOLD))
            .append(Component.literal(" for ").withStyle(ChatFormatting.GRAY))
            .append(sideComponent)
            .append(Component.literal("!").withStyle(ChatFormatting.GRAY)))
        game.playSound(player.blockPosition(), SoundEvents.GOAT_HORN_SOUND_VARIANTS[1], 4.0f, 1.0f)
        if (capturedCount(side) >= 2) {
            if (Ctf.options.elimination.value) {
                val losing = if (side == TeamSide.RED) TeamSide.BLUE else TeamSide.RED
                sendMessage(game.playerManager.players, Component.literal("${losing.displayName} has lost both flags! They will no longer respawn on death.").withStyle(if (losing == TeamSide.RED) ChatFormatting.RED else ChatFormatting.BLUE))
                checkEliminationWin()
            } else {
                game.winningSide = side
                game.requestEnd()
            }
        }
    }
}
