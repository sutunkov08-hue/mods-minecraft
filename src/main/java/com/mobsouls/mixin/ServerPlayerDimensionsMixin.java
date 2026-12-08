package com.mobsouls.mixin;

import com.mobsouls.data.SoulState;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class ServerPlayerDimensionsMixin {
    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void mobsouls$morphDimensions(EntityPose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (self.getWorld().isClient() || !(self instanceof ServerPlayerEntity player)) {
            return;
        }
        Identifier morph = SoulState.get(player.getServer()).dataFor(player.getUuid()).morph;
        if (morph == null) {
            return;
        }
        cir.setReturnValue(Registries.ENTITY_TYPE.get(morph).getDimensions());
    }

    @Inject(method = "getEyeHeight(Lnet/minecraft/entity/EntityPose;)F", at = @At("HEAD"), cancellable = true)
    private void mobsouls$morphEyeHeight(EntityPose pose, CallbackInfoReturnable<Float> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (self.getWorld().isClient() || !(self instanceof ServerPlayerEntity player)) {
            return;
        }
        Identifier morph = SoulState.get(player.getServer()).dataFor(player.getUuid()).morph;
        if (morph == null) {
            return;
        }
        cir.setReturnValue(Registries.ENTITY_TYPE.get(morph).getDimensions().height * 0.85f);
    }
}
