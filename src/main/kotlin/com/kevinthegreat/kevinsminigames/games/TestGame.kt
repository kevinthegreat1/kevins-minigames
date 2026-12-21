package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.utils.sendTitle
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.server.MinecraftServer
import net.minecraft.world.scores.TeamColor

class TestGame(server: MinecraftServer) : Minigame(Companion, server) {
    override val teams = setOf(
        addTeam("red", TeamColor.RED),
        addTeam("blue", TeamColor.BLUE)
    )

    override fun onStart() {
        sendTitle(players, Component.literal("Starting ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    override fun onEnd() {
        sendTitle(players, Component.literal("Ending ${type.name}"), ::ClientboundSetTitleTextPacket)
    }

    companion object : MinigameType<TestGame>() {
        override val id = KevinsMinigames.id("test")
        override val name = "Test"
        override fun create(server: MinecraftServer) = TestGame(server)
    }
}
