package org.example.java.all_things_have_spirits.mixin;

import java.util.UUID;

import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;

/**
 * 马 / 驴 / 骡的 {@code getOwnerUUID()} 读私有字段 {@code owner}，不参与实体数据同步，
 * 客户端永远是 null。这里在返回空时回退到 {@link SealOwnerNetwork} 的客户端缓存，
 * 好让驯契马在好感度放大镜 / 梳子判定里也能被认成「自己的生物」。
 * <p>
 * 服务端不受影响：驯服时已经写了原版 {@code setTamed / setOwnerUUID}，本方法的返回值本来就不为空。
 */
@Mixin(AbstractHorse.class)
public abstract class AbstractHorseOwnerSyncMixin {
    @Inject(method = "getOwnerUUID", at = @At("RETURN"), cancellable = true)
    private void ats$fallbackSealOwner(CallbackInfoReturnable<UUID> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        UUID sealOwner = SealOwnerNetwork.getClientOwner(((Mob) (Object) this).getId());
        if (sealOwner != null) {
            cir.setReturnValue(sealOwner);
        }
    }
}
