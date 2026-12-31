package com.kevinthegreat.kevinsminigames.managers

import com.kevinthegreat.kevinsminigames.games.Minigame
import com.kevinthegreat.kevinsminigames.utils.sendMessage
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.numbers.NumberFormat
import net.minecraft.network.chat.numbers.StyledFormat
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.scores.ReadOnlyScoreInfo
import net.minecraft.world.scores.TeamColor
import net.minecraft.world.scores.criteria.ObjectiveCriteria
import java.util.*

class ScoreboardManager(private val minigame: Minigame) {
    private val gameTeam = addTeam("game", TeamColor.WHITE, suffix = null)

    internal fun addTeam(name: String, color: TeamColor, suffix: String? = " [$name]") =
        minigame.server.scoreboard.addPlayerTeam("${minigame.type.id.namespace}_${minigame.type.id.path}_$name")
            .also { it.setPlayerPrefix(Component.literal("[${minigame.type.name}] ")) }
            .also { it.color = Optional.of(color) }
            .also { if (suffix != null) it.setPlayerSuffix(Component.literal(suffix)) }

    internal fun onJoin(player: ServerPlayer) {
        if (player.team !in minigame.teams.keys) {
            minigame.server.scoreboard.addPlayerToTeam(player.scoreboardName, gameTeam)
        }
    }

    internal fun removePlayer(player: ServerPlayer, preserveTeam: Boolean) {
        if (player.team == gameTeam || (!preserveTeam && player.team in minigame.teams.keys)) {
            minigame.server.scoreboard.removePlayerFromTeam(player.scoreboardName)
        }
    }

    internal fun addObjective(
        name: String,
        criteria: ObjectiveCriteria = ObjectiveCriteria.DUMMY,
        displayName: String,
        renderType: ObjectiveCriteria.RenderType = criteria.defaultRenderType,
        displayAutoUpdate: Boolean = false,
        numberFormat: NumberFormat? = null,
    ) = minigame.server.scoreboard.addObjective(
        "${minigame.type.id.namespace}_${minigame.type.id.path}_$name",
        criteria,
        Component.literal("[${minigame.type.name}] ").append(displayName),
        renderType,
        displayAutoUpdate,
        numberFormat,
    )

    internal fun initScores(player: ServerPlayer) =
        minigame.objectives.keys.filterNot { it.criteria.isReadOnly }
            .forEach { minigame.server.scoreboard.getOrCreatePlayerScore(player, it, true).set(0) }

    internal fun resetScores(player: ServerPlayer) =
        minigame.objectives.keys.filterNot { it.criteria.isReadOnly }
            .forEach { minigame.server.scoreboard.resetSinglePlayerScore(player, it) }

    internal fun showObjectives() = minigame.objectives.forEach { (objective, options) ->
        options.displaySlot?.let { minigame.server.scoreboard.setDisplayObjective(it, objective) }
    }

    internal fun showResults(players: Collection<ServerPlayer>) {
        minigame.objectives.filterKeys { !it.criteria.isReadOnly }.forEach { (objective, options) ->
            sendMessage(players, objective.displayName)

            val comparator = compareBy<Pair<Component, ReadOnlyScoreInfo>> { (_, score) -> score.value() }
                .let { if (options.sortAscending) it else it.reversed() }
            val numberFormat = objective.numberFormatOrDefault(StyledFormat.NO_STYLE)

            players.mapNotNull { player -> minigame.server.scoreboard.getPlayerScoreInfo(player, objective)?.let { player.displayName to it } }
                .sortedWith(comparator)
                .let { if (options.showTop >= 0) it.take(options.showTop) else it }
                .map { (player, score) -> Component.empty()
                    .append(player)
                    .append(": ")
                    .append(score.formatValue(numberFormat))
                }
                .forEach { sendMessage(players, it) }
        }
    }

    internal fun cleanUp() {
        minigame.teams.keys.forEach(minigame.server.scoreboard::removePlayerTeam)
        minigame.server.scoreboard.removePlayerTeam(gameTeam)
        minigame.objectives.keys.forEach(minigame.server.scoreboard::removeObjective)
    }
}
