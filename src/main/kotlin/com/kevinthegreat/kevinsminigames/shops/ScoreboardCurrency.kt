package com.kevinthegreat.kevinsminigames.shops

import com.kevinthegreat.kevinsminigames.games.Minigame
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.Objective

class ScoreboardCurrency(private val minigame: Minigame<*>, private val objective: Objective) : Currency {
    override val displayName = objective.displayName

    override fun balance(player: ServerPlayer) =
        minigame.server.scoreboard.getPlayerScoreInfo(player, objective)?.value() ?: 0

    override fun withdraw(player: ServerPlayer, amount: Int): Boolean {
        if (amount < 0) return false
        if (amount == 0) return true

        val score = minigame.server.scoreboard.getOrCreatePlayerScore(player, objective, true)
        val current = score.get()
        if (current < amount) return false
        score.set(current - amount)
        return true
    }

    override fun deposit(player: ServerPlayer, amount: Int) {
        if (amount < 0) throw IllegalArgumentException("Amount must be non-negative")
        if (amount == 0) return

        val score = minigame.server.scoreboard.getOrCreatePlayerScore(player, objective, true)
        score.set(score.get() + amount)
    }
}
