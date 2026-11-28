package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 玩家搭建的铁傀儡不攻击任何被驯服的生物（玩家自己的 + 别的玩家的）。
 * <p>原版铁傀儡靠 {@code NearestAttackableTargetGoal} 选目标，最终都会走 {@code Mob#setTarget}，
 * Forge 在那里发 {@link LivingChangeTargetEvent}，取消即可，不需要 mixin。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class GolemTargetingEvents {

    private GolemTargetingEvents() {
    }

    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof IronGolem)) {
            return;
        }
        LivingEntity target = event.getNewTarget();
        if (target == null || target == event.getEntity()) {
            return;
        }
        if (SealedMobData.isTamedMob(target)) {
            event.setCanceled(true);
        }
    }
}
