package com.mobsouls.client;

import com.mobsouls.MobSouls;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.UUID;

public class MobSoulsClient implements ClientModInitializer {
    public static KeyBinding OPEN_MENU;
    public static KeyBinding USE_ABILITY;
    public static KeyBinding OPEN_CREATIVE_MENU;
    public static int soulStyle = 0;

    @Override
    public void onInitializeClient() {
        OPEN_MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mobsouls.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.mobsouls"));
        USE_ABILITY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mobsouls.ability", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.mobsouls"));
        OPEN_CREATIVE_MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mobsouls.creative_menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.mobsouls"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MENU.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new SoulMenuScreen(false));
                }
            }
            while (OPEN_CREATIVE_MENU.wasPressed()) {
                if (client.player == null) {
                    continue;
                }
                if (client.player.isCreative()) {
                    client.setScreen(new SoulMenuScreen(true));
                } else {
                    client.player.sendMessage(Text.translatable("msg.mobsouls.creative_only"), true);
                }
            }
            while (USE_ABILITY.wasPressed()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(MobSouls.ABILITY_CHANNEL, PacketByteBufs.create());
                }
            }
            ClientGhostManager.tick(client);
        });

        ClientPlayNetworking.registerGlobalReceiver(MobSouls.SOUL_SYNC_CHANNEL, (client, handler, buf, responseSender) -> {
            int count = buf.readVarInt();
            ArrayList<net.minecraft.util.Identifier> souls = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                net.minecraft.util.Identifier id = buf.readIdentifier();
                if (id != null) {
                    souls.add(id);
                }
            }
            net.minecraft.util.Identifier morph = buf.readBoolean() ? buf.readIdentifier() : null;
            client.execute(() -> {
                ClientSoulData.set(souls, morph);
                if (client.player != null) {
                    ClientGhostManager.setDisguise(client.player.getUuid(), morph);
                }
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(MobSouls.MORPH_SYNC_CHANNEL, (client, handler, buf, responseSender) -> {
            UUID uuid = buf.readUuid();
            net.minecraft.util.Identifier morph = buf.readBoolean() ? buf.readIdentifier() : null;
            client.execute(() -> ClientGhostManager.setDisguise(uuid, morph));
        });
    }

    public static void sendMorph(String mobId) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeString(mobId);
        ClientPlayNetworking.send(MobSouls.MORPH_CHANNEL, buf);
    }
}
