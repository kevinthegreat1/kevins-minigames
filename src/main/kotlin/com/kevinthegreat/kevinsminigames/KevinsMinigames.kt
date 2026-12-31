package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.impl.ctf.Ctf
import com.kevinthegreat.kevinsminigames.games.impl.PvpGame
import com.kevinthegreat.kevinsminigames.games.impl.Spleef
import com.kevinthegreat.kevinsminigames.games.impl.TestGame
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.player.AttackBlockCallback
import net.fabricmc.fabric.api.event.player.AttackEntityCallback
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents
import net.fabricmc.fabric.api.event.player.UseBlockCallback
import net.fabricmc.fabric.api.event.player.UseEntityCallback
import net.fabricmc.fabric.api.event.player.UseItemCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionResult
import net.minecraft.world.level.gamerules.GameRules
import org.slf4j.LoggerFactory

object KevinsMinigames : ModInitializer {
	private const val MOD_ID: String = "kevins-minigames"
	private val LOGGER = LoggerFactory.getLogger(MOD_ID)

	internal val minigames = listOf(
		TestGame,
		PvpGame,
		Spleef,
		Ctf,
	).associateBy { it.id }.toMutableMap()
	private val minigameManagers = mutableMapOf<MinecraftServer, MinigameManager>()

	fun id(path: String) = Identifier.fromNamespaceAndPath(MOD_ID, path)
	fun info(message: String) = LOGGER.info("[Kevin's Minigames] $message")

	fun getManager(server: MinecraftServer?) = minigameManagers[server]

	fun registerMinigame(minigame: MinigameType) {
		if (minigames.containsKey(minigame.id)) throw IllegalArgumentException("Minigame with id ${minigame.id} is already registered")
		if (minigame is MinigameOptions<*>) checkOptions(minigame)
		minigames[minigame.id] = minigame
	}

	override fun onInitialize() {
		// Check that all option fields are valid
		minigames.values.filterIsInstance<MinigameOptions<*>>().forEach(::checkOptions)

		ServerLifecycleEvents.SERVER_STARTED.register { server ->
			server.gameRules.set(GameRules.KEEP_INVENTORY, true, server)
			server.gameRules.set(GameRules.IMMEDIATE_RESPAWN, true, server)
			server.gameRules.set(GameRules.BLOCK_DROPS, false, server)
			server.gameRules.set(GameRules.ENTITY_DROPS, false, server)
			minigameManagers[server] = MinigameManager(server)
		}
		ServerLifecycleEvents.SERVER_STOPPING.register { server ->
			minigameManagers[server]?.endAll(true)
			minigameManagers.remove(server)
		}

		MinigameCommands.init()

		ServerTickEvents.END_LEVEL_TICK.register { minigameManagers[it.server]?.tick(it) }
		ServerPlayConnectionEvents.JOIN.register { listener, _, server ->
			minigameManagers[server]?.onPlayerJoin(listener.player)
		}
		ServerPlayConnectionEvents.DISCONNECT.register { listener, server ->
			minigameManagers[server]?.removePlayer(listener.player, true)
		}
		ServerLivingEntityEvents.AFTER_DEATH.register { entity, source ->
			if (entity is ServerPlayer) minigameManagers[entity.level().server]?.onDeath(entity, source)
		}
		ServerPlayerEvents.AFTER_RESPAWN.register { oldPlayer, newPlayer, alive ->
			minigameManagers[newPlayer.level().server]?.onRespawn(oldPlayer, newPlayer, alive)
		}

		AttackEntityCallback.EVENT.register { player, level, hand, entity, _ ->
			if (player !is ServerPlayer) return@register InteractionResult.PASS
			minigameManagers[level.server]?.getMinigameOf(player)?.onAttackEntity(player, entity, hand) ?: InteractionResult.PASS
		}
		AttackBlockCallback.EVENT.register { player, level, _, pos, direction ->
			if (player !is ServerPlayer) return@register InteractionResult.PASS
			minigameManagers[level.server]?.getMinigameOf(player)?.onAttackBlock(player, pos, direction) ?: InteractionResult.PASS
		}
		PlayerBlockBreakEvents.BEFORE.register { level, player, pos, state, _ ->
			if (player !is ServerPlayer) return@register true
			minigameManagers[level.server]?.getMinigameOf(player)?.onBlockBreak(player, pos, state) ?: true
		}
		UseEntityCallback.EVENT.register { player, level, hand, entity, _ ->
			if (player !is ServerPlayer) return@register InteractionResult.PASS
			minigameManagers[level.server]?.getMinigameOf(player)?.onUseEntity(player, entity, hand) ?: InteractionResult.PASS
		}
		UseBlockCallback.EVENT.register { player, level, hand, hitResult ->
			if (player !is ServerPlayer) return@register InteractionResult.PASS
			minigameManagers[level.server]?.getMinigameOf(player)?.onUseBlock(player, hitResult.blockPos, hand, hitResult) ?: InteractionResult.PASS
		}
		UseItemCallback.EVENT.register { player, level, hand ->
			if (player !is ServerPlayer) return@register InteractionResult.PASS
			minigameManagers[level.server]?.getMinigameOf(player)?.onUseItem(player, hand) ?: InteractionResult.PASS
		}
	}

	private fun checkOptions(minigame: MinigameOptions<*>) = minigame.options.accept { _, _ -> }
}
