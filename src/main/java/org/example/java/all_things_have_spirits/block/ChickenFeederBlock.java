package org.example.java.all_things_have_spirits.block;

import javax.annotation.Nullable;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 小鸡喂食器：模型 7×16×7（x/z 5~12），右键放入种子，方块实体每 20 tick 喂一次附近的鸡。
 * 罐内按“16 个种子一层”显示，最多 8 层，层数存在方块状态 seeds 里（由方块实体同步）。
 */
public class ChickenFeederBlock extends BaseEntityBlock {

    /** 罐内可见的种子层数 0..8，用于切换 blockstate 模型。 */
    public static final IntegerProperty SEEDS = IntegerProperty.create("seeds", 0, ChickenFeederBlockEntity.MAX_LAYERS);

    /** 和模型一致：x/z 5/16~12/16，高 1 格。 */
    public static final VoxelShape SHAPE = Block.box(5.0D, 0.0D, 5.0D, 12.0D, 16.0D, 12.0D);

    public ChickenFeederBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEEDS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChickenFeederBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, All_things_have_spirits.CHICKEN_FEEDER_BE.get(),
                ChickenFeederBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof ChickenFeederBlockEntity feeder)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (player.isShiftKeyDown() && held.isEmpty()) {
                // 蹲下 + 空手：一次把罐里的种子全部掏出来，背包放不下的掉在脚下
                int stored = feeder.getSeedCount();
                if (stored <= 0) {
                    player.displayClientMessage(Component.translatable(
                            "block.all_things_have_spirits.chicken_feeder.empty"), true);
                } else {
                    ItemStack taken = feeder.removeSeeds(stored);
                    int amount = taken.getCount();
                    player.getInventory().add(taken);
                    if (!taken.isEmpty()) {
                        player.drop(taken, false);
                    }
                    level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 0.8F);
                    player.displayClientMessage(Component.translatable(
                            "block.all_things_have_spirits.chicken_feeder.took", amount), true);
                }
            } else if (ChickenFeederBlockEntity.isSeed(held)) {
                // 一次右键最多放满一层（16 个），受剩余容量限制
                ChickenFeederBlockEntity.InsertResult result = feeder.insertSeeds(held,
                        ChickenFeederBlockEntity.SEEDS_PER_LAYER);
                switch (result) {
                    case OK -> {
                        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
                        player.displayClientMessage(Component.translatable(
                                "block.all_things_have_spirits.chicken_feeder.remaining", feeder.getSeedCount()), true);
                    }
                    case FULL -> player.displayClientMessage(Component.translatable(
                            "block.all_things_have_spirits.chicken_feeder.full"), true);
                    case WRONG_TYPE -> player.displayClientMessage(Component.translatable(
                            "block.all_things_have_spirits.chicken_feeder.wrong_seed"), true);
                }
            } else if (held.isEmpty()) {
                player.displayClientMessage(Component.translatable(
                        "block.all_things_have_spirits.chicken_feeder.remaining", feeder.getSeedCount()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ChickenFeederBlockEntity feeder
                && !feeder.getSeeds().isEmpty()) {
            popResource(level, pos, feeder.getSeeds().copy());
            feeder.clearSeeds();
        }
        super.playerWillDestroy(level, pos, state, player);
    }
}