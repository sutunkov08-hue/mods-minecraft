package com.mobsouls.ability;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.world.World;

public record MobStats(float maxHealth, float attackDamage, MobAbilities.MobAbility ability) {
    public static MobStats of(World world, EntityType<?> type) {
        LivingEntity entity = (LivingEntity) type.create(world);
        if (entity == null) {
            return new MobStats(20.0f, 0.0f, MobAbilities.NONE);
        }
        float hp = entity.getMaxHealth();
        EntityAttributeInstance damageAttr = entity.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        float damage = damageAttr != null ? (float) damageAttr.getBaseValue() : 0.0f;
        MobAbilities.MobAbility ability = MobAbilities.forType(type);
        entity.discard();
        return new MobStats(hp, damage, ability);
    }

    public int hearts() {
        return Math.round(maxHealth / 2.0f);
    }
}
