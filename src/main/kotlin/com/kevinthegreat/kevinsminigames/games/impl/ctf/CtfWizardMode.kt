package com.kevinthegreat.kevinsminigames.games.impl.ctf

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffects
import kotlin.math.max
import java.util.UUID

internal class CtfWizardMode(private val game: Ctf) {
    private val cooldowns = mutableMapOf<UUID, Int>()

    fun reset() {
        cooldowns.clear()
    }

    fun initialize(state: CtfPlayerState) {
        if (Ctf.options.wizardBattle.value) state.scrolls = CtfItems.randomScrolls()
    }

    fun giveScrolls(player: ServerPlayer, state: CtfPlayerState) {
        state.scrolls.take(3).forEach { game.loadout.giveItem(player, CtfItems.scrollStack(it)) }
    }

    fun handleUse(player: ServerPlayer, itemId: String): InteractionResult {
        if ((cooldowns[player.uuid] ?: 0) > 0) return InteractionResult.CONSUME
        useScroll(player, itemId)
        cooldowns[player.uuid] = 20
        return InteractionResult.SUCCESS
    }

    fun reroll(player: ServerPlayer) {
        player.inventory.clearOrCountMatchingItems({ CtfItems.isScroll(it) }, false, -1, player.inventoryMenu.getCraftSlots())
        val state = game.playerStates.state(player)
        state.scrolls = CtfItems.randomScrolls()
        giveScrolls(player, state)
    }

    fun removePlayer(player: ServerPlayer) {
        cooldowns.remove(player.uuid)
    }

    fun tick() {
        cooldowns.entries.forEach { it.setValue(it.value - 1) }
        cooldowns.entries.removeIf { it.value <= 0 }
    }

    private fun useScroll(player: ServerPlayer, id: String) {
        when (id) {
            CtfItems.ITEM_SCROLL_FIREBALL -> game.combat.launchProjectile(player, ProjectileKind.FIREBALL, 1.2, 25)
            CtfItems.ITEM_SCROLL_FROST -> game.combat.launchProjectile(player, ProjectileKind.FROST, 1.2, 25)
            CtfItems.ITEM_SCROLL_MAGIC -> game.combat.launchProjectile(player, ProjectileKind.MAGIC, 1.5, 25)
            CtfItems.ITEM_SCROLL_SHIELD -> {
                game.addEffect(player, MobEffects.RESISTANCE, 6 * 20, 1)
                game.addEffect(player, MobEffects.ABSORPTION, 10 * 20, 0)
            }
            CtfItems.ITEM_SCROLL_BLINK -> {
                val look = player.lookAngle
                val target = player.position().add(look.scale(8.0))
                val bounds = game.mapManager.boundingBox
                if (bounds == null || (target.x in bounds.minX().toDouble()..bounds.maxX() + 1.0 && target.z in bounds.minZ().toDouble()..bounds.maxZ() + 1.0)) {
                    player.teleportTo(game.level, target.x, max(target.y, game.level.minY + 1.0), target.z, emptySet(), player.yRot, player.xRot, true)
                }
            }
        }
    }
}
