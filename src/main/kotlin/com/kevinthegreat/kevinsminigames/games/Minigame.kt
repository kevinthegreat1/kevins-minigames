package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import com.kevinthegreat.kevinsminigames.shops.Shop
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.Objective
import net.minecraft.world.scores.PlayerTeam

interface Minigame {
    val type: MinigameType
    val server: MinecraftServer
    val level: ServerLevel

    val teams: Map<PlayerTeam, PlayerOptions>
    val defaultPlayerOptions: PlayerOptions
    val objectives: Map<Objective, ObjectiveOptions>
    val shops: Map<Identifier, Shop>

    val started: Boolean

    fun addPlayer(player: ServerPlayer): Boolean

    fun hasPlayer(player: ServerPlayer): Boolean

    fun isEliminated(player: ServerPlayer): Boolean

    fun removePlayer(player: ServerPlayer, preserveTeam: Boolean = false): Boolean

    fun joinTeam(player: ServerPlayer, team: PlayerTeam)

    fun requestEnd(force: Boolean = false): MinigameEndResult
}
