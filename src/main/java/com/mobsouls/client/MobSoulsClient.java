package com.mobsouls.client;

import com.mobsouls.MobSouls;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class MobSoulsClient implements ClientModInitializer {
    public static KeyBinding OPEN_MENU;
    public static int soulStyle = 0;

    @Override
    public void onInitializeClient() {
        OPEN_MENU = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.mobsouls.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.mobsouls"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (OPEN_MENU.wasPressed()) {
                if (client.player != null) {
                    client.setScreen(new SoulMenuScreen());
                }
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(MobSouls.SOUL_SYNC_CHANNEL, (client, handler, buf, responseSender) -> {
            int count = buf.readVarInt();
            java.util.List<net.minecraft.util.Identifier> souls = new java.util.ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                net.minecraft.util.Identifier id = buf.readIdentifier();
                if (id != null) {
                    souls.add(id);
                }
            }
            net.minecraft.util.Identifier morph = buf.readBoolean() ? buf.readIdentifier() : null;
            client.execute(() -> ClientSoulData.set(souls, morph));
        });
    }
}
