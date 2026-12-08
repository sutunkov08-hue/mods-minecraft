package com.mobsouls.ability;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class MobAbilities {
    public record EffectDef(StatusEffect effect, int amplifier) {
    }

    public static class MobAbility {
        public final String id;
        public final List<EffectDef> effects;
        public final boolean teleportOnDamage;

        public MobAbility(String id, List<EffectDef> effects, boolean teleportOnDamage) {
            this.id = id;
            this.effects = effects;
            this.teleportOnDamage = teleportOnDamage;
        }

        public MutableText name() {
            return Text.translatable("ability.mobsouls." + id);
        }

        public MutableText description() {
            return Text.translatable("ability.mobsouls." + id + ".desc");
        }

        public void applyTo(ServerPlayerEntity player) {
            for (EffectDef def : effects) {
                player.addStatusEffect(new StatusEffectInstance(def.effect(), 100, def.amplifier(), true, false, true));
            }
        }

        public void clearFrom(ServerPlayerEntity player) {
            for (EffectDef def : effects) {
                player.removeStatusEffect(def.effect());
            }
        }
    }

    public static final MobAbility NONE = new MobAbility("none", List.of(), false);

    private static final Map<Identifier, MobAbility> MAP = new HashMap<>();

    private static MobAbility register(String abilityId, boolean teleport, Object... effectSpecs) {
        List<EffectDef> effects = new ArrayList<>();
        for (int i = 0; i < effectSpecs.length; i += 2) {
            effects.add(new EffectDef((StatusEffect) effectSpecs[i], (Integer) effectSpecs[i + 1]));
        }
        MobAbility ability = new MobAbility(abilityId, effects, teleport);
        return ability;
    }

    private static void bind(String ability, String... mobIds) {
        MobAbility a = ABILITIES.get(ability);
        for (String mobId : mobIds) {
            MAP.put(new Identifier("minecraft", mobId), a);
        }
    }

    private static final Map<String, MobAbility> ABILITIES = new HashMap<>();

    public static void init() {
        ABILITIES.put("dark_flesh", register("dark_flesh", false, StatusEffects.RESISTANCE, 0));
        ABILITIES.put("bone_swift", register("bone_swift", false, StatusEffects.SPEED, 0));
        ABILITIES.put("explosive_jump", register("explosive_jump", false, StatusEffects.JUMP_BOOST, 1));
        ABILITIES.put("night_eyes", register("night_eyes", false, StatusEffects.NIGHT_VISION, 0));
        ABILITIES.put("ender_step", register("ender_step", true, StatusEffects.NIGHT_VISION, 0));
        ABILITIES.put("fireproof", register("fireproof", false, StatusEffects.FIRE_RESISTANCE, 0));
        ABILITIES.put("slime_jump", register("slime_jump", false, StatusEffects.JUMP_BOOST, 1));
        ABILITIES.put("iron_skin", register("iron_skin", false, StatusEffects.RESISTANCE, 1));
        ABILITIES.put("brute_force", register("brute_force", false, StatusEffects.STRENGTH, 0, StatusEffects.RESISTANCE, 0));
        ABILITIES.put("sharp_fangs", register("sharp_fangs", false, StatusEffects.STRENGTH, 0));
        ABILITIES.put("swift_hooves", register("swift_hooves", false, StatusEffects.SPEED, 1));
        ABILITIES.put("light_wings", register("light_wings", false, StatusEffects.SLOW_FALLING, 0));
        ABILITIES.put("water_breath", register("water_breath", false, StatusEffects.WATER_BREATHING, 0));
        ABILITIES.put("alchemy", register("alchemy", false, StatusEffects.REGENERATION, 0));
        ABILITIES.put("frost_armor", register("frost_armor", false, StatusEffects.RESISTANCE, 0));
        ABILITIES.put("warrior", register("warrior", false, StatusEffects.STRENGTH, 0));

        bind("dark_flesh", "zombie", "zombie_villager", "husk", "drowned", "zombie_horse", "zombified_piglin");
        bind("bone_swift", "skeleton", "stray");
        bind("explosive_jump", "creeper");
        bind("night_eyes", "spider", "cave_spider");
        bind("ender_step", "enderman", "endermite");
        bind("fireproof", "blaze", "magma_cube", "ghast");
        bind("slime_jump", "slime");
        bind("iron_skin", "iron_golem", "shulker", "snow_golem");
        bind("brute_force", "warden", "ravager");
        bind("sharp_fangs", "wolf", "fox", "polar_bear", "panda", "ocelot");
        bind("swift_hooves", "horse", "donkey", "mule", "camel", "llama", "trader_llama");
        bind("light_wings", "bee", "parrot", "allay", "bat", "phantom", "chicken", "vex");
        bind("water_breath", "axolotl", "dolphin", "squid", "glow_squid", "turtle", "cod", "salmon",
                "pufferfish", "tropical_fish", "guardian", "elder_guardian", "frog", "tadpole");
        bind("alchemy", "witch");
        bind("warrior", "wither_skeleton", "piglin", "piglin_brute", "vindicator", "pillager", "evoker", "illusioner");
    }

    public static MobAbility forType(EntityType<?> type) {
        return MAP.getOrDefault(Registries.ENTITY_TYPE.getId(type), NONE);
    }

    public static MobAbility byId(String id) {
        return ABILITIES.getOrDefault(id, NONE);
    }
}
