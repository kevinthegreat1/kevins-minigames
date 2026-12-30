package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.KevinsMinigames
import com.kevinthegreat.kevinsminigames.shops.ScoreboardCurrency
import com.kevinthegreat.kevinsminigames.shops.ShopOffer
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
            name: String,
            icon: Item,
            display: String,
            currency: ScoreboardCurrency,
            cost: Int,
            canPurchase: (ServerPlayer) -> Boolean = { true },
            onPurchase: (ServerPlayer) -> Boolean,
        ) = ShopOffer(
            id = KevinsMinigames.id("ctf_shop_$name"),
            icon = ItemStackTemplate(icon),
            display = Component.literal(display),
            currency = currency,
            cost = cost,
            canPurchase = canPurchase,
            onPurchase = onPurchase,
        )

        offers += offer("shears", Items.SHEARS, "Shears", game.coins, 15, { !game.state(it).hasShears }) {
            game.state(it).hasShears = true
            game.applyGear(it)
            true
        }
        offers += offer("axe", Items.STONE_AXE, "Stone Axe", game.coins, 30, { !game.state(it).hasAxe }) {
            game.state(it).hasAxe = true
            game.applyGear(it)
            true
        }

        val armorNames = listOf("Chainmail", "Iron", "Diamond", "Netherite")
        val armorCosts = listOf(10, 20, 40, 80)
        for (tier in 0..3) {
            offers += offer("armor_upgrade_$tier", Items.LEATHER_CHESTPLATE, "Armor Upgrade: ${armorNames[tier]}", game.gems, armorCosts[tier], { game.state(it).armorLevel == tier }) {
                game.state(it).armorLevel = tier + 1
                game.applyGear(it)
                true
            }
        }
        val meleeNames = listOf("Stone", "Iron", "Diamond", "Netherite")
        val meleeCosts = listOf(15, 25, 40, 60)
        for (tier in 0..3) {
            offers += offer("melee_upgrade_$tier", Items.WOODEN_SWORD, "Melee Upgrade: ${meleeNames[tier]}", game.gems, meleeCosts[tier], { game.state(it).meleeLevel == tier }) {
                game.state(it).meleeLevel = tier + 1
                game.applyGear(it)
                true
            }
        }
        val armorEnchantCosts = listOf(10, 30, 60)
        for (tier in 0..2) {
            offers += offer("armor_enchant_$tier", Items.IRON_CHESTPLATE, "Armor Enchant: Protection ${tier + 1}", game.gems, armorEnchantCosts[tier], { game.state(it).armorEnchantLevel == tier }) {
                game.state(it).armorEnchantLevel = tier + 1
                game.applyGear(it)
                true
            }
        }
        val meleeEnchantCosts = listOf(30, 60)
        for (tier in 0..1) {
            offers += offer("melee_enchant_$tier", Items.IRON_SWORD, "Melee Enchant: Sharpness ${tier + 1}", game.gems, meleeEnchantCosts[tier], { game.state(it).meleeEnchantLevel == tier }) {
                game.state(it).meleeEnchantLevel = tier + 1
                game.applyGear(it)
                true
            }
        }
        offers += offer("ranged_enchant_0", Items.BOW, "Ranged Enchant: Power I", game.gems, 40, { game.state(it).rangedEnchantLevel == 0 }) {
            game.state(it).rangedEnchantLevel = 1
            game.applyGear(it)
            true
        }

        offers += offer("speed_potion", Items.POTION, "Speed Potion", game.coins, 40, onPurchase = { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_SPEED_POTION, "Speed Potion")); true
        })
        offers += offer("invisibility_potion", Items.POTION, "Invisibility Potion", game.coins, 70, onPurchase = { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_INVIS_POTION, "Invisibility Potion")); true
        })
        offers += offer("gravity_potion", Items.POTION, "Low Gravity Potion", game.coins, 30, onPurchase = { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_GRAVITY_POTION, "Low Gravity Potion")); true
        })
        offers += offer("knockback_potion", Items.POTION, "Knockback Resistance Potion", game.coins, 50, onPurchase = { p ->
            game.giveItem(p, CtfItems.potionStack(CtfItems.ITEM_KNOCKBACK_POTION, "Knockback Resistance Potion")); true
        })
        offers += offer("gold_apple", Items.GOLDEN_APPLE, "Gold Apple", game.coins, 20, onPurchase = { p ->
            game.giveItem(p, ItemStack(Items.GOLDEN_APPLE)); true
        })
        offers += offer("bread", Items.BREAD, "Bread x4", game.coins, 5, onPurchase = { p ->
            game.giveItem(p, ItemStack(Items.BREAD, 4)); true
        })
        offers += offer("ammo", Items.ARROW, "Ranged Ammo x8", game.coins, 10, onPurchase = { p ->
            game.giveItem(p, ItemStack(Items.ARROW, 8)); true
        })
        offers += offer("wool", Items.WOOL.pick(DyeColor.WHITE), "Wool x32", game.coins, 5, onPurchase = { p ->
            game.giveItem(p, CtfItems.teamWoolStack(game.sideOf(p), 32)); true
        })
        offers += offer("wood", Items.WARPED_PLANKS, "Planks x12", game.coins, 10, onPurchase = { p ->
            game.giveItem(p, CtfItems.teamPlanksStack(game.sideOf(p), 12)); true
        })
        offers += offer("wind_charge", Items.WIND_CHARGE, "Wind Charge x3", game.coins, 25, onPurchase = { p ->
            game.giveItem(p, ItemStack(Items.WIND_CHARGE, 3)); true
        })
        offers += offer("trap_kit", Items.TRIPWIRE_HOOK, "Trap Kit x2", game.coins, 45, onPurchase = { p ->
            game.giveItem(p, CtfItems.trapKitStack(2)); true
        })
        offers += offer("wool_bomb", Items.FIREWORK_STAR, "Wool Missile", game.coins, 35, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_WOOL_BOMB, "Wool Missile", 1, 3)); true
        })
        offers += offer("smoke_bomb", Items.FIREWORK_STAR, "Smoke Bomb", game.coins, 40, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.FIREWORK_STAR, CtfItems.ITEM_SMOKE_BOMB, "Smoke Bomb", 1, 3)); true
        })
        offers += offer("launch_feather", Items.FEATHER, "Launch Feather", game.coins, 25, { game.countItem(it, CtfItems.ITEM_LAUNCH_FEATHER) < 3 }) { p ->
            game.giveItem(p, CtfItems.customStack(Items.FEATHER, CtfItems.ITEM_LAUNCH_FEATHER, "Launch Feather", 1, 3)); true
        }
        offers += offer("honey_pack", Items.HONEYCOMB, "Honeycomb", game.coins, 15, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.HONEYCOMB, CtfItems.ITEM_HONEY, "Honeycomb", 1, 3)); true
        })
        offers += offer("tnt", Items.TNT, "TNT", game.coins, 30, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.TNT, CtfItems.ITEM_TNT, "TNT", 1, 2)); true
        })
        offers += offer("zombie_snowball", Items.SNOWBALL, "Zombie Snowball x2", game.coins, 30, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_ZOMBIE_SNOWBALL, "Zombie Snowball", 2, 2)); true
        })
        offers += offer("mega_zombie_snowball", Items.SNOWBALL, "Mega Zombie Snowball", game.coins, 70, onPurchase = { p ->
            game.giveItem(p, CtfItems.customStack(Items.SNOWBALL, CtfItems.ITEM_MEGA_ZOMBIE_SNOWBALL, "Mega Zombie Snowball", 1, 1)); true
        })
        offers += offer("flamethrower", Items.FIRE_CHARGE, "Flamethrower", game.coins, 25, onPurchase = { p ->
            game.giveItem(p, CtfItems.flamethrowerStack(30)); true
        })
        offers += offer("reroll_scrolls", Items.FLOW_POTTERY_SHERD, "Reroll Scrolls", game.gems, 15, { Ctf.options.wizardBattle.value }) { p ->
            game.wizardMode.reroll(p)
            true
        }
        return offers
    }
}
