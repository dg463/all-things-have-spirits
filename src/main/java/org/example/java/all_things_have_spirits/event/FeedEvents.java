package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.FeedItem;

/**
 * 已驯服的狼 / 猫被右键时，原版 mobInteract 会优先执行「右键切换坐下」并返回 SUCCESS，
 * 导致 Item#interactLivingEntity 收不到这次交互。这里在 Forge 的 EntityInteract 事件里抢先喂饲料。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class FeedEvents {
    private FeedEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof FeedItem feedItem)) {
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target) || !FeedItem.canFeed(target)) {
            return;
        }
        InteractionResult result = feedItem.feed(stack, event.getEntity(), target);
        if (!result.consumesAction()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(result);
    }
}
