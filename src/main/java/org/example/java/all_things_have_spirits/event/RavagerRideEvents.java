package org.example.java.all_things_have_spirits.event;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;
import org.example.java.all_things_have_spirits.item.AllSoulsWithinReachItem;
import org.example.java.all_things_have_spirits.item.CombItem;
import org.example.java.all_things_have_spirits.item.FeedItem;
import org.example.java.all_things_have_spirits.item.MountSelectorItem;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 右键自己的劫掠兽即可直接骑上去，不需要乘骑选择器。
 * <p>劫掠兽没有原版交互，所以走 Forge 的 {@link PlayerInteractEvent.EntityInteract} 抢先处理
 * （与 {@code MountSelectorEvents} / {@code FeedEvents} 同样的做法）。
 * 骑上之后：朝向与 WASD 由 {@code RavagerControlMixin} 接管，shift 下马由 {@code MountSelectorEvents}
 * 的 tick 兜底负责——所以这里必须写下 {@link MountSelectorItem#PLAYER_RIDING} 标记。</p>
 *
 * <p>手里拿着镇王印或乘骑选择器时不抢交互，保留它们各自的驯服 / 选中 / 解除语义。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class RavagerRideEvents {

    private RavagerRideEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof Mob mount) || !SealedMountControl.supports(mount)
                || !mount.isAlive() || player.isSpectator() || player.isShiftKeyDown()) {
            return;
        }
        // 只有合法主人可直接骑；野生 / 别人的坐骑保持原版行为。
        if (!SealedMountControl.isOwner(mount, player)) {
            return;
        }
        if (holdsDedicatedItem(player)) {
            return;
        }
        if (player.level().isClientSide()) {
            cancel(event, null);
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (player.isPassenger()) {
            cancel(event, Component.translatable(MountSelectorItem.MSG_PLAYER_ALREADY_RIDING));
            return;
        }
        if (!mount.getPassengers().isEmpty()) {
            cancel(event, Component.translatable(MountSelectorItem.MSG_SEAT_TAKEN, mount.getDisplayName()));
            return;
        }
        if (!player.startRiding(mount, true)) {
            cancel(event, Component.translatable(MountSelectorItem.MSG_CANNOT_RIDE, mount.getDisplayName()));
            return;
        }
        player.getPersistentData().putBoolean(MountSelectorItem.PLAYER_RIDING, true);
        player.displayClientMessage(
                Component.translatable(MountSelectorItem.MSG_PLAYER_MOUNTED, mount.getDisplayName()), true);
        MountSelectorItem.playEffects(serverPlayer.serverLevel(), mount, true);
        cancel(event, null);
    }

    /** 镇王印 / 乘骑选择器在主手或副手时都不抢交互。 */
    private static boolean holdsDedicatedItem(Player player) {
        return isDedicated(player.getMainHandItem()) || isDedicated(player.getOffhandItem());
    }

    private static boolean isDedicated(ItemStack stack) {
        return stack.getItem() instanceof TamingContractSealItem
                || stack.getItem() instanceof MountSelectorItem
                || stack.getItem() instanceof AllSoulsRingItem
                || stack.getItem() instanceof AllSoulsWithinReachItem
                || stack.getItem() instanceof CombItem
                || stack.getItem() instanceof FeedItem;
    }

    private static void cancel(PlayerInteractEvent.EntityInteract event, Component message) {
        if (message != null && event.getEntity() instanceof ServerPlayer player) {
            player.displayClientMessage(message, true);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
