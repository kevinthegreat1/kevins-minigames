package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.AbstractMinigame
import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameJoinResult
import com.kevinthegreat.kevinsminigames.utils.clearPlayerState
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.level.GameType
import net.minecraft.world.scores.PlayerTeam

class MinigameManager(val server: MinecraftServer) {
    private val games = mutableMapOf<MinigameType, AbstractMinigame<*>>()

    fun getMinigame(minigame: MinigameType) = games[minigame]
    fun getMinigameOrCreate(minigame: MinigameType) = games.getOrPut(minigame) { minigame.create(server) }
    fun getMinigameOf(player: ServerPlayer) = games.values.firstOrNull { it.hasPlayer(player) }

    fun onPlayerJoin(player: ServerPlayer) {
        val overworld = server.overworld()
        val spawn = overworld.respawnData
        val pos = spawn.pos()
        clearPlayerState(player)
        player.setGameMode(GameType.ADVENTURE)
        player.setRespawnPosition(ServerPlayer.RespawnConfig(spawn, true), false)
        player.teleportTo(overworld, pos.x + 0.5, pos.y.toDouble(), pos.z + 0.5, emptySet(), spawn.yaw, spawn.pitch, true)
    }

    fun addPlayer(minigame: MinigameType, player: ServerPlayer): MinigameJoinResult {
        getMinigameOf(player)?.let { if (it.type != minigame) return MinigameJoinResult.IN_ANOTHER_GAME }
        return if (getMinigameOrCreate(minigame).addPlayer(player)) MinigameJoinResult.SUCCESS else MinigameJoinResult.ALREADY_JOINED
    }

    fun removePlayer(player: ServerPlayer, preserveTeam: Boolean = false) = games.values.filter { it.hasPlayer(player) }
        .map { it.removePlayer(player, preserveTeam) }
        .any()

    fun joinTeam(minigame: Minigame, player: ServerPlayer, team: PlayerTeam): Boolean {
        if (!minigame.teams.containsKey(team)) return false

        minigame.joinTeam(player, team)

        return true
    }

    fun onDeath(victim: ServerPlayer, source: DamageSource) = getMinigameOf(victim)?.onDeath(victim, source)

    fun onRespawn(oldPlayer: ServerPlayer, newPlayer: ServerPlayer, alive: Boolean) =
        getMinigameOf(oldPlayer)?.onRespawn(oldPlayer, newPlayer, alive)

    fun start(minigame: MinigameType) = getMinigameOrCreate(minigame).start()
        .also { KevinsMinigames.info("Attempted to start minigame '${minigame.name}' with result '$it'.") }

    internal fun tick(level: ServerLevel) = games.values.filter { it.level == level }
        .filter(AbstractMinigame<*>::tickInternal)
        .forEach(::restart)

    fun end(minigame: MinigameType, force: Boolean = false) = end(getMinigame(minigame), force)

    fun end(minigame: AbstractMinigame<*>?, force: Boolean = false): MinigameEndResult {
        val endResult = minigame?.requestEnd(force) ?: return MinigameEndResult.NOT_STARTED

        if (endResult == MinigameEndResult.SUCCESS && force) {
            minigame.finishEnding()
            games.remove(minigame.type)
        }

        KevinsMinigames.info("Attempted to end minigame '${minigame.type.name}' with force=$force and result '$endResult'.")
        return endResult
    }

    fun endAll(force: Boolean = false) {
        games.values.toList().forEach { end(it, force) }
    }

    private fun restart(minigame: AbstractMinigame<*>) {
        val type = minigame.type
        val players = minigame.finishEnding()
        games.remove(type)

        val newGame = getMinigameOrCreate(type)
        players.filterNot { it.isRemoved }.forEach(newGame::addPlayer)
    }
}
