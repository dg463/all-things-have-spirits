package org.example.java.all_things_have_spirits.event;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.MountSelectorItem;

/**
 * 已驯服的狼 / 猫 / 马被右键时，原版 mobInteract 会抢在 Item#interactLivingEntity 之前
 * （狼猫切换坐下、马直接让玩家骑上去），所以选择器在 EntityInteract 里抢先处理并取消原版交互。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class MountSelectorEvents {
    private MountSelectorEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof MountSelectorItem item)) {
            return;
        }
        if (!(event.getTarget() instanceof Mob mob)) {
            return;
        }
        Player player = event.getEntity();
        if (player.level().isClientSide) {
            // 客户端只取消原版预测，状态全部由服务端决定
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        InteractionResult result = item.handleInteraction(stack, player, mob);
        if (result.consumesAction()) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    /**
     * 下马兜底：原版只有 Vehicle（马/船/矿车）会在潜行时收到 STOP_RIDING，
     * 玩家骑普通生物时按 shift 不一定能下来，这里按 shift 主动放人。
     */
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) {
            return;
        }
        if (!player.getPersistentData().getBoolean(MountSelectorItem.PLAYER_RIDING)) {
            return;
        }
        if (!player.isPassenger()) {
            player.getPersistentData().remove(MountSelectorItem.PLAYER_RIDING);
            return;
        }
        if (!player.isShiftKeyDown()) {
            return;
        }
        Entity vehicle = player.getVehicle();
        player.stopRiding();
        player.getPersistentData().remove(MountSelectorItem.PLAYER_RIDING);
        if (vehicle != null) {
            player.displayClientMessage(
                    Component.translatable(MountSelectorItem.MSG_PLAYER_DISMOUNTED, vehicle.getDisplayName()), true);
        }
    }
}
