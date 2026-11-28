package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Player;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ravager 自有控制乘客覆写不经过 Mob；已驯服个体只接受主人玩家控制。 */
@Mixin(Ravager.class)
public abstract class RavagerPassengerMixin {
    @Inject(method = "getControllingPassenger", at = @At("HEAD"), cancellable = true)
    private void ats$sealedOwnerOnly(CallbackInfoReturnable<LivingEntity> cir) {
        Ravager mob = (Ravager) (Object) this;
        boolean sealed = mob.level().isClientSide() ? SealOwnerNetwork.getClientOwner(mob.getId()) != null
                : SealedMobData.isSealed(mob);
        if (sealed && mob.getFirstPassenger() instanceof Player) {
            cir.setReturnValue(SealedMountControl.rider(mob));
        }
    }
}
