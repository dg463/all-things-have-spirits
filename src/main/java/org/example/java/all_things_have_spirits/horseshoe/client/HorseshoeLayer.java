package org.example.java.all_things_have_spirits.horseshoe.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.HorseModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.example.java.all_things_have_spirits.horseshoe.HorseshoeCarrier;
import org.example.java.all_things_have_spirits.horseshoe.HorseshoeItem;

/**
 * 马掌外观层：马身上有马掌时，按材质把对应的 64×64 贴图叠在马模型上。
 * 贴图只在四条腿的 UV 区域有像素，其余部分透明，所以只会画出蹄子上的马掌。
 */
@OnlyIn(Dist.CLIENT)
public class HorseshoeLayer extends RenderLayer<Horse, HorseModel<Horse>> {
    private final HorseModel<Horse> model;

    public HorseshoeLayer(RenderLayerParent<Horse, HorseModel<Horse>> parent, EntityModelSet modelSet) {
        super(parent);
        this.model = new HorseModel<>(modelSet.bakeLayer(ModelLayers.HORSE));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, Horse horse,
            float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw,
            float headPitch) {
        if (!(horse instanceof HorseshoeCarrier carrier)) {
            return;
        }
        ItemStack stack = carrier.getSyncedHorseshoe();
        if (!(stack.getItem() instanceof HorseshoeItem horseshoe)) {
            return;
        }
        this.getParentModel().copyPropertiesTo(this.model);
        this.model.prepareMobModel(horse, limbSwing, limbSwingAmount, partialTick);
        this.model.setupAnim(horse, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        VertexConsumer vertex = bufferSource.getBuffer(RenderType.entityCutoutNoCull(horseshoe.getOverlayTexture()));
        this.model.renderToBuffer(poseStack, vertex, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }
}
