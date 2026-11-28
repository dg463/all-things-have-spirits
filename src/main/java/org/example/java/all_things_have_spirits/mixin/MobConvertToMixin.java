package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.example.java.all_things_have_spirits.ai.seal.ConversionInheritance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 生物转换后继承驯服主人。
 * <p>{@code Mob#convertTo} 是村民被感染、僵尸变溺尸、僵尸村民被治愈、猪灵/疣猪兽僵尸化等
 * 所有转换的公共出口，而且它不发 Forge 的 {@code LivingConversionEvent}，所以在 RETURN 处
 * 拿到新生物再把主人标签与驯契 AI 补上。不修改任何原版方法体。</p>
 */
@Mixin(Mob.class)
public abstract class MobConvertToMixin {

    @Inject(method = "convertTo", at = @At("RETURN"))
    private void ats$inheritOwnerOnConversion(EntityType<?> type, boolean keepPassengers,
            CallbackInfoReturnable<Mob> cir) {
        ConversionInheritance.inherit((Mob) (Object) this, cir.getReturnValue());
    }
}
