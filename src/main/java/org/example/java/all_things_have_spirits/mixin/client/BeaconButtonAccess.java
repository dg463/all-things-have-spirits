package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 读取/替换原版效果按钮的效果（粉色界面单独把急迫/跳跃提升换成活力/健壮）。 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconPowerButton")
public interface BeaconButtonAccess {

    @Accessor("effect")
    MobEffect ats$getEffect();

    @Invoker("setEffect")
    void ats$setEffect(MobEffect effect);

    @Accessor("isPrimary")
    boolean ats$isPrimary();
}
