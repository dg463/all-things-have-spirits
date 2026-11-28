package org.example.java.all_things_have_spirits.block;

import org.example.java.all_things_have_spirits.Config;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 小鸡喂食器的方块实体：存种子（单一种类，最多 128 个 = 8 层 × 16 个），每 20 tick 喂一次周围 1 格内、
 * 且面朝喂食器的鸡。
 * <ul>
 *   <li>成年鸡：必须不在繁殖冷却（age == 0）才会吃，吃后进入繁殖状态（等同玩家喂种子）。</li>
 *   <li>幼年鸡：成长进度一次 +200 tick（10 秒），同一只小鸡 30 秒内最多吃一次。</li>
 * </ul>
 * 每满 16 个种子在罐内多显示一层（最多 8 层），层数写入方块状态 {@link ChickenFeederBlock#SEEDS}。
 */
public class ChickenFeederBlockEntity extends BlockEntity {

    /** 每层种子数：每放入 16 个种子堆叠出一层。 */
    public static final int SEEDS_PER_LAYER = 16;
    /** 罐内最多 8 层。 */
    public static final int MAX_LAYERS = 8;
    public static final int CAPACITY = SEEDS_PER_LAYER * MAX_LAYERS;
    public static final int MAX_FEED_PER_TICK = 3;
    /** 幼年鸡两次进食之间的最小间隔：30 秒（600 tick）。 */
    public static final int BABY_FEED_COOLDOWN = 600;
    /** 鸡的朝向判定阈值：水平视线与「鸡 → 喂食器」夹角 ≤ 60°（cos60° = 0.5）。 */
    public static final double FACING_DOT = 0.5D;
    /** 幼年鸡上次进食的游戏时间存在实体持久化数据里的键。 */
    public static final String LAST_FED_KEY = "AtsFeederLastFed";

    public enum InsertResult {
        OK,
        FULL,
        WRONG_TYPE
    }

    private ItemStack seeds = ItemStack.EMPTY;
    private int tickCounter;
    private ChickenFeederItemHandler itemHandler;

    public ChickenFeederBlockEntity(BlockPos pos, BlockState state) {
        super(All_things_have_spirits.CHICKEN_FEEDER_BE.get(), pos, state);
    }

    /** 原版鸡能吃的种子：小麦 / 西瓜 / 南瓜 / 甜菜根。 */
    public static boolean isSeed(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(Items.WHEAT_SEEDS) || stack.is(Items.MELON_SEEDS)
                || stack.is(Items.PUMPKIN_SEEDS) || stack.is(Items.BEETROOT_SEEDS));
    }

    public ItemStack getSeeds() {
        return this.seeds;
    }

    /** 漏斗等相邻容器通过 Forge 的 IItemHandler 能力访问本方块（单槽、只放种子）。 */
    public ChickenFeederItemHandler getItemHandler() {
        if (this.itemHandler == null) {
            this.itemHandler = new ChickenFeederItemHandler(this);
        }
        return this.itemHandler;
    }

    public int getSeedCount() {
        return this.seeds.isEmpty() ? 0 : this.seeds.getCount();
    }

    /** 当前应该显示的层数：floor(数量 / 16)，封顶 8。 */
    public int getLayers() {
        return Math.min(MAX_LAYERS, getSeedCount() / SEEDS_PER_LAYER);
    }

    public void clearSeeds() {
        this.seeds = ItemStack.EMPTY;
        this.setChanged();
        this.syncState();
    }

    /**
     * 存入种子，一次最多 {@code limit} 个，且不超过剩余容量。
     *
     * @return OK 成功；FULL 已装满；WRONG_TYPE 手里不是种子或与已存种类不同
     */
    public InsertResult insertSeeds(ItemStack held, int limit) {
        if (!isSeed(held)) {
            return InsertResult.WRONG_TYPE;
        }
        if (!this.seeds.isEmpty() && !ItemStack.isSameItemSameTags(this.seeds, held)) {
            return InsertResult.WRONG_TYPE;
        }
        int space = CAPACITY - getSeedCount();
        if (space <= 0) {
            return InsertResult.FULL;
        }
        int moved = Math.min(Math.min(limit, space), held.getCount());
        if (moved <= 0) {
            return InsertResult.FULL;
        }
        addSeeds(held.copyWithCount(moved));
        held.shrink(moved);
        return InsertResult.OK;
    }

    /** 把种子并入罐内（不校验种类和容量，调用方负责），并同步层数与存档标记。 */
    public void addSeeds(ItemStack stack) {
        int amount = stack.getCount();
        if (amount <= 0) {
            return;
        }
        if (this.seeds.isEmpty()) {
            this.seeds = stack.copyWithCount(amount);
        } else {
            this.seeds.grow(amount);
        }
        this.setChanged();
        this.syncState();
    }

    /** 从罐内取出至多 {@code amount} 个种子并返回对应物品；罐空返回空栈。 */
    public ItemStack removeSeeds(int amount) {
        int removed = Math.min(amount, getSeedCount());
        if (removed <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack out = this.seeds.copyWithCount(removed);
        this.seeds.shrink(removed);
        if (this.seeds.isEmpty()) {
            this.seeds = ItemStack.EMPTY;
        }
        this.setChanged();
        this.syncState();
        return out;
    }

    /** 把当前数量对应的层数写回方块状态，客户端据此切换模型。只在服务端执行。 */
    private void syncState() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        BlockState state = this.getBlockState();
        int layers = getLayers();
        if (state.getValue(ChickenFeederBlock.SEEDS) != layers) {
            this.level.setBlock(this.worldPosition, state.setValue(ChickenFeederBlock.SEEDS, layers), Block.UPDATE_ALL);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChickenFeederBlockEntity feeder) {
        feeder.tickCounter++;
        if (feeder.tickCounter < Config.chickenFeederFeedIntervalTicks) {
            return;
        }
        feeder.tickCounter = 0;
        if (feeder.seeds.isEmpty()) {
            return;
        }
        feeder.feedNearby(level, pos);
    }

    private void feedNearby(Level level, BlockPos pos) {
        // 只有喂食器中心 1 格半径内的鸡才会被喂
        AABB area = new AABB(pos).inflate(Config.chickenFeederFeedRadius);
        long gameTime = level.getGameTime();
        List<Chicken> chickens = level.getEntitiesOfClass(Chicken.class, area,
                chicken -> chicken.isAlive() && canFeed(chicken, gameTime));
        int fed = 0;
        for (Chicken chicken : chickens) {
            if (fed >= MAX_FEED_PER_TICK || this.seeds.isEmpty()) {
                break;
            }
            // 必须面朝喂食器；背对/侧对的鸡不消耗种子，也不写进食冷却
            if (!isFacing(chicken, pos)) {
                continue;
            }
            this.seeds.shrink(1);
            fed++;
            if (chicken.isBaby()) {
                chicken.setAge(Math.min(0, chicken.getAge() + Config.chickenFeederBabyBoostTicks));
                chicken.getPersistentData().putLong(LAST_FED_KEY, gameTime);
            } else {
                chicken.setInLove(null);
            }
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HEART,
                        pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
                        3, 0.3D, 0.3D, 0.3D, 0.0D);
            }
            level.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.BLOCKS,
                    0.7F, 1.0F + level.random.nextFloat() * 0.2F);
        }
        if (fed > 0) {
            if (this.seeds.isEmpty()) {
                this.seeds = ItemStack.EMPTY;
            }
            this.setChanged();
            this.syncState();
        }
    }

    /**
     * 能否进食：成年鸡必须不在繁殖冷却（age == 0）且没有在恋爱中；
     * 幼年鸡必须还在成长、且距离上次进食已超过 30 秒。
     */
    private static boolean canFeed(Chicken chicken, long gameTime) {
        if (chicken.isBaby()) {
            return chicken.getAge() < 0 && isBabyCooldownOver(chicken, gameTime);
        }
        return chicken.getAge() == 0 && chicken.canFallInLove();
    }

    /** 幼年鸡 30 秒进食冷却：上次进食时间记在鸡实体的持久化数据里，跨存档、跨喂食器共用。 */
    private static boolean isBabyCooldownOver(Chicken chicken, long gameTime) {
        CompoundTag data = chicken.getPersistentData();
        // 用「键是否存在」判断有没有吃过，避免世界刚开局 gameTime == 0 时和“从未进食”混淆
        if (!data.contains(LAST_FED_KEY)) {
            return true;
        }
        return gameTime - data.getLong(LAST_FED_KEY) >= BABY_FEED_COOLDOWN;
    }

    /** 鸡的水平视线与「鸡 → 喂食器中心」方向夹角不超过 60° 才算面朝。 */
    public static boolean isFacing(Chicken chicken, BlockPos pos) {
        Vec3 toFeeder = new Vec3(pos.getX() + 0.5D - chicken.getX(), 0.0D, pos.getZ() + 0.5D - chicken.getZ());
        if (toFeeder.lengthSqr() < 1.0E-4D) {
            // 站在喂食器所在格内，视为面朝
            return true;
        }
        Vec3 look = chicken.getViewVector(1.0F);
        Vec3 lookFlat = new Vec3(look.x, 0.0D, look.z);
        if (lookFlat.lengthSqr() < 1.0E-4D) {
            return false;
        }
        return toFeeder.normalize().dot(lookFlat.normalize()) >= FACING_DOT;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        // 读档后按存档里的数量修正层数（旧存档没有 seeds 属性时默认 0）
        this.syncState();
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (!this.seeds.isEmpty()) {
            tag.put("Seeds", this.seeds.save(new CompoundTag()));
        }
        tag.putInt("TickCounter", this.tickCounter);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.seeds = tag.contains("Seeds") ? ItemStack.of(tag.getCompound("Seeds")) : ItemStack.EMPTY;
        this.tickCounter = tag.getInt("TickCounter");
    }
}
