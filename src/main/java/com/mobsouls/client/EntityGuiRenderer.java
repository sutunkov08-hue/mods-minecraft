package com.mobsouls.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

public final class EntityGuiRenderer {
    private EntityGuiRenderer() {
    }

    public static void drawLivingEntity(MatrixStack matrices, LivingEntity entity, float x, float y,
                                        float scale, float yawOffset) {
        MinecraftClient client = MinecraftClient.getInstance();

        float bodyYaw = 180.0f + yawOffset;
        entity.bodyYaw = bodyYaw;
        entity.prevBodyYaw = bodyYaw;
        entity.setYaw(bodyYaw);
        entity.setPitch(0.0f);
        entity.headYaw = bodyYaw;
        entity.prevHeadYaw = bodyYaw;
        entity.fallDistance = 0.0f;

        matrices.push();
        matrices.translate(x, y, 50.0);
        matrices.multiplyPositionMatrix(new Matrix4f().scaling(scale, scale, -scale));
        matrices.multiply(new Quaternionf().rotateZ((float) Math.PI));

        DiffuseLighting.method_34742();
        EntityRenderDispatcher dispatcher = client.getEntityRenderDispatcher();
        dispatcher.setRenderShadows(false);
        VertexConsumerProvider.Immediate immediate = client.getBufferBuilders().getEntityVertexConsumers();
        RenderSystem.runAsFancy(() -> dispatcher.render(entity, 0.0, 0.0, 0.0, 0.0f, 1.0f, matrices, immediate, 0xF000F0));
        immediate.draw();
        dispatcher.setRenderShadows(true);
        matrices.pop();
        DiffuseLighting.enableGuiDepthLighting();
    }
}
