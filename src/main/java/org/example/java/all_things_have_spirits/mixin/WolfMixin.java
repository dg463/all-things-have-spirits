package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.animal.Wolf;

import org.example.java.all_things_have_spirits.frisbee.WolfFetchFrisbeeGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 给原版狗加一个“叼飞盘”目标。 */
@Mixin(Wolf.class)
public abstract class WolfMixin {

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void ats$addFetchFrisbeeGoal(CallbackInfo ci) {
        Wolf wolf = (Wolf) (Object) this;
        wolf.goalSelector.addGoal(2, new WolfFetchFrisbeeGoal(wolf));
    }
}
