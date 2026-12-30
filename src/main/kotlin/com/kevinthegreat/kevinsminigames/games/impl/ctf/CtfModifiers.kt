package com.kevinthegreat.kevinsminigames.games.impl.ctf

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import kotlin.random.Random

internal class CtfModifiers(private val game: Ctf) {
    private var coinRainTimer = 0
    private var apocalypseTimer = 0
    private var luckyBlockTimer = 0

    fun reset() {
        coinRainTimer = 0
        apocalypseTimer = 0
        luckyBlockTimer = 0
    }

    fun tick() {
        if (!game.started) return
        if (Ctf.options.coinRain.value) {
            coinRainTimer++
            if (coinRainTimer >= 40) {
                coinRainTimer = 0
                game.combat.spawnCoinRainPickup()
            }
        }
        if (Ctf.options.apocalypse.value) {
            apocalypseTimer++
            if (apocalypseTimer >= 400) {
                apocalypseTimer = 0
                game.combat.spawnZombie(game.combat.randomMapPosition(), TeamSide.RED, false)
            }
        }
        if (Ctf.options.luckyBlocks.value) {
            luckyBlockTimer++
            if (luckyBlockTimer >= 350) {
                luckyBlockTimer = 0
                val pos = game.combat.randomMapPosition()
                val item = ItemEntity(game.level, pos.x, pos.y + 0.5, pos.z, CtfItems.luckyBlockStack())
                item.setDefaultPickUpDelay()
                game.level.addFreshEntity(item)
            }
        }
    }

    fun onKill(killer: ServerPlayer) {
        if (Ctf.options.luckyBlocks.value) game.loadout.giveItem(killer, CtfItems.luckyBlockStack())
    }

    fun useLuckyBlock(player: ServerPlayer) {
        when (Random.nextInt(6)) {
            0 -> { game.coins.deposit(player, 20); player.sendSystemMessage(Component.literal("Lucky! +20 Coins").withStyle(ChatFormatting.GOLD)) }
            1 -> { game.gems.deposit(player, 10); player.sendSystemMessage(Component.literal("Lucky! +10 Gems").withStyle(ChatFormatting.GREEN)) }
            2 -> { game.loadout.giveItem(player, CtfItems.potionStack(CtfItems.ITEM_SPEED_POTION, "Speed Potion")); player.sendSystemMessage(Component.literal("Lucky! A Speed Potion").withStyle(ChatFormatting.YELLOW)) }
            3 -> { game.loadout.giveItem(player, ItemStack(Items.GOLDEN_APPLE, 2)); player.sendSystemMessage(Component.literal("Lucky! Golden Apples").withStyle(ChatFormatting.YELLOW)) }
            4 -> { game.loadout.giveItem(player, CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_SMOKE_BOMB, "Smoke Bomb", 1, 3)); player.sendSystemMessage(Component.literal("Lucky! A Smoke Bomb").withStyle(ChatFormatting.YELLOW)) }
            else -> {
                game.combat.spawnTimedExplosion(player, player.position())
                player.sendSystemMessage(Component.literal("Unlucky! TNT!").withStyle(ChatFormatting.RED))
            }
        }
    }
}
