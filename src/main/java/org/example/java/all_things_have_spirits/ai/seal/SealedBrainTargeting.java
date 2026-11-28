package org.example.java.all_things_have_spirits.ai.seal;

import javax.annotation.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.schedule.Activity;

/**
 * 猪灵 / 猪灵蛮兵的「当前目标」桥接。
 * <p>这两类生物是 Brain 驱动：攻击行为（{@code MeleeAttack} / {@code CrossbowAttack}）只读
 * {@link MemoryModuleType#ATTACK_TARGET}，不读 {@code Mob#target} 字段，所以给它们
 * {@code setTarget} 不会产生任何攻击。它们的 FIGHT activity 又以
 * {@code StopAttackingIfTargetInvalid} 开头，谓词是「目标不是自己最近合法目标就停止」；
 * 而 {@code isNearestValidAttackTarget} 会优先看 {@link MemoryModuleType#ANGRY_AT}。
 * 因此桥接必须同时写 {@code ATTACK_TARGET} 与 {@code ANGRY_AT}，否则记忆每 tick 被清掉，
 * {@code MeleeAttack} 永远轮不到。</p>
 * <p>同步点放在目标 Goal 的 {@code tick()}：{@code Mob#serverAiStep} 先 tick 目标选择器、
 * 再调用 {@code customServerAiStep()}（Brain tick），所以这里写下的记忆和 activity 会在同 tick
 * 的 Brain tick 之前生效，不需要额外 Mixin。</p>
 */
public final class SealedBrainTargeting {
    /** 怒气记忆的存活时间；每次同步都会刷新，Goal 停止后靠它自然过期兜底。 */
    private static final long ANGER_TTL_TICKS = 100L;

    private SealedBrainTargeting() {
    }

    /** 只桥接已确认的猪灵与猪灵蛮兵，避免影响坚守者或第三方 Brain 生物。 */
    public static boolean isBrainDriven(Mob mob) {
        return mob instanceof Piglin || mob instanceof PiglinBrute;
    }

    /** 直接把目标写进 Brain；{@code mob.setTarget} 存的是字段，猪灵的 {@code getTarget} 只读 Brain。 */
    public static void apply(Mob mob, LivingEntity victim) {
        if (!isBrainDriven(mob)) {
            mob.setTarget(victim);
            return;
        }
        write(mob, victim);
        mob.setTarget(victim);
    }

    /** 把 {@code mob.getTarget()} 镜像到 Brain；目标无效时清掉之前的记忆。 */
    public static void sync(Mob mob) {
        if (!isBrainDriven(mob) || !SealedMobData.isSealed(mob)) {
            return;
        }
        Brain<?> brain = brain(mob);
        LivingEntity target = mob.getTarget();
        if (target == null || !SealedMobData.isAttackable(mob, target)) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            brain.eraseMemory(MemoryModuleType.ANGRY_AT);
            return;
        }
        write(mob, target);
    }

    private static void write(Mob mob, LivingEntity target) {
        Brain<?> brain = brain(mob);
        brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
        brain.setMemoryWithExpiry(MemoryModuleType.ANGRY_AT, target.getUUID(), ANGER_TTL_TICKS);
        brain.setActiveActivityIfPossible(Activity.FIGHT);
    }

    /** 清掉 Brain 里的目标与怒气，并同步清理 {@code Mob#target}。 */
    public static void clear(Mob mob) {
        if (!isBrainDriven(mob)) {
            return;
        }
        Brain<?> brain = brain(mob);
        brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        brain.eraseMemory(MemoryModuleType.ANGRY_AT);
        // AbstractPiglin#getTarget 只读 Brain，字段可能仍是旧值；这里一并清掉。
        mob.setTarget(null);
    }

    /** 当前目标：Brain 记忆优先，退化到 {@code Mob#target}。 */
    @Nullable
    public static LivingEntity currentTarget(Mob mob) {
        if (!isBrainDriven(mob)) {
            return mob.getTarget();
        }
        return brain(mob).getMemory(MemoryModuleType.ATTACK_TARGET).orElseGet(mob::getTarget);
    }

    private static Brain<?> brain(Mob mob) {
        return mob instanceof Piglin piglin ? piglin.getBrain() : ((PiglinBrute) mob).getBrain();
    }
}