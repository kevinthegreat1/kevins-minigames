package com.kevinthegreat.kevinsminigames.games

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageSource

interface PvpGame {
    fun onDeath(victim: ServerPlayer, killer: ServerPlayer?, source: DamageSource) {}
}
