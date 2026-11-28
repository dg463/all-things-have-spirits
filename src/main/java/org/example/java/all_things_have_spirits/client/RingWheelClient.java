package org.example.java.all_things_have_spirits.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

/** 客户端：按住 X 打开万灵归藏戒轮盘，松开 X 提交选中格。 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, value = Dist.CLIENT)
public final class RingWheelClient {

    /** 只有 X 松开过才允许再次打开，避免按住 X 时被反复开关（看起来就是闪）。 */
    private static boolean armed = true;
    /** 关闭后的重开冷却（tick），彻底杜绝“开→关→开”的同帧抖动。 */
    private static int reopenCooldown;

    private RingWheelClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (reopenCooldown > 0) {
            reopenCooldown--;
        }
        if (minecraft.player == null || minecraft.level == null) {
            return;
        }
        boolean down = isWheelKeyDown(minecraft);
        if (!down) {
            armed = true;
        }
        if (minecraft.screen instanceof RingWheelScreen wheel) {
            if (!down) {
                wheel.commitAndClose();
                reopenCooldown = 8;
            }
            return;
        }
        if (minecraft.screen != null || !down || !armed || reopenCooldown > 0) {
            return;
        }
        ItemStack stack = heldRing(minecraft.player);
        if (stack.isEmpty() || AllSoulsRingItem.getStored(stack).isEmpty()) {
            return;
        }
        armed = false;
        minecraft.setScreen(new RingWheelScreen(stack));
    }

    /**
     * 读 GLFW 的物理按键状态，而不是 {@link KeyMapping#isDown()}：打开界面时原版会
     * {@code KeyMapping.releaseAll()}，映射状态会变 false，用它判断就会“开→立刻关→再开”地闪。
     */
    private static boolean isWheelKeyDown(Minecraft minecraft) {
        InputConstants.Key key = RingKeybinds.RING_WHEEL.getKey();
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(minecraft.getWindow().getWindow(), key.getValue());
        }
        return RingKeybinds.RING_WHEEL.isDown();
    }

    public static ItemStack heldRing(Player player) {
        if (player.getMainHandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }
}
