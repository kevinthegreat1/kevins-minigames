package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.PvpGame
import com.kevinthegreat.kevinsminigames.games.TestGame
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import org.slf4j.LoggerFactory

object KevinsMinigames : ModInitializer {
	const val MOD_ID: String = "kevins-minigames"

	private val LOGGER = LoggerFactory.getLogger(MOD_ID)

	val minigames = listOf(
		TestGame,
		PvpGame,
	).associateBy { it.id }.toMutableMap()
	val minigameManagers = mutableMapOf<MinecraftServer, MinigameManager>()

	override fun onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register { server ->
			minigameManagers[server] = MinigameManager(server)
		}
		ServerLifecycleEvents.SERVER_STOPPING.register { server ->
			minigameManagers[server]?.endAll()
			minigameManagers.remove(server)
		}

		MinigameCommands.init()

		ServerPlayConnectionEvents.DISCONNECT.register { listener, server ->
			minigameManagers[server]?.removePlayer(listener.player)
		}
	}

	fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)
}
