package org.example.java.all_things_have_spirits.pet;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlockEntity;

/**
 * 跟随模式的宠物离玩家太远时，原版会把宠物传送到玩家身边；装了粉色宠物信标后改成传送到最近的粉色信标旁边。
 * <p>只在“确实有粉色信标在附近”时才接管，找不到信标就保持原版行为。</p>
 */
public final class PetRecall {

    private static final int BEACON_SEARCH_Y = 16;
    private static final int AVOID_ALREADY_NEAR = 8;
    private static final int REFRESH_TICKS = 40;
    private static final int EMPTY_REFRESH_TICKS = 100;

    private static final Map<Level, BeaconCache> CACHE = new WeakHashMap<>();

    private PetRecall() {
    }

    private static final class BeaconCache {
        private long tick;
        private BlockPos center = BlockPos.ZERO;
        private int radius;
        private final List<BlockPos> positions = new ArrayList<>();
    }

    /**
     * 把跟随模式的宠物传送到最近的粉色信标旁。
     *
     * @return 是否已传送（false 表示让原版继续把宠物传送到玩家身边）
     */
    public static boolean tryTeleportToBeacon(TamableAnimal pet, LivingEntity owner) {
        if (!(pet.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!Config.pinkBeaconPetRecall || pet.isOrderedToSit()) {
            return false;
        }
        LivingEntity actualOwner = owner != null ? owner : pet.getOwner();
        if (actualOwner == null || actualOwner.level() != level) {
            return false;
        }
        int radius = Config.pinkBeaconPetRecallRadius;
        BlockPos beacon = findNearestPinkBeacon(level, actualOwner.blockPosition(), radius);
        if (beacon == null) {
            beacon = findNearestPinkBeacon(level, pet.blockPosition(), radius);
        }
        if (beacon == null) {
            return false;
        }
        if (pet.distanceToSqr(Vec3.atCenterOf(beacon)) <= (double) (AVOID_ALREADY_NEAR * AVOID_ALREADY_NEAR)) {
            return false;
        }
        BlockPos spot = findStandSpot(level, beacon);
        if (spot == null) {
            return false;
        }
        Vec3 from = pet.position();
        pet.getNavigation().stop();
        pet.moveTo(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, pet.getYRot(), pet.getXRot());
        level.sendParticles(ParticleTypes.PORTAL, from.x, from.y + 0.5D, from.z, 20, 0.4D, 0.4D, 0.4D, 0.1D);
        level.sendParticles(ParticleTypes.PORTAL, spot.getX() + 0.5D, spot.getY() + 0.5D, spot.getZ() + 0.5D,
                20, 0.4D, 0.4D, 0.4D, 0.1D);
        level.playSound(null, from.x, from.y, from.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.6F, 1.0F);
        level.playSound(null, spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.NEUTRAL, 0.6F, 1.0F);
        return true;
    }

    /** 清空信标位置缓存（信标被放置/破坏后立即生效，测试也用它）。 */
    public static void clearCache() {
        CACHE.clear();
    }

    /** 以 {@code center} 为中心找最近的粉色信标方块实体（先查缓存，避免每 tick 全量扫描）。 */
    public static BlockPos findNearestPinkBeacon(Level level, BlockPos center, int radius) {
        List<BlockPos> positions = beaconsNear(level, center, radius);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos pos : positions) {
            if (Math.abs(pos.getY() - center.getY()) > BEACON_SEARCH_Y) {
                continue;
            }
            double distance = pos.distSqr(center);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos;
            }
        }
        return best;
    }

    private static List<BlockPos> beaconsNear(Level level, BlockPos center, int radius) {
        BeaconCache cache = CACHE.computeIfAbsent(level, key -> new BeaconCache());
        long now = level.getGameTime();
        long interval = cache.positions.isEmpty() ? EMPTY_REFRESH_TICKS : REFRESH_TICKS;
        double moveLimit = Math.max(radius / 2.0D, 8.0D);
        boolean stale = cache.radius != radius
                || cache.center.distSqr(center) > moveLimit * moveLimit
                || now - cache.tick >= interval;
        if (stale) {
            cache.center = center.immutable();
            cache.radius = radius;
            cache.tick = now;
            cache.positions.clear();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    for (int dy = -BEACON_SEARCH_Y; dy <= BEACON_SEARCH_Y; dy++) {
                        BlockPos pos = center.offset(dx, dy, dz);
                        if (!level.hasChunkAt(pos)) {
                            continue;
                        }
                        if (level.getBlockEntity(pos) instanceof PinkBeaconBlockEntity) {
                            cache.positions.add(pos.immutable());
                        }
                    }
                }
            }
        }
        return cache.positions;
    }

    /** 优先站到信标正上方，其次紧邻的四面。 */
    public static BlockPos findStandSpot(Level level, BlockPos beacon) {
        BlockPos above = beacon.above();
        if (isStandable(level, above)) {
            return above;
        }
        int[][] offsets = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] offset : offsets) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos pos = beacon.offset(offset[0], dy, offset[1]);
                if (isStandable(level, pos)) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static boolean isStandable(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) {
            return false;
        }
        BlockPos below = pos.below();
        BlockState support = level.getBlockState(below);
        return !support.isAir() && support.isCollisionShapeFullBlock(level, below);
    }
}
