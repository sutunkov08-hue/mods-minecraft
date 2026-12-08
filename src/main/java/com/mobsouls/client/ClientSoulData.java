package com.mobsouls.client;

import com.mobsouls.ability.MobStats;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ClientSoulData {
    public static List<Identifier> souls = new ArrayList<>();
    public static Identifier morph = null;

    private static final Map<Identifier, MobStats> STATS_CACHE = new HashMap<>();

    private ClientSoulData() {
    }

    public static void set(List<Identifier> newSouls, Identifier newMorph) {
        souls = new ArrayList<>(newSouls);
        morph = newMorph;
    }

    public static MobStats stats(Identifier mobId) {
        return STATS_CACHE.computeIfAbsent(mobId, id -> {
            EntityType<?> type = Registries.ENTITY_TYPE.get(id);
            return MobStats.of(MinecraftClient.getInstance().world, type);
        });
    }
}
