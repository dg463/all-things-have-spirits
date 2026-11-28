package org.example.java.all_things_have_spirits.event;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

/**
 * 万灵归藏戒的服务端行为（收纳入口在 {@link AllSoulsRingItem#onLeftClickEntity}）：
 * <ul>
 *   <li>长按右键 → 全部放出：每 {@value AllSoulsRingItem#RELEASE_INTERVAL} tick 放出一只。</li>
 *   <li>每秒结算收容生物恢复；玩家退出时清理放出队列。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class AllSoulsRingEvents {

    /** 正在依次放出全部宠物的玩家队列。 */
    private static final Map<UUID, ReleaseQueue> QUEUES = new HashMap<>();

    private static final class ReleaseQueue {
        private final Deque<UUID> ids = new ArrayDeque<>();
        private int cooldown;
    }

    private AllSoulsRingEvents() {
    }

    public static boolean isReleasing(Player player) {
        return QUEUES.containsKey(player.getUUID());
    }

    /** 长按右键触发：把当前收容顺序排进队列，之后每 4 tick 放出一只。 */
    public static void startReleaseAll(ServerPlayer player, ItemStack stack) {
        if (QUEUES.containsKey(player.getUUID())) {
            return;
        }
        List<AllSoulsRingItem.StoredPet> stored = AllSoulsRingItem.getStored(stack);
        if (stored.isEmpty()) {
            return;
        }
        ReleaseQueue queue = new ReleaseQueue();
        for (AllSoulsRingItem.StoredPet pet : stored) {
            queue.ids.add(pet.entryId());
        }
        queue.cooldown = 0;
        QUEUES.put(player.getUUID(), queue);
        player.displayClientMessage(
                Component.translatable(AllSoulsRingItem.MSG_RELEASE_ALL, stored.size()), true);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        // 每秒给物品栏里所有万灵归藏戒中的收容生物回一次血
        if (player.tickCount % 20 == 0) {
            healRings(player);
        }
        ReleaseQueue queue = QUEUES.get(player.getUUID());
        if (queue == null) {
            return;
        }
        if (queue.cooldown > 0) {
            queue.cooldown--;
            return;
        }
        ItemStack stack = ringStack(player);
        if (stack.isEmpty() || !(stack.getItem() instanceof AllSoulsRingItem ring)) {
            QUEUES.remove(player.getUUID());
            return;
        }
        UUID next = queue.ids.poll();
        if (next == null) {
            QUEUES.remove(player.getUUID());
            return;
        }
        AllSoulsRingItem.StoredPet pet = AllSoulsRingItem.findById(stack, next);
        if (pet == null) {
            // 已经被单独放出/移出，继续下一只
            return;
        }
        int variant = queue.ids.size();
        if (ring.spawnFromPet(serverPlayer, pet, variant)) {
            AllSoulsRingItem.removeById(stack, next);
        }
        queue.cooldown = AllSoulsRingItem.RELEASE_INTERVAL;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        QUEUES.remove(event.getEntity().getUUID());
    }

    /** 每秒结算一次所有戒指的收容生物恢复（主物品栏 + 副手）。 */
    private static void healRings(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof AllSoulsRingItem) {
                AllSoulsRingItem.healStored(stack);
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (stack.getItem() instanceof AllSoulsRingItem) {
                AllSoulsRingItem.healStored(stack);
            }
        }
    }

    private static ItemStack ringStack(Player player) {
        if (player.getMainHandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getOffhandItem();
        }
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof AllSoulsRingItem) {
                return stack;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (stack.getItem() instanceof AllSoulsRingItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }
}
