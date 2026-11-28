package org.example.java.all_things_have_spirits.frisbee.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/** 注册飞盘实体的渲染器。 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FrisbeeClientEvents {
    private FrisbeeClientEvents() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(All_things_have_spirits.FRISBEE_ENTITY.get(), FrisbeeRenderer::new);
    }
}
