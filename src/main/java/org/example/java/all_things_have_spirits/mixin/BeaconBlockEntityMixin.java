package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlockEntity;
import org.example.java.all_things_have_spirits.block.PinkBeaconEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 粉色宠物信标的效果结算与效果校验。
 * <ul>
 *     <li>{@code applyEffects}：粉色信标改由 {@link PinkBeaconEffects} 只给有主生物上效果；</li>
 *     <li>{@code getValidEffectById}：放行活力/健壮，避免读档/校验丢失。</li>
 * </ul>
 */
@Mixin(BeaconBlockEntity.class)
public abstract class BeaconBlockEntityMixin {

    @Inject(method = "applyEffects", at = @At("HEAD"), cancellable = true)
    private static void ats$applyToOwnedMobs(Level level, BlockPos pos, int beaconLevel,
                                             MobEffect primary, MobEffect secondary, CallbackInfo ci) {
        if (level.getBlockEntity(pos) instanceof PinkBeaconBlockEntity pink) {
            PinkBeaconEffects.applyOwnedMobEffects(level, pos, beaconLevel, pink.getSelectedEffects());
            ci.cancel();
        }
    }

    @Inject(method = "getValidEffectById", at = @At("RETURN"), cancellable = true)
    private static void ats$acceptPetBeaconEffects(int id, CallbackInfoReturnable<MobEffect> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        MobEffect vitality = All_things_have_spirits.VITALITY_EFFECT.get();
        MobEffect robust = All_things_have_spirits.ROBUST_EFFECT.get();
        if (id == BuiltInRegistries.MOB_EFFECT.getId(vitality)) {
            cir.setReturnValue(vitality);
        } else if (id == BuiltInRegistries.MOB_EFFECT.getId(robust)) {
            cir.setReturnValue(robust);
        }
    }
}
