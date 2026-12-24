package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.IntOption
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import net.minecraft.server.MinecraftServer

abstract class TimedGame<out T>(type: T, server: MinecraftServer) : GameWithOptions<T>(type, server)
        where T : MinigameType, T : MinigameOptions<*>, T : TimedGame.TimeLimitProvider {
    override fun tick() {
        super.tick()

        if (tick >= type.timeLimit.value) shouldEnd = true
    }

    interface TimeLimitProvider {
        val timeLimit: IntOption
    }
}
