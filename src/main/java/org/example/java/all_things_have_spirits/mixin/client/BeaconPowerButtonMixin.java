package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import org.example.java.all_things_have_spirits.block.PinkBeaconEffects;
import org.example.java.all_things_have_spirits.client.PinkBeaconScreenAccess;
import org.example.java.all_things_have_spirits.client.PinkBeaconScreens;
import org.example.java.all_things_have_spirits.mixin.BeaconMenuAccessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 粉色信标满级时，点效果按钮不再走原版“只设置 primary/secondary”的逻辑，
 * 而是把效果塞进界面自己的 3 个待确认槽（点击即可在 2×2 面板里看到）。
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconPowerButton")
public abstract class BeaconPowerButtonMixin {

    @Shadow
    @Final
    private boolean isPrimary;

    @Shadow
    private MobEffect effect;

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void ats$collectPinkPick(CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        BeaconScreen screen = PinkBeaconScreens.current(minecraft);
        if (screen == null) {
            return;
        }
        BeaconMenu menu = screen.getMenu();
        if (menu == null) {
            return;
        }
        ContainerData data = ((BeaconMenuAccessor) (Object) menu).ats$getData();
        if (!PinkBeaconEffects.isPinkBeaconData(data.get(1)) || data.get(0) < 4) {
            return;
        }
        ci.cancel();
        if (!this.isPrimary || this.effect == null || this.effect == MobEffects.REGENERATION) {
            return;
        }
        ((PinkBeaconScreenAccess) (Object) screen).ats$addPendingPick(this.effect);
        // 让原版确定按钮的激活判断（hasPayment && primary != null）继续成立，并刷新按钮状态。
        ((BeaconScreenAccessor) screen).ats$setPrimary(this.effect);
        ((BeaconScreenAccessor) screen).ats$updateButtons();
    }
}
