package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer

data class ShopOffer(
    val id: Identifier,
    val display: Component,
    val currency: Currency,
    val cost: Int,
    val canPurchase: (ServerPlayer) -> Boolean = { true },
    val onPurchase: (ServerPlayer) -> Boolean = { true },
) {
    init {
        require(cost > 0) { "Cost must be positive" }
    }
}
