package org.example.java.all_things_have_spirits.event;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.AllSoulsWithinReachItem;

/**
 * 万灵归咫尺的两个事件：
 * <ul>
 *   <li>右键绑定 / 潜行右键解绑：已驯服的狼 / 猫 / 马会被原版 mobInteract 抢先处理，所以在 EntityInteract 里抢先处理。</li>
 *   <li>手持发光：每 10 tick 给所有绑定宠物刷新 1 秒发光效果，并顺手缓存它们最后的位置。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class AllSoulsEvents {

    /** 1 秒发光，10 tick 刷新一次，中间不会断。 */
    private static final int GLOW_DURATION = 20;
    private static final int GLOW_INTERVAL = 10;
    private static final double POSITION_CACHE_DISTANCE_SQR = 16.0D;

    private AllSoulsEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof AllSoulsWithinReachItem item)) {
            return;
        }
        if (event.getEntity().level().isClientSide) {
            return;
        }
        if (!(event.getTarget() instanceof LivingEntity target)) {
            return;
        }
        InteractionResult result = item.bind(stack, event.getEntity(), target);
        if (!result.consumesAction()) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player.level().isClientSide || player.tickCount % GLOW_INTERVAL != 0) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        ItemStack stack = heldItem(player);
        if (!(stack.getItem() instanceof AllSoulsWithinReachItem)) {
            return;
        }
        List<AllSoulsWithinReachItem.BoundPet> pets = AllSoulsWithinReachItem.getBoundPets(stack);
        if (pets.isEmpty()) {
            return;
        }
        for (AllSoulsWithinReachItem.BoundPet pet : pets) {
            Entity entity = serverPlayer.serverLevel().getEntity(pet.id());
            if (!(entity instanceof LivingEntity living) || !living.isAlive()) {
                continue;
            }
            living.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_DURATION, 0, true, false, false));
            BlockPos current = living.blockPosition();
            if (current.distSqr(pet.pos()) >= POSITION_CACHE_DISTANCE_SQR) {
                AllSoulsWithinReachItem.updatePosition(stack, pet.id(), current);
            }
        }
    }

    private static ItemStack heldItem(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof AllSoulsWithinReachItem) {
            return main;
        }
        return player.getOffhandItem();
    }
}
