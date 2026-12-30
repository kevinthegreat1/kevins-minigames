package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.AbstractMinigame
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.GameType
import net.minecraft.world.level.Level

interface MinigameType {
    val id: Identifier
    val name: String

    val minPlayers get() = 1
    val assignUnassignedPlayers get() = true
    val dimension get() = Level.OVERWORLD
    val gameMode get() = GameType.DEFAULT_MODE

    val timeLimit get() = -1
    val respawnDelay get() = 5 * 20
    val endDelay get() = 10 * 20

    fun create(server: MinecraftServer): AbstractMinigame<*>
}
