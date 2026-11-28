package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import org.example.java.all_things_have_spirits.pet.PetRecall;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 宠物“跟随模式”下走丢时，原版 {@link FollowOwnerGoal#teleportToOwner()} 会把它传送到玩家身边；
 * 这里改成优先传送到粉色宠物信标旁边（找不到信标时保持原版）。
 */
@Mixin(FollowOwnerGoal.class)
public abstract class FollowOwnerGoalMixin {

    @Shadow
    @Final
    private TamableAnimal tamable;

    @Shadow
    private LivingEntity owner;

    @Inject(method = "teleportToOwner", at = @At("HEAD"), cancellable = true)
    private void ats$recallToPetBeacon(CallbackInfo ci) {
        if (PetRecall.tryTeleportToBeacon(this.tamable, this.owner)) {
            ci.cancel();
        }
    }
}
