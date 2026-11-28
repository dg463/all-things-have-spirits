package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * 驯契生物的「当前目标」桥。
 * <p>坚守者的目标存在 Brain 的 ATTACK_TARGET 记忆里，不走 Mob#setTarget 字段，也不经过
 * Forge 的 LivingChangeTargetEvent；猪灵 / 猪灵蛮兵同理，但它们还要求同时写怒气记忆，
 * 具体委托给 {@link SealedBrainTargeting}。这里集中处理写入、清除与坚守者的允许范围。</p>
 */
public final class SealedWardenTargeting {
    /** 还手时给攻击者加的怒气，保证 Brain 的攻击行为能真正启动。 */

    private SealedWardenTargeting() {
    }

    /** 让生物攻击 victim；坚守者写 Brain 记忆并加怒气，猪灵/蛮兵同步 Brain，其他生物走原版 setTarget。 */
    public static void apply(Mob mob, @Nullable LivingEntity victim) {
        if (victim == null) {
            clear(mob);
            return;
        }
        if (mob instanceof Warden warden) {
            warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, victim);
            warden.increaseAngerAt(victim, Config.wardenRetaliateAnger, true);
        } else if (SealedBrainTargeting.isBrainDriven(mob)) {
            SealedBrainTargeting.apply(mob, victim);
        } else {
            mob.setTarget(victim);
        }
    }

    /** 当前攻击目标；坚守者/猪灵读取 Brain，而不是 Mob 的普通目标字段。 */
    @Nullable
    public static LivingEntity currentTarget(Mob mob) {
        if (mob instanceof Warden warden) {
            return warden.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        }
        if (SealedBrainTargeting.isBrainDriven(mob)) {
            return SealedBrainTargeting.currentTarget(mob);
        }
        return mob.getTarget();
    }

    /** 清掉当前目标。 */
    public static void clear(Mob mob) {
        if (mob instanceof Warden warden) {
            warden.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        } else if (SealedBrainTargeting.isBrainDriven(mob)) {
            SealedBrainTargeting.clear(mob);
        } else {
            mob.setTarget(null);
        }
    }

    /**
     * 已驯契坚守者允许把谁当目标：只允许「打它的生物」「主人正在打 / 打过的生物」「正在攻击主人的生物」。
     * 原版怒气与振动索敌都要经过 canTargetEntity，不在名单里的（包括主人和其他驯契生物）一律拒绝。
     */
    public static boolean mayTarget(Warden warden, @Nullable Entity entity) {
        if (!(entity instanceof LivingEntity target) || !SealedMobData.isAttackable(warden, target)) {
            return false;
        }
        if (target == warden.getLastHurtByMob()) {
            return true;
        }
        ServerPlayer owner = SealedMobData.findOwner(warden);
        if (owner == null) {
            return false;
        }
        if (target == owner.getLastHurtMob()) {
            return true;
        }
        return target instanceof Mob other && other.getTarget() == owner;
    }
}
