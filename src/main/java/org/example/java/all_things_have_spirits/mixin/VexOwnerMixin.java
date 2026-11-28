package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 被驯服的唤魔者召唤出的恼鬼，在写入原版主人之后补一份「玩家封印」标记：
 * 原版 Vex 的主人字段只能是 Mob，玩家的归属用本模组的封印数据表达，
 * 这样恼鬼不会攻击玩家与其它已驯服生物，并计入玩家的驯服生物集合。
 */
@Mixin(Vex.class)
public abstract class VexOwnerMixin {

    @Inject(method = "setOwner", at = @At("TAIL"))
    private void ats$sealSummonedVex(Mob owner, CallbackInfo ci) {
        if (!(owner instanceof Evoker evoker) || evoker.level().isClientSide) {
            return;
        }
        ServerPlayer player = SealedMobData.findOwner(evoker);
        if (player == null) {
            return;
        }
        SealedMobData.setOwner((Vex) (Object) this, player);
    }
}
