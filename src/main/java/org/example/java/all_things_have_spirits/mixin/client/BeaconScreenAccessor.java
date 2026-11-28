package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.world.effect.MobEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** 粉色界面点选时同步原版的 primary 字段，让原版确定按钮的激活条件（hasPayment && primary != null）成立。 */
@Mixin(BeaconScreen.class)
public interface BeaconScreenAccessor {

    @Accessor("primary")
    void ats$setPrimary(MobEffect effect);

    /** 点选后重建按钮，让原版确定按钮重新计算激活状态，并让换表/隐藏逻辑重新生效。 */
    @Invoker("updateButtons")
    void ats$updateButtons();
}
