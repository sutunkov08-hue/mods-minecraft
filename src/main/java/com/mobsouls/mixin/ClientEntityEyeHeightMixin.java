package com.mobsouls.mixin;

import com.mobsouls.client.ClientGhostManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class ClientEntityEyeHeightMixin {
    @Inject(method = "getEyeHeight(Lnet/minecraft/entity/EntityPose;Lnet/minecraft/entity/EntityDimensions;)F", at = @At("HEAD"), cancellable = true)
    private void mobsouls$morphEyeHeightClient(EntityPose pose, EntityDimensions dims, CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;
        if (!(self instanceof PlayerEntity player) || !self.getWorld().isClient()) {
            return;
        }
        Identifier morph = ClientGhostManager.getDisguise(player.getUuid());
        if (morph == null) {
            return;
        }
        cir.setReturnValue(Registries.ENTITY_TYPE.get(morph).getDimensions().height * 0.85f);
    }
}
