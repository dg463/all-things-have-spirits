package org.example.java.all_things_have_spirits.block;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 宠物床：Blockbench 导出的 16x9x16 床形方块。
 * <p>碰撞体积是一整个立方体（1x1x1，方便当"家具底座"用），选中轮廓仍按模型几何显示；
 * 方块实体负责"夜晚绑定宠物 + 宠物死亡后第二天复活"。</p>
 */
public class PetBedBlock extends HorizontalDirectionalBlock implements EntityBlock {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    /** 只用于选中描边，碰撞用的是整格立方体。 */
    private static final VoxelShape OUTLINE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.0D, 16.0D),   // 底板
            Block.box(3.0D, 3.0D, 1.0D, 13.0D, 6.0D, 13.0D),   // 坐垫
            Block.box(3.0D, 3.0D, 13.0D, 13.0D, 9.0D, 16.0D),  // 靠背
            Block.box(0.0D, 3.0D, 0.0D, 3.0D, 8.0D, 16.0D),    // 左扶手
            Block.box(13.0D, 3.0D, 0.0D, 16.0D, 8.0D, 16.0D)   // 右扶手
    );

    public PetBedBlock() {
        super(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS).noOcclusion());
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    // ------------------------------------------------------------------ 形状

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    /** 碰撞体积：整格footprint、8/16 格高（宠物可以直接走上去）。 */
    private static final VoxelShape COLLISION = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 8.0D, 16.0D);

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION;
    }

    // ------------------------------------------------------------------ 方块实体

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PetBedBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof PetBedBlockEntity bed && tickLevel instanceof ServerLevel serverLevel) {
                bed.serverTick(serverLevel, pos, tickState);
            }
        };
    }

    // ------------------------------------------------------------------ 交互：显示绑定状态

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof PetBedBlockEntity bed)) {
            return InteractionResult.PASS;
        }
        if (bed.isBound()) {
            player.displayClientMessage(Component.translatable(
                    "block.all_things_have_spirits.pet_bed.occupied", bed.getPetName()), true);
        } else {
            player.displayClientMessage(Component.translatable(
                    "block.all_things_have_spirits.pet_bed.empty"), true);
        }
        return InteractionResult.CONSUME;
    }
}
