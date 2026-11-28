package org.example.java.all_things_have_spirits.item;

import net.minecraft.client.gui.screens.Screen;

/** 只在客户端加载：{@link WildHuntGuideItem} 的工具提示需要知道 Shift 是否按住。 */
public final class WildHuntGuideClient {
    private WildHuntGuideClient() {
    }

    public static boolean shiftDown() {
        return Screen.hasShiftDown();
    }
}
