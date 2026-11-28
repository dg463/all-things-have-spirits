package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import org.example.java.all_things_have_spirits.block.PinkBeaconEffects;
import org.example.java.all_things_have_spirits.client.PinkBeaconScreenAccess;
import org.example.java.all_things_have_spirits.client.PinkBeaconScreens;
import org.example.java.all_things_have_spirits.mixin.BeaconMenuAccessor;
import org.example.java.all_things_have_spirits.network.ModNetwork;
import org.example.java.all_things_have_spirits.network.PinkBeaconSelectPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 粉色信标满级时，原版确定按钮发送的包只能带 2 个效果；
 * 这里改成先发我们的 3 选择包，再关闭界面（与原版确定的收尾一致）。
 */
@Mixin(targets = "net.minecraft.client.gui.screens.inventory.BeaconScreen$BeaconConfirmButton")
public abstract class BeaconConfirmButtonMixin {

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void ats$commitPinkPicks(CallbackInfo ci) {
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
        PinkBeaconScreenAccess access = (PinkBeaconScreenAccess) (Object) screen;
        if (!access.ats$hasPendingPicks() || minecraft.getConnection() == null) {
            return;
        }
        MobEffect[] pending = access.ats$getPendingPicks();
        int[] ids = new int[pending.length];
        for (int i = 0; i < pending.length; i++) {
            MobEffect effect = pending[i];
            ids[i] = effect == null ? -1 : BuiltInRegistries.MOB_EFFECT.getId(effect);
        }
        ModNetwork.INSTANCE.sendToServer(new PinkBeaconSelectPacket(menu.containerId, ids));
        if (minecraft.player != null) {
            minecraft.player.closeContainer();
        }
    }
}
