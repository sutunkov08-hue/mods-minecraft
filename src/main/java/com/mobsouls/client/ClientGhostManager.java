package com.mobsouls.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ClientGhostManager {
    private static final Map<UUID, Identifier> DISGUISES = new HashMap<>();
    private static final Map<UUID, LivingEntity> GHOSTS = new HashMap<>();
    private static final Set<UUID> FAKE_HIDDEN = new HashSet<>();
    private static int nextGhostId = -900000;

    private ClientGhostManager() {
    }

    public static void setDisguise(UUID uuid, Identifier morph) {
        if (morph == null) {
            DISGUISES.remove(uuid);
        } else {
            DISGUISES.put(uuid, morph);
        }
    }

    public static void clearAll() {
        DISGUISES.clear();
        GHOSTS.clear();
        FAKE_HIDDEN.clear();
    }

    public static void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            clearAll();
            return;
        }
        for (UUID uuid : new ArrayList<>(DISGUISES.keySet())) {
            PlayerEntity target = uuid.equals(client.player.getUuid())
                    ? client.player
                    : client.world.getPlayerByUuid(uuid);
            Identifier morphId = DISGUISES.get(uuid);
            if (target == null || morphId == null) {
                unhideAndRemove(client, uuid);
                continue;
            }
            LivingEntity ghost = GHOSTS.get(uuid);
            EntityType<?> expected = Registries.ENTITY_TYPE.get(morphId);
            if (ghost == null || !ghost.isAlive() || ghost.getWorld() != client.world || ghost.getType() != expected) {
                removeGhost(client, uuid);
                ghost = spawnGhost(client, morphId);
                if (ghost == null) {
                    continue;
                }
                GHOSTS.put(uuid, ghost);
            }
            updateGhost(client, ghost, target, uuid);
            if (!target.hasStatusEffect(StatusEffects.INVISIBILITY)) {
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.INVISIBILITY, 220, 0, true, false, false));
                FAKE_HIDDEN.add(uuid);
            }
        }
        for (UUID uuid : new ArrayList<>(GHOSTS.keySet())) {
            if (!DISGUISES.containsKey(uuid)) {
                unhideAndRemove(client, uuid);
            }
        }
    }

    private static void updateGhost(MinecraftClient client, LivingEntity ghost, LivingEntity target, UUID uuid) {
        ghost.refreshPositionAndAngles(target.getX(), target.getY(), target.getZ(), target.getYaw(), target.getPitch());
        ghost.headYaw = target.headYaw;
        ghost.bodyYaw = target.bodyYaw;
        ghost.prevHeadYaw = target.prevHeadYaw;
        ghost.prevBodyYaw = target.prevBodyYaw;
        ghost.setSneaking(target.isSneaking());
        ghost.fallDistance = 0.0f;
        boolean firstPersonSelf = uuid.equals(client.player.getUuid())
                && client.options.getPerspective().isFirstPerson();
        ghost.setInvisible(firstPersonSelf);
    }

    private static LivingEntity spawnGhost(MinecraftClient client, Identifier morphId) {
        EntityType<?> type = Registries.ENTITY_TYPE.get(morphId);
        if (client.world == null) {
            return null;
        }
        LivingEntity ghost = (LivingEntity) type.create(client.world);
        if (ghost == null) {
            return null;
        }
        ghost.setId(nextGhostId--);
        ghost.setNoGravity(true);
        ghost.setSilent(true);
        ghost.setInvulnerable(true);
        client.world.addEntity(ghost.getId(), ghost);
        return ghost;
    }

    private static void removeGhost(MinecraftClient client, UUID uuid) {
        LivingEntity ghost = GHOSTS.remove(uuid);
        if (ghost != null) {
            ghost.setRemoved(Entity.RemovalReason.DISCARDED);
        }
    }

    private static void unhideAndRemove(MinecraftClient client, UUID uuid) {
        removeGhost(client, uuid);
        if (FAKE_HIDDEN.remove(uuid)) {
            PlayerEntity target = uuid.equals(client.player.getUuid())
                    ? client.player
                    : client.world.getPlayerByUuid(uuid);
            if (target != null) {
                target.removeStatusEffect(StatusEffects.INVISIBILITY);
            }
        }
    }
}
