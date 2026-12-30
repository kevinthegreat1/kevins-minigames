package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.utils.sendMessage
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.math.max

internal class CtfRewards(private val game: Ctf) {
    fun onDeath(victim: ServerPlayer, killer: ServerPlayer?) {
        val victimState = game.playerStates.state(victim)
        victimState.killStreak = 0
        victimState.killStreakTimer = 0
        val gemScore = game.gems.balance(victim)
        val stolen = if (gemScore > 0) max(1, gemScore / 4) else 0
        if (stolen > 0) {
            game.gems.withdraw(victim, stolen)
            victim.sendSystemMessage(Component.literal("You lost $stolen Gems!").withStyle(ChatFormatting.GRAY))
        }
        val killerSide = killer?.let(game::sideOf)
        if (killer != null && killer != victim && killerSide != null && killerSide != game.sideOf(victim)) {
            val killerState = game.playerStates.state(killer)
            killerState.killStreak++
            killerState.killStreakTimer = 1200
            game.coins.deposit(killer, 12)
            game.gems.deposit(killer, stolen + 6)
            if (game.loadout.countItem(killer, Items.BREAD) < 61) game.loadout.giveItem(killer, ItemStack(Items.BREAD, 4))
            if (game.loadout.countItem(killer, Items.ARROW) < 61) game.loadout.giveItem(killer, ItemStack(Items.ARROW, 4))
            game.addEffect(killer, MobEffects.INSTANT_HEALTH, 1, 0)
            game.modifiers.onKill(killer)
            killer.sendSystemMessage(Component.empty()
                .append(Component.literal("Killed ").withStyle(ChatFormatting.GRAY))
                .append(victim.displayName)
                .append(Component.literal(" (+12 Coins)").withStyle(ChatFormatting.GOLD)))
            announceKillStreak(killer, killerState.killStreak)
        }
    }

    private fun announceKillStreak(killer: ServerPlayer, streak: Int) {
        val message = when (streak) {
            3 -> Component.empty()
                .append(killer.displayName)
                .append(Component.literal(" is on a ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("3").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" kill streak! Bazinga!").withStyle(ChatFormatting.GOLD))
            5 -> Component.empty()
                .append(killer.displayName)
                .append(Component.literal(" is on a ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("5").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(" kill streak! Holy Moly!").withStyle(ChatFormatting.GOLD))
            10 -> Component.empty()
                .append(killer.displayName)
                .append(Component.literal(" is ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("UNSTOPPABLE").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" with a 10 kill streak!").withStyle(ChatFormatting.GOLD))
            else -> return
        }
        sendMessage(game.playerManager.players, message)
    }
}
