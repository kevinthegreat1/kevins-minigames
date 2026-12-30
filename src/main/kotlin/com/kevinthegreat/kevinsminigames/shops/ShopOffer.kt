package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.component.ItemLore

data class ShopOffer(
    val id: Identifier,
    val icon: ItemStackTemplate,
    val display: Component,
    val currency: Currency,
    val cost: Int,
    val canPurchase: (ServerPlayer) -> Boolean = { true },
    val onPurchase: (ServerPlayer) -> Boolean = { true },
) {
    val iconStack = icon.withCount(1).create()
        .also { require(!it.isEmpty) { "Shop offer icon template must create a valid item stack" } }
        .also { it.set(DataComponents.CUSTOM_NAME, display) }
        .also {
            it.set(
                DataComponents.LORE,
                ItemLore(
                    listOf(
                        Component.literal("Cost: $cost ").append(currency.displayName),
                        Component.literal("Click to purchase"),
                    )
                ),
            )
        }
        get() = field.copy()

    init {
        require(cost > 0) { "Cost must be positive" }
    }
}
