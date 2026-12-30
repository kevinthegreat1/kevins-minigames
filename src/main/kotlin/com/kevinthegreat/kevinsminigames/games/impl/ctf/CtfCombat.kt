package com.kevinthegreat.kevinsminigames.games.impl.ctf

import com.mojang.math.Transformation
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.particles.DustParticleOptions
import net.minecraft.core.particles.ItemParticleOption
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Display
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

internal enum class ProjectileKind { SMOKE_BOMB, WOOL_BOMB, FLAMETHROWER, ZOMBIE_SNOWBALL, MEGA_ZOMBIE_SNOWBALL, FIREBALL, FROST, MAGIC }

internal class CtfCombat(private val game: Ctf) {
    private val projectiles = mutableListOf<CtfProjectile>()
    private val linearProjectiles = mutableListOf<LinearProjectile>()
    private val timedExplosions = mutableListOf<TimedExplosion>()
    private val traps = mutableListOf<CtfTrap>()
    private val pickups = mutableListOf<CtfPickup>()
    private val spawnedMobs = mutableListOf<Entity>()
    private val trappedPlayers = mutableMapOf<UUID, TrappedPlayer>()

    fun tick() {
        tickProjectiles()
        tickLinearProjectiles()
        tickExplosions()
        tickTraps()
        tickPickups()
        tickTrappedPlayers()
    }

    fun cleanup() {
        projectiles.forEach { it.entity.discard() }
        projectiles.clear()
        linearProjectiles.clear()
        timedExplosions.forEach { it.display.discard() }
        timedExplosions.clear()
        traps.clear()
        pickups.forEach { it.entity.discard() }
        pickups.clear()
        spawnedMobs.forEach { it.discard() }
        spawnedMobs.clear()
        trappedPlayers.forEach { (uuid, trap) ->
            findPlayer(uuid)?.let { restoreTrapped(it, trap) }
        }
        trappedPlayers.clear()
    }

    fun onPlayerRemoved(player: ServerPlayer) = releaseTrapped(player)

    fun onPlayerDeath(player: ServerPlayer) = releaseTrapped(player)

    private fun releaseTrapped(player: ServerPlayer) {
        trappedPlayers.remove(player.uuid)?.let { restoreTrapped(player, it) }
    }

    private fun findPlayer(uuid: UUID) = game.playerManager.players.firstOrNull { it.uuid == uuid }

    fun launchProjectile(player: ServerPlayer, kind: ProjectileKind, speed: Double, maxTicks: Int) {
        val look = player.lookAngle
        val snowball = Snowball(game.level, player, ItemStack(Items.SNOWBALL))
        snowball.setDeltaMovement(look.x * speed, look.y * speed, look.z * speed)
        game.level.addFreshEntity(snowball)
        projectiles += CtfProjectile(kind, player.uuid, game.sideOf(player) ?: TeamSide.BLUE, snowball, maxTicks)
        game.playSound(player.blockPosition(), SoundEvents.SNOWBALL_THROW, 1.0f, 1.0f)
    }

    fun launchLinearProjectile(player: ServerPlayer, kind: ProjectileKind, speed: Double, maxTicks: Int) {
        val start = player.position().add(0.0, 1.6, 0.0)
        linearProjectiles += LinearProjectile(kind, player.uuid, game.sideOf(player) ?: TeamSide.BLUE, start, player.lookAngle.normalize(), speed, maxTicks)
        when (kind) {
            ProjectileKind.WOOL_BOMB -> game.playSound(player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 3.0f, 0.0f)
            ProjectileKind.SMOKE_BOMB -> game.playSound(player.blockPosition(), SoundEvents.EGG_THROW, 2.0f, 1.75f)
            else -> game.playSound(player.blockPosition(), SoundEvents.SNOWBALL_THROW, 1.0f, 1.0f)
        }
    }

    fun placeTnt(player: ServerPlayer, target: BlockPos): Boolean {
        if (!game.inBounds(target)) return false
        val state = game.level.getBlockState(target)
        if (!state.isAir && !state.canBeReplaced()) return false
        val baseY = if (isProjectilePass(target.below())) target.y + 1.0 else target.y.toDouble()
        val box = AABB(target.x + 0.125, baseY, target.z + 0.125, target.x + 0.875, baseY + 1.0, target.z + 0.875)
        if (!game.level.noCollision(null, box) || game.level.getEntities(null, box).isNotEmpty()) return false
        spawnTimedExplosion(player, Vec3(target.x + 0.5, baseY + 0.5, target.z + 0.5))
        return true
    }

    fun spawnTimedExplosion(player: ServerPlayer, pos: Vec3) {
        val display = Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, game.level)
        display.blockState = Blocks.TNT.defaultBlockState()
        display.setPos(pos.x, pos.y, pos.z)
        display.setTransformation(Transformation(Vector3f(-0.5f, -0.5f, -0.5f), Quaternionf(), Vector3f(1f, 1f, 1f), Quaternionf()))
        game.level.addFreshEntity(display)
        timedExplosions += TimedExplosion(player.uuid, game.sideOf(player) ?: TeamSide.BLUE, pos, 0, display)
        game.playSound(BlockPos.containing(pos), SoundEvents.TNT_PRIMED, 1.0f, 1.0f)
    }

    fun placeTrap(player: ServerPlayer) {
        val side = game.sideOf(player) ?: return
        traps += CtfTrap(player.uuid, side, player.position().add(0.0, 0.5, 0.0))
        game.playSound(player.blockPosition(), SoundEvents.CHEST_CLOSE, 2.0f, 2.0f)
    }

    fun spawnCoinRainPickup() {
        val pos = randomMapPosition()
        val isGem = Random.nextInt(4) == 0
        val stack = if (isGem) ItemStack(Items.EMERALD).apply { set(DataComponents.ITEM_NAME, Component.literal("Gem").withStyle(ChatFormatting.GREEN)) }
        else ItemStack(Items.SUNFLOWER).apply { set(DataComponents.ITEM_NAME, Component.literal("Coin").withStyle(ChatFormatting.GOLD)) }
        val entity = ItemEntity(game.level, pos.x, pos.y + 1.0, pos.z, stack)
        entity.setPickUpDelay(32767)
        entity.isNoGravity = true
        entity.setDeltaMovement(0.0, 0.0, 0.0)
        game.level.addFreshEntity(entity)
        pickups += CtfPickup(entity, isGem, if (isGem) Random.nextInt(1, 3) else Random.nextInt(3, 6))
    }

    fun randomMapPosition(): Vec3 {
        val bounds = game.mapManager.boundingBox ?: return Vec3(1000.5, 100.0, 1000.5)
        val x = Random.nextInt(bounds.minX() + 4, bounds.maxX() - 3) + 0.5
        val z = Random.nextInt(bounds.minZ() + 4, bounds.maxZ() - 3) + 0.5
        for (y in bounds.maxY() - 10 downTo bounds.minY()) {
            val state = game.level.getBlockState(BlockPos.containing(x, y.toDouble(), z))
            if (!state.isAir && state.isSolidRender) return Vec3(x, y + 1.0, z)
        }
        return Vec3(x, 100.0, z)
    }

    fun spawnZombie(pos: Vec3, side: TeamSide, mega: Boolean) {
        val zombie = Zombie(game.level)
        zombie.setPos(pos.x, pos.y, pos.z)
        zombie.customName = Component.literal("${side.displayName} Zombie").withStyle(if (side == TeamSide.RED) ChatFormatting.RED else ChatFormatting.BLUE)
        if (mega) {
            zombie.getAttribute(Attributes.MAX_HEALTH)?.baseValue = 50.0
            zombie.health = 50.0f
            zombie.getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = 8.0
            zombie.getAttribute(Attributes.ATTACK_KNOCKBACK)?.baseValue = 4.0
        }
        game.level.addFreshEntity(zombie)
        spawnedMobs += zombie
    }

    private fun tickProjectiles() {
        if (projectiles.isEmpty()) return
        val iterator = projectiles.iterator()
        while (iterator.hasNext()) {
            val projectile = iterator.next()
            projectile.ticks++
            if (!projectile.entity.isRemoved) projectile.lastPos = projectile.entity.position()
            val done = projectile.ticks >= projectile.maxTicks || projectile.entity.isRemoved || projectile.entity.onGround()
            if (done) {
                val pos = projectile.lastPos
                projectile.entity.discard()
                iterator.remove()
                detonateProjectile(projectile.kind, projectile.owner, projectile.side, pos)
            }
        }
    }

    private fun tickLinearProjectiles() {
        if (linearProjectiles.isEmpty()) return
        val iterator = linearProjectiles.iterator()
        while (iterator.hasNext()) {
            val projectile = iterator.next()
            projectile.ticks++
            projectile.pos = projectile.pos.add(projectile.direction.scale(projectile.speed))
            when (projectile.kind) {
                ProjectileKind.WOOL_BOMB -> {
                    sendParticles(DustParticleOptions(0xFFFFFF, 2f), projectile.pos, 3, 0.1, 0.1, 0.1, 0.01)
                    sendParticles(ParticleTypes.SMALL_FLAME, projectile.pos, 3, 0.0, 0.0, 0.0, 0.025)
                }
                ProjectileKind.SMOKE_BOMB -> sendParticles(ParticleTypes.SMOKE, projectile.pos, 10, 0.1, 0.1, 0.1, 0.01)
                else -> {}
            }
            val hitBlock = !isProjectilePass(BlockPos.containing(projectile.pos.x, projectile.pos.y, projectile.pos.z))
            val hitEnemy = projectile.kind == ProjectileKind.SMOKE_BOMB &&
                hasEnemyWithin(projectile.side, projectile.pos.add(0.0, -1.0, 0.0), 1.0)
            if (hitBlock || hitEnemy || projectile.ticks >= projectile.maxTicks) {
                iterator.remove()
                detonateProjectile(projectile.kind, projectile.owner, projectile.side, projectile.pos)
            }
        }
    }

    private fun detonateProjectile(kind: ProjectileKind, ownerId: UUID, side: TeamSide, pos: Vec3) {
        val center = BlockPos.containing(pos)
        when (kind) {
            ProjectileKind.SMOKE_BOMB -> {
                sendParticles(ParticleTypes.LARGE_SMOKE, pos, 200, 0.0, 0.0, 0.0, 0.35)
                sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos, 1000, 2.0, 2.0, 2.0, 0.01)
                forEachEnemyPlayer(side, pos, 6.0) { enemy ->
                    game.addEffect(enemy, MobEffects.BLINDNESS, 4 * 20, 0)
                    game.addEffect(enemy, MobEffects.SLOWNESS, 8 * 20, 1)
                    game.addEffect(enemy, MobEffects.WEAKNESS, 6 * 20, 0)
                }
                game.playSound(center, SoundEvents.FIRE_EXTINGUISH, 2.0f, 0.0f)
            }
            ProjectileKind.WOOL_BOMB -> {
                sendParticles(ParticleTypes.POOF, pos, 200, 0.0, 0.0, 0.0, 0.35)
                forEachBlockInRadius(center, 3) { blockPos ->
                    if (Ctf.isTeamWool(game.level.getBlockState(blockPos))) {
                        game.level.setBlock(blockPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)
                    }
                }
                game.playSound(center, SoundEvents.GENERIC_EXPLODE, 2.0f, 2.0f)
            }
            ProjectileKind.FLAMETHROWER -> {
                forEachEnemyPlayer(side, pos, 3.0) { enemy ->
                    enemy.hurtServer(game.level, game.level.damageSources().onFire(), 2.0f)
                    enemy.remainingFireTicks = max(enemy.remainingFireTicks, 60)
                }
            }
            ProjectileKind.ZOMBIE_SNOWBALL, ProjectileKind.MEGA_ZOMBIE_SNOWBALL ->
                spawnZombie(pos, side, kind == ProjectileKind.MEGA_ZOMBIE_SNOWBALL)
            ProjectileKind.FIREBALL -> {
                val owner = findPlayer(ownerId)
                forEachEnemyPlayer(side, pos, 3.0) { enemy ->
                    val source = if (owner != null) game.level.damageSources().playerAttack(owner) else game.level.damageSources().onFire()
                    enemy.hurtServer(game.level, source, 6.0f)
                    enemy.remainingFireTicks = max(enemy.remainingFireTicks, 60)
                }
                game.playSound(center, SoundEvents.GENERIC_EXPLODE, 1.0f, 1.0f)
            }
            ProjectileKind.FROST -> {
                forEachEnemyPlayer(side, pos, 3.0) { enemy ->
                    game.addEffect(enemy, MobEffects.SLOWNESS, 5 * 20, 1)
                }
            }
            ProjectileKind.MAGIC -> {
                val owner = findPlayer(ownerId)
                forEachEnemyPlayer(side, pos, 2.5) { enemy ->
                    val source = if (owner != null) game.level.damageSources().playerAttack(owner) else game.level.damageSources().magic()
                    enemy.hurtServer(game.level, source, 5.0f)
                }
            }
        }
    }

    private fun tickExplosions() {
        if (timedExplosions.isEmpty()) return
        val iterator = timedExplosions.iterator()
        while (iterator.hasNext()) {
            val explosion = iterator.next()
            explosion.ticks++
            if (explosion.ticks >= 60) {
                val center = BlockPos.containing(explosion.pos)
                explosion.display.discard()
                iterator.remove()
                val owner = findPlayer(explosion.owner)
                forEachEnemyPlayer(explosion.side, explosion.pos, 4.0) { enemy ->
                    val source = if (owner != null) game.level.damageSources().playerAttack(owner) else game.level.damageSources().genericKill()
                    enemy.hurtServer(game.level, source, 8.0f)
                    enemy.remainingFireTicks = max(enemy.remainingFireTicks, 40)
                }
                forEachBlockInRadius(center, 4) { blockPos ->
                    if (Ctf.isBreakableBlock(game.level.getBlockState(blockPos))) {
                        game.level.setBlock(blockPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)
                    }
                }
                game.playSound(center, SoundEvents.GENERIC_EXPLODE, 3.0f, 1.0f)
            }
        }
    }

    private fun tickTraps() {
        if (traps.isEmpty()) return
        val iterator = traps.iterator()
        while (iterator.hasNext()) {
            val trap = iterator.next()
            trap.ticks++
            if (trap.ticks <= 100) {
                sendParticles(ParticleTypes.ENCHANTED_HIT, trap.pos, 5, 0.0, 0.25, 0.0, 0.0)
            }
            if (trap.ticks == 100) {
                game.playSound(BlockPos.containing(trap.pos), SoundEvents.TRIAL_SPAWNER_SPAWN_MOB, 2.0f, 1.5f)
                sendParticles(ParticleTypes.ENCHANTED_HIT, trap.pos, 50, 0.0, 0.5, 0.0, 0.5)
                sendParticles(trapDust(trap.side, 2f), trap.pos, 12, 0.1, 0.5, 0.1, 0.0)
            }
            if (trap.ticks > 100) {
                sendParticlesToTeam(trap.side, ParticleTypes.CRIT, trap.pos, 5, 0.0, 0.5, 0.0, 0.1)
                sendParticlesToTeam(trap.side, trapDust(trap.side, 1f), trap.pos, 2, 0.1, 0.25, 0.1, 0.0)
            }
            if (isProjectilePass(BlockPos.containing(trap.pos.x, trap.pos.y - 0.25, trap.pos.z))) {
                trap.pos = trap.pos.subtract(0.0, 0.05, 0.0)
            }
            if (trap.ticks >= 100) {
                var triggered = false
                forEachEnemyPlayer(trap.side, trap.pos.add(0.0, -1.0, 0.0), 2.0) { enemy ->
                    triggered = true
                    enemy.hurtServer(game.level, game.level.damageSources().genericKill(), 9.0f)
                    if (enemy.isAlive) trapPlayer(enemy, 70)
                    enemy.sendSystemMessage(Component.literal("You walked into an enemy trap!").withStyle(ChatFormatting.ITALIC, ChatFormatting.GRAY))
                    sendParticles(ParticleTypes.DAMAGE_INDICATOR, enemy.position().add(0.0, 1.0, 0.0), 50, 0.0, 0.0, 0.0, 0.35)
                }
                if (triggered) {
                    detonateTrap(trap)
                    iterator.remove()
                    continue
                }
            }
            if (trap.ticks >= 3600) {
                detonateTrap(trap)
                iterator.remove()
            }
        }
    }

    private fun trapPlayer(player: ServerPlayer, duration: Int) {
        trappedPlayers[player.uuid]?.let {
            it.ticks = duration
            return
        }
        val movement = player.getAttribute(Attributes.MOVEMENT_SPEED)
        val jump = player.getAttribute(Attributes.JUMP_STRENGTH)
        val interaction = player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE)
        trappedPlayers[player.uuid] = TrappedPlayer(movement?.baseValue, jump?.baseValue, interaction?.baseValue, duration)
        movement?.baseValue = 0.0
        jump?.baseValue = 0.0
        interaction?.baseValue = -1.0
    }

    private fun tickTrappedPlayers() {
        if (trappedPlayers.isEmpty()) return
        val iterator = trappedPlayers.entries.iterator()
        while (iterator.hasNext()) {
            val (uuid, trap) = iterator.next()
            val player = findPlayer(uuid)
            if (player == null) {
                iterator.remove()
                continue
            }
            trap.ticks--
            game.addEffect(player, MobEffects.WEAKNESS, 20, 10)
            sendParticles(ItemParticleOption(ParticleTypes.ITEM, Items.COBWEB), player.position().add(0.0, 1.0, 0.0), 1, 0.5, 0.5, 0.5, 0.0)
            if (trap.ticks <= 0) {
                restoreTrapped(player, trap)
                iterator.remove()
            }
        }
    }

    private fun restoreTrapped(player: ServerPlayer, trap: TrappedPlayer) {
        trap.movementSpeed?.let { player.getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = it }
        trap.jumpStrength?.let { player.getAttribute(Attributes.JUMP_STRENGTH)?.baseValue = it }
        trap.blockInteractionRange?.let { player.getAttribute(Attributes.BLOCK_INTERACTION_RANGE)?.baseValue = it }
    }

    private fun detonateTrap(trap: CtfTrap) {
        game.playSound(BlockPos.containing(trap.pos), SoundEvents.FIREWORK_ROCKET_BLAST, 1.0f, 0.0f)
        sendParticles(ParticleTypes.SMOKE, trap.pos.add(0.0, 0.25, 0.0), 500, 0.0, 0.25, 0.0, 0.05)
    }

    private fun tickPickups() {
        if (pickups.isEmpty()) return
        val iterator = pickups.iterator()
        while (iterator.hasNext()) {
            val pickup = iterator.next()
            if (pickup.entity.isRemoved) {
                iterator.remove()
                continue
            }
            val collector = game.playerManager.players.firstOrNull {
                !it.isSpectator && it.distanceToSqr(pickup.entity) <= 2.25
            }
            if (collector != null) {
                if (pickup.isGem) game.gems.deposit(collector, pickup.amount) else game.coins.deposit(collector, pickup.amount)
                game.playSound(collector.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, 0.5f, 1.5f)
                pickup.entity.discard()
                iterator.remove()
            }
        }
    }

    private fun isProjectilePass(pos: BlockPos) =
        game.level.getBlockState(pos).getCollisionShape(game.level, pos).isEmpty

    private fun trapDust(side: TeamSide, scale: Float) =
        DustParticleOptions(if (side == TeamSide.BLUE) 0x3B5BFF else 0xFF4545, scale)

    private fun sendParticles(particle: ParticleOptions, pos: Vec3, count: Int, dx: Double, dy: Double, dz: Double, speed: Double) {
        game.level.sendParticles(particle, true, true, pos.x, pos.y, pos.z, count, dx, dy, dz, speed)
    }

    private fun sendParticlesToTeam(side: TeamSide, particle: ParticleOptions, pos: Vec3, count: Int, dx: Double, dy: Double, dz: Double, speed: Double) {
        for (player in game.playerManager.players) {
            if (game.sideOf(player) == side) {
                game.level.sendParticles(player, particle, true, true, pos.x, pos.y, pos.z, count, dx, dy, dz, speed)
            }
        }
    }

    private fun hasEnemyWithin(side: TeamSide, pos: Vec3, radius: Double): Boolean {
        val radiusSq = radius * radius
        return game.playerManager.players.any {
            !it.isSpectator && !it.isDeadOrDying &&
                game.sideOf(it)?.let { playerSide -> playerSide != side } == true &&
                it.distanceToSqr(pos) <= radiusSq
        }
    }

    private fun forEachEnemyPlayer(side: TeamSide, pos: Vec3, radius: Double, action: (ServerPlayer) -> Unit) {
        val radiusSq = radius * radius
        for (player in game.playerManager.players.toList()) {
            if (player.isSpectator || player.isDeadOrDying) continue
            val playerSide = game.sideOf(player) ?: continue
            if (playerSide == side) continue
            if (player.distanceToSqr(pos) <= radiusSq) action(player)
        }
    }

    private fun forEachBlockInRadius(center: BlockPos, radius: Int, action: (BlockPos) -> Unit) {
        for (x in center.x - radius..center.x + radius) {
            for (y in center.y - radius..center.y + radius) {
                for (z in center.z - radius..center.z + radius) {
                    action(BlockPos(x, y, z))
                }
            }
        }
    }

    private data class CtfProjectile(
        val kind: ProjectileKind,
        val owner: UUID,
        val side: TeamSide,
        val entity: Snowball,
        val maxTicks: Int,
        var ticks: Int = 0,
        var lastPos: Vec3 = entity.position(),
    )

    private data class LinearProjectile(
        val kind: ProjectileKind,
        val owner: UUID,
        val side: TeamSide,
        var pos: Vec3,
        val direction: Vec3,
        val speed: Double,
        val maxTicks: Int,
        var ticks: Int = 0,
    )

    private data class TimedExplosion(
        val owner: UUID,
        val side: TeamSide,
        val pos: Vec3,
        var ticks: Int = 0,
        val display: Display.BlockDisplay,
    )

    private data class CtfTrap(
        val owner: UUID,
        val side: TeamSide,
        var pos: Vec3,
        var ticks: Int = 0,
    )

    private data class CtfPickup(val entity: ItemEntity, val isGem: Boolean, val amount: Int)

    private data class TrappedPlayer(
        val movementSpeed: Double?,
        val jumpStrength: Double?,
        val blockInteractionRange: Double?,
        var ticks: Int,
    )
}
