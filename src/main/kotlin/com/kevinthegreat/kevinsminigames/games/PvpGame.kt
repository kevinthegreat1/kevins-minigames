package com.kevinthegreat.kevinsminigames.games

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.MinigameType
import com.kevinthegreat.kevinsminigames.options.MinigameOptions
import com.kevinthegreat.kevinsminigames.options.ObjectiveOptions
import com.kevinthegreat.kevinsminigames.options.OptionsGroup
import com.kevinthegreat.kevinsminigames.options.TeamOptions
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items
import net.minecraft.world.scores.DisplaySlot
import net.minecraft.world.scores.criteria.ObjectiveCriteria

class PvpGame(server: MinecraftServer) : TimedGame<PvpGame.Companion>(Companion, server) {
    override val defaultTeamOptions = TeamOptions(
        persistentItems = mapOf(
            0 to ItemStackTemplate(Items.IRON_SWORD),
            EquipmentSlot.FEET.getIndex(Inventory.INVENTORY_SIZE) to ItemStackTemplate(Items.IRON_BOOTS),
            EquipmentSlot.LEGS.getIndex(Inventory.INVENTORY_SIZE) to ItemStackTemplate(Items.IRON_LEGGINGS),
            EquipmentSlot.CHEST.getIndex(Inventory.INVENTORY_SIZE) to ItemStackTemplate(Items.IRON_CHESTPLATE),
            EquipmentSlot.HEAD.getIndex(Inventory.INVENTORY_SIZE) to ItemStackTemplate(Items.IRON_HELMET),
        )
    )

    override val objectives = mapOf(
        addObjective(
            "kills",
            ObjectiveCriteria.KILL_COUNT_PLAYERS,
            "Kills"
        ) to ObjectiveOptions(DisplaySlot.SIDEBAR, showTop = 3)
    )

    companion object : MinigameType(), MinigameOptions<PvpOptions>, TimeLimitProvider {
        override val id = KevinsMinigames.id("pvp")
        override val name = "PvP"
        override val minPlayers = 2
        override val options = PvpOptions()
        override val timeLimit = options.timeLimit

        override fun create(server: MinecraftServer) = PvpGame(server)
    }

    class PvpOptions : OptionsGroup() {
        val timeLimit = int(Component.literal("Time limit"), 10 * 60 * 20, 1 * 60 * 20, 30 * 60 * 20, 60 * 20)
    }
}
