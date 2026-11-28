package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;

/** 主动索敌：16 格内最近的、没有主人标签的敌对生物。 */
public class SealedAttackHostileGoal extends TargetGoal {
    @Nullable
    private Mob victim;

    public SealedAttackHostileGoal(Mob mob) {
        super(mob, true);
    }

    @Override
    public boolean canUse() {
        this.victim = null;
        if (!SealedMobData.isSealed(this.mob) || SealedMobData.findOwner(this.mob) == null) {
            return false;
        }
        // 已经有有效目标时交给当前目标与原有攻击 AI，不每 tick 重新选
        LivingEntity current = this.mob.getTarget();
        if (current != null && current.isAlive() && SealedMobData.isAttackable(this.mob, current)) {
            return false;
        }
        AABB area = this.mob.getBoundingBox().inflate(Config.hostileRange);
        List<Mob> candidates = this.mob.level().getEntitiesOfClass(Mob.class, area,
                candidate -> candidate instanceof Enemy && SealedMobData.isAttackable(this.mob, candidate));
        Mob nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Mob candidate : candidates) {
            double distance = this.mob.distanceToSqr(candidate);
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = candidate;
            }
        }
        if (nearest == null) {
            return false;
        }
        this.victim = nearest;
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
