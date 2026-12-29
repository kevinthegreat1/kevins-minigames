package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.server.level.ServerPlayer

interface Currency {
    fun balance(player: ServerPlayer): Int

    fun canAfford(player: ServerPlayer, amount: Int) = amount in 0..balance(player)

    fun withdraw(player: ServerPlayer, amount: Int): Boolean

    fun deposit(player: ServerPlayer, amount: Int)
}
