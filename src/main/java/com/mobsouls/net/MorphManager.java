package com.mobsouls.net;

import com.mobsouls.ability.MobAbilities;
import com.mobsouls.ability.MobStats;
import com.mobsouls.data.SoulState;
import com.mobsouls.item.SoulItem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.entity.projectile.ShulkerBulletEntity;
import net.minecraft.entity.projectile.SmallFireballEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Direction;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MorphManager {
    public static final UUID MORPH_HEALTH_UUID = UUID.fromString("7e8f5a01-6c2b-4b1f-9a3e-1f2c3d4e5f60");
    public static final UUID MORPH_DAMAGE_UUID = UUID.fromString("8f9a6b12-7d3c-4c2a-b0f4-2a3b4c5d6e70");
    private static final Random RANDOM = Random.create();
    private static final long ABILITY_COOLDOWN_MS = 15000;
    private static final Map<UUID, Long> ABILITY_COOLDOWNS = new HashMap<>();

    private MorphManager() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(MorphManager::tick);
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> reapply(newPlayer));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(MorphManager::allowDamage);
    }

    private static void tick(MinecraftServer server) {
        SoulState state = SoulState.get(server);
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            absorbSouls(player, state);
            SoulState.PlayerData data = state.dataFor(player.getUuid());
            if (data.morph != null) {
                if (server.getTicks() % 40 == 0) {
                    MobAbilities.forType(Registries.ENTITY_TYPE.get(data.morph)).applyTo(player);
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 100, 0, true, false, false));
                }
                if (server.getTicks() % 20 == 0) {
                    player.calculateDimensions();
                }
            }
        }
    }

    private static void absorbSouls(ServerPlayerEntity player, SoulState state) {
        var inventory = player.getInventory();
        boolean changed = false;
        for (int i = 0; i < inventory.size(); i++) {
            var stack = inventory.getStack(i);
            if (!(stack.getItem() instanceof SoulItem)) {
                continue;
            }
            Identifier mobId = SoulItem.getMobId(stack);
            if (mobId == null) {
                continue;
            }
            SoulState.PlayerData data = state.dataFor(player.getUuid());
            if (data.addSoul(mobId)) {
                changed = true;
                MorphNetworking.sendActionbar(player,
                        Text.translatable("msg.mobsouls.soul_absorbed", SoulItem.mobName(mobId)));
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 1.0f, 1.4f);
            }
            stack.decrement(1);
        }
        if (changed) {
            state.markDirty();
            MorphNetworking.sync(player);
        }
    }

    public static boolean morph(ServerPlayerEntity player, Identifier mobId) {
        SoulState state = SoulState.get(player.getServer());
        SoulState.PlayerData data = state.dataFor(player.getUuid());
        if (!data.hasSoul(mobId) && !player.isCreative()) {
            MorphNetworking.sendErrorbar(player, Text.translatable("msg.mobsouls.no_soul"));
            return false;
        }
        data.setMorph(mobId);
        state.markDirty();
        applyMobForm(player, mobId);
        player.calculateDimensions();
        MorphNetworking.sync(player);
        MorphNetworking.broadcastMorph(player, player.getServer(), mobId);
        player.getWorld().playSound(null, player.getBlockPos(),
                SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 1.0f, 0.7f);
        MorphNetworking.sendActionbar(player,
                Text.translatable("msg.mobsouls.morphed", SoulItem.mobName(mobId)));
        return true;
    }

    public static void unmorph(ServerPlayerEntity player) {
        SoulState state = SoulState.get(player.getServer());
        SoulState.PlayerData data = state.dataFor(player.getUuid());
        if (data.morph == null) {
            return;
        }
        MobAbilities.forType(Registries.ENTITY_TYPE.get(data.morph)).clearFrom(player);
        data.setMorph(null);
        state.markDirty();
        removeHealthModifier(player);
        removeDamageModifier(player);
        player.removeStatusEffect(StatusEffects.INVISIBILITY);
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
        restoreAbilities(player);
        player.setInvisible(false);
        player.calculateDimensions();
        MorphNetworking.sync(player);
        MorphNetworking.broadcastMorph(player, player.getServer(), null);
        player.getWorld().playSound(null, player.getBlockPos(),
                SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 1.0f, 1.3f);
        MorphNetworking.sendActionbar(player, Text.translatable("msg.mobsouls.unmorphed"));
    }

    public static void activateAbility(ServerPlayerEntity player) {
        Identifier morph = SoulState.get(player.getServer()).dataFor(player.getUuid()).morph;
        if (morph == null) {
            MorphNetworking.sendErrorbar(player, Text.translatable("msg.mobsouls.not_morphed"));
            return;
        }
        MobAbilities.MobAbility ability = MobAbilities.forType(Registries.ENTITY_TYPE.get(morph));
        if (ability.effects.isEmpty() && !ability.teleportOnDamage && ability.ranged == MobAbilities.RangedKind.NONE) {
            MorphNetworking.sendActionbar(player, Text.translatable("msg.mobsouls.ability_none"));
            return;
        }
        boolean isRanged = ability.ranged != MobAbilities.RangedKind.NONE;
        long cooldown = isRanged ? 2000L : ABILITY_COOLDOWN_MS;
        long now = System.currentTimeMillis();
        long readyAt = ABILITY_COOLDOWNS.getOrDefault(player.getUuid(), 0L);
        if (now < readyAt) {
            long seconds = (readyAt - now + 999) / 1000;
            MorphNetworking.sendErrorbar(player,
                    Text.translatable("msg.mobsouls.ability_cooldown", seconds));
            return;
        }
        ABILITY_COOLDOWNS.put(player.getUuid(), now + cooldown);

        if (isRanged) {
            shootRanged(player, ability.ranged);
        }
        if (ability.teleportOnDamage) {
            teleportForward(player);
        }
        if (!ability.effects.isEmpty() && !isRanged) {
            for (MobAbilities.EffectDef def : ability.effects) {
                player.addStatusEffect(new StatusEffectInstance(def.effect(), 200, def.amplifier() + 1, false, true, true));
            }
            player.getWorld().playSound(null, player.getBlockPos(),
                    SoundEvents.ENTITY_EVOKER_CAST_SPELL, SoundCategory.PLAYERS, 1.0f, 1.0f);
        }
        MorphNetworking.sendActionbar(player,
                Text.translatable("msg.mobsouls.ability_used", ability.name()));
    }

    private static void shootRanged(ServerPlayerEntity player, MobAbilities.RangedKind kind) {
        Vec3d look = player.getRotationVector();
        switch (kind) {
            case ARROW -> {
                ArrowEntity arrow = new ArrowEntity(player.getWorld(), player);
                arrow.setPosition(player.getX(), player.getEyeY() - 0.1, player.getZ());
                arrow.setVelocity(look.x * 3.0, look.y * 3.0, look.z * 3.0);
                arrow.setCritical(true);
                player.getWorld().spawnEntity(arrow);
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_ARROW_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case GHAST_FIREBALL -> {
                FireballEntity fireball = new FireballEntity(player.getWorld(), player,
                        look.x * 2.0, look.y * 2.0, look.z * 2.0, 1);
                player.getWorld().spawnEntity(fireball);
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_GHAST_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case BLAZE_VOLLEY -> {
                for (int i = -1; i <= 1; i++) {
                    SmallFireballEntity fire = new SmallFireballEntity(player.getWorld(), player,
                            (look.x + i * 0.08) * 0.7, look.y * 0.7, look.z * 0.7);
                    player.getWorld().spawnEntity(fire);
                }
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_BLAZE_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case SNOWBALL -> {
                SnowballEntity snowball = new SnowballEntity(player.getWorld(), player);
                snowball.setPosition(player.getX(), player.getEyeY() - 0.1, player.getZ());
                snowball.setVelocity(look.x * 1.6, look.y * 1.6 + 0.1, look.z * 1.6);
                player.getWorld().spawnEntity(snowball);
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_SNOWBALL_THROW, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case WITHER_SKULL -> {
                WitherSkullEntity skull = new WitherSkullEntity(player.getWorld(), player,
                        look.x, look.y, look.z);
                skull.setPosition(player.getX(), player.getEyeY() - 0.1, player.getZ());
                player.getWorld().spawnEntity(skull);
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_WITHER_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case SHULKER_BULLET -> {
                LivingEntity target = null;
                HitResult hit = player.raycast(64.0, 0.0f, false);
                if (hit instanceof EntityHitResult entityHit
                        && entityHit.getEntity() instanceof LivingEntity living
                        && living != player) {
                    target = living;
                }
                Direction.Axis axis = Direction.getFacing(look.x, look.y, look.z).getAxis();
                ShulkerBulletEntity bullet = new ShulkerBulletEntity(player.getWorld(), player, target, axis);
                bullet.setPosition(player.getX(), player.getEyeY() - 0.1, player.getZ());
                player.getWorld().spawnEntity(bullet);
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_SHULKER_SHOOT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            }
            case EXPLOSION -> {
                HitResult hit = player.raycast(10.0, 0.0f, false);
                Vec3d pos = hit.getType() != HitResult.Type.MISS
                        ? hit.getPos()
                        : player.getPos().add(look.multiply(6.0));
                player.getWorld().createExplosion(player, pos.x, pos.y, pos.z, 3.0f,
                        World.ExplosionSourceType.MOB);
            }
            default -> {
            }
        }
    }

    private static void teleportForward(ServerPlayerEntity player) {
        ServerWorld world = player.getServerWorld();
        Vec3d look = player.getRotationVector();
        for (double distance : new double[]{8.0, 12.0, 16.0, 5.0, 20.0}) {
            Vec3d candidate = player.getPos().add(look.multiply(distance));
            BlockPos pos = BlockPos.ofFloored(candidate);
            BlockPos below = pos.down();
            if (world.getBlockState(below).getBlock() != Blocks.AIR
                    && world.isAir(pos) && world.isAir(pos.up())) {
                player.teleport(world, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5,
                        player.getYaw(), player.getPitch());
                player.getWorld().playSound(null, player.getBlockPos(),
                        SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
                return;
            }
        }
        double x = player.getX() + (RANDOM.nextDouble() - 0.5) * 24.0;
        double z = player.getZ() + (RANDOM.nextDouble() - 0.5) * 24.0;
        player.teleport(world, x, player.getY(), z, player.getYaw(), player.getPitch());
        player.getWorld().playSound(null, player.getBlockPos(),
                SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    public static void reapply(ServerPlayerEntity player) {
        SoulState state = SoulState.get(player.getServer());
        Identifier morph = state.dataFor(player.getUuid()).morph;
        if (morph != null) {
            applyMobForm(player, morph);
        }
    }

    private static void applyMobForm(ServerPlayerEntity player, Identifier mobId) {
        EntityType<?> type = Registries.ENTITY_TYPE.get(mobId);
        MobStats stats = MobStats.of(player.getWorld(), type);

        EntityAttributeInstance attr = player.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        attr.removeModifier(MORPH_HEALTH_UUID);
        double target = Math.max(2.0, stats.maxHealth());
        double bonus = target - attr.getBaseValue();
        if (Math.abs(bonus) > 0.01) {
            attr.addTemporaryModifier(new EntityAttributeModifier(MORPH_HEALTH_UUID,
                    "mobsouls_morph_health", bonus, EntityAttributeModifier.Operation.ADDITION));
        }
        player.setHealth(player.getMaxHealth());
        MobAbilities.MobAbility ability = MobAbilities.forType(type);
        ability.applyTo(player);

        EntityAttributeInstance damageAttr = player.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        damageAttr.removeModifier(MORPH_DAMAGE_UUID);
        double baseDamage = damageAttr.getBaseValue();
        double targetDamage = Math.max(0.0, stats.attackDamage());
        double damageBonus = targetDamage - baseDamage;
        if (Math.abs(damageBonus) > 0.01) {
            damageAttr.addTemporaryModifier(new EntityAttributeModifier(MORPH_DAMAGE_UUID,
                    "mobsouls_morph_damage", damageBonus, EntityAttributeModifier.Operation.ADDITION));
        }

        player.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 220, 0, true, false, false));
        player.setInvisible(true);
        restoreAbilities(player);
        if (ability.canFly) {
            player.getAbilities().allowFlying = true;
            player.sendAbilitiesUpdate();
        }
    }

    private static void restoreAbilities(ServerPlayerEntity player) {
        player.getAbilities().allowFlying = player.isCreative() || player.isSpectator();
        player.getAbilities().flying = player.getAbilities().flying && player.getAbilities().allowFlying;
        player.sendAbilitiesUpdate();
    }

    private static void removeHealthModifier(ServerPlayerEntity player) {
        EntityAttributeInstance attr = player.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        attr.removeModifier(MORPH_HEALTH_UUID);
    }

    private static void removeDamageModifier(ServerPlayerEntity player) {
        EntityAttributeInstance attr = player.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (attr != null) {
            attr.removeModifier(MORPH_DAMAGE_UUID);
        }
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (entity.getWorld().isClient() || !(entity instanceof ServerPlayerEntity player)) {
            return true;
        }
        Identifier morph = SoulState.get(player.getServer()).dataFor(player.getUuid()).morph;
        if (morph == null || source.getAttacker() == null) {
            return true;
        }
        MobAbilities.MobAbility ability = MobAbilities.forType(Registries.ENTITY_TYPE.get(morph));
        if (ability.teleportOnDamage && RANDOM.nextFloat() < 0.3f) {
            double x = player.getX() + (RANDOM.nextDouble() - 0.5) * 24.0;
            double z = player.getZ() + (RANDOM.nextDouble() - 0.5) * 24.0;
            double y = player.getY() + 8;
            while (y > player.getWorld().getBottomY() && !player.getWorld().getBlockState(player.getBlockPos()).getFluidState().isEmpty()) {
                y += 1;
            }
            player.teleport(player.getServerWorld(), x, y, z, player.getYaw(), player.getPitch());
            player.getWorld().playSound(null, player.getBlockPos(),
                    SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
            return false;
        }
        return true;
    }
}
