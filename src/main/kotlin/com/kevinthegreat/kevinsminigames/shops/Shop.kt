package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier

class Shop(val id: Identifier, val title: Component, val offers: List<ShopOffer>) {
    init {
        require(offers.size <= 54) { "Shop cannot have more than 54 offers" }
        require(offers.map { it.id }.toSet().size == offers.size) { "Shop offers must have unique ids" }
    }

    fun getOffer(id: Identifier) = offers.firstOrNull { it.id == id }
}
