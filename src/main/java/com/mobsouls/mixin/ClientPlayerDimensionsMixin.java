package com.mobsouls.mixin;

import com.mobsouls.client.ClientGhostManager;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class ClientPlayerDimensionsMixin {
    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void mobsouls$morphDimensionsClient(EntityPose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!self.getWorld().isClient()) {
            return;
        }
        Identifier morph = ClientGhostManager.getDisguise(self.getUuid());
        if (morph == null) {
            return;
        }
        cir.setReturnValue(Registries.ENTITY_TYPE.get(morph).getDimensions());
    }

    @Inject(method = "getEyeHeight(Lnet/minecraft/entity/EntityPose;)F", at = @At("HEAD"), cancellable = true)
    private void mobsouls$morphEyeHeightClient(EntityPose pose, CallbackInfoReturnable<Float> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (!self.getWorld().isClient()) {
            return;
        }
        Identifier morph = ClientGhostManager.getDisguise(self.getUuid());
        if (morph == null) {
            return;
        }
        cir.setReturnValue(Registries.ENTITY_TYPE.get(morph).getDimensions().height * 0.85f);
    }
}
