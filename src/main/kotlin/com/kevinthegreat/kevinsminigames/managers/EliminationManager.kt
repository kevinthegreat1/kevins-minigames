package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.EliminationGame
import com.kevinthegreat.kevinsminigames.games.Minigame
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType
import java.util.UUID

class EliminationManager(private val minigame: Minigame, private val playerManager: PlayerManager) {
    private val eliminated = mutableSetOf<UUID>()

    fun isEliminated(player: ServerPlayer) = player.uuid in eliminated

    internal fun onRespawn(player: ServerPlayer): Boolean {
        if (!isEliminated(player)) {
            if (minigame !is EliminationGame || !minigame.shouldEliminate(player)) return false
            eliminated += player.uuid
            checkEnd()
        }
        player.setGameMode(GameType.SPECTATOR)
        return true
    }

    internal fun checkEnd() {
        if (minigame.started
            && minigame is EliminationGame
            && minigame.shouldEnd(playerManager.players.filterNot(::isEliminated))
        ) minigame.requestEnd()
    }

    internal fun clear() {
        eliminated.clear()
    }
}
