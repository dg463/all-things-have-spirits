package org.example.java.all_things_have_spirits.client;

import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * 粉色信标的光柱渲染器。
 * <p>原版 {@link BeaconRenderer} 声明了 shouldRenderOffScreen，光柱因此会被放进「离屏方块实体」集合，
 * 但 1.20.1 的这一遍渲染还会用 {@code BlockEntity#getRenderBoundingBox()} 再做一次视锥判断
 * （盒子默认只有方块那一格），所以方块本体一离开画面，几十格高的光柱就整根不画了。
 * 配合 {@code PinkBeaconBlockEntity#getRenderBoundingBox()}，这里再放开渲染器的三项判断：
 * <ul>
 *   <li>{@link #shouldRenderOffScreen} 恒为 true：方块实体被放进“离屏渲染”集合，不随区块渲染段的视锥判断一起丢弃；</li>
 *   <li>{@link #shouldRender} 改成只按球面距离过滤，不再受摄像机朝向影响；</li>
 *   <li>{@link #getViewDistance} 放大到 512 格：远距离仍然能看到光柱。</li>
 * </ul>
 * 另外 {@code PinkBeaconBlockEntity#getRenderBoundingBox()} 把裁剪盒拉高到整根光柱——1.20.1 在画离屏方块实体时
 * 仍会按这个盒子做视锥判断，盒子只有方块那一格时，方块一转出视野光柱就会消失。
 * 光柱颜色仍由 {@code PinkBeaconBlockEntity#getBeamSections()} 决定。
 */
public class PinkBeaconRenderer extends BeaconRenderer {

    public PinkBeaconRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRenderOffScreen(BeaconBlockEntity beacon) {
        return true;
    }

    @Override
    public boolean shouldRender(BeaconBlockEntity beacon, Vec3 cameraPos) {
        // 只按球面距离剔除，不再看摄像机朝向，避免“方块不在画面里 → 光柱也没了”
        return cameraPos.distanceToSqr(Vec3.atCenterOf(beacon.getBlockPos())) < 512.0D * 512.0D;
    }

    @Override
    public int getViewDistance() {
        return 512;
    }
}
