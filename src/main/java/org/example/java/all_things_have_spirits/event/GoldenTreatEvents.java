package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.GoldenTreatItem;

/**
 * 已驯服且主人是自己的狼 / 猫，原版 mobInteract 会优先执行「右键切换坐下」并返回 SUCCESS，
 * 导致 Item#interactLivingEntity 永远收不到这次交互（金骨头喂不了自己的狗就是这个原因）。
 * 在 Forge 的 EntityInteract 事件里抢先处理：命中我们的物品就直接喂食并取消原版交互。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class GoldenTreatEvents {
    private GoldenTreatEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof GoldenTreatItem treat)) {
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target) || !treat.canFeed(target)) {
            return;
        }
        InteractionResult result = treat.feed(stack, event.getEntity(), target);
        if (!result.consumesAction()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(result);
    }
}
