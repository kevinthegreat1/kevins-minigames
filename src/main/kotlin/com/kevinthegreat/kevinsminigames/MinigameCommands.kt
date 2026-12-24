package com.kevinthegreat.kevinsminigames

import com.kevinthegreat.kevinsminigames.games.GameWithOptions
import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import com.kevinthegreat.kevinsminigames.utils.MinigameEndResult
import com.kevinthegreat.kevinsminigames.utils.MinigameJoinResult
import com.kevinthegreat.kevinsminigames.utils.MinigameStartResult
import com.kevinthegreat.kevinsminigames.utils.sendMessage
import com.mojang.brigadier.Command
import com.mojang.brigadier.builder.RequiredArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType
import com.mojang.brigadier.exceptions.Dynamic3CommandExceptionType
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.BooleanArgument
import net.minecraft.commands.arguments.CompoundTagArgument
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.IdentifierArgument
import net.minecraft.commands.arguments.TeamArgument
import net.minecraft.commands.arguments.selector.EntitySelector
import net.minecraft.commands.suggestions.SuggestionContext
import net.minecraft.commands.suggestions.SuggestionProviders
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerPlayer

object MinigameCommands {
    private val SUGGEST_MINIGAMES = SuggestionProviders.serverOnly { _, _, builder ->
        SuggestionContext.suggest(
            KevinsMinigames.minigames.keys.map { it.toString() },
            builder
        )
    }
    private val SUGGEST_TEAMS = SuggestionProviders.serverOnly { _, context, builder ->
        val minigame = try {
            getMinigameOfSource(context)
        } catch (_: Exception) {
            return@serverOnly builder.buildFuture()
        }
        return@serverOnly SuggestionContext.suggest(minigame.teams.keys.map { it.name }, builder)
    }

    private val ERROR_MANAGER = SimpleCommandExceptionType(Component.literal("No minigame manager found for this server"))
    private val ERROR_PLAYER = SimpleCommandExceptionType(Component.literal("You must be a player to use this command"))
    private val ERROR_MINIGAME_ARG = DynamicCommandExceptionType { Component.literal("Invalid minigame argument $it") }
    private val ERROR_MINIGAME_OF_SOURCE = SimpleCommandExceptionType(Component.literal("You are not in a minigame"))
    private val ERROR_ADD_PLAYER = Dynamic3CommandExceptionType { minigame, player, reason -> Component.literal("Failed to add player $player to minigame $minigame since $reason") }
    private val ERROR_REMOVE_PLAYER = Dynamic2CommandExceptionType { minigame, player -> Component.literal("Failed to remove player $player from minigame $minigame") }
    private val ERROR_JOIN_TEAM = Dynamic2CommandExceptionType { minigame, team -> Component.literal("Failed to join team $team in minigame $minigame") }
    private val ERROR_START_GAME = Dynamic2CommandExceptionType { minigame, reason -> Component.literal("Failed to start minigame $minigame since $reason") }
    private val ERROR_END_GAME = Dynamic2CommandExceptionType { minigame, reason -> Component.literal("Failed to end minigame $minigame since $reason") }
    private val ERROR_NO_OPTIONS = SimpleCommandExceptionType(Component.literal("This minigame has no options"))
    private val ERROR_INVALID_OPTIONS = SimpleCommandExceptionType(Component.literal("Invalid option values"))

    fun init() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("minigame")
                    .then(
                        Commands.literal("invite").then(
                            playersArg().executes(::invitePlayers)
                        )
                    ).then(
                        Commands.literal("join").then(
                            minigameArg().executes(::addPlayer)
                        )
                    ).then(
                        Commands.literal("leave").executes(::removePlayer)
                    ).then(
                        Commands.literal("team").then(
                            teamArg().executes(::joinTeam)
                        )
                    ).then(
                        Commands.literal("start").then(
                            minigameArg().executes(::startGame)
                        )
                    ).then(
                        Commands.literal("end").then(
                            minigameArg().then(
                                forceArg().executes { endGame(it, BooleanArgument.getBool(it, "force")) }
                            ).executes(::endGame)
                        )
                    ).then(
                        Commands.literal("options").then(
                            Commands.literal("apply").then(
                                minigameArg().then(
                                    Commands.argument("values", CompoundTagArgument.compoundTag()).executes(::applyOptions)
                                )
                            )
                        ).then(
                            minigameArg().then(
                                playersArg().executes(::showOptionsToPlayers)
                            ).executes(::showOptionsToSelf)
                        )
                    )
            )
        }
    }

    private fun minigameArg(): RequiredArgumentBuilder<CommandSourceStack, Identifier> =
        Commands.argument("minigame", IdentifierArgument.id()).suggests(SUGGEST_MINIGAMES)

    private fun playersArg(): RequiredArgumentBuilder<CommandSourceStack, EntitySelector> =
        Commands.argument("players", EntityArgument.players())

    private fun teamArg(): RequiredArgumentBuilder<CommandSourceStack, String> =
        Commands.argument("team", TeamArgument.team()).suggests(SUGGEST_TEAMS)

    private fun forceArg(): RequiredArgumentBuilder<CommandSourceStack, Boolean> =
        Commands.argument("force", BooleanArgument.bool())

    private fun getManager(context: CommandContext<*>): MinigameManager {
        val server = when (val source = context.source) {
            is CommandSourceStack -> source.server
            is SuggestionContext -> source.server()
            else -> throw ERROR_MANAGER.create()
        }
        return KevinsMinigames.getManager(server) ?: throw ERROR_MANAGER.create()
    }

    private fun getPlayer(context: CommandContext<*>): ServerPlayer = when (val source = context.source) {
        is CommandSourceStack -> source.player ?: throw ERROR_PLAYER.create()
        is SuggestionContext if source.entity() is ServerPlayer -> source.entity() as ServerPlayer
        else -> throw ERROR_PLAYER.create()
    }

    private fun getMinigame(context: CommandContext<CommandSourceStack>): MinigameType {
        val id = IdentifierArgument.getId(context, "minigame")
        return KevinsMinigames.minigames[id] ?: throw ERROR_MINIGAME_ARG.create(id)
    }

    private fun getMinigameOfSource(context: CommandContext<*>): Minigame<*> {
        val player = getPlayer(context)
        return getManager(context).getMinigameOf(player) ?: throw ERROR_MINIGAME_OF_SOURCE.create()
    }

    private fun invitePlayers(context: CommandContext<CommandSourceStack>): Int {
        val minigame = getMinigameOfSource(context).type
        val players = EntityArgument.getPlayers(context, "players")
        val from = context.source.player?.displayName ?: Component.literal("Someone")

        sendMessage(
            players,
            Component.empty()
                .append(from)
                .append(Component.literal(" has invited you to join ${minigame.name}. "))
                .append(Component.literal("Click here to join.").withStyle {
                    it.withClickEvent(ClickEvent.RunCommand("/minigame join ${minigame.id}"))
                })
        )

        return Command.SINGLE_SUCCESS
    }

    private fun addPlayer(context: CommandContext<CommandSourceStack>): Int {
        val manager = getManager(context)
        val minigame = getMinigame(context)
        val player = getPlayer(context)

        val joinResult = manager.addPlayer(minigame, player)

        if (joinResult == MinigameJoinResult.SUCCESS) {
            context.source.sendSuccess({ Component.literal("You have joined ${minigame.name}") }, false)
        } else {
            throw ERROR_ADD_PLAYER.create(minigame.name, player.displayName.string, joinResult.reason)
        }

        return Command.SINGLE_SUCCESS
    }

    private fun removePlayer(context: CommandContext<CommandSourceStack>): Int {
        val manager = getManager(context)
        val minigame = getMinigameOfSource(context)
        val player = getPlayer(context)

        val removed = manager.removePlayer(player)

        if (removed) {
            context.source.sendSuccess({ Component.literal("You have left ${minigame.type.name}") }, false)
        } else {
            throw ERROR_REMOVE_PLAYER.create(minigame.type.name, player.displayName.string)
        }

        return Command.SINGLE_SUCCESS
    }

    private fun joinTeam(context: CommandContext<CommandSourceStack>): Int {
        val manager = getManager(context)
        val minigame = getMinigameOfSource(context)
        val player = getPlayer(context)
        val team = TeamArgument.getTeam(context, "team")

        val joined = manager.joinTeam(minigame, player, team)

        if (joined) {
            context.source.sendSuccess({ Component.literal("You have joined team ${team.name}") }, false)
        } else {
            throw ERROR_JOIN_TEAM.create(minigame.type.name, team.name)
        }

        return Command.SINGLE_SUCCESS
    }

    private fun startGame(context: CommandContext<CommandSourceStack>): Int {
        val manager = getManager(context)
        val minigame = getMinigame(context)

        val startResult = manager.start(minigame)

        if (startResult == MinigameStartResult.SUCCESS) {
            context.source.sendSuccess({ Component.literal("Started ${minigame.name}") }, false)
        } else {
            throw ERROR_START_GAME.create(minigame.name, startResult.reason)
        }

        return Command.SINGLE_SUCCESS
    }

    private fun endGame(context: CommandContext<CommandSourceStack>, force: Boolean = false): Int {
        val manager = getManager(context)
        val minigame = getMinigame(context)

        val endResult = manager.end(minigame, force)

        if (endResult == MinigameEndResult.SUCCESS) {
            context.source.sendSuccess({ Component.literal("Ended ${minigame.name}") }, false)
        } else {
            throw ERROR_END_GAME.create(minigame.name, endResult.reason)
        }

        return Command.SINGLE_SUCCESS
    }

    private fun showOptionsToSelf(context: CommandContext<CommandSourceStack>) =
        showOptions(context, listOf(getPlayer(context)))

    private fun showOptionsToPlayers(context: CommandContext<CommandSourceStack>) =
        showOptions(context, EntityArgument.getPlayers(context, "players"))

    private fun showOptions(context: CommandContext<CommandSourceStack>, players: Collection<ServerPlayer>): Int {
        val manager = getManager(context)
        val minigame = getMinigame(context)
        val game = manager.getMinigameOrCreate(minigame) as? GameWithOptions<*> ?: throw ERROR_NO_OPTIONS.create()

        game.openOptionsDialog(players)

        context.source.sendSuccess({ Component.literal("Opened options for ${minigame.name}") }, false)

        return Command.SINGLE_SUCCESS
    }

    private fun applyOptions(context: CommandContext<CommandSourceStack>): Int {
        val minigame = getMinigame(context)
        val options = (minigame as? MinigameOptions<*>)?.options ?: throw ERROR_NO_OPTIONS.create()
        val values = CompoundTagArgument.getCompoundTag(context, "values")

        if (!options.applyTag(values)) throw ERROR_INVALID_OPTIONS.create()

        context.source.sendSuccess({ Component.literal("Updated options for ${minigame.name}") }, false)

        return Command.SINGLE_SUCCESS
    }
}
