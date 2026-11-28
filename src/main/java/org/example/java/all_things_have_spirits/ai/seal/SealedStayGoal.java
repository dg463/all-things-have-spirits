package org.example.java.all_things_have_spirits.ai.seal;

import java.util.EnumSet;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * 「待命」模式：高优先级占住 MOVE / LOOK，压住随机游荡与跟随，让生物停在原地。
 * <p>只在 {@code SealedMobData.getMode(mob) == STAY} 时启用；占用中不移动、不寻路。</p>
 */
public class SealedStayGoal extends Goal {
    private final Mob mob;

    public SealedStayGoal(Mob mob) {
        this.mob = mob;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return !this.mob.level().isClientSide
                && SealedMobData.isSealed(this.mob)
                && SealedMobData.getMode(this.mob) == SealedMobMode.STAY
                && !this.mob.isPassenger();
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        hold();
    }

    @Override
    public void tick() {
        hold();
    }

    private void hold() {
        if (this.mob.getNavigation() != null) {
            this.mob.getNavigation().stop();
        }
        this.mob.setDeltaMovement(0.0D, this.mob.getDeltaMovement().y, 0.0D);
    }
}