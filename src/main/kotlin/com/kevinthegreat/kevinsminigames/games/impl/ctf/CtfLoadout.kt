package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.Prediction
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

internal class CtfLoadout(private val game: Ctf) {
    fun applyAttackSpeed(player: ServerPlayer) {
        player.getAttribute(Attributes.ATTACK_SPEED)?.baseValue = if (Ctf.options.pvpVersion.value) 100000.0 else 4.0
    }

    fun resetAttackSpeed(player: ServerPlayer) {
        player.getAttribute(Attributes.ATTACK_SPEED)?.baseValue = Attributes.DEFAULT_ATTACK_SPEED
    }

    fun applyGear(player: ServerPlayer) {
        val state = game.playerStates.state(player)
        if (game.sideOf(player) == null) return
        applyArmor(player)
        if (Ctf.options.wizardBattle.value) {
            game.wizardMode.giveScrolls(player, state)
        } else {
            player.inventory.setItem(0, CtfItems.swordStack(game, player))
            player.inventory.setItem(1, CtfItems.bowStack(game, player))
            player.inventory.setItem(2, if (state.hasShears) CtfItems.shearsStack(game) else ItemStack.EMPTY)
            player.inventory.setItem(3, if (state.hasAxe) CtfItems.axeStack(game) else ItemStack.EMPTY)
            onInventoryChanged(player)
        }
    }

    fun applyArmor(player: ServerPlayer) {
        if (game.sideOf(player) == null) return
        val carrying = game.flags.carryingFlagType(player)
        for (slot in listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            if (slot == EquipmentSlot.HEAD && carrying != null) {
                player.setItemSlot(slot, CtfItems.flagItemStack(game, carrying))
            } else {
                player.setItemSlot(slot, CtfItems.armorStack(game, player, slot))
            }
        }
        onInventoryChanged(player)
    }

    fun updateSword(player: ServerPlayer) {
        removeItems(player) { CtfItems.isMeleeItem(it) }
        giveItem(player, CtfItems.swordStack(game, player))
    }

    fun updateBow(player: ServerPlayer) {
        removeItems(player) { it.item == Items.BOW }
        giveItem(player, CtfItems.bowStack(game, player))
    }

    private fun removeItems(player: ServerPlayer, predicate: (ItemStack) -> Boolean) {
        player.inventory.clearOrCountMatchingItems(predicate, false, -1, player.inventoryMenu.getCraftSlots())
        onInventoryChanged(player)
    }

    fun giveItem(player: ServerPlayer, stack: ItemStack) {
        if (stack.isEmpty) return
        player.inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)
        onInventoryChanged(player)
    }

    private fun countItems(player: ServerPlayer, predicate: (ItemStack) -> Boolean) =
        player.inventory.clearOrCountMatchingItems(predicate, true, Int.MAX_VALUE, player.inventoryMenu.getCraftSlots())

    fun countItem(player: ServerPlayer, id: String) =
        countItems(player) { CtfItems.customItemId(it) == id }

    fun countItem(player: ServerPlayer, item: Item) =
        countItems(player) { it.item == item }
}
