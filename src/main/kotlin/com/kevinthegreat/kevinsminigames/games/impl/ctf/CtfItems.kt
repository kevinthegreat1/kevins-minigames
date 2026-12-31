package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.kevinthegreat.kevinsminigames.utils.onInventoryChanged
import net.minecraft.ChatFormatting
import net.minecraft.advancements.predicates.BlockPredicate
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.util.Unit
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.EquipmentSlotGroup
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.item.*
import net.minecraft.world.item.component.CustomData
import net.minecraft.world.item.component.DyedItemColor
import net.minecraft.world.item.component.ItemAttributeModifiers
import net.minecraft.world.item.component.ItemLore
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.item.enchantment.Enchantment
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.item.enchantment.ItemEnchantments
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import kotlin.math.max

internal object CtfItems {
    private const val CUSTOM_ITEM_KEY = "ctf_item"
    const val ITEM_FLAG = "flag"
    const val ITEM_SHEARS = "shears"
    const val ITEM_AXE = "axe"
    const val ITEM_SPEED_POTION = "speed_potion"
    const val ITEM_INVIS_POTION = "invis_potion"
    const val ITEM_GRAVITY_POTION = "gravity_potion"
    const val ITEM_KNOCKBACK_POTION = "knockback_potion"
    const val ITEM_HONEY = "honey"
    const val ITEM_LAUNCH_FEATHER = "launch_feather"
    const val ITEM_SMOKE_BOMB = "smoke_bomb"
    const val ITEM_WOOL_BOMB = "wool_bomb"
    const val ITEM_FLAMETHROWER = "flamethrower"
    const val ITEM_ZOMBIE_SNOWBALL = "zombie_snowball"
    const val ITEM_MEGA_ZOMBIE_SNOWBALL = "mega_zombie_snowball"
    const val ITEM_TNT = "tnt"
    const val ITEM_TRAP_KIT = "trap_kit"
    const val ITEM_LUCKY_BLOCK = "lucky_block"
    const val ITEM_SCROLL_FIREBALL = "scroll_fireball"
    const val ITEM_SCROLL_FROST = "scroll_frost"
    const val ITEM_SCROLL_MAGIC = "scroll_magic"
    const val ITEM_SCROLL_SHIELD = "scroll_shield"
    const val ITEM_SCROLL_BLINK = "scroll_blink"

    private val meleeItems = setOf(Items.WOODEN_SWORD, Items.STONE_SWORD, Items.IRON_SWORD, Items.DIAMOND_SWORD, Items.NETHERITE_SWORD)
    private val scrollItems = setOf(
        ITEM_SCROLL_FIREBALL,
        ITEM_SCROLL_FROST,
        ITEM_SCROLL_MAGIC,
        ITEM_SCROLL_SHIELD,
        ITEM_SCROLL_BLINK,
    )
    private val actionCooldowns = mapOf(
        ITEM_LAUNCH_FEATHER to 8,
        ITEM_SMOKE_BOMB to 8,
        ITEM_WOOL_BOMB to 8,
        ITEM_TRAP_KIT to 8,
        ITEM_FLAMETHROWER to 5,
        ITEM_LUCKY_BLOCK to 10,
    )
    private val customActionItems = actionCooldowns.keys + scrollItems

    fun customItemId(stack: ItemStack) =
        stack.get(DataComponents.CUSTOM_DATA)?.copyTag()?.getString(CUSTOM_ITEM_KEY)?.orElse(null)

    fun setCustomItem(stack: ItemStack, id: String) {
        val tag = CompoundTag().apply { putString(CUSTOM_ITEM_KEY, id) }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag))
    }

    fun customStack(item: Item, id: String, name: String, count: Int = 1, maxStack: Int? = null) =
        ItemStack(item, count).apply {
            set(DataComponents.ITEM_NAME, Component.literal(name).withStyle(ChatFormatting.YELLOW))
            setCustomItem(this, id)
            if (maxStack != null) set(DataComponents.MAX_STACK_SIZE, maxStack)
            if (item == Items.FEATHER || item == Items.TRIPWIRE_HOOK || item == Items.FIREWORK_STAR || item == Items.FIRE_CHARGE) {
                set(DataComponents.LORE, ItemLore(listOf(Component.literal("Use to activate").withStyle(ChatFormatting.GRAY))))
            }
        }

    fun potionStack(id: String, name: String) = customStack(Items.POTION, id, name, 1, 3)
    fun trapKitStack(count: Int) = customStack(Items.TRIPWIRE_HOOK, ITEM_TRAP_KIT, "Trap Kit", count, 4)
    fun flamethrowerStack(count: Int) = customStack(Items.FIRE_CHARGE, ITEM_FLAMETHROWER, "Flamethrower", count, 90)
    fun luckyBlockStack() = customStack(Items.PLAYER_HEAD, ITEM_LUCKY_BLOCK, "Lucky Block", 1, 1)

    fun scrollStack(id: String): ItemStack {
        val name = when (id) {
            ITEM_SCROLL_FIREBALL -> "Fireball Scroll"
            ITEM_SCROLL_FROST -> "Frost Ray Scroll"
            ITEM_SCROLL_MAGIC -> "Magic Missile Scroll"
            ITEM_SCROLL_SHIELD -> "Shield Scroll"
            ITEM_SCROLL_BLINK -> "Blink Scroll"
            else -> "Scroll"
        }
        return customStack(Items.PAPER, id, name, 1, 1)
    }

    fun randomScrolls() = scrollItems.shuffled()

    fun flagItemStack(game: Ctf, type: FlagType) = ItemStack(type.woolItem).apply {
        set(DataComponents.ITEM_NAME, Component.literal(type.displayName).withStyle(type.color))
        addEnchantment(game.server, this, Enchantments.BINDING_CURSE, 1)
        setCustomItem(this, ITEM_FLAG)
    }

    fun teamWoolStack(game: Ctf, side: TeamSide?, count: Int): ItemStack {
        val color = if ((side ?: TeamSide.BLUE) == TeamSide.BLUE) DyeColor.BLUE else DyeColor.RED
        return ItemStack(Blocks.WOOL.pick(color).asItem(), count).apply { applyBuildComponents(game, this) }
    }

    fun teamPlanksStack(game: Ctf, side: TeamSide?, count: Int): ItemStack {
        val block = if ((side ?: TeamSide.BLUE) == TeamSide.BLUE) Blocks.WARPED_PLANKS else Blocks.CRIMSON_PLANKS
        return ItemStack(block.asItem(), count).apply { applyBuildComponents(game, this) }
    }

    private val canPlaceOnAny = AdventureModePredicate(listOf(BlockPredicate.Builder.block().build()))

    fun applyBuildComponents(game: Ctf, stack: ItemStack) {
        stack.allowBreaking(game)
        stack.set(DataComponents.CAN_PLACE_ON, canPlaceOnAny)
    }

    private fun ItemStack.allowBreaking(game: Ctf) {
        val blocks = game.server.registryAccess().lookupOrThrow(Registries.BLOCK)
        set(
            DataComponents.CAN_BREAK,
            AdventureModePredicate(
                listOf(
                    BlockPredicate.Builder.block()
                        .of(blocks, Blocks.WOOL.red, Blocks.WOOL.blue, Blocks.WARPED_PLANKS, Blocks.CRIMSON_PLANKS)
                        .build()
                )
            )
        )
    }

    fun addEnchantment(server: MinecraftServer, stack: ItemStack, key: ResourceKey<Enchantment>, level: Int) {
        val holder = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).orElse(null) ?: return
        val mutable = ItemEnchantments.Mutable(ItemEnchantments.EMPTY)
        mutable.set(holder, level)
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable())
    }

    fun armorStack(game: Ctf, player: ServerPlayer, slot: EquipmentSlot): ItemStack {
        val state = game.playerStates.state(player)
        val side = game.sideOf(player) ?: TeamSide.BLUE
        val item = when (slot) {
            EquipmentSlot.HEAD -> Items.LEATHER_HELMET
            EquipmentSlot.CHEST -> Items.LEATHER_CHESTPLATE
            EquipmentSlot.LEGS -> when (state.armorLevel) {
                0 -> Items.LEATHER_LEGGINGS
                1 -> Items.CHAINMAIL_LEGGINGS
                2 -> Items.IRON_LEGGINGS
                3 -> Items.DIAMOND_LEGGINGS
                else -> Items.NETHERITE_LEGGINGS
            }
            EquipmentSlot.FEET -> when (state.armorLevel) {
                0 -> Items.LEATHER_BOOTS
                1 -> Items.CHAINMAIL_BOOTS
                2 -> Items.IRON_BOOTS
                3 -> Items.DIAMOND_BOOTS
                else -> Items.NETHERITE_BOOTS
            }
            else -> Items.AIR
        }
        return ItemStack(item).apply {
            val flavorName = when (item) {
                Items.LEATHER_BOOTS -> "Leather Sandals"
                Items.IRON_BOOTS -> "Iron Flip Flops"
                Items.NETHERITE_BOOTS -> "Netherite Heels"
                else -> null
            }
            if (flavorName != null) set(DataComponents.ITEM_NAME, Component.literal(flavorName).withStyle(ChatFormatting.GRAY))
            set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            if (state.armorEnchantLevel > 0) {
                addEnchantment(game.server, this, Enchantments.PROTECTION, state.armorEnchantLevel)
            }
            if (item == Items.LEATHER_HELMET || item == Items.LEATHER_CHESTPLATE || item == Items.LEATHER_LEGGINGS || item == Items.LEATHER_BOOTS) {
                set(DataComponents.DYED_COLOR, DyedItemColor(if (side == TeamSide.RED) 0xD10000 else 0x1E6FD1))
            }
        }
    }

    fun swordStack(game: Ctf, player: ServerPlayer): ItemStack {
        val state = game.playerStates.state(player)
        val item = when (state.meleeLevel) {
            0 -> Items.WOODEN_SWORD
            1 -> Items.STONE_SWORD
            2 -> Items.IRON_SWORD
            3 -> Items.DIAMOND_SWORD
            else -> Items.NETHERITE_SWORD
        }
        return ItemStack(item).apply {
            set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            allowBreaking(game)
            if (state.meleeEnchantLevel > 0) addEnchantment(game.server, this, Enchantments.SHARPNESS, state.meleeEnchantLevel)
        }
    }

    fun bowStack(game: Ctf, player: ServerPlayer): ItemStack {
        val state = game.playerStates.state(player)
        return ItemStack(Items.BOW).apply {
            set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
            allowBreaking(game)
            if (state.rangedEnchantLevel > 0) addEnchantment(game.server, this, Enchantments.POWER, state.rangedEnchantLevel)
        }
    }

    fun shearsStack(game: Ctf) = ItemStack(Items.SHEARS).apply {
        set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
        allowBreaking(game)
        addEnchantment(game.server, this, Enchantments.EFFICIENCY, 4)
        setCustomItem(this, ITEM_SHEARS)
    }

    fun axeStack(game: Ctf) = ItemStack(Items.STONE_AXE).apply {
        set(DataComponents.UNBREAKABLE, Unit.INSTANCE)
        allowBreaking(game)
        set(
            DataComponents.ATTRIBUTE_MODIFIERS,
            ItemAttributeModifiers.builder()
                .add(
                    Attributes.ATTACK_DAMAGE,
                    AttributeModifier(Identifier.withDefaultNamespace("attack_damage"), 0.0, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND,
                )
                .add(
                    Attributes.ATTACK_SPEED,
                    AttributeModifier(Identifier.withDefaultNamespace("attack_speed"), -3.5, AttributeModifier.Operation.ADD_VALUE),
                    EquipmentSlotGroup.MAINHAND,
                )
                .build(),
        )
        setCustomItem(this, ITEM_AXE)
    }

    fun isMeleeItem(stack: ItemStack) = stack.item in meleeItems

    fun isBuildBlock(stack: ItemStack) =
        stack.item == Blocks.WOOL.blue.asItem() ||
            stack.item == Blocks.WOOL.red.asItem() ||
            stack.item == Blocks.WARPED_PLANKS.asItem() ||
            stack.item == Blocks.CRIMSON_PLANKS.asItem()

    fun isScroll(stack: ItemStack) = customItemId(stack) in scrollItems

    fun handleUse(game: Ctf, player: ServerPlayer, hand: InteractionHand, stack: ItemStack, hitResult: BlockHitResult? = null): InteractionResult {
        val itemId = customItemId(stack) ?: return InteractionResult.PASS
        if (itemId in customActionItems) {
            if (game.playerStates.state(player).itemCooldown > 0) return InteractionResult.CONSUME
            if (!player.offhandItem.isEmpty) {
                player.sendSystemMessage(Component.literal("Clear your offhand item to use this!").withStyle(ChatFormatting.RED))
                return InteractionResult.FAIL
            }
        }
        val result = when (itemId) {
            ITEM_SPEED_POTION, ITEM_INVIS_POTION, ITEM_GRAVITY_POTION, ITEM_KNOCKBACK_POTION -> {
                consumePotion(game, player, stack, itemId)
                InteractionResult.SUCCESS
            }
            ITEM_HONEY -> {
                player.removeEffect(MobEffects.BLINDNESS)
                player.removeEffect(MobEffects.POISON)
                player.removeEffect(MobEffects.WEAKNESS)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_LAUNCH_FEATHER -> {
                val look = player.lookAngle
                val velocity = Vec3(look.x * 2.0, max(0.35, look.y * 2.0 + 0.35), look.z * 2.0)
                player.setDeltaMovement(velocity)
                player.setOnGround(false)
                player.connection.send(ClientboundSetEntityMotionPacket(player))
                game.playSound(player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, 1.0f, 2.0f)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_SMOKE_BOMB -> {
                game.combat.launchLinearProjectile(player, ProjectileKind.SMOKE_BOMB, 0.9, 40)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_WOOL_BOMB -> {
                game.combat.launchLinearProjectile(player, ProjectileKind.WOOL_BOMB, 0.825, 100)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_FLAMETHROWER -> {
                game.combat.launchProjectile(player, ProjectileKind.FLAMETHROWER, 1.3, 10)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_ZOMBIE_SNOWBALL -> {
                game.combat.launchProjectile(player, ProjectileKind.ZOMBIE_SNOWBALL, 1.3, 100)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_MEGA_ZOMBIE_SNOWBALL -> {
                game.combat.launchProjectile(player, ProjectileKind.MEGA_ZOMBIE_SNOWBALL, 1.3, 100)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_TNT -> {
                val hit = hitResult ?: return InteractionResult.FAIL
                if (hit.direction == Direction.DOWN) return InteractionResult.FAIL
                val target = BlockPlaceContext(player, hand, stack, hit).clickedPos
                if (!game.combat.placeTnt(player, target)) return InteractionResult.FAIL
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_TRAP_KIT -> {
                game.combat.placeTrap(player)
                consumeOne(player, hand)
                InteractionResult.SUCCESS
            }
            ITEM_LUCKY_BLOCK -> {
                consumeOne(player, hand)
                game.modifiers.useLuckyBlock(player)
                InteractionResult.SUCCESS
            }
            in scrollItems -> game.wizardMode.handleUse(player, itemId)
            else -> InteractionResult.FAIL
        }
        if (result == InteractionResult.SUCCESS) {
            val cooldown = actionCooldowns[itemId] ?: 0
            if (cooldown > 0) game.playerStates.state(player).itemCooldown = cooldown
        }
        return result
    }

    private fun consumePotion(game: Ctf, player: ServerPlayer, stack: ItemStack, id: String) {
        when (id) {
            ITEM_SPEED_POTION -> game.addEffect(player, MobEffects.SPEED, 45 * 20, 1)
            ITEM_INVIS_POTION -> game.addEffect(player, MobEffects.INVISIBILITY, 20 * 20, 0)
            ITEM_GRAVITY_POTION -> {
                game.addEffect(player, MobEffects.JUMP_BOOST, 30 * 20, 1)
                game.addEffect(player, MobEffects.SLOW_FALLING, 30 * 20, 0)
            }
            ITEM_KNOCKBACK_POTION -> game.addEffect(player, MobEffects.RESISTANCE, 8 * 20, 2)
        }
        stack.shrink(1)
        onInventoryChanged(player)
    }

    fun consumeOne(player: ServerPlayer, hand: InteractionHand) {
        val stack = player.getItemInHand(hand)
        if (!stack.isEmpty) stack.shrink(1)
        onInventoryChanged(player)
    }
}
