package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer

class Shop(val id: Identifier, val title: Component, val offers: List<ShopOffer>) {
    val rows = Math.ceilDiv((offers.maxOfOrNull { it.slot } ?: 0) + 1, 9)

    init {
        require(offers.size <= 54) { "Shop cannot have more than 54 offers" }
        require(offers.map { it.id }.toSet().size == offers.size) { "Shop offers must have unique ids" }
        require(offers.all { it.slot in 0..53 }) { "Shop offer slots must be between 0 and 53" }
    }

    fun getOffer(id: Identifier) = offers.firstOrNull { it.id == id }

    fun getOffer(slot: Int, player: ServerPlayer) = offers.firstOrNull { it.slot == slot && it.visible(player) }
}
