package org.example.java.all_things_have_spirits.horseshoe.client;

import net.minecraft.client.model.HorseModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/** 把马掌外观层挂到原版马（Horse）的渲染器上。 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HorseshoeClientEvents {
    private HorseshoeClientEvents() {
    }

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        LivingEntityRenderer<Horse, HorseModel<Horse>> renderer = event.getRenderer(EntityType.HORSE);
        if (renderer != null) {
            renderer.addLayer(new HorseshoeLayer(renderer, event.getEntityModels()));
        }
    }
}
