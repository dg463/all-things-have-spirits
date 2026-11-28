package org.example.java.all_things_have_spirits.frisbee;

import java.util.EnumSet;
import java.util.List;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.AABB;
import org.example.java.all_things_have_spirits.attribute.FavorAttributes;

/**
 * 驯服的狗看到自己主人扔出的飞盘就去追：靠近时起跳、叼住（飞盘挂成狗身上的乘客），
 * 冒心形粒子，然后跑向主人，靠近后把飞盘还给主人。
 */
public class WolfFetchFrisbeeGoal extends Goal {
    private static final double SEARCH_RANGE = 32.0D;
    private static final double CHASE_SPEED = 1.35D;
    private static final double RETURN_SPEED = 1.2D;
    private static final double CATCH_DISTANCE_SQR = 4.0D;

    private final Wolf wolf;
    private FrisbeeEntity target;
    private int repathTicks;
    private int carryingTicks;

    public WolfFetchFrisbeeGoal(Wolf wolf) {
        this.wolf = wolf;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private FrisbeeEntity carried() {
        return this.wolf.getFirstPassenger() instanceof FrisbeeEntity frisbee ? frisbee : null;
    }

    private FrisbeeEntity currentTarget() {
        if (this.target != null && !this.target.isRemoved() && this.target.getVehicle() == null
                && this.thrownByOwner(this.target) && this.target.distanceToSqr(this.wolf) < SEARCH_RANGE * SEARCH_RANGE) {
            return this.target;
        }
        this.target = this.findFrisbee();
        return this.target;
    }

    @Override
    public boolean canUse() {
        if (!this.wolf.isTame() || this.wolf.isInSittingPose() || this.wolf.getOwnerUUID() == null) {
            return false;
        }
        return this.carried() != null || this.currentTarget() != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.carried() != null) {
            return this.carryingTicks < 20 * 20;
        }
        return this.currentTarget() != null;
    }

    @Override
    public void start() {
        this.carryingTicks = 0;
        this.repathTicks = 0;
    }

    @Override
    public void stop() {
        this.wolf.getNavigation().stop();
        this.target = null;
    }

    @Override
    public void tick() {
        FrisbeeEntity carried = this.carried();
        if (carried != null) {
            this.carryingTicks++;
            Entity owner = carried.getOwner();
            if (owner == null || !owner.isAlive()) {
                if (this.carryingTicks > 100) {
                    carried.deliverTo(this.wolf);
                }
                return;
            }
            this.wolf.getLookControl().setLookAt(owner, 10.0F, this.wolf.getMaxHeadXRot());
            if (this.wolf.distanceToSqr(owner) < 6.0D) {
                carried.deliverTo(owner);
                return;
            }
            // 沿着地面走回去（飞盘/玩家都在地面高度）
            if (--this.repathTicks <= 0) {
                this.repathTicks = this.adjustedTickDelay(10);
                this.wolf.getNavigation().moveTo(owner.getX(), this.wolf.getY(), owner.getZ(), RETURN_SPEED);
            }
            return;
        }

        FrisbeeEntity frisbee = this.currentTarget();
        if (frisbee == null) {
            return;
        }
        this.wolf.getLookControl().setLookAt(frisbee, 10.0F, this.wolf.getMaxHeadXRot());
        // 关键：按狗自己的地面高度寻路，飞盘本身在空中，直接用它的 y 求不到路径
        if (--this.repathTicks <= 0) {
            this.repathTicks = this.adjustedTickDelay(10);
            this.wolf.getNavigation().moveTo(frisbee.getX(), this.wolf.getY(), frisbee.getZ(), CHASE_SPEED);
        }
        double distanceSqr = this.wolf.distanceToSqr(frisbee);
        if (distanceSqr < 9.0D && this.wolf.onGround()) {
            this.wolf.getJumpControl().jump();
        }
        if (distanceSqr < CATCH_DISTANCE_SQR && frisbee.startRiding(this.wolf, true)) {
            this.carryingTicks = 0;
            this.repathTicks = 0;
            this.target = null;
            if (this.wolf.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HEART, frisbee.getX(), frisbee.getY() + 0.4D, frisbee.getZ(),
                        7, 0.3D, 0.3D, 0.3D, 0.0D);
            }
            // 叼住主人扔出的飞盘：+3~8 好感度
            FavorAttributes.addFavor(this.wolf, 3 + this.wolf.getRandom().nextInt(6));
        }
    }

    private boolean thrownByOwner(FrisbeeEntity frisbee) {
        Entity owner = frisbee.getOwner();
        return owner != null && this.wolf.getOwnerUUID().equals(owner.getUUID());
    }

    private FrisbeeEntity findFrisbee() {
        AABB area = this.wolf.getBoundingBox().inflate(SEARCH_RANGE);
        List<FrisbeeEntity> candidates = this.wolf.level().getEntitiesOfClass(FrisbeeEntity.class, area,
                frisbee -> !frisbee.isRemoved() && frisbee.getVehicle() == null && this.thrownByOwner(frisbee));
        FrisbeeEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (FrisbeeEntity frisbee : candidates) {
            double distance = frisbee.distanceToSqr(this.wolf);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = frisbee;
            }
        }
        return best;
    }
}
