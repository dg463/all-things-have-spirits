package org.example.java.all_things_have_spirits.block;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 小鸡喂食器的客户端设置：玻璃罐贴图只有全透明(alpha=0)与不透明两种像素，
 * 必须把方块注册成 cutout 渲染层——否则默认 solid 会忽略 alpha，玻璃罐变成灰白实心块，
 * 罐里的种子层也看不到。cutout 会丢弃全透明像素，透明处不写深度，罐内种子自然透出。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ChickenFeederClientEvents {

    private ChickenFeederClientEvents() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(
                All_things_have_spirits.CHICKEN_FEEDER_BLOCK.get(), RenderType.cutout()));
    }
}
