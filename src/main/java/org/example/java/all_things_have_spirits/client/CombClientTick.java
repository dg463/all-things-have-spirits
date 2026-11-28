package org.example.java.all_things_have_spirits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.network.CombNetwork;

/**
 * 客户端：右键生物只由客户端发包，不会调用物品的 interactLivingEntity，
 * 所以刷子动画要在客户端自己开始。冷却/归属都先判断，冷却期间完全静默。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, value = Dist.CLIENT)
public final class CombClientTick {

    private static final double MAX_DISTANCE_SQR = 16.0D;

    private CombClientTick() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        if (player.isUsingItem()) {
            return;
        }
        if (!minecraft.options.keyUse.isDown()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(All_things_have_spirits.COMB.get())) {
            return;
        }
        Entity picked = minecraft.crosshairPickEntity;
        if (!(picked instanceof LivingEntity target)) {
            return;
        }
        if (!(target instanceof OwnableEntity ownable) || !player.getUUID().equals(ownable.getOwnerUUID())) {
            return;
        }
        if (player.distanceToSqr(target) > MAX_DISTANCE_SQR) {
            return;
        }
        if (CombNetwork.isOnClientCooldown(target.getId(), minecraft.level.getGameTime())) {
            return;
        }
        CombNetwork.setClientTarget(target.getId());
        player.startUsingItem(InteractionHand.MAIN_HAND);
    }
}
