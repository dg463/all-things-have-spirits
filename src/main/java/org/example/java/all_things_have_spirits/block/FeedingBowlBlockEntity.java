package org.example.java.all_things_have_spirits.block;

import org.example.java.all_things_have_spirits.Config;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 装了饲料的喂食盆：每 20 tick 吸引 8 格内可繁殖（成年且不在繁殖冷却）的动物走向它，进入 1.5 格接触距离后使其求偶。
 * 每次接触 50% 概率不消耗饲料层；层数存在方块状态里，方块实体本身不存数据。
 */
public class FeedingBowlBlockEntity extends BlockEntity {
    /** 处理间隔（tick）。 */
    public static final int TICK_INTERVAL = 20;

    /** 漏斗使用的物品处理器（1 个饲料 = 1 层）。 */
    private final FeedingBowlItemHandler itemHandler = new FeedingBowlItemHandler(this);

    public FeedingBowlBlockEntity(BlockPos pos, BlockState state) {
        super(All_things_have_spirits.FEEDING_BOWL_BE.get(), pos, state);
    }

    /** 供漏斗（IItemHandler 能力）使用的处理器。 */
    public FeedingBowlItemHandler getItemHandler() {
        return this.itemHandler;
    }

    /** 当前饲料层数（存在方块状态里）。 */
    public int getLayers() {
        BlockState state = this.getBlockState();
        return state.hasProperty(FeedingBowlBlock.FEED) ? state.getValue(FeedingBowlBlock.FEED) : 0;
    }

    /** 设置饲料层数：只改方块状态；客户端与被替换掉的方块实体一律忽略。 */
    public void setLayers(int layers) {
        int clamped = Mth.clamp(layers, 0, FeedingBowlBlock.MAX_FEED);
        Level level = this.level;
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(this.worldPosition);
        if (!(state.getBlock() instanceof FeedingBowlBlock) || state.getValue(FeedingBowlBlock.FEED) == clamped) {
            return;
        }
        level.setBlockAndUpdate(this.worldPosition, state.setValue(FeedingBowlBlock.FEED, clamped));
        this.setChanged();
    }

    /**
     * 能吃的动物：成年且不在繁殖冷却（age == 0），并且当前没在求偶。
     * 原版 Animal#canFallInLove() 只判断 inLove，不判断年龄；繁殖冷却表现为 age > 0（繁殖后 setAge(6000)），
     * 幼崽是 age < 0，所以必须自己补 age == 0 这一条，否则冷却中的动物会被反复喂成求偶、白白消耗饲料。
     */
    private static boolean canEat(Animal animal) {
        return animal.getAge() == 0 && animal.canFallInLove() && !animal.isInLove();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FeedingBowlBlockEntity feeder) {
        int layers = state.getValue(FeedingBowlBlock.FEED);
        if (layers <= 0 || level.getGameTime() % TICK_INTERVAL != 0L) {
            return;
        }
        double centerX = pos.getX() + 0.5D;
        double centerY = pos.getY() + 0.5D;
        double centerZ = pos.getZ() + 0.5D;
        List<Animal> animals = level.getEntitiesOfClass(Animal.class, new AABB(pos).inflate(Config.feedingBowlAttractRadius),
                FeedingBowlBlockEntity::canEat);
        for (Animal animal : animals) {
            double dx = animal.getX() - centerX;
            double dz = animal.getZ() - centerZ;
            double dy = animal.getY() - pos.getY();
            if (Math.abs(dy) <= Config.feedingBowlContactRadius && dx * dx + dz * dz <= Config.feedingBowlContactRadius * Config.feedingBowlContactRadius) {
                animal.setInLove(null);
                if (level instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HEART, centerX, centerY + 0.6D, centerZ,
                            4, 0.3D, 0.3D, 0.3D, 0.0D);
                    serverLevel.playSound(null, centerX, centerY, centerZ, SoundEvents.GENERIC_EAT,
                            SoundSource.NEUTRAL, 0.7F, 1.1F);
                }
                // 50% 概率不消耗饲料：只有随机数 >= 0.5 才扣掉一层
                if (level.getRandom().nextFloat() >= 0.5F) {
                    level.setBlockAndUpdate(pos, state.setValue(FeedingBowlBlock.FEED, layers - 1));
                }
                // 每 20 tick 最多触发 1 只，避免一群动物瞬间把饲料掏空
                return;
            }
            animal.getNavigation().moveTo(centerX, centerY, pos.getZ() + 0.5D, 1.0D);
        }
    }
}
