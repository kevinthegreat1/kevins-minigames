package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.team.TeamData
import net.minecraft.server.MinecraftServer
import net.minecraft.world.scores.TeamColor

class TestGame(server: MinecraftServer) : Minigame(Companion, server) {
    override val teams = mapOf(
        addTeam("red", TeamColor.RED) to TeamData(),
        addTeam("blue", TeamColor.BLUE) to TeamData()
    )

    companion object : MinigameType<TestGame>() {
        override val id = KevinsMinigames.id("test")
        override val name = "Test"
        override fun create(server: MinecraftServer) = TestGame(server)
    }
}
