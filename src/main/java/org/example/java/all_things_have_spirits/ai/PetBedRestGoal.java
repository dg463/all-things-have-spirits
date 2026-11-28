package org.example.java.all_things_have_spirits.ai;

import org.example.java.all_things_have_spirits.Config;
import java.util.EnumSet;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.block.PetBedBlockEntity;

/**
 * 夜晚：16 格内、周围 8 格无敌对生物时，任何"有主人"的生物（{@link OwnableEntity}，
 * 狼、猫、鹦鹉、马、驴、羊驼以及模组生物都算）寻路到宠物床旁边的落脚点，
 * 到床边后垫步上床面（8/16 高）休息；只有真正在床上时才进入休息状态并绑定。
 * <p>之所以需要"落脚点 + 垫步"：原版寻路不会把有碰撞的矮方块当成可走节点，
 * 直接 moveTo 床中心会找不到路径，宠物会一直站着不动。</p>
 */
public class PetBedRestGoal extends Goal {

    private static final int SEARCH_Y = 2;
    private static final int SEARCH_INTERVAL = 40;
    /** 离床中心多近就可以直接站上去（格）。 */
    private static final double STEP_ON_DISTANCE = 1.35D;

    private final Mob pet;
    private final double speedModifier;

    @Nullable
    private BlockPos bedPos;
    @Nullable
    private BlockPos approachPos;
    private boolean resting;
    private int cooldown;
    private int nextSearch;

    public PetBedRestGoal(Mob pet, double speedModifier) {
        this.pet = pet;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        if (this.pet.level().isClientSide() || !(this.pet.level() instanceof ServerLevel level)) {
            return false;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        if (!(this.pet instanceof OwnableEntity ownable) || ownable.getOwnerUUID() == null) {
            return false;
        }
        if (this.pet instanceof TamableAnimal tame && tame.isOrderedToSit()) {
            return false;
        }
        if (!level.isNight() || this.hasEnemiesNearby(level)) {
            return false;
        }
        if (this.pet.tickCount < this.nextSearch) {
            return false;
        }
        this.nextSearch = this.pet.tickCount + SEARCH_INTERVAL;
        BlockPos found = this.findBed(level, this.pet.blockPosition());
        if (found == null) {
            return false;
        }
        BlockPos approach = this.findApproach(level, found);
        if (approach == null) {
            return false;
        }
        this.bedPos = found;
        this.approachPos = approach;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.bedPos == null) {
            return false;
        }
        if (!(this.pet.level() instanceof ServerLevel level) || !level.isNight()) {
            return false;
        }
        if (this.resting) {
            return this.isOnBed();
        }
        return true;
    }

    @Override
    public void start() {
        this.resting = false;
        this.navigate();
    }

    @Override
    public void tick() {
        if (this.bedPos == null) {
            return;
        }
        if (this.isOnBed()) {
            this.arrive((ServerLevel) this.pet.level());
            return;
        }
        double dx = this.pet.getX() - (this.bedPos.getX() + 0.5D);
        double dz = this.pet.getZ() - (this.bedPos.getZ() + 0.5D);
        if (Math.sqrt(dx * dx + dz * dz) <= STEP_ON_DISTANCE) {
            this.stepOntoBed();
            this.arrive((ServerLevel) this.pet.level());
            return;
        }
        if (this.pet.getNavigation().isDone()) {
            this.navigate();
        }
    }

    private void navigate() {
        Vec3 target = this.approachPos != null ? Vec3.atBottomCenterOf(this.approachPos)
                : Vec3.atBottomCenterOf(this.bedPos);
        this.pet.getNavigation().moveTo(target.x, target.y, target.z, this.speedModifier);
    }

    /** 走到床边后垫一步站上床面（最多约 1 格，避免宠物卡在床旁边）。 */
    private void stepOntoBed() {
        if (this.bedPos == null) {
            return;
        }
        this.pet.getNavigation().stop();
        this.pet.moveTo(this.bedPos.getX() + 0.5D, this.bedPos.getY() + 0.5D, this.bedPos.getZ() + 0.5D,
                this.pet.getYRot(), this.pet.getXRot());
        this.pet.fallDistance = 0.0F;
    }

    private boolean isOnBed() {
        if (this.bedPos == null) {
            return false;
        }
        double dx = Math.abs(this.pet.getX() - (this.bedPos.getX() + 0.5D));
        double dz = Math.abs(this.pet.getZ() - (this.bedPos.getZ() + 0.5D));
        double feet = this.pet.getY() - this.bedPos.getY();
        return dx <= 0.6D && dz <= 0.6D && feet >= 0.4D && feet <= 0.95D;
    }

    private void arrive(ServerLevel level) {
        if (this.bedPos == null) {
            return;
        }
        BlockEntity blockEntity = level.getBlockEntity(this.bedPos);
        if (!(blockEntity instanceof PetBedBlockEntity bed) || !bed.canBindTo(this.pet) || bed.awaitingRespawn()) {
            this.bedPos = null;
            return;
        }
        if (!bed.isBound()) {
            bed.bind(this.pet);
        }
        if (bed.isBoundTo(this.pet.getUUID())) {
            this.pet.getNavigation().stop();
            if (this.pet instanceof TamableAnimal tame) {
                tame.setOrderedToSit(true);
            }
            this.resting = true;
        } else {
            this.bedPos = null;
        }
    }

    @Override
    public void stop() {
        if (this.resting) {
            this.resting = false;
            if (this.pet instanceof TamableAnimal tame
                    && this.pet.level() instanceof ServerLevel level && !level.isNight()) {
                tame.setOrderedToSit(false);
            }
        }
        this.pet.getNavigation().stop();
        this.bedPos = null;
        this.approachPos = null;
        this.cooldown = 20;
    }

    private boolean hasEnemiesNearby(ServerLevel level) {
        return !level.getEntitiesOfClass(Monster.class,
                this.pet.getBoundingBox().inflate(Config.petBedEnemyRadius),
                LivingEntity::isAlive).isEmpty();
    }

    @Nullable
    private BlockPos findApproach(ServerLevel level, BlockPos bed) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos candidate = bed.relative(direction);
            if (!isFree(level, candidate) || !level.getBlockState(candidate.below()).blocksMotion()) {
                continue;
            }
            double dist = this.pet.blockPosition().distSqr(candidate);
            if (dist < bestDist) {
                bestDist = dist;
                best = candidate.immutable();
            }
        }
        return best;
    }

    private static boolean isFree(ServerLevel level, BlockPos pos) {
        VoxelShape feet = level.getBlockState(pos).getCollisionShape(level, pos);
        VoxelShape head = level.getBlockState(pos.above()).getCollisionShape(level, pos.above());
        return feet.isEmpty() && head.isEmpty();
    }

    @Nullable
    private BlockPos findBed(ServerLevel level, BlockPos center) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        // 已经绑定的宠物只认自己那张床，避免每张候选床都重复查一次旧床
        PetBedBlockEntity home = PetBedBlockEntity.findPetHome(level, this.pet);
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-Config.petBedSearchRadius, -SEARCH_Y, -Config.petBedSearchRadius),
                center.offset(Config.petBedSearchRadius, SEARCH_Y, Config.petBedSearchRadius))) {
            if (!level.getBlockState(pos).is(All_things_have_spirits.PET_BED_BLOCK.get())) {
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof PetBedBlockEntity bed)) {
                continue;
            }
            if (!bed.canBindTo(this.pet) || bed.awaitingRespawn()) {
                continue;
            }
            if (home != null && bed != home) {
                continue;
            }
            double dist = center.distSqr(pos);
            if (dist < bestDist) {
                bestDist = dist;
                best = pos.immutable();
            }
        }
        return best;
    }
}
