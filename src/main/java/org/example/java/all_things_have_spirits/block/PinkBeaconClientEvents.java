package org.example.java.all_things_have_spirits.block;

import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.client.PinkBeaconRenderer;

/**
 * 粉色信标的客户端设置：
 * <ul>
 *   <li>光柱用 {@link PinkBeaconRenderer}（原版 {@code BeaconRenderer} 的子类），颜色由方块实体
 *       {@link PinkBeaconBlockEntity#getBeamSections()} 决定。</li>
 *   <li>方块外壳（玻璃）和核心贴图都只有“全透明 / 不透明”两种像素，没有半透明过渡，所以注册成
 *       {@link RenderType#cutout()} 而不是 translucent：translucent 层会按距离排序并关闭深度写入，
 *       斜着看时玻璃外壳可能整片盖住里面的粉色核心，看起来就是“核心的材质在某些角度不显示”。
 *       cutout 用 alpha 测试、不排序、正常写深度，核心不会再被外壳盖掉。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PinkBeaconClientEvents {

    private PinkBeaconClientEvents() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(All_things_have_spirits.PINK_BEACON_BE.get(), PinkBeaconRenderer::new);
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // 原版信标玻璃贴图是半透明的，所以原版把它放在 translucent；我们的玻璃/核心都是硬 alpha，用 cutout 更稳
        event.enqueueWork(() -> ItemBlockRenderTypes.setRenderLayer(
                All_things_have_spirits.PINK_BEACON_BLOCK.get(), RenderType.cutout()));
    }
}
