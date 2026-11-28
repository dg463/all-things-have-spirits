package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家骑普通生物时坐到生物身上：1.20.1 的 {@code Entity#getPassengersRidingOffset()} 默认是 0，
 * 玩家会站在生物脚底、模型穿模；这里只对「没有座位偏移的 Mob」把乘客放到生物顶部。
 * 马/猪/船等原版坐骑有自己的偏移（或不是 Mob），行为保持不变。
 */
@Mixin(Entity.class)
public abstract class PlayerRidePositionMixin {

    @Inject(method = "positionRider", at = @At("HEAD"), cancellable = true)
    private void ats$seatPlayerOnMobTop(Entity passenger, CallbackInfo ci) {
        if (!(passenger instanceof Player)) {
            return;
        }
        if (!(((Object) this) instanceof Mob mob)) {
            return;
        }
        if (mob.getPassengersRidingOffset() != 0.0D || !mob.getPassengers().contains(passenger)) {
            return;
        }
        passenger.setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.85D, mob.getZ());
        ci.cancel();
    }
}
