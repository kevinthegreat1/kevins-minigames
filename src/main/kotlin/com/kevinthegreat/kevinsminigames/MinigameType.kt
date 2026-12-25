package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.Minigame
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level

abstract class MinigameType {
    abstract val id: Identifier
    abstract val name: String

    open val minPlayers = 1
    open val assignUnassignedPlayers = true
    open val dimension = Level.OVERWORLD
    open val gameMode = GameType.DEFAULT_MODE

    open val timeLimit = -1
    open val respawnDelay = 5 * 20
    open val endDelay = 10 * 20

    abstract fun create(server: MinecraftServer): Minigame<*>
}
