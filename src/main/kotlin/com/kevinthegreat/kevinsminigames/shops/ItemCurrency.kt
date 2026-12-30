package com.kevinthegreat.kevinsminigames.shops

import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Prediction
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate

class ItemCurrency(val item: ItemStackTemplate) : Currency {
    private val unitStack = item.withCount(1).create().also {
        require(!it.isEmpty) { "Item currency template must create a valid item stack" }
    }

    override val displayName get() = unitStack.hoverName

    private fun matches(stack: ItemStack) = ItemStack.isSameItemSameComponents(stack, unitStack)

    override fun balance(player: ServerPlayer): Int {
        var count = 0
        forEachInventorySlot { slot ->
            val stack = player.inventory.getItem(slot)
            if (matches(stack)) count += stack.count
        }
        return count
    }

    override fun withdraw(player: ServerPlayer, amount: Int): Boolean {
        if (amount < 0) return false
        if (amount == 0) return true
        if (!canAfford(player, amount)) return false

        var remaining = amount
        forEachInventorySlot { slot ->
            if (remaining == 0) return@forEachInventorySlot
            val stack = player.inventory.getItem(slot)
            if (!matches(stack)) return@forEachInventorySlot

            val take = minOf(remaining, stack.count)
            stack.shrink(take)
            if (player.inventory.getItem(slot).isEmpty) {
                player.inventory.setItem(slot, ItemStack.EMPTY)
            }
            remaining -= take
        }

        if (remaining > 0) {
            deposit(player, amount - remaining)
            return false
        }

        onInventoryChanged(player)
        return true
    }

    override fun deposit(player: ServerPlayer, amount: Int) {
        if (amount < 0) throw IllegalArgumentException("Amount must be non-negative")
        if (amount == 0) return

        var remaining = amount
        val maxStackSize = unitStack.maxStackSize
        while (remaining > 0) {
            val count = minOf(remaining, maxStackSize)
            val stack = unitStack.copyWithCount(count)
            if (!player.inventory.add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY)
                ?.also { it.setNoPickUpDelay() }
                ?.also { it.setTarget(player.uuid) }
            remaining -= count
        }
        onInventoryChanged(player)
    }

    private fun forEachInventorySlot(action: (Int) -> Unit) {
        for (slot in 0 until Inventory.INVENTORY_SIZE) action(slot)
        action(Inventory.SLOT_OFFHAND)
    }
}
