package org.example.java.all_things_have_spirits.mixin;

import java.util.Optional;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 原版 {@code BeaconMenu#stillValid} 硬编码检查方块是不是 {@code Blocks.BEACON}，
 * 这里补一条“位置上是粉色信标也算有效”。
 * <p>另外：满级时生命恢复是固定附带的，点它不应该扣付款物品，所以直接取消。</p>
 */
@Mixin(BeaconMenu.class)
public abstract class BeaconMenuMixin {

    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void ats$acceptPinkBeacon(Player player, CallbackInfoReturnable<Boolean> cir) {
        boolean valid = this.access.evaluate((level, pos) ->
                level.getBlockState(pos).is(All_things_have_spirits.PINK_BEACON_BLOCK.get())
                        && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D,
                true);
        if (valid) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "updateEffects", at = @At("HEAD"), cancellable = true)
    private void ats$skipFixedRegeneration(Optional<MobEffect> primary, Optional<MobEffect> secondary,
                                           CallbackInfo ci) {
        if (primary.isPresent()) {
            return;
        }
        if (secondary.isEmpty() || secondary.get() != MobEffects.REGENERATION) {
            return;
        }
        boolean pink = this.access.evaluate((level, pos) ->
                level.getBlockEntity(pos) instanceof PinkBeaconBlockEntity, false);
        if (pink) {
            ci.cancel();
        }
    }
}
