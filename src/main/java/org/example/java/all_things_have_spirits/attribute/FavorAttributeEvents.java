package org.example.java.all_things_have_spirits.attribute;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

import java.util.List;

/**
 * 把好感度/好感等级挂到所有非玩家生物上，并在运行期保持等级与加成同步。
 * 同步策略：生物进入世界时刷新一次；此后每 20 tick（1 秒）比对一次等级，
 * 这样即使用原版 /attribute 改好感度、或别的系统直接写属性，也会在一秒内生效。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class FavorAttributeEvents {

    private FavorAttributeEvents() {
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof LivingEntity living && !(living instanceof Player)) {
            FavorAttributes.refresh(living);
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide() || entity instanceof Player) {
            return;
        }
        if (entity.tickCount % 20 != 0) {
            return;
        }
        if (!FavorAttributes.isInSync(entity)) {
            FavorAttributes.refresh(entity);
        }
    }

    /**
     * 满好感生物免疫不大于 1 点的伤害。
     * 1.20.1 Forge 没有 LivingIncomingDamageEvent，这里用伤害结算最前面的 LivingAttackEvent，
     * 看的是原始伤害值，因此 1 点的环境伤害（饥饿、仙人掌等）同样会被挡掉；2 点及以上照常结算。
     */
    @SubscribeEvent
    public static void onIncomingDamage(LivingAttackEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player) {
            return;
        }
        if (event.getAmount() > FavorAttributes.MAX_IMMUNE_DAMAGE) {
            return;
        }
        if (FavorAttributes.isMaxFavor(entity)) {
            event.setCanceled(true);
        }
    }

    /** 属性注册阶段：给除玩家外的所有实体类型补上这两个属性。 */
    @Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {

        private ModBus() {
        }

        @SubscribeEvent
        public static void onModifyAttributes(EntityAttributeModificationEvent event) {
            for (EntityType<?> rawType : List.copyOf(event.getTypes())) {
                if (rawType == EntityType.PLAYER) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                EntityType<? extends LivingEntity> type = (EntityType<? extends LivingEntity>) rawType;
                if (!event.has(type, ModAttributes.FAVOR.get())) {
                    event.add(type, ModAttributes.FAVOR.get(), 0.0D);
                }
                if (!event.has(type, ModAttributes.FAVOR_LEVEL.get())) {
                    event.add(type, ModAttributes.FAVOR_LEVEL.get(), 0.0D);
                }
            }
        }
    }
}
