package org.example.java.all_things_have_spirits.ai.seal;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;

import org.example.java.all_things_have_spirits.mixin.NearestAttackableTargetGoalAccessor;

/**
 * 给驯契生物注入「目标选择 + 跟随主人」的 AI；实际攻击/寻路仍由生物自身原版 AI 执行。
 * <p>坚守者是例外：原版 Warden 的目标 Goal 只做「怒气/感知玩家 → 自己索敌」，
 * 全部移除后只保留护主、协战、挨打还手三个目标，不再自己找生物打。</p>
 */
public final class SealedMobGoals {
    private SealedMobGoals() {
    }

    /** 幂等安装：读档、区块加载、驯服成功、戒指放出时都可以安全重复调用。 */
    public static void install(Mob mob) {
        if (mob.level().isClientSide || !SealedMobData.isSealed(mob)) {
            return;
        }
        if (org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat.isNativeOwnedMob(mob)) {
            // Clean only our legacy injected goals; leave all native Goety goals/commands intact.
            mob.goalSelector.removeAllGoals(goal -> goal instanceof SealedFollowOwnerGoal
                    || goal instanceof SealedWitchSupportGoal);
            mob.targetSelector.removeAllGoals(goal -> goal instanceof SealedProtectOwnerGoal
                    || goal instanceof SealedAttackOwnerTargetGoal || goal instanceof SealedAttackHostileGoal
                    || goal instanceof SealedRetaliateGoal);
            return;
        }
        // 老存档 / 戒指放出的生物也补一遍「不僵尸化、不加入袭击」
        SealedMobData.applyTamedPolicies(mob);
        // 原版宠物（狼/猫等）自带的跟随目标交给本模组接管，否则 WANDER 模式仍会被原版拉着走。
        if (mob instanceof TamableAnimal pet) {
            mob.goalSelector.removeAllGoals(goal -> goal instanceof FollowOwnerGoal);
            pet.setOrderedToSit(SealedMobData.getMode(mob) == SealedMobMode.STAY);
        }
        // 待命模式：高优先级占住 MOVE/LOOK，压住随机游荡与跟随。
        if (!(mob instanceof EnderDragon) && !hasGoal(mob.goalSelector, SealedStayGoal.class)) {
            mob.goalSelector.addGoal(0, new SealedStayGoal(mob));
        }
        boolean warden = mob instanceof Warden;
        if (warden) {
            // 原版坚守者只有 targetSelector 会自己索敌（怒气、感知玩家），清空后不会主动锁定任何人
            mob.targetSelector.removeAllGoals(goal -> true);
            SealedWardenTargeting.clear(mob);
        } else {
            removePlayerTargetGoals(mob);
        }
        // 按 Goal 类型分别幂等：老存档已经有目标 Goal，也要能补上跟随 Goal。
        if (!(mob instanceof EnderDragon) && !hasGoal(mob.goalSelector, SealedFollowOwnerGoal.class)) {
            mob.goalSelector.addGoal(5, new SealedFollowOwnerGoal(mob));
        }
        if (!hasGoal(mob.targetSelector, SealedProtectOwnerGoal.class)) {
            mob.targetSelector.addGoal(1, new SealedProtectOwnerGoal(mob));
        }
        if (!hasGoal(mob.targetSelector, SealedAttackOwnerTargetGoal.class)) {
            mob.targetSelector.addGoal(2, new SealedAttackOwnerTargetGoal(mob));
        }
        if (mob instanceof Witch && !hasGoal(mob.goalSelector, SealedWitchSupportGoal.class)) {
            // 女巫：向残血的主人/友军投治疗、恢复药水，自己着火时投抗火药水
            mob.goalSelector.addGoal(1, new SealedWitchSupportGoal(mob));
        }
        if (warden) {
            // 只有坚守者去掉主动索敌、改成「被打才还手」
            if (!hasGoal(mob.targetSelector, SealedRetaliateGoal.class)) {
                mob.targetSelector.addGoal(0, new SealedRetaliateGoal(mob));
            }
        } else if (!hasGoal(mob.targetSelector, SealedAttackHostileGoal.class)) {
            mob.targetSelector.addGoal(3, new SealedAttackHostileGoal(mob));
        }
    }

    /**
     * 移除「以玩家为目标类型」的原版目标 Goal。
     * <p>这些 Goal 会被 {@code TamingContractSealEvents#onChangeTarget} 拦掉赋值，目标一直是 null，
     * 但它们仍然处于运行状态并占着 {@link Goal.Flag#TARGET}，导致后加的 {@link SealedAttackHostileGoal}
     * 永远起不来——驯服的苦力怕因此没有目标、不膨胀也不会爆炸，其它敌对生物同理不主动打怪。</p>
     */
    private static void removePlayerTargetGoals(Mob mob) {
        mob.targetSelector.removeAllGoals(goal -> goal instanceof NearestAttackableTargetGoal<?> nearest
                && Player.class.isAssignableFrom(
                        ((NearestAttackableTargetGoalAccessor) (Object) nearest).ats$targetType()));
    }

    private static boolean hasGoal(GoalSelector selector, Class<? extends Goal> type) {
        for (WrappedGoal wrapped : selector.getAvailableGoals()) {
            if (type.isInstance(wrapped.getGoal())) {
                return true;
            }
        }
        return false;
    }
}
