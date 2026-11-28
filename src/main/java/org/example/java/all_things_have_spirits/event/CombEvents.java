package org.example.java.all_things_have_spirits.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.CombItem;
import org.example.java.all_things_have_spirits.network.CombNetwork;

import java.util.List;

/**
 * 梳子的服务端辅助逻辑：
 * 1. 抢在宠物原版 mobInteract（右键坐下 / 喂食）之前取消交互，否则拿着梳子右键自己的狗会先让它坐下；
 * 冷却中则完全静默（只把剩余冷却同步给客户端）。
 * 2. 定期把附近处于冷却中的宠物的剩余冷却同步给客户端，重登 / 换维度后也不会在冷却期误播动画。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class CombEvents {

    private static final double SYNC_RANGE = 16.0D;
    private static final int SYNC_INTERVAL = 20;

    private CombEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!event.getItemStack().is(All_things_have_spirits.COMB.get())) {
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target) || target instanceof Player) {
            return;
        }
        Player player = event.getEntity();
        if (!(target instanceof OwnableEntity ownable) || !player.getUUID().equals(ownable.getOwnerUUID())) {
            return;
        }
        // 取消原版交互：不让宠物因为右键而坐下，也不触发喂食
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player instanceof ServerPlayer serverPlayer) {
            long remaining = CombItem.remainingCooldown(target);
            if (remaining > 0L) {
                CombNetwork.send(serverPlayer, target.getId(), (int) Math.min(remaining, Integer.MAX_VALUE));
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % SYNC_INTERVAL != 0) {
            return;
        }
        List<LivingEntity> nearby = player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(SYNC_RANGE), entity -> entity instanceof OwnableEntity);
        for (LivingEntity pet : nearby) {
            long remaining = CombItem.remainingCooldown(pet);
            if (remaining > 0L) {
                CombNetwork.send(player, pet.getId(), (int) Math.min(remaining, Integer.MAX_VALUE));
            }
        }
    }
}
