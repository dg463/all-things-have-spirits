package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.Mob;
import org.example.java.all_things_have_spirits.ai.seal.SummonOwnerLinker;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 保留整个 Mob.tick 内的阶段转换来源，包括 baseTick 先 discard 再生成子体的路径。 */
@Mixin(Mob.class)
public abstract class MobTickSourceMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void ats$beginSpawnSource(CallbackInfo ci) {
        SummonOwnerLinker.beginMobTick((Mob) (Object) this);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void ats$endSpawnSource(CallbackInfo ci) {
        Mob mob = (Mob) (Object) this;
        SummonOwnerLinker.endMobTick(mob);
        SealedMobData.clearFriendlyAggression(mob);
    }
}
