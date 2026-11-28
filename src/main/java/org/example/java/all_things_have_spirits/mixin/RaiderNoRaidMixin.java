package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 已驯服的灾厄村民不再加入袭击：袭击招募时会调用 {@link Raider#canJoinRaid()}。 */
@Mixin(Raider.class)
public abstract class RaiderNoRaidMixin {

    @Inject(method = "canJoinRaid", at = @At("HEAD"), cancellable = true)
    private void ats$blockRaidForSealed(CallbackInfoReturnable<Boolean> cir) {
        if (SealedMobData.isSealed((Mob) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
