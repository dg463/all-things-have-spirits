package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import javax.annotation.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

/**
 * 挨打还手：被别的生物攻击时把攻击者设为目标。
 * <p>只安装在坚守者身上：它的原版目标 Goal 被全部移除后，需要用这个补回「被打会还手」；
 * 其他驯契生物保留原版还手 AI，不需要这个 Goal。</p>
 */
public class SealedRetaliateGoal extends TargetGoal {
    @Nullable
    private LivingEntity victim;

    public SealedRetaliateGoal(Mob mob) {
        super(mob, false);
    }

    @Override
    public boolean canUse() {
        this.victim = null;
        if (!SealedMobData.isSealed(this.mob)) {
            return false;
        }
        LivingEntity attacker = this.mob.getLastHurtByMob();
        if (!SealedMobData.isAttackable(this.mob, attacker)) {
            return false;
        }
        if (this.mob.distanceToSqr(attacker) > Config.protectRange * Config.protectRange) {
            return false;
        }
        this.victim = attacker;
        return true;
    }

    @Override
    public void start() {
        this.targetMob = this.victim;
        SealedWardenTargeting.apply(this.mob, this.victim);
        super.start();
    }
}
