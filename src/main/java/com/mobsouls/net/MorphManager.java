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
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MorphManager {
    public static final UUID MORPH_HEALTH_UUID = UUID.fromString("7e8f5a01-6c2b-4b1f-9a3e-1f2c3d4e5f60");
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
            if (data.morph != null && server.getTicks() % 40 == 0) {
                MobAbilities.forType(Registries.ENTITY_TYPE.get(data.morph)).applyTo(player);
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
        player.setHealth(Math.min(player.getHealth(), player.getMaxHealth()));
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
        if (ability.effects.isEmpty() && !ability.teleportOnDamage) {
            MorphNetworking.sendActionbar(player, Text.translatable("msg.mobsouls.ability_none"));
            return;
        }
        long now = System.currentTimeMillis();
        long readyAt = ABILITY_COOLDOWNS.getOrDefault(player.getUuid(), 0L);
        if (now < readyAt) {
            long seconds = (readyAt - now + 999) / 1000;
            MorphNetworking.sendErrorbar(player,
                    Text.translatable("msg.mobsouls.ability_cooldown", seconds));
            return;
        }
        ABILITY_COOLDOWNS.put(player.getUuid(), now + ABILITY_COOLDOWN_MS);

        if (ability.teleportOnDamage) {
            teleportForward(player);
        }
        for (MobAbilities.EffectDef def : ability.effects) {
            player.addStatusEffect(new StatusEffectInstance(def.effect(), 200, def.amplifier() + 1, false, true, true));
        }
        player.getWorld().playSound(null, player.getBlockPos(),
                SoundEvents.ENTITY_EVOKER_CAST_SPELL, SoundCategory.PLAYERS, 1.0f, 1.0f);
        MorphNetworking.sendActionbar(player,
                Text.translatable("msg.mobsouls.ability_used", ability.name()));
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
        MobAbilities.forType(type).applyTo(player);
    }

    private static void removeHealthModifier(ServerPlayerEntity player) {
        EntityAttributeInstance attr = player.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        attr.removeModifier(MORPH_HEALTH_UUID);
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
