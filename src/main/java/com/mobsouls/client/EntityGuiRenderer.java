package com.mobsouls.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;

public final class EntityGuiRenderer {
    private EntityGuiRenderer() {
    }

    public static void drawLivingEntity(MatrixStack matrices, LivingEntity entity, float x, float y,
                                        float scale, float yaw) {
        MinecraftClient client = MinecraftClient.getInstance();
        entity.bodyYaw = yaw;
        entity.headYaw = yaw;
        entity.prevYaw = yaw;
        entity.prevHeadYaw = yaw;
        entity.prevBodyYaw = yaw;
        entity.fallDistance = 0.0f;

        matrices.push();
        matrices.translate(x, y, 100.0f);
        matrices.scale(scale, scale, -scale);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));

        DiffuseLighting.enableGuiDepthLighting();
        VertexConsumerProvider.Immediate immediate = client.getBufferBuilders().getEntityVertexConsumers();
        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        dispatcher.setRenderShadows(false);
        dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0f, 1.0f, matrices, immediate, 0xF000F0);
        immediate.draw();
        matrices.pop();
        DiffuseLighting.disableGuiDepthLighting();
    }
}
