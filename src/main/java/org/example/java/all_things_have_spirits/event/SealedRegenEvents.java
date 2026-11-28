package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 已驯服 / 有主的生物在「没有敌对目标」时缓慢回血（默认每 20 tick，也就是 1 秒，恢复 1 点）。
 * <p>
 * 数值全部来自 {@code [seal.regen]} 配置（{@code enabled} / {@code intervalTicks} / {@code amount}）；
 * 关闭或 {@code amount <= 0} 时完全不动。战斗中有敌对目标不回血。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class SealedRegenEvents {
    private SealedRegenEvents() {
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (event.getEntity() instanceof Mob mob) {
            regen(mob);
        }
    }

    /** 单个生物的回复判定；抽成静态方法，方便 GameTest 直接调用（不必等真实 tick）。 */
    public static void regen(Mob mob) {
        if (!Config.sealRegenEnabled || Config.sealRegenAmount <= 0.0D) {
            return;
        }
        if (mob.level().isClientSide()) {
            return;
        }
        int interval = Math.max(1, Config.sealRegenIntervalTicks);
        if (mob.tickCount % interval != 0) {
            return;
        }
        if (!SealedMobData.isTamedMob(mob)) {
            return;
        }
        if (mob.getHealth() >= mob.getMaxHealth()) {
            return;
        }
        // 有敌对目标时不回血。
        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive()) {
            return;
        }
        mob.heal((float) Config.sealRegenAmount);
    }
}