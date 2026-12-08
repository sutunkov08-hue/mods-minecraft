package com.mobsouls;

import com.mobsouls.ability.MobAbilities;
import com.mobsouls.data.SoulState;
import com.mobsouls.item.SoulItem;
import com.mobsouls.net.MorphManager;
import com.mobsouls.net.MorphNetworking;
import net.fabricmc.api.ModInitializer;
import net.minecraft.item.Item;
import net.minecraft.util.Rarity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MobSouls implements ModInitializer {
    public static final String MOD_ID = "mobsouls";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Identifier MORPH_CHANNEL = new Identifier(MOD_ID, "morph");
    public static final Identifier ABILITY_CHANNEL = new Identifier(MOD_ID, "ability");
    public static final Identifier SOUL_SYNC_CHANNEL = new Identifier(MOD_ID, "soul_sync");
    public static final Identifier MORPH_SYNC_CHANNEL = new Identifier(MOD_ID, "morph_sync");

    public static final Item SOUL = new SoulItem(new Item.Settings().maxCount(16).rarity(Rarity.EPIC));

    @Override
    public void onInitialize() {
        Registry.register(Registries.ITEM, new Identifier(MOD_ID, "soul"), SOUL);
        MobAbilities.init();
        SoulDropHandler.register();
        MorphNetworking.registerServer();
        MorphManager.register();
        LOGGER.info("Mob Souls initialized");
    }

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    public static SoulState souls(net.minecraft.server.MinecraftServer server) {
        return SoulState.get(server);
    }
}
