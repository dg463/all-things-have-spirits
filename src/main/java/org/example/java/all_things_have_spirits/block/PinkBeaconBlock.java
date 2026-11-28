package org.example.java.all_things_have_spirits.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeaconBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 粉色信标：逻辑和原版信标完全一样（金字塔底座、范围增益、界面），
 * 区别只有两点：方块本身是 {@link net.minecraft.world.level.block.BeaconBeamBlock} 且颜色为粉色；
 * 方块实体会把"没有染色（白色）"的光柱段换成粉色，所以不插玻璃也是粉色光柱。
 */
public class PinkBeaconBlock extends BeaconBlock {

    public PinkBeaconBlock(Properties properties) {
        super(properties);
    }

    @Override
    public DyeColor getColor() {
        return DyeColor.PINK;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PinkBeaconBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return (lvl, pos, st, be) -> {
            if (be instanceof PinkBeaconBlockEntity beacon) {
                PinkBeaconBlockEntity.tick(lvl, pos, st, beacon);
            }
        };
    }
}