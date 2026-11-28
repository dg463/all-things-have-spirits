package org.example.java.all_things_have_spirits.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.lwjgl.glfw.GLFW;

/** 万灵归藏戒的按键：按住 X 打开轮盘。 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RingKeybinds {

    public static final String CATEGORY = "key.categories.all_things_have_spirits";

    public static final KeyMapping RING_WHEEL = new KeyMapping(
            "key.all_things_have_spirits.ring_wheel",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_X,
            CATEGORY);

    private RingKeybinds() {
    }

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(RING_WHEEL);
    }
}
