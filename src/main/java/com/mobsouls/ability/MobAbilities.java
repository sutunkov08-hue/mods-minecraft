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
    public enum RangedKind {
        NONE, ARROW, GHAST_FIREBALL, BLAZE_VOLLEY, SNOWBALL, WITHER_SKULL, SHULKER_BULLET
    }

    public record EffectDef(StatusEffect effect, int amplifier) {
    }

    public static class MobAbility {
        public final String id;
        public final List<EffectDef> effects;
        public final boolean teleportOnDamage;
        public final RangedKind ranged;
        public final boolean canFly;

        public MobAbility(String id, List<EffectDef> effects, boolean teleportOnDamage,
                          RangedKind ranged, boolean canFly) {
            this.id = id;
            this.effects = effects;
            this.teleportOnDamage = teleportOnDamage;
            this.ranged = ranged;
            this.canFly = canFly;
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

    public static final MobAbility NONE = new MobAbility("none", List.of(), false, RangedKind.NONE, false);

    private static final Map<Identifier, MobAbility> MAP = new HashMap<>();
    private static final Map<String, MobAbility> ABILITIES = new HashMap<>();

    private static MobAbility register(String id, boolean teleport, RangedKind ranged, boolean canFly,
                                       Object... effectSpecs) {
        List<EffectDef> effects = new ArrayList<>();
        for (int i = 0; i < effectSpecs.length; i += 2) {
            effects.add(new EffectDef((StatusEffect) effectSpecs[i], (Integer) effectSpecs[i + 1]));
        }
        MobAbility ability = new MobAbility(id, effects, teleport, ranged, canFly);
        ABILITIES.put(id, ability);
        return ability;
    }

    private static void bind(String ability, String... mobIds) {
        MobAbility a = ABILITIES.get(ability);
        for (String mobId : mobIds) {
            MAP.put(new Identifier("minecraft", mobId), a);
        }
    }

    public static void init() {
        register("dark_flesh", false, RangedKind.NONE, false, StatusEffects.RESISTANCE, 0);
        register("bone_swift", false, RangedKind.ARROW, false, StatusEffects.SPEED, 0);
        register("explosive_jump", false, RangedKind.NONE, false, StatusEffects.JUMP_BOOST, 1);
        register("night_eyes", false, RangedKind.NONE, false, StatusEffects.NIGHT_VISION, 0);
        register("ender_step", true, RangedKind.NONE, false, StatusEffects.NIGHT_VISION, 0);
        register("fireproof", false, RangedKind.NONE, false, StatusEffects.FIRE_RESISTANCE, 0);
        register("sky_bombard", false, RangedKind.GHAST_FIREBALL, true, StatusEffects.FIRE_RESISTANCE, 0);
        register("flame_volley", false, RangedKind.BLAZE_VOLLEY, true, StatusEffects.FIRE_RESISTANCE, 0);
        register("slime_jump", false, RangedKind.NONE, false, StatusEffects.JUMP_BOOST, 1);
        register("iron_skin", false, RangedKind.NONE, false, StatusEffects.RESISTANCE, 1);
        register("brute_force", false, RangedKind.NONE, false, StatusEffects.STRENGTH, 0, StatusEffects.RESISTANCE, 0);
        register("sharp_fangs", false, RangedKind.NONE, false, StatusEffects.STRENGTH, 0);
        register("swift_hooves", false, RangedKind.NONE, false, StatusEffects.SPEED, 1);
        register("light_wings", false, RangedKind.NONE, true, StatusEffects.SLOW_FALLING, 0);
        register("water_breath", false, RangedKind.NONE, false, StatusEffects.WATER_BREATHING, 0);
        register("alchemy", false, RangedKind.NONE, false, StatusEffects.REGENERATION, 0);
        register("snow_slinger", false, RangedKind.SNOWBALL, false, StatusEffects.RESISTANCE, 0);
        register("warrior", false, RangedKind.ARROW, false, StatusEffects.STRENGTH, 0);
        register("skull_storm", false, RangedKind.WITHER_SKULL, true, StatusEffects.WITHER, 0);
        register("shulker_shot", false, RangedKind.SHULKER_BULLET, false, StatusEffects.RESISTANCE, 0);

        bind("dark_flesh", "zombie", "zombie_villager", "husk", "drowned", "zombie_horse", "zombified_piglin");
        bind("bone_swift", "skeleton", "stray");
        bind("explosive_jump", "creeper");
        bind("night_eyes", "spider", "cave_spider");
        bind("ender_step", "enderman", "endermite");
        bind("fireproof", "magma_cube");
        bind("sky_bombard", "ghast");
        bind("flame_volley", "blaze");
        bind("slime_jump", "slime");
        bind("iron_skin", "iron_golem");
        bind("brute_force", "warden", "ravager");
        bind("sharp_fangs", "wolf", "fox", "polar_bear", "panda", "ocelot");
        bind("swift_hooves", "horse", "donkey", "mule", "camel", "llama", "trader_llama");
        bind("light_wings", "bee", "parrot", "allay", "bat", "phantom", "vex");
        bind("water_breath", "axolotl", "dolphin", "squid", "glow_squid", "turtle", "cod", "salmon",
                "pufferfish", "tropical_fish", "guardian", "elder_guardian", "frog", "tadpole");
        bind("alchemy", "witch");
        bind("snow_slinger", "snow_golem");
        bind("shulker_shot", "shulker");
        bind("skull_storm", "wither");
        bind("warrior", "wither_skeleton", "piglin", "piglin_brute", "vindicator", "pillager", "evoker", "illusioner");
    }

    public static MobAbility forType(EntityType<?> type) {
        return MAP.getOrDefault(Registries.ENTITY_TYPE.getId(type), NONE);
    }
}
