package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 在原版骑乘物理入口读取玩家输入；旁观客户端不重复计算移动。 */
@Mixin(LivingEntity.class)
public abstract class SealedMountMovementMixin {
    @Shadow protected abstract void jumpFromGround();
    @Unique private int ats$mountJumpCooldown;

    @Inject(method = "getRiddenInput", at = @At("HEAD"), cancellable = true)
    private void ats$mountInput(Player player, Vec3 original, CallbackInfoReturnable<Vec3> cir) {
        if ((Object) this instanceof Mob mob && SealedMountControl.rider(mob) == player) {
            cir.setReturnValue(SealedMountControl.input(player));
        }
    }

    @Inject(method = "getRiddenSpeed", at = @At("HEAD"), cancellable = true)
    private void ats$mountSpeed(Player player, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof Mob mob && SealedMountControl.rider(mob) == player) {
            float multiplier = mob instanceof Ravager ? 1.3F : 1.0F;
            cir.setReturnValue((float) mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * multiplier);
        }
    }

    @Inject(method = "tickRidden", at = @At("HEAD"))
    private void ats$mountDirectionAndJump(Player player, Vec3 input, CallbackInfo ci) {
        if (!((Object) this instanceof Mob mob) || SealedMountControl.rider(mob) != player) {
            return;
        }
        float yaw = player.getYRot();
        mob.setYRot(yaw);
        mob.yRotO = yaw;
        mob.setXRot(player.getXRot() * 0.5F);
        mob.setYHeadRot(yaw);
        mob.yBodyRot = yaw;
        mob.yBodyRotO = yaw;
        if (ats$mountJumpCooldown > 0) {
            ats$mountJumpCooldown--;
        }
        if (SealedMountControl.isDemonicHorse(mob) && mob.isControlledByLocalInstance()
                && mob.onGround() && ats$mountJumpCooldown == 0
                && ((LivingEntityJumpAccessor) player).ats$isJumping()) {
            jumpFromGround();
            ats$mountJumpCooldown = 10;
        }
    }
}
