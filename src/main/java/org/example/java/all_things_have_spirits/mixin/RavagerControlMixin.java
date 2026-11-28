package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 合法主人进入原版 travelRidden 流程，取代 tick 末尾写输入的无效控制。 */
@Mixin(Mob.class)
public abstract class RavagerControlMixin {
    @Inject(method = "getControllingPassenger", at = @At("HEAD"), cancellable = true)
    private void ats$ownerControlsMount(CallbackInfoReturnable<LivingEntity> cir) {
        Player rider = SealedMountControl.rider((Mob) (Object) this);
        if (rider != null) {
            cir.setReturnValue(rider);
        }
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void ats$pauseAutonomousMovement(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        if (SealedMountControl.rider(mob) != null) {
            mob.getNavigation().stop();
            // 不永久修改 Goal flag / NoAI：下马后的下一次 serverAiStep 自动恢复。
            ci.cancel();
        }
    }
}
