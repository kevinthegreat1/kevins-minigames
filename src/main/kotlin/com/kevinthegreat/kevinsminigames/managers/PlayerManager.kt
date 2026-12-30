package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.GameWithLobby
import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import com.kevinthegreat.kevinsminigames.options.TeamOptions
import com.kevinthegreat.kevinsminigames.utils.clearInventory
import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import net.minecraft.core.BlockPos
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

    internal fun addPlayer(player: ServerPlayer): Boolean {
        if (!players.add(player)) return false

        if (minigame.started) {
            if (minigame.isEliminated(player)) player.setGameMode(GameType.SPECTATOR)
            else configurePlayer(player)
        } else {
            configureLobby(player)
        }

        return true
    }

    internal fun hasPlayer(player: ServerPlayer) = players.contains(player)

    internal fun removePlayer(player: ServerPlayer): Boolean {
        if (!players.remove(player)) return false

        if (player.team in minigame.teams.keys) {
            minigame.server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
        scoreboardManager.resetScores(player)
        clearInventory(player)
        player.removeAllEffects()
        onInventoryChanged(player)
        if (player.isSpectator) player.setGameMode(minigame.type.gameMode)

        return true
    }

    internal fun getTeamOptions(team: PlayerTeam?) = minigame.teams[team] ?: minigame.defaultTeamOptions

    internal fun joinTeam(player: ServerPlayer, team: PlayerTeam) {
        minigame.server.scoreboard.addPlayerToTeam(player.scoreboardName, team)

        if (minigame.started) configurePlayer(player)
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

    private fun configureLobby(player: ServerPlayer) {
        if (minigame is GameWithLobby) {
            teleportToSpawn(player, minigame.lobbySpawn) { minigame.lobbyOrigin.offset(it) }
        } else {
            teleportToSpawn(player, minigame.defaultTeamOptions.spawn)
        }
        player.setGameMode(GameType.ADVENTURE)
    }

    internal fun configurePlayer(player: ServerPlayer) {
        scoreboardManager.initScores(player)
        onPlayerConfigure(player)
        configurePlayerOnSpawn(player)
    }

    internal fun configurePlayerOnSpawn(player: ServerPlayer, team: TeamOptions = getTeamOptions(player.team)) {
        clearInventory(player)
        team.persistentItems.forEach { (slot, stack) -> player.inventory.setItem(slot, stack.create()) }
        onInventoryChanged(player)

        player.removeAllEffects()
        player.setGameMode(minigame.type.gameMode)
        player.health = player.maxHealth
        teleportToSpawn(player, team.spawn)
        onPlayerSpawn(player)
    }

    private fun teleportToSpawn(player: ServerPlayer, spawn: SpawnOptions, transform: (BlockPos) -> BlockPos = { it }) {
        val spawnPos = transform(spawn.spawnPos ?: minigame.level.respawnData.pos())
        val yaw = spawn.spawnYaw ?: minigame.level.respawnData.yaw
        val pitch = spawn.spawnPitch ?: minigame.level.respawnData.pitch
        player.setRespawnPosition(ServerPlayer.RespawnConfig(LevelData.RespawnData(GlobalPos(minigame.level.dimension(), spawnPos), yaw, pitch), true), false)
        player.teleportTo(minigame.level, spawnPos.x.toDouble(), spawnPos.y.toDouble(), spawnPos.z.toDouble(), emptySet(), yaw, pitch, true)
    }

    internal fun cleanUp() {
        players.forEach { player ->
            clearInventory(player)
            player.removeAllEffects()
            onInventoryChanged(player)
        }
        players.filter { it.isSpectator }.forEach { it.setGameMode(minigame.type.gameMode) }
        players.clear()
    }
}
