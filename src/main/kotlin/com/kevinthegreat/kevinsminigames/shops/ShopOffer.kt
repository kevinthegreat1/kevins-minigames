package com.kevinthegreat.kevinsminigames.shops

import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.component.ItemLore

class ShopOffer(
    val id: Identifier,
    val slot: Int,
    val icon: ItemStackTemplate,
    val currency: Currency,
    val cost: (ServerPlayer) -> Int,
    val display: (ServerPlayer) -> Component,
    val lore: (ServerPlayer, Int) -> List<Component> = { _, price ->
        listOf(
            Component.literal("Cost: $price ").append(currency.displayName),
            Component.literal("Click to purchase"),
        )
    },
    val canPurchase: (ServerPlayer) -> Boolean = { true },
    val onPurchase: (ServerPlayer) -> Boolean = { true },
    val visible: (ServerPlayer) -> Boolean = { true },
) {
    fun iconStack(player: ServerPlayer): ItemStack {
        val price = cost(player)
        require(price > 0) { "Cost must be positive" }
        return icon.create()
            .also { require(!it.isEmpty) { "Shop offer icon template must create a valid item stack" } }
            .also { it.set(DataComponents.ITEM_NAME, display(player)) }
            .also { it.set(DataComponents.LORE, ItemLore(lore(player, price))) }
    }
}
