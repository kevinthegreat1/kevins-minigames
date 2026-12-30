package com.kevinthegreat.kevinsminigames.shops

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.managers.ShopManager
import com.kevinthegreat.kevinsminigames.utils.ShopPurchaseResult
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.inventory.MenuType
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.level.block.Blocks

class ShopMenu(
    private val minigame: Minigame,
    private val shopManager: ShopManager,
    private val shop: Shop,
    private val player: ServerPlayer,
    containerId: Int,
) : AbstractContainerMenu(menuType(shop.rows), containerId) {
    private val container = SimpleContainer(shop.rows * 9)

    /**
     * @see net.minecraft.world.inventory.ChestMenu
     */
    init {
        container.startOpen(player)
        for (slot in 0 until shop.rows * 9) {
            container.setItem(slot, getOfferIcon(slot))
            addSlot(ShopSlot(container, slot, 8 + slot % 9 * 18, 18 + slot / 9 * 18))
        }
        addStandardInventorySlots(player.inventory, 8, 18 + shop.rows * 18 + 13)
    }

    override fun clicked(slotIndex: Int, buttonNum: Int, containerInput: ContainerInput, player: Player) {
        if (slotIndex !in 0 until shop.rows * 9) return super.clicked(slotIndex, buttonNum, containerInput, player)
        if (containerInput != ContainerInput.PICKUP || buttonNum != CONTAINER_CLICK_PRIMARY) return
        if (player !is ServerPlayer) return
        val offer = shop.getOffer(slotIndex, player) ?: return
        val price = offer.cost(player)
        val display = offer.display(player)
        val result = shopManager.purchase(player, shop, offer)
        if (result == ShopPurchaseResult.SUCCESS) {
            refreshOffers()
            player.sendSystemMessage(
                Component.empty()
                    .append("Purchased ")
                    .append(display)
                    .append(" for ")
                    .append(Component.literal("$price ").append(offer.currency.displayName))
            )
        } else {
            player.sendSystemMessage(Component.literal("Purchase failed: ${result.reason}"))
        }
    }

    private fun refreshOffers() {
        for (slot in 0 until shop.rows * 9) container.setItem(slot, getOfferIcon(slot))
        broadcastChanges()
    }

    private fun getOfferIcon(slot: Int) = shop.getOffer(slot, player)?.iconStack(player) ?: fillerIcon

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
        private val fillerIcon
            get() = ItemStack(Blocks.STAINED_GLASS_PANE.pick(DyeColor.LIGHT_GRAY).asItem()).apply {
                set(DataComponents.ITEM_NAME, Component.empty())
                set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay(false, true, LinkedHashSet()))
            }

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
