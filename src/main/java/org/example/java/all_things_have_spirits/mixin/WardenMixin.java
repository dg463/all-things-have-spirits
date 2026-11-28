package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedWardenTargeting;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 坚守者的索敌走 Brain（怒气 / 振动），不触发 LivingChangeTargetEvent，也不经过 Mob#setTarget。
 * 这里在 canTargetEntity 入口把已驯契坚守者的目标范围收窄到「还手 / 主人目标 / 攻击主人的生物」。
 */
@Mixin(Warden.class)
public abstract class WardenMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void ats$restrictSealedTargeting(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        Warden warden = (Warden) (Object) this;
        if (SealedMobData.isSealed(warden)) {
            callback.setReturnValue(SealedWardenTargeting.mayTarget(warden, entity));
        }
    }
}
