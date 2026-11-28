package org.example.java.all_things_have_spirits.horseshoe;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 手持马掌右键自己已驯服的马：直接把马掌装进马掌槽。
 * 槽里已有同种马掌时不拦截，交还原本的交互（普通右键可以上马）；
 * 槽里是别的材质就替换，换下来的优先塞回背包，塞不下掉在脚边；创造模式不消耗手上的马掌。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class HorseshoeInteraction {
    private HorseshoeInteraction() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack held = event.getItemStack();
        if (!(held.getItem() instanceof HorseshoeItem) || !(event.getTarget() instanceof AbstractHorse horse)
                || !(horse instanceof HorseshoeCarrier carrier)) {
            return;
        }
        // 槽里已经是同一种马掌：不拦截，交还原版（可以正常上马）
        ItemStack worn = carrier.getSyncedHorseshoe();
        if (!worn.isEmpty() && worn.getItem() == held.getItem()) {
            return;
        }
        Player player = event.getEntity();
        // 需要换/装马掌：客户端也取消，避免原版把这次右键当成“骑上去”
        event.setCanceled(true);
        if (event.getLevel().isClientSide() || player.level().isClientSide()) {
            return;
        }
        if (!horse.isTamed()) {
            sendActionBar(player, "message.all_things_have_spirits.horseshoe.not_tamed");
            return;
        }
        if (!player.getUUID().equals(horse.getOwnerUUID())) {
            sendActionBar(player, "message.all_things_have_spirits.horseshoe.not_owner");
            return;
        }
        ItemStack replaced = equip(carrier.getHorseshoeContainer(), held, player.getAbilities().instabuild);
        if (!replaced.isEmpty() && !player.getInventory().add(replaced)) {
            player.drop(replaced, false);
        }
        player.swing(event.getHand());
        player.level().playSound(null, horse.getX(), horse.getY(), horse.getZ(), SoundEvents.ARMOR_EQUIP_GENERIC,
                SoundSource.NEUTRAL, 1.0F, 1.0F);
    }

    /**
     * 纯槽位逻辑：把手上一枚马掌放进槽位，返回被换下来的旧马掌（可能是空）。
     * 创造模式不扣手上的物品。
     */
    public static ItemStack equip(SimpleContainer container, ItemStack held, boolean creative) {
        ItemStack replaced = container.getItem(0);
        if (creative) {
            container.setItem(0, held.copyWithCount(1));
        } else {
            container.setItem(0, held.split(1));
        }
        return replaced;
    }

    private static void sendActionBar(Player player, String translationKey) {
        player.displayClientMessage(Component.translatable(translationKey).withStyle(ChatFormatting.RED), true);
    }
}
