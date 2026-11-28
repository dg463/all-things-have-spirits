package org.example.java.all_things_have_spirits.frisbee.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.example.java.all_things_have_spirits.frisbee.FrisbeeEntity;

/** 把飞盘画成旋转的扁平物品模型。 */
@OnlyIn(Dist.CLIENT)
public class FrisbeeRenderer extends EntityRenderer<FrisbeeEntity> {
    private final ItemRenderer itemRenderer;

    public FrisbeeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.25F;
    }

    @Override
    public void render(FrisbeeEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
            MultiBufferSource bufferSource, int packedLight) {
        ItemStack stack = entity.getItem();
        if (stack.isEmpty()) {
            return;
        }
        Entity vehicle = entity.getVehicle();
        poseStack.pushPose();
        if (vehicle != null) {
            // 被狗叼住：按狗头朝向算出嘴的位置，把飞盘放在嘴前
            Vec3 wolfPos = vehicle.getPosition(partialTicks);
            float headYaw = vehicle.getYHeadRot();
            Vec3 mouth = wolfPos
                    .add(Vec3.directionFromRotation(0.0F, headYaw).scale(0.62D))
                    .add(0.0D, vehicle.getBbHeight() * 0.58D, 0.0D);
            Vec3 delta = mouth.subtract(entity.getPosition(partialTicks));
            poseStack.translate(delta.x, delta.y, delta.z);
            poseStack.mulPose(Axis.YP.rotationDegrees(-headYaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.scale(0.7F, 0.7F, 0.7F);
        } else {
            poseStack.translate(0.0D, 0.25D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.getLifeTicks() + partialTicks) * 36.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            poseStack.scale(1.2F, 1.2F, 1.2F);
        }
        this.itemRenderer.renderStatic(stack, ItemDisplayContext.FIXED, packedLight, OverlayTexture.NO_OVERLAY,
                poseStack, bufferSource, entity.level(), entity.getId());
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(FrisbeeEntity entity) {
        return new ResourceLocation("all_things_have_spirits", "textures/item/frisbee.png");
    }
}
