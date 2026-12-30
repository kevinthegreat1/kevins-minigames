package com.kevinthegreat.kevinsminigames.shops

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.managers.ShopManager
import com.kevinthegreat.kevinsminigames.utils.ShopPurchaseResult
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack

class ShopMenu(
    private val minigame: Minigame<*>,
    private val shopManager: ShopManager,
    private val shop: Shop,
    private val player: ServerPlayer,
    containerId: Int,
) : AbstractContainerMenu(menuType(rowsFor(shop)), containerId) {
    private val containerRows = rowsFor(shop)
    private val container = SimpleContainer(containerRows * 9)

    /**
     * @see net.minecraft.world.inventory.ChestMenu
     */
    init {
        container.startOpen(player)
        for (slot in 0 until containerRows * 9) {
            if (slot < shop.offers.size) {
                container.setItem(slot, shop.offers[slot].iconStack)
            }
            addSlot(ShopSlot(container, slot, 8 + slot % 9 * 18, 18 + slot / 9 * 18))
        }
        addStandardInventorySlots(player.inventory, 8, 18 + containerRows * 18 + 13)
    }

    override fun clicked(slotIndex: Int, buttonNum: Int, containerInput: ContainerInput, player: Player) {
        if (slotIndex !in 0 until containerRows * 9) return super.clicked(slotIndex, buttonNum, containerInput, player)
        if (slotIndex >= shop.offers.size || containerInput != ContainerInput.PICKUP || buttonNum != CONTAINER_CLICK_PRIMARY) return
        if (player !is ServerPlayer) return
        val offer = shop.offers[slotIndex]
        val result = shopManager.purchase(player, shop, offer)
        if (result == ShopPurchaseResult.SUCCESS) {
            player.sendSystemMessage(Component.empty().append("Purchased ").append(offer.display))
        } else {
            player.sendSystemMessage(Component.literal("Purchase failed: ${result.reason}"))
        }
    }

    override fun quickMoveStack(player: Player, slotIndex: Int) = ItemStack.EMPTY

    override fun stillValid(player: Player) = player === this.player && minigame.hasPlayer(player)

    override fun removed(player: Player) {
        super.removed(player)
        container.stopOpen(player)
    }

    private class ShopSlot(container: Container, slot: Int, x: Int, y: Int) : Slot(container, slot, x, y, Section.CONTAINER) {
        override fun mayPlace(stack: ItemStack) = false

        override fun mayPickup(player: Player) = false
    }

    companion object {
        private fun rowsFor(shop: Shop) = Math.ceilDiv(shop.offers.size, 9).coerceIn(1, 6)

        private fun menuType(rows: Int) = when (rows) {
            1 -> MenuType.GENERIC_9x1
            2 -> MenuType.GENERIC_9x2
            3 -> MenuType.GENERIC_9x3
            4 -> MenuType.GENERIC_9x4
            5 -> MenuType.GENERIC_9x5
            6 -> MenuType.GENERIC_9x6
            else -> throw IllegalArgumentException("Invalid number of rows: $rows")
        }
    }
}
