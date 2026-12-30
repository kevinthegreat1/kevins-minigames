package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.shops.Currency
import com.kevinthegreat.kevinsminigames.shops.ItemCurrency
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.shops.ShopMenu
import com.kevinthegreat.kevinsminigames.shops.ShopOffer
import com.kevinthegreat.kevinsminigames.utils.ShopPurchaseResult
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.SimpleMenuProvider

class ShopManager(private val minigame: Minigame) {
    fun getShop(id: Identifier) = minigame.shops[id]

    fun getOffer(shopId: Identifier, offerId: Identifier) = getShop(shopId)?.getOffer(offerId)

    fun openShop(player: ServerPlayer, shopId: Identifier) =
        getShop(shopId)?.let { openShop(player, it) } ?: false

    fun openShop(player: ServerPlayer, shop: Shop): Boolean {
        if (!minigame.hasPlayer(player)) return false
        val provider = SimpleMenuProvider(
            { containerId, _, _ -> ShopMenu(minigame, this, shop, player, containerId) },
            shop.title,
        )
        return player.openMenu(provider).isPresent
    }

    fun purchase(player: ServerPlayer, shopId: Identifier, offerId: Identifier): ShopPurchaseResult {
        val shop = getShop(shopId) ?: return ShopPurchaseResult.NOT_FOUND
        val offer = shop.getOffer(offerId) ?: return ShopPurchaseResult.NOT_FOUND
        return purchase(player, shop, offer)
    }

    fun purchase(player: ServerPlayer, shop: Shop, offer: ShopOffer): ShopPurchaseResult {
        if (!minigame.hasPlayer(player)) return ShopPurchaseResult.NOT_IN_GAME
        if (shop.getOffer(offer.id) !== offer || !offer.visible(player)) return ShopPurchaseResult.NOT_FOUND
        if (!offer.canPurchase(player)) return ShopPurchaseResult.CANNOT_PURCHASE

        val cost = offer.cost(player)
        if (!offer.currency.canAfford(player, cost)) return offer.currency.result()
        if (!offer.currency.withdraw(player, cost)) return offer.currency.result()

        if (!offer.onPurchase(player)) {
            offer.currency.deposit(player, cost)
            return ShopPurchaseResult.PURCHASE_FAILED
        }

        return ShopPurchaseResult.SUCCESS
    }

    private fun Currency.result() = when (this) {
        is ItemCurrency -> ShopPurchaseResult.NOT_ENOUGH_ITEMS
        else -> ShopPurchaseResult.NOT_ENOUGH_CURRENCY
    }
}
