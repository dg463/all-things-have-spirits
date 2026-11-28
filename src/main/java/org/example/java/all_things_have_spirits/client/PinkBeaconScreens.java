package org.example.java.all_things_have_spirits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;

/** 取当前打开的信标界面：正常情况就是 Screen 本身，包装界面通过 {@link PinkBeaconScreenHolder} 暴露。 */
public final class PinkBeaconScreens {

    private PinkBeaconScreens() {
    }

    public static BeaconScreen current(Minecraft minecraft) {
        Screen screen = minecraft.screen;
        if (screen instanceof BeaconScreen beacon) {
            return beacon;
        }
        if (screen instanceof PinkBeaconScreenHolder holder) {
            return holder.ats$getBeaconScreen();
        }
        return null;
    }
}
