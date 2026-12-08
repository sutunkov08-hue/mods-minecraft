package com.mobsouls;

import com.mobsouls.data.SoulState;
import com.mobsouls.item.SoulItem;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;

public final class SoulDropHandler {
    private SoulDropHandler() {
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity.getWorld().isClient()) {
                return;
            }
            if (entity instanceof PlayerEntity || entity instanceof ArmorStandEntity) {
                return;
            }
            if (!(damageSource.getAttacker() instanceof ServerPlayerEntity player)) {
                return;
            }
            EntityType<?> type = entity.getType();
            var mobId = Registries.ENTITY_TYPE.getId(type);
            var state = SoulState.get(entity.getWorld().getServer());
            if (state.hasSoul(player.getUuid(), mobId)) {
                return;
            }
            ItemStack stack = SoulItem.forMob(type);
            ItemEntity drop = new ItemEntity(entity.getWorld(), entity.getX(), entity.getY() + 0.5, entity.getZ(), stack);
            entity.getWorld().spawnEntity(drop);
        });
    }
}
