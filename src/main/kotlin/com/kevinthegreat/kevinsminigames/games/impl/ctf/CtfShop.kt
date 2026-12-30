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

        offers += offer(0, "shears", Items.SHEARS, "Shears", game.coins, 15, canPurchase = { !game.state(it).hasShears }) { p ->
            game.state(p).hasShears = true
            game.giveItem(p, CtfItems.shearsStack(game))
            true
        }
        offers += offer(1, "axe", Items.STONE_AXE, "Axe", game.coins, 30, canPurchase = { !game.state(it).hasAxe }) { p ->
            game.state(p).hasAxe = true
            game.giveItem(p, CtfItems.axeStack(game))
            true
        }

        offers += offer(3, "speed_potion", Items.POTION, "Speed Potion", game.coins, 40) { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_SPEED_POTION, "Speed Potion")); true
        }
        offers += offer(4, "invisibility_potion", Items.POTION, "Invisibility Potion", game.coins, 70) { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_INVIS_POTION, "Invisibility Potion")); true
        }
        offers += offer(5, "gravity_potion", Items.POTION, "Low Gravity Potion", game.coins, 30) { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_GRAVITY_POTION, "Low Gravity Potion")); true
        }
        offers += offer(6, "knockback_potion", Items.POTION, "Knockback Resistance Potion", game.coins, 50) { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_KNOCKBACK_POTION, "Knockback Resistance Potion")); true
        }

        offers += upgradeOffer(7, "melee_upgrade", Items.WOODEN_SWORD, "Upgrade Melee Weapon Tier", ChatFormatting.GREEN, listOf("Stone", "Iron", "Diamond", "Netherite"), listOf(15, 25, 40, 60), { game.state(it).meleeLevel }, visible = wizardVisible) { p ->
            game.state(p).meleeLevel++
            game.updateSword(p)
        }
        offers += offer(7, "reroll_scrolls", Items.FLOW_POTTERY_SHERD, "Reroll Scrolls", game.gems, 15, visible = { Ctf.options.wizardBattle.value }) { p ->
            game.wizardMode.reroll(p)
            true
        }
        offers += upgradeOffer(8, "melee_enchant", Items.IRON_SWORD, "Enchant Melee Weapon", ChatFormatting.AQUA, listOf("Sharpness I", "Sharpness II"), listOf(30, 60), { game.state(it).meleeEnchantLevel }, visible = wizardVisible) { p ->
            game.state(p).meleeEnchantLevel++
            game.updateSword(p)
        }

        offers += offer(9, "zombie_snowball", Items.ZOMBIE_SPAWN_EGG, "Zombie Snowball", game.coins, 30, count = 2, visible = apocalypseVisible) { p ->
            game.giveItem(p, CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_ZOMBIE_SNOWBALL, "Zombie Snowball", 2, 2)); true
        }
        offers += offer(10, "mega_zombie_snowball", Items.ZOMBIE_SPAWN_EGG, "Mega Zombie Snowball", game.coins, 70, visible = apocalypseVisible) { p ->
            game.giveItem(p, CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_MEGA_ZOMBIE_SNOWBALL, "Mega Zombie Snowball", 1, 1)); true
        }
        offers += offer(11, "flamethrower", Items.FIRE_CHARGE, "Flamethrower Ammo", game.coins, 25, visible = apocalypseVisible) { p ->
            game.giveItem(p, CtfItems.flamethrowerStack(30)); true
        }

        offers += offer(12, "trap_kit", Items.TRIPWIRE_HOOK, "Trap Kit", game.coins, 45, count = 2) { p ->
            game.giveItem(p, CtfItems.trapKitStack(2)); true
        }
        offers += offer(13, "gold_apple", Items.GOLDEN_APPLE, "Gold Apple", game.coins, 20) { p ->
            game.giveItem(p, ItemStack(Items.GOLDEN_APPLE)); true
        }
        offers += offer(14, "launch_feather", Items.FEATHER, "Launch Feather", game.coins, 25, canPurchase = { game.countItem(it, CtfItems.ITEM_LAUNCH_FEATHER) < 3 }) { p ->
            game.giveItem(p, CtfItems.customStack(Items.FEATHER, CtfItems.ITEM_LAUNCH_FEATHER, "Launch Feather", 1, 3)); true
        }
        offers += offer(15, "honey_pack", Items.HONEYCOMB, "Honeycomb", game.coins, 15) { p ->
            game.giveItem(p, CtfItems.customStack(Items.HONEYCOMB, CtfItems.ITEM_HONEY, "Honeycomb", 1, 3)); true
        }
        offers += upgradeOffer(16, "armor_upgrade", Items.LEATHER_CHESTPLATE, "Upgrade Armor Tier", ChatFormatting.GREEN, listOf("Chainmail", "Iron", "Diamond", "Netherite"), listOf(10, 20, 40, 80), { game.state(it).armorLevel }) { p ->
            game.state(p).armorLevel++
            game.applyArmor(p)
        }
        offers += upgradeOffer(17, "armor_enchant", Items.IRON_CHESTPLATE, "Enchant Armor", ChatFormatting.AQUA, listOf("Protection I", "Protection II", "Protection III"), listOf(10, 30, 60), { game.state(it).armorEnchantLevel }) { p ->
            game.state(p).armorEnchantLevel++
            game.applyArmor(p)
        }

        offers += offer(18, "wool", Items.WOOL.pick(DyeColor.WHITE), "Wool Block", game.coins, 5, count = 32) { p ->
            game.giveItem(p, CtfItems.teamWoolStack(game.sideOf(p), 32)); true
        }
        offers += offer(19, "wood", Items.BIRCH_PLANKS, "Wooden Planks", game.coins, 10, count = 12) { p ->
            game.giveItem(p, CtfItems.teamPlanksStack(game.sideOf(p), 12)); true
        }
        offers += offer(21, "wind_charge", Items.WIND_CHARGE, "Wind Charge", game.coins, 25, count = 3) { p ->
            game.giveItem(p, ItemStack(Items.WIND_CHARGE, 3)); true
        }
        offers += offer(22, "wool_bomb", Items.FIREWORK_STAR, "Wool Missile", game.coins, 35) { p ->
            game.giveItem(p, CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_WOOL_BOMB, "Wool Missile", 1, 3)); true
        }
        offers += offer(23, "smoke_bomb", Items.FIREWORK_STAR, "Smoke Bomb", game.coins, 40) { p ->
            game.giveItem(p, CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_SMOKE_BOMB, "Smoke Bomb", 1, 3)); true
        }
        offers += offer(24, "tnt", Items.TNT, "TNT", game.coins, 30, visible = wizardVisible) { p ->
            game.giveItem(p, CtfItems.customStack(Items.TNT, CtfItems.ITEM_TNT, "TNT", 1, 2)); true
        }
        offers += offer(25, "ammo", Items.ARROW, "Ranged Ammo", game.coins, 10, count = 8, visible = wizardVisible) { p ->
            game.giveItem(p, ItemStack(Items.ARROW, 8)); true
        }
        offers += upgradeOffer(26, "ranged_enchant", Items.BOW, "Enchant Ranged Weapon", ChatFormatting.AQUA, listOf("Power I"), listOf(40), { game.state(it).rangedEnchantLevel }, visible = wizardVisible) { p ->
            game.state(p).rangedEnchantLevel++
            game.updateBow(p)
        }

        return offers
    }
}
