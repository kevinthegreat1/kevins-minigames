package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType

class RespawnManager(
    private val minigame: Minigame,
    private val playerManager: PlayerManager,
    private val eliminationManager: EliminationManager,
) {
    private val respawnTimers = mutableMapOf<ServerPlayer, Int>()

    internal fun onJoin(player: ServerPlayer) {
        if (!minigame.started) return
        if (minigame.teams.isNotEmpty() && player.team !in minigame.teams.keys) {
            playerManager.configureSpectator(player)
            player.sendSystemMessage(Component.literal("You are a spectator until you join a team. Use /minigame team <team> to join."))
            return
        }
        if (eliminationManager.onRespawn(player)) {
            playerManager.configureSpectator(player)
            return
        }
        playerManager.configurePlayer(player)
    }

    internal fun onRespawn(oldPlayer: ServerPlayer, newPlayer: ServerPlayer, alive: Boolean) {
        if (!playerManager.players.remove(oldPlayer)) return
        playerManager.players.add(newPlayer)
        respawnTimers.remove(oldPlayer)

        if (!minigame.started) return
        if (!alive) {
            if (eliminationManager.onRespawn(newPlayer)) return
            if (minigame.type.respawnDelay > 0) {
                newPlayer.setGameMode(GameType.SPECTATOR)
                respawnTimers[newPlayer] = minigame.type.respawnDelay
                showRespawnTimer(newPlayer, minigame.type.respawnDelay)
                return
            }
        }
        playerManager.configurePlayerOnSpawn(newPlayer)
    }

    internal fun tick() {
        respawnTimers.keys.toList().forEach { player ->
            val remaining = (respawnTimers[player] ?: return@forEach) - 1
            if (remaining > 0) {
                respawnTimers[player] = remaining
                if (remaining % 20 == 0) showRespawnTimer(player, remaining)
            } else {
                respawnTimers.remove(player)
                clearRespawnTitle(player)
                if (player in playerManager.players) playerManager.configurePlayerOnSpawn(player)
            }
        }
    }

    internal fun removePlayer(player: ServerPlayer) = respawnTimers.remove(player)?.also { clearRespawnTitle(player) }

    internal fun clear() {
        respawnTimers.keys.forEach(::clearRespawnTitle)
        respawnTimers.clear()
    }

    private fun showRespawnTimer(player: ServerPlayer, ticks: Int) {
        val seconds = ticks / 20
        player.connection.send(ClientboundSetTitlesAnimationPacket(0, 20, 0))
        sendTitle(player, Component.literal("$seconds"), ::ClientboundSetTitleTextPacket)
    }

    private fun clearRespawnTitle(player: ServerPlayer) {
        player.connection.send(ClientboundClearTitlesPacket(true))
    }
}
