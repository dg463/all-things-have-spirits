package org.example.java.all_things_have_spirits.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.attribute.FavorAttributes;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 好感度来源：
 * 1. 宠物（主人是玩家、且当前生物不是玩家）击杀其他生物：+2~3；
 * 2. 玩家喂自己的宠物吃东西（物品确实被消耗）：+4~6。原版喂食逻辑不拦截。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class FavorGainEvents {

    private static final Map<UUID, PendingFeed> PENDING_FEEDS = new ConcurrentHashMap<>();

    private FavorGainEvents() {
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof LivingEntity killer) || killer instanceof Player) {
            return;
        }
        if (!(killer instanceof OwnableEntity ownable) || ownable.getOwnerUUID() == null) {
            return;
        }
        FavorAttributes.addFavor(killer, 2 + killer.level().getRandom().nextInt(2));
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof LivingEntity target) || target instanceof Player) {
            return;
        }
        if (!isOwnedBy(target, player)) {
            return;
        }
        ItemStack stack = player.getItemInHand(event.getHand());
        if (stack.isEmpty()) {
            return;
        }
        PENDING_FEEDS.put(player.getUUID(),
                new PendingFeed(target.getId(), event.getHand(), stack.getCount(), player.getAbilities().instabuild));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player)) {
            return;
        }
        PendingFeed pending = PENDING_FEEDS.remove(player.getUUID());
        if (pending == null) {
            return;
        }
        Entity entity = player.level().getEntity(pending.entityId());
        if (!(entity instanceof LivingEntity target) || !isOwnedBy(target, player)) {
            return;
        }
        ItemStack stack = player.getItemInHand(pending.hand());
        boolean eaten = stack.getCount() < pending.countBefore();
        if (!eaten && pending.instabuild) {
            eaten = target instanceof Animal animal && animal.isFood(stack);
        }
        if (eaten) {
            FavorAttributes.addFavor(target, 4 + player.getRandom().nextInt(3));
        }
    }

    private static boolean isOwnedBy(Entity entity, Player player) {
        return entity instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID());
    }

    private record PendingFeed(int entityId, InteractionHand hand, int countBefore, boolean instabuild) {
    }
}
