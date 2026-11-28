package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;

/**
 * 护主：主人被攻击时，把攻击者设为目标，剩下的攻击/寻路交给生物原本的 AI。
 * <p>除了「主人最近被谁打」，也会主动找「已经把目标锁定成主人、但还没造成伤害」的生物，
 * 这样僵尸刚盯上玩家时宠物就会迎上去。</p>
 */
public class SealedProtectOwnerGoal extends TargetGoal {
    @Nullable
    private LivingEntity victim;

    public SealedProtectOwnerGoal(Mob mob) {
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
        LivingEntity attacker = owner.getLastHurtByMob();
        if (this.isValidVictim(attacker)) {
            this.victim = attacker;
            return true;
        }
        this.victim = this.findThreatToOwner(owner);
        return this.victim != null;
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

    private boolean isValidVictim(@Nullable LivingEntity candidate) {
        return SealedMobData.isAttackable(this.mob, candidate)
                && this.mob.distanceToSqr(candidate) <= Config.protectRange * Config.protectRange;
    }

    /** 在响应范围内找最近的、已经把主人当目标的生物。 */
    @Nullable
    private LivingEntity findThreatToOwner(ServerPlayer owner) {
        LivingEntity nearest = null;
        double nearestDistance = Config.protectRange * Config.protectRange;
        for (Mob candidate : this.mob.level().getEntitiesOfClass(Mob.class,
                this.mob.getBoundingBox().inflate(Config.protectRange))) {
            if (candidate.getTarget() != owner || !SealedMobData.isAttackable(this.mob, candidate)) {
                continue;
            }
            double distance = this.mob.distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        return nearest;
    }
}
