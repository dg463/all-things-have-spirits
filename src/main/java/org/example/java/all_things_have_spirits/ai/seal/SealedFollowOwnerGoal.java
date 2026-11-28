package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;

/**
 * 封印生物跟随主人：空闲时靠近主人，战斗时让位给攻击目标；离得太远直接传送到主人身边。
 *
 * <p>只做移动，不碰目标选择；服务端运行。</p>
 */
public class SealedFollowOwnerGoal extends Goal {

    /** 重新下达路径的间隔（tick）。 */
    private static final int REPATH_INTERVAL = 10;

    private final Mob mob;
    @Nullable
    private ServerPlayer owner;

    public SealedFollowOwnerGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.mob.level().isClientSide || this.mob instanceof EnderDragon) {
            return false;
        }
        if (!SealedMobData.isSealed(this.mob) || this.mob.getTarget() != null || this.mob.isPassenger()) {
            return false;
        }
        if (SealedMobData.getMode(this.mob) != SealedMobMode.FOLLOW) {
            return false;
        }
        ServerPlayer candidate = SealedMobData.findOwner(this.mob);
        if (!isValidOwner(candidate)) {
            return false;
        }
        // 主人正骑在这只生物身上：跟随目标距离永远是 0，把移动交给生物自己的闲逛 AI
        if (candidate.getVehicle() == this.mob) {
            return false;
        }
        this.owner = candidate;
        return this.mob.distanceToSqr(candidate) > sq(Config.followStartDistance);
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mob.level().isClientSide || !SealedMobData.isSealed(this.mob)) {
            return false;
        }
        if (SealedMobData.getMode(this.mob) != SealedMobMode.FOLLOW) {
            return false;
        }
        if (this.mob.getTarget() != null || this.mob.isPassenger() || !isValidOwner(this.owner)) {
            return false;
        }
        if (this.owner.getVehicle() == this.mob) {
            return false;
        }
        return this.mob.distanceToSqr(this.owner) > sq(Config.followStopDistance);
    }

    @Override
    public void start() {
        if (this.owner != null) {
            this.followOwner();
        }
    }

    @Override
    public void tick() {
        if (this.owner == null || this.mob.tickCount % REPATH_INTERVAL != 0) {
            return;
        }
        if (this.mob.distanceToSqr(this.owner) > sq(Config.teleportDistance)) {
            this.teleportNearOwner(this.owner);
        } else {
            this.followOwner();
        }
    }

    @Override
    public void stop() {
        this.owner = null;
        if (this.mob.getNavigation() != null) {
            this.mob.getNavigation().stop();
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    /** 配置里写的是「格」，距离比较要用平方。 */
    private static double sq(double distance) {
        return distance * distance;
    }

    private boolean isValidOwner(@Nullable ServerPlayer candidate) {
        return candidate != null
                && candidate.isAlive()
                && !candidate.isSpectator()
                && candidate.level() == this.mob.level();
    }

    /** 飞行生物（凋零/恶魂）直接给移动控制器下目标点，地面生物走寻路。 */
    private void followOwner() {
        if (this.owner == null) {
            return;
        }
        double speed = this.mob.distanceToSqr(this.owner) > sq(Config.followSprintDistance)
                ? Config.followSprintSpeed : Config.followSpeed;
        if (this.mob.getNavigation() instanceof FlyingPathNavigation) {
            this.mob.getMoveControl().setWantedPosition(
                    this.owner.getX(), this.owner.getY() + 1.0D, this.owner.getZ(), speed);
        } else if (this.mob.getNavigation() != null) {
            this.mob.getNavigation().moveTo(this.owner, speed);
        }
    }

    /** 在主人周围找两格空气落脚；找不到就不传送，下一轮再试。 */
    private void teleportNearOwner(ServerPlayer owner) {
        if (this.mob.isPassenger()) {
            return;
        }
        BlockPos base = owner.blockPosition();
        for (int attempt = 0; attempt < 10; attempt++) {
            BlockPos pos = base.offset(
                    this.mob.getRandom().nextInt(7) - 3, 0, this.mob.getRandom().nextInt(7) - 3);
            if (!this.mob.level().isEmptyBlock(pos) || !this.mob.level().isEmptyBlock(pos.above())) {
                continue;
            }
            this.mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D,
                    this.mob.getYRot(), this.mob.getXRot());
            this.mob.setDeltaMovement(0.0D, 0.0D, 0.0D);
            if (this.mob.getNavigation() != null) {
                this.mob.getNavigation().stop();
            }
            return;
        }
    }
}
