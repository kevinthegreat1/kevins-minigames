package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.GameWithLobby
import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import com.kevinthegreat.kevinsminigames.utils.clearInventory
import com.kevinthegreat.kevinsminigames.utils.clearPlayerState
import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import net.minecraft.core.GlobalPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.level.GameType
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.scores.PlayerTeam

class PlayerManager(
    private val minigame: Minigame,
    private val scoreboardManager: ScoreboardManager,
    private val onPlayerConfigure: (ServerPlayer) -> Unit = {},
    private val onPlayerSpawn: (ServerPlayer) -> Unit = {},
) {
    internal val players = mutableSetOf<ServerPlayer>()

    internal fun addPlayer(player: ServerPlayer) = players.add(player)

    internal fun hasPlayer(player: ServerPlayer) = players.contains(player)

    internal fun removePlayer(player: ServerPlayer, preserveTeam: Boolean): Boolean {
        if (!players.remove(player)) return false

        if (!preserveTeam && player.team in minigame.teams.keys) {
            minigame.server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
        scoreboardManager.resetScores(player)
        clearPlayerState(player)
        if (player.isSpectator) player.setGameMode(minigame.type.gameMode)

        return true
    }

    internal fun getPlayerOptions(player: ServerPlayer) = minigame.teams[player.team] ?: minigame.defaultPlayerOptions

    internal fun joinTeam(player: ServerPlayer, team: PlayerTeam) {
        minigame.server.scoreboard.addPlayerToTeam(player.scoreboardName, team)

        if (minigame.started && !minigame.isEliminated(player)) configurePlayer(player)
    }

    internal fun assignTeams() {
        if (!minigame.type.assignUnassignedPlayers || minigame.teams.isEmpty()) return

        val shuffledTeams = minigame.teams.keys.shuffled()
        players.filter { it.team !in minigame.teams.keys }
            .shuffled()
            .forEach { player ->
                val smallestTeam = shuffledTeams.minBy { it.players.size }
                minigame.server.scoreboard.addPlayerToTeam(player.scoreboardName, smallestTeam)
                player.sendSystemMessage(Component.literal("You have been assigned to team ${smallestTeam.name}"))
            }
    }

    internal fun configureLobby(player: ServerPlayer) {
        if (minigame is GameWithLobby) {
            teleportToSpawn(player, minigame.lobbySpawn)
        } else {
            teleportToSpawn(player, minigame.defaultPlayerOptions.spawn)
        }
        player.setGameMode(GameType.ADVENTURE)
    }

    internal fun configureSpectator(player: ServerPlayer) {
        teleportToSpawn(player, minigame.defaultPlayerOptions.spawn)
        player.setGameMode(GameType.SPECTATOR)
    }

    internal fun configurePlayer(player: ServerPlayer) {
        scoreboardManager.initScores(player)
        onPlayerConfigure(player)
        configurePlayerOnSpawn(player)
    }

    internal fun configurePlayerOnSpawn(player: ServerPlayer, options: PlayerOptions = getPlayerOptions(player)) {
        clearInventory(player)
        options.persistentItems.forEach { (slot, stack) -> player.inventory.setItem(slot, stack.create()) }
        onInventoryChanged(player)

        player.removeAllEffects()
        player.setGameMode(minigame.type.gameMode)
        player.health = player.maxHealth
        teleportToSpawn(player, options.spawn)
        onPlayerSpawn(player)
    }

    private fun teleportToSpawn(player: ServerPlayer, spawn: SpawnOptions?) {
        val respawnData = minigame.level.respawnData
        val pos = spawn?.pos ?: respawnData.pos()
        val yaw = spawn?.yaw ?: respawnData.yaw
        val pitch = spawn?.pitch ?: respawnData.pitch
        player.setRespawnPosition(ServerPlayer.RespawnConfig(LevelData.RespawnData(GlobalPos(minigame.level.dimension(), pos), yaw, pitch), true), false)
        player.teleportTo(minigame.level, pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), emptySet(), yaw, pitch, true)
    }

    internal fun cleanUp() {
        players.forEach(::clearPlayerState)
        players.filter { it.isSpectator }.forEach { it.setGameMode(minigame.type.gameMode) }
        players.clear()
    }
}
