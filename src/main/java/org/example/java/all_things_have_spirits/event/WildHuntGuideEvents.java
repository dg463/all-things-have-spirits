package org.example.java.all_things_have_spirits.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.guide.GuideEffects;
import org.example.java.all_things_have_spirits.ai.guide.WildHuntGuideEffects;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 狂野狩猎指南的事件层。
 * <ul>
 *   <li>{@link LivingEvent.LivingTickEvent}：每秒（默认 20 tick）把宠物的最大生命加成同步成主人指南里的种类数，
 *       指南被丢掉 / 收起来时自动清掉；</li>
 *   <li>{@link LivingDamageEvent}：宠物的伤害按种类数放大（近战、投射物、爆炸统一处理）。</li>
 * </ul>
 * <p>击杀记录在 {@link PetKillCreditEvents} 里写（那里已经解析好了「哪只宠物属于谁」）。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class WildHuntGuideEvents {
    /** 宠物加成刷新间隔（tick）。 */
    public static final int REFRESH_INTERVAL_TICKS = 20;

    private WildHuntGuideEvents() {
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            refresh(mob);
        }
    }

    /** 抽成静态方法，方便 GameTest 直接调用（不必等真实 tick）。 */
    public static void refresh(Mob mob) {
        if (mob == null || mob.level().isClientSide()) {
            return;
        }
        if (mob.tickCount % REFRESH_INTERVAL_TICKS != 0) {
            return;
        }
        if (!SealedMobData.isTamedMob(mob)) {
            return;
        }
        int types = 0;
        ServerPlayer owner = GuideEffects.onlineOwner(mob);
        if (owner != null) {
            types = WildHuntGuideEffects.huntedTypes(owner);
        }
        WildHuntGuideEffects.applyToPet(mob, types);
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        double multiplier = WildHuntGuideEffects.damageMultiplier(event.getSource(), event.getEntity());
        if (multiplier <= 1.0D) {
            return;
        }
        event.setAmount((float) (event.getAmount() * multiplier));
    }
}
