package org.example.java.all_things_have_spirits.block;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 喂食盆：相邻同类方块会互相打通——接触侧的墙在模型和碰撞箱里都消失。
 * 四个方向都是喂食盆时只剩 base（模型靠 blockstate 的 multipart 按属性裁剪，碰撞箱用同一套规则）。
 * 属性 north/east/south/west = true 表示该方向邻居也是喂食盆，此时该侧的墙与相邻角柱不显示。
 * 属性 feed = 0..5 表示里面堆了几层饲料；满了以后右键会把新的一层传给 BFS 相邻的盆。
 */
public class FeedingBowlBlock extends Block implements EntityBlock {

    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    /** 饲料层数：0 空，5 满（顶面正好到 8px 盆沿）。 */
    public static final IntegerProperty FEED = IntegerProperty.create("feed", 0, 5);
    public static final int MAX_FEED = 5;

    private static final VoxelShape BASE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D);
    private static final VoxelShape WALL_NORTH = Block.box(1.0D, 2.0D, 0.0D, 15.0D, 8.0D, 1.0D);
    private static final VoxelShape WALL_EAST = Block.box(15.0D, 2.0D, 1.0D, 16.0D, 8.0D, 15.0D);
    private static final VoxelShape WALL_SOUTH = Block.box(1.0D, 2.0D, 15.0D, 15.0D, 8.0D, 16.0D);
    private static final VoxelShape WALL_WEST = Block.box(0.0D, 2.0D, 1.0D, 1.0D, 8.0D, 15.0D);
    private static final VoxelShape PILLAR_NW = Block.box(0.0D, 2.0D, 0.0D, 1.0D, 8.0D, 1.0D);
    private static final VoxelShape PILLAR_NE = Block.box(15.0D, 2.0D, 0.0D, 16.0D, 8.0D, 1.0D);
    private static final VoxelShape PILLAR_SW = Block.box(0.0D, 2.0D, 15.0D, 1.0D, 8.0D, 16.0D);
    private static final VoxelShape PILLAR_SE = Block.box(15.0D, 2.0D, 15.0D, 16.0D, 8.0D, 16.0D);

    /** 下标掩码：NORTH=1、EAST=2、SOUTH=4、WEST=8（true = 该侧邻居也是喂食盆）。 */
    private static final VoxelShape[] SHAPES = new VoxelShape[16];

    static {
        for (int mask = 0; mask < 16; mask++) {
            boolean north = (mask & 1) != 0;
            boolean east = (mask & 2) != 0;
            boolean south = (mask & 4) != 0;
            boolean west = (mask & 8) != 0;
            VoxelShape shape = BASE;
            if (!north) {
                shape = Shapes.or(shape, WALL_NORTH);
            }
            if (!east) {
                shape = Shapes.or(shape, WALL_EAST);
            }
            if (!south) {
                shape = Shapes.or(shape, WALL_SOUTH);
            }
            if (!west) {
                shape = Shapes.or(shape, WALL_WEST);
            }
            // 角柱：相邻两侧都连接时才隐藏（与"只剩 base"的观感一致）
            if (!north || !west) {
                shape = Shapes.or(shape, PILLAR_NW);
            }
            if (!north || !east) {
                shape = Shapes.or(shape, PILLAR_NE);
            }
            if (!south || !west) {
                shape = Shapes.or(shape, PILLAR_SW);
            }
            if (!south || !east) {
                shape = Shapes.or(shape, PILLAR_SE);
            }
            SHAPES[mask] = shape;
        }
    }

    public FeedingBowlBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, Boolean.FALSE)
                .setValue(EAST, Boolean.FALSE)
                .setValue(SOUTH, Boolean.FALSE)
                .setValue(WEST, Boolean.FALSE)
                .setValue(FEED, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, FEED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[shapeIndex(state)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[shapeIndex(state)];
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            state = state.setValue(propertyFor(direction),
                    isBowl(context.getLevel().getBlockState(context.getClickedPos().relative(direction))));
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        BlockState result = super.updateShape(state, direction, neighborState, level, pos, neighborPos);
        if (direction.getAxis().isHorizontal()) {
            return result.setValue(propertyFor(direction), isBowl(neighborState));
        }
        return result;
    }

    /** 手持饲料右键：给点击处或 BFS 最近的未满盆加一层；全都满了就提示并不消耗。 */
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
            BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (player.isShiftKeyDown() || !held.is(All_things_have_spirits.FEED.get())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            // 客户端只做动作预测，真正的加层在服务端
            return InteractionResult.SUCCESS;
        }
        BlockPos target = findFeedTarget(level, pos);
        if (target == null) {
            player.displayClientMessage(
                    Component.translatable("block.all_things_have_spirits.feeding_bowl.full"), true);
            return InteractionResult.PASS;
        }
        BlockState targetState = level.getBlockState(target);
        level.setBlockAndUpdate(target, targetState.setValue(FEED, targetState.getValue(FEED) + 1));
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        level.playSound(null, target, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    /** 从点击位置按 BFS 由近到远找第一个还能装饲料的喂食盆（含自己）；同距离按 北→东→南→西 展开。 */
    @Nullable
    public static BlockPos findFeedTarget(Level level, BlockPos origin) {
        for (BlockPos pos : connectedBowls(level, origin)) {
            if (level.getBlockState(pos).getValue(FEED) < MAX_FEED) {
                return pos;
            }
        }
        return null;
    }

    /**
     * 从 origin 起按 BFS 收集所有紧贴相连的喂食盆（含自己）。
     * 只认上下左右直接相邻，不看 north/east/south/west 属性；顺序固定为 北→东→南→西 的层序遍历，
     * 漏斗用它把一次插入均摊到整簇。
     */
    public static List<BlockPos> connectedBowls(Level level, BlockPos origin) {
        List<BlockPos> bowls = new ArrayList<>();
        if (!isBowl(level.getBlockState(origin))) {
            return bowls;
        }
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        seen.add(origin);
        queue.add(origin);
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            bowls.add(current);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos next = current.relative(direction);
                if (seen.add(next) && isBowl(level.getBlockState(next))) {
                    queue.add(next);
                }
            }
        }
        return bowls;
    }

    /** 破坏时除了喂食盆本体，还按层数掉饲料。 */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        int layers = state.getValue(FEED);
        if (layers > 0) {
            drops.add(new ItemStack(All_things_have_spirits.FEED.get(), layers));
        }
        return drops;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FeedingBowlBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != All_things_have_spirits.FEEDING_BOWL_BE.get()) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<FeedingBowlBlockEntity>) FeedingBowlBlockEntity::serverTick;
    }

    /** 该方块状态在 {@link #SHAPES} 里的下标。 */
    public static int shapeIndex(BlockState state) {
        int mask = 0;
        if (state.getValue(NORTH)) {
            mask |= 1;
        }
        if (state.getValue(EAST)) {
            mask |= 2;
        }
        if (state.getValue(SOUTH)) {
            mask |= 4;
        }
        if (state.getValue(WEST)) {
            mask |= 8;
        }
        return mask;
    }

    /** 水平方向对应的连接属性。 */
    public static BooleanProperty propertyFor(Direction direction) {
        switch (direction) {
            case NORTH:
                return NORTH;
            case EAST:
                return EAST;
            case SOUTH:
                return SOUTH;
            case WEST:
                return WEST;
            default:
                throw new IllegalArgumentException("喂食盆只有水平方向的连接属性: " + direction);
        }
    }

    private static boolean isBowl(BlockState state) {
        return state.getBlock() instanceof FeedingBowlBlock;
    }
}
