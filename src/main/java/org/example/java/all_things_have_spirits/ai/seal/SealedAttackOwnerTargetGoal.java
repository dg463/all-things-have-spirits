package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

/** 协战：主人攻击了某个生物时，宠物把那个生物设为目标。 */
public class SealedAttackOwnerTargetGoal extends TargetGoal {
    @Nullable
    private LivingEntity victim;

    public SealedAttackOwnerTargetGoal(Mob mob) {
        super(mob, false);
    }

    @Override
    public boolean canUse() {
        this.victim = null;
        if (!SealedMobData.isSealed(this.mob)) {
            return false;
        }
        ServerPlayer owner = SealedMobData.findOwner(this.mob);
        if (owner == null || owner.level() != this.mob.level()) {
            return false;
        }
        LivingEntity ownerTarget = owner.getLastHurtMob();
        if (!SealedMobData.isAttackable(this.mob, ownerTarget)) {
            return false;
        }
        if (this.mob.distanceToSqr(ownerTarget) > Config.protectRange * Config.protectRange) {
            return false;
        }
        this.victim = ownerTarget;
        return true;
    }

    @Override
    public void start() {
        this.targetMob = this.victim;
        SealedWardenTargeting.apply(this.mob, this.victim);
        super.start();
    }

    @Override
    public void tick() {
        // 猪灵/蛮兵的 Brain 只认 ATTACK_TARGET 记忆；在 Brain tick 之前把目标/怒气/FIGHT 再压实。
        SealedBrainTargeting.sync(this.mob);
    }

    @Override
    public void stop() {
        super.stop();
        // Goal 结束后清掉 Brain 记忆，避免猪灵继续追到范围外或保留永久怒气。
        SealedBrainTargeting.clear(this.mob);
    }
}
