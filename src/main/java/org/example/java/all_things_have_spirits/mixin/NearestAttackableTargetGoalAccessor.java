package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 只为读 {@code targetType}：判断某个原版「最近目标」Goal 是不是以玩家为目标类型。
 * 用于给驯服生物移除这些 Goal（它们会占住 {@code Goal.Flag.TARGET}，让本模组自己的索敌 Goal 起不来）。
 */
@Mixin(NearestAttackableTargetGoal.class)
public interface NearestAttackableTargetGoalAccessor {

    @Accessor("targetType")
    Class<?> ats$targetType();
}
