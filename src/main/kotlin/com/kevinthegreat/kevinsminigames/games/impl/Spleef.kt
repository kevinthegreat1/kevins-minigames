package com.kevinthegreat.kevinsminigames.games.impl

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.games.EliminationGame
import com.kevinthegreat.kevinsminigames.games.GameWithMap
import com.kevinthegreat.kevinsminigames.games.AbstractMinigame
import com.kevinthegreat.kevinsminigames.options.MapOptions
import com.kevinthegreat.kevinsminigames.options.PlayerOptions
import com.kevinthegreat.kevinsminigames.options.SpawnOptions
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType

class Spleef(server: MinecraftServer) : AbstractMinigame<Spleef.Companion>(Companion, server), GameWithMap, EliminationGame {
    override val map = MapOptions(id, name)

    override val defaultPlayerOptions = PlayerOptions(
        spawn = SpawnOptions(BlockPos(4, 1, 4)),
        persistentItems = mapOf(0 to ItemStackTemplate(Items.IRON_SHOVEL)),
    )

    override fun shouldEliminate(player: ServerPlayer) = true

    companion object : MinigameType {
        override val id = KevinsMinigames.id("spleef")
        override val name = "Spleef"
        override val minPlayers = 2
        override val dimension = ResourceKey.create(Registries.DIMENSION, id)
        override val gameMode = GameType.SURVIVAL

        override fun create(server: MinecraftServer) = Spleef(server)
    }
}
