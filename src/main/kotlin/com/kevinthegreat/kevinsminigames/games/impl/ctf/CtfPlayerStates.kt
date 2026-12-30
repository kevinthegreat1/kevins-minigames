package com.kevinthegreat.kevinsminigames.games.impl.ctf

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffects
import java.util.UUID

internal data class CtfPlayerState(
    var armorLevel: Int = 0,
    var meleeLevel: Int = 0,
    var armorEnchantLevel: Int = 0,
    var meleeEnchantLevel: Int = 0,
    var rangedEnchantLevel: Int = 0,
    var hasShears: Boolean = false,
    var hasAxe: Boolean = false,
    var killStreak: Int = 0,
    var killStreakTimer: Int = 0,
    var itemCooldown: Int = 0,
    var scrolls: List<String> = emptyList(),
)

internal class CtfPlayerStates(private val game: Ctf) {
    private val states = mutableMapOf<UUID, CtfPlayerState>()

    fun contains(player: ServerPlayer) = player.uuid in states

    fun state(player: ServerPlayer) = states.getOrPut(player.uuid, ::CtfPlayerState)

    fun remove(player: ServerPlayer) {
        states.remove(player.uuid)
    }

    fun clear() {
        states.clear()
    }

    fun tick() {
        for (player in game.playerManager.players.toList()) {
            val state = states[player.uuid] ?: continue
            if (state.itemCooldown > 0) state.itemCooldown--
            if (state.killStreakTimer > 0) {
                state.killStreakTimer--
                if (state.killStreakTimer == 0) state.killStreak = 0
            }
            if (state.killStreak >= 5 && !player.isSpectator && player.isAlive) {
                game.addEffect(player, MobEffects.SPEED, 20, 0)
            }
        }
    }
}
