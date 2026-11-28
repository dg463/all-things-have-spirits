package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.guide.GuideEffects;

/**
 * 环境保护指南（以及和平共处指南）的「驯服生物不破坏方块」逻辑。
 * <p>主路径是 {@link EntityMobGriefingEvent}：1.20.1 的 {@code Level#explode} 在
 * {@code ExplosionInteraction.MOB} 分支会读它，返回 false 就降级成 {@code BlockInteraction.KEEP}
 * ——苦力怕爆炸、凋零头颅爆炸都不会再动方块，但实体伤害照常；末影人搬方块、劫掠兽撞作物、
 * 羊吃草、烈焰人/恶魂点火、凋零本体拆方块也都读同一个事件。</p>
 * <p>{@link ExplosionEvent.Detonate} 里再调 {@code clearToBlow()} 兜底，防止第三方模组用
 * BLOCK/TNT 交互绕过 griefing 检查。不取消 {@code ExplosionEvent.Start}。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class EnvironmentalGuideEvents {
    private EnvironmentalGuideEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onMobGriefing(EntityMobGriefingEvent event) {
        if (GuideEffects.protectsOwnerPets(event.getEntity())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        LivingEntity source = event.getExplosion().getIndirectSourceEntity();
        if (source != null && GuideEffects.protectsOwnerPets(source)) {
            event.getExplosion().clearToBlow();
        }
    }
}
