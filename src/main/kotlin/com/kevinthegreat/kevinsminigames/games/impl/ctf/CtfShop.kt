package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.shops.ScoreboardCurrency
import com.kevinthegreat.kevinsminigames.shops.ShopOffer
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemStackTemplate
import net.minecraft.world.item.Items

internal object CtfShop {
    val ID = KevinsMinigames.id("ctf_shop")

    fun createOffers(game: Ctf): List<ShopOffer> {
        val offers = mutableListOf<ShopOffer>()
        fun offer(
            slot: Int,
            name: String,
            icon: Item,
            display: String,
            currency: ScoreboardCurrency,
            cost: Int,
            count: Int = 1,
            color: ChatFormatting = ChatFormatting.YELLOW,
            visible: (ServerPlayer) -> Boolean = { true },
            canPurchase: (ServerPlayer) -> Boolean = { true },
            onPurchase: (ServerPlayer) -> Boolean = { true },
        ) = ShopOffer(
            id = KevinsMinigames.id("ctf_shop_$name"),
            slot = slot,
            icon = ItemStackTemplate(icon, count),
            currency = currency,
            display = { Component.literal(display).withStyle(color) },
            cost = { cost },
            canPurchase = canPurchase,
            onPurchase = onPurchase,
            visible = visible,
        )

        fun giveOffer(
            slot: Int,
            name: String,
            icon: Item,
            display: String,
            cost: Int,
            count: Int = 1,
            visible: (ServerPlayer) -> Boolean = { true },
            canPurchase: (ServerPlayer) -> Boolean = { true },
            stack: (ServerPlayer) -> ItemStack,
        ) = offer(
            slot, name, icon, display, game.coins, cost, count,
            visible = visible,
            canPurchase = canPurchase,
        ) { player ->
            game.loadout.giveItem(player, stack(player))
            true
        }

        fun upgradeOffer(
            slot: Int,
            name: String,
            icon: Item,
            display: String,
            color: ChatFormatting,
            tiers: List<String>,
            costs: List<Int>,
            level: (ServerPlayer) -> Int,
            visible: (ServerPlayer) -> Boolean = { true },
            onUpgrade: (ServerPlayer) -> Unit,
        ) = ShopOffer(
            id = KevinsMinigames.id("ctf_shop_$name"),
            slot = slot,
            icon = ItemStackTemplate(icon),
            currency = game.gems,
            cost = { costs[level(it).coerceAtMost(costs.lastIndex)] },
            display = { Component.literal(display).withStyle(color) },
            lore = { _, _ ->
                buildList {
                    add(Component.literal("[Permanent] ").withStyle(ChatFormatting.DARK_AQUA))
                    add(Component.empty())
                    for (index in tiers.indices) {
                        add(
                            Component.literal("${tiers[index]}: ").withStyle(ChatFormatting.GRAY)
                                .append(Component.literal("${costs[index]} Gems").withStyle(ChatFormatting.GREEN))
                        )
                    }
                    add(Component.empty())
                }
            },
            canPurchase = { level(it) < costs.size },
            onPurchase = { player ->
                if (level(player) < costs.size) {
                    onUpgrade(player)
                    true
                } else false
            },
            visible = visible,
        )

        val wizardVisible: (ServerPlayer) -> Boolean = { !Ctf.options.wizardBattle.value }
        val apocalypseVisible: (ServerPlayer) -> Boolean = { Ctf.options.apocalypse.value }

        offers += giveOffer(0, "shears", Items.SHEARS, "Shears", 15, canPurchase = { !game.playerStates.state(it).hasShears }) { p ->
            game.playerStates.state(p).hasShears = true
            CtfItems.shearsStack(game)
        }
        offers += giveOffer(1, "axe", Items.STONE_AXE, "Axe", 30, canPurchase = { !game.playerStates.state(it).hasAxe }) { p ->
            game.playerStates.state(p).hasAxe = true
            CtfItems.axeStack(game)
        }

        offers += giveOffer(3, "speed_potion", Items.POTION, "Speed Potion", 40) {
            CtfItems.potionStack(CtfItems.ITEM_SPEED_POTION, "Speed Potion")
        }
        offers += giveOffer(4, "invisibility_potion", Items.POTION, "Invisibility Potion", 70) {
            CtfItems.potionStack(CtfItems.ITEM_INVIS_POTION, "Invisibility Potion")
        }
        offers += giveOffer(5, "gravity_potion", Items.POTION, "Low Gravity Potion", 30) {
            CtfItems.potionStack(CtfItems.ITEM_GRAVITY_POTION, "Low Gravity Potion")
        }
        offers += giveOffer(6, "knockback_potion", Items.POTION, "Knockback Resistance Potion", 50) {
            CtfItems.potionStack(CtfItems.ITEM_KNOCKBACK_POTION, "Knockback Resistance Potion")
        }

        offers += upgradeOffer(7, "melee_upgrade", Items.WOODEN_SWORD, "Upgrade Melee Weapon Tier", ChatFormatting.GREEN, listOf("Stone", "Iron", "Diamond", "Netherite"), listOf(15, 25, 40, 60), { game.playerStates.state(it).meleeLevel }, visible = wizardVisible) { p ->
            game.playerStates.state(p).meleeLevel++
            game.loadout.updateSword(p)
        }
        offers += offer(7, "reroll_scrolls", Items.FLOW_POTTERY_SHERD, "Reroll Scrolls", game.gems, 15, visible = { Ctf.options.wizardBattle.value }) { p ->
            game.wizardMode.reroll(p)
            true
        }
        offers += upgradeOffer(8, "melee_enchant", Items.IRON_SWORD, "Enchant Melee Weapon", ChatFormatting.AQUA, listOf("Sharpness I", "Sharpness II"), listOf(30, 60), { game.playerStates.state(it).meleeEnchantLevel }, visible = wizardVisible) { p ->
            game.playerStates.state(p).meleeEnchantLevel++
            game.loadout.updateSword(p)
        }

        offers += giveOffer(9, "zombie_snowball", Items.ZOMBIE_SPAWN_EGG, "Zombie Snowball", 30, count = 2, visible = apocalypseVisible) {
            CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_ZOMBIE_SNOWBALL, "Zombie Snowball", 2, 2)
        }
        offers += giveOffer(10, "mega_zombie_snowball", Items.ZOMBIE_SPAWN_EGG, "Mega Zombie Snowball", 70, visible = apocalypseVisible) {
            CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_MEGA_ZOMBIE_SNOWBALL, "Mega Zombie Snowball", 1, 1)
        }
        offers += giveOffer(11, "flamethrower", Items.FIRE_CHARGE, "Flamethrower Ammo", 25, visible = apocalypseVisible) {
            CtfItems.flamethrowerStack(30)
        }

        offers += giveOffer(12, "trap_kit", Items.TRIPWIRE_HOOK, "Trap Kit", 45, count = 2) {
            CtfItems.trapKitStack(2)
        }
        offers += giveOffer(13, "gold_apple", Items.GOLDEN_APPLE, "Gold Apple", 20) {
            ItemStack(Items.GOLDEN_APPLE)
        }
        offers += giveOffer(14, "launch_feather", Items.FEATHER, "Launch Feather", 25, canPurchase = { game.loadout.countItem(it, CtfItems.ITEM_LAUNCH_FEATHER) < 3 }) {
            CtfItems.customStack(Items.FEATHER, CtfItems.ITEM_LAUNCH_FEATHER, "Launch Feather", 1, 3)
        }
        offers += giveOffer(15, "honey_pack", Items.HONEYCOMB, "Honeycomb", 15) {
            CtfItems.customStack(Items.HONEYCOMB, CtfItems.ITEM_HONEY, "Honeycomb", 1, 3)
        }
        offers += upgradeOffer(16, "armor_upgrade", Items.LEATHER_CHESTPLATE, "Upgrade Armor Tier", ChatFormatting.GREEN, listOf("Chainmail", "Iron", "Diamond", "Netherite"), listOf(10, 20, 40, 80), { game.playerStates.state(it).armorLevel }) { p ->
            game.playerStates.state(p).armorLevel++
            game.loadout.applyArmor(p)
        }
        offers += upgradeOffer(17, "armor_enchant", Items.IRON_CHESTPLATE, "Enchant Armor", ChatFormatting.AQUA, listOf("Protection I", "Protection II", "Protection III"), listOf(10, 30, 60), { game.playerStates.state(it).armorEnchantLevel }) { p ->
            game.playerStates.state(p).armorEnchantLevel++
            game.loadout.applyArmor(p)
        }

        offers += giveOffer(18, "wool", Items.WOOL.pick(DyeColor.WHITE), "Wool Block", 5, count = 32) {
            CtfItems.teamWoolStack(game, game.sideOf(it), 32)
        }
        offers += giveOffer(19, "wood", Items.BIRCH_PLANKS, "Wooden Planks", 10, count = 12) {
            CtfItems.teamPlanksStack(game, game.sideOf(it), 12)
        }
        offers += giveOffer(21, "wind_charge", Items.WIND_CHARGE, "Wind Charge", 25, count = 3) {
            ItemStack(Items.WIND_CHARGE, 3)
        }
        offers += giveOffer(22, "wool_bomb", Items.FIREWORK_STAR, "Wool Missile", 35) {
            CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_WOOL_BOMB, "Wool Missile", 1, 3)
        }
        offers += giveOffer(23, "smoke_bomb", Items.FIREWORK_STAR, "Smoke Bomb", 40) {
            CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_SMOKE_BOMB, "Smoke Bomb", 1, 3)
        }
        offers += giveOffer(24, "tnt", Items.TNT, "TNT", 30, visible = wizardVisible) {
            CtfItems.customStack(Items.TNT, CtfItems.ITEM_TNT, "TNT", 1, 2)
        }
        offers += giveOffer(25, "ammo", Items.ARROW, "Ranged Ammo", 10, count = 8, visible = wizardVisible) {
            ItemStack(Items.ARROW, 8)
        }
        offers += upgradeOffer(26, "ranged_enchant", Items.BOW, "Enchant Ranged Weapon", ChatFormatting.AQUA, listOf("Power I"), listOf(40), { game.playerStates.state(it).rangedEnchantLevel }, visible = wizardVisible) { p ->
            game.playerStates.state(p).rangedEnchantLevel++
            game.loadout.updateBow(p)
        }

        return offers
    }
}
