package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import net.minecraft.server.MinecraftServer

abstract class TimedGame(type: MinigameType.Timed, server: MinecraftServer) : Minigame<MinigameType.Timed>(type, server) {
    override fun tick() {
        super.tick()

        if (tick >= type.timeLimit) shouldEnd = true
    }
}
