package com.mobsouls.data;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.util.Identifier;
import net.minecraft.world.PersistentState;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class SoulState extends PersistentState {
    private static final String KEY = "mobsouls_state";

    private final Map<UUID, PlayerData> players = new HashMap<>();

    public static class PlayerData {
        public final Set<Identifier> souls = new HashSet<>();
        public Identifier morph;

        public boolean hasSoul(Identifier mobId) {
            return souls.contains(mobId);
        }

        public boolean addSoul(Identifier mobId) {
            return souls.add(mobId);
        }

        public void setMorph(Identifier mobId) {
            this.morph = mobId;
        }
    }

    public static SoulState get(net.minecraft.server.MinecraftServer server) {
        return server.getOverworld().getPersistentStateManager().getOrCreate(SoulState::fromNbt, SoulState::new, KEY);
    }

    public static SoulState fromNbt(NbtCompound nbt) {
        SoulState state = new SoulState();
        NbtCompound playersNbt = nbt.getCompound("players");
        for (String key : playersNbt.getKeys()) {
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            NbtCompound playerNbt = playersNbt.getCompound(key);
            PlayerData data = state.dataFor(uuid);
            NbtList souls = playerNbt.getList("souls", NbtElement.STRING_TYPE);
            for (NbtElement element : souls) {
                Identifier id = Identifier.tryParse(element.asString());
                if (id != null) {
                    data.souls.add(id);
                }
            }
            if (playerNbt.contains("morph") && !playerNbt.getString("morph").isEmpty()) {
                data.morph = Identifier.tryParse(playerNbt.getString("morph"));
            }
        }
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        NbtCompound playersNbt = new NbtCompound();
        for (Map.Entry<UUID, PlayerData> entry : players.entrySet()) {
            NbtCompound playerNbt = new NbtCompound();
            NbtList souls = new NbtList();
            for (Identifier id : entry.getValue().souls) {
                souls.add(net.minecraft.nbt.NbtString.of(id.toString()));
            }
            playerNbt.put("souls", souls);
            playerNbt.putString("morph", entry.getValue().morph == null ? "" : entry.getValue().morph.toString());
            playersNbt.put(entry.getKey().toString(), playerNbt);
        }
        nbt.put("players", playersNbt);
        return nbt;
    }

    public PlayerData dataFor(UUID uuid) {
        return players.computeIfAbsent(uuid, u -> new PlayerData());
    }

    public boolean hasSoul(UUID uuid, Identifier mobId) {
        return dataFor(uuid).hasSoul(mobId);
    }
}
