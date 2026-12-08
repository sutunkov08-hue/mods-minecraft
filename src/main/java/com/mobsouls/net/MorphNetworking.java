package com.mobsouls.net;

import com.mobsouls.MobSouls;
import com.mobsouls.data.SoulState;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

public final class MorphNetworking {
    private MorphNetworking() {
    }

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(MobSouls.MORPH_CHANNEL, (server, player, handler, buf, responseSender) -> {
            String mobId = buf.readString(256);
            server.execute(() -> {
                if (mobId.isEmpty()) {
                    MorphManager.unmorph(player);
                } else {
                    Identifier id = Identifier.tryParse(mobId);
                    if (id != null) {
                        MorphManager.morph(player, id);
                    }
                }
            });
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            server.execute(() -> {
                sync(handler.player);
                MorphManager.reapply(handler.player);
            });
        });
    }

    public static void sync(ServerPlayerEntity player) {
        var state = SoulState.get(player.getServer());
        var data = state.dataFor(player.getUuid());
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(data.souls.size());
        for (Identifier id : data.souls) {
            buf.writeIdentifier(id);
        }
        buf.writeBoolean(data.morph != null);
        if (data.morph != null) {
            buf.writeIdentifier(data.morph);
        }
        ServerPlayNetworking.send(player, MobSouls.SOUL_SYNC_CHANNEL, buf);
    }

    public static void sendActionbar(ServerPlayerEntity player, Text text) {
        player.sendMessage(text.copy().formatted(Formatting.AQUA), true);
    }
}
