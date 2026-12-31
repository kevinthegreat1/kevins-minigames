package com.kevinthegreat.kevinsminigames.games.impl

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.games.AbstractMinigame
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import net.minecraft.server.MinecraftServer
import net.minecraft.world.scores.TeamColor

class TestGame(server: MinecraftServer) : AbstractMinigame<TestGame.Companion>(Companion, server) {
    override val teams = mapOf(
        addTeam("red", TeamColor.RED) to PlayerOptions(),
        addTeam("blue", TeamColor.BLUE) to PlayerOptions()
    )

    companion object : MinigameType {
        override val id = KevinsMinigames.id("test")
        override val name = "Test"
        override fun create(server: MinecraftServer) = TestGame(server)
    }
}
