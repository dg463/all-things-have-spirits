package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 驯服的狼长成成年时，在脚下掉 1~2 个狼牙。 */
@Mixin(AgeableMob.class)
public abstract class AgeableMobMixin {

    @Inject(method = "ageBoundaryReached", at = @At("TAIL"))
    private void ats$dropWolfFangsOnGrowth(CallbackInfo ci) {
        AgeableMob mob = (AgeableMob) (Object) this;
        // 只在“幼年 -> 成年”这一侧触发；变成幼年（isBaby() 为 true）和客户端同步都跳过
        if (mob.level().isClientSide || mob.isBaby()) {
            return;
        }
        if (mob instanceof Wolf wolf && wolf.isTame()) {
            int count = 1 + mob.getRandom().nextInt(2);
            mob.spawnAtLocation(new ItemStack(All_things_have_spirits.WOLF_FANG.get(), count));
        }
    }
}
