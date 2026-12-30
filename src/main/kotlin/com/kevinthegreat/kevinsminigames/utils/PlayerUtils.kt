package com.kevinthegreat.kevinsminigames.utils

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.network.chat.ResolutionContext
import net.minecraft.network.protocol.Packet
import net.minecraft.server.level.ServerPlayer

fun clearInventory(player: ServerPlayer) {
    player.inventory.clearOrCountMatchingItems({ true }, false, -1, player.inventoryMenu.getCraftSlots())
}

fun onInventoryChanged(player: ServerPlayer) {
    player.containerMenu.broadcastChanges()
    player.inventoryMenu.slotsChanged(player.inventory)
}

fun clearPlayerState(player: ServerPlayer) {
    clearInventory(player)
    player.removeAllEffects()
    onInventoryChanged(player)
}

fun sendTitle(players: Collection<ServerPlayer>, message: Component, factory: (Component) -> Packet<*>) =
    players.forEach { sendTitle(it, message, factory) }

fun sendTitle(player: ServerPlayer, message: Component, factory: (Component) -> Packet<*>) {
    player.connection.send(
        factory(
            ComponentUtils.resolve(
                ResolutionContext.builder().withEntityOverride(player).build(),
                message
            )
        )
    )
}

fun sendMessage(players: Collection<ServerPlayer>, message: Component) {
    players.forEach {
        it.sendSystemMessage(message)
    }
}
