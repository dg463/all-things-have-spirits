package org.example.java.all_things_have_spirits.ai.seal;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.example.java.all_things_have_spirits.mixin.WitherBossAccessor;

/**
 * 隐藏已驯服 boss 的血条。
 * <p>原版凋灵的血条是实体自己的 {@code ServerBossEvent}（走 {@link WitherBossAccessor}）；
 * 末影龙的血条挂在 {@code EndDragonFight} 上且每 tick 都会重新可见，由 {@code EndDragonFightMixin} 压制。</p>
 *
 * <p>其它模组 boss（传奇怪物 / 诡厄巫法 / Mowzie / 灾变……）基本都把 {@code ServerBossEvent} 作为字段
 * 存在实体里，所以这里反射遍历类继承链上的 {@link BossEvent} 字段，对 {@code ServerBossEvent}
 * 调 {@code setVisible(false)} + {@code removeAllPlayers()}。字段列表按类缓存，反射失败静默跳过。</p>
 *
 * <p>模组 boss 会在 {@code startSeenByPlayer} 或每 tick {@code setVisible(true)} 时把条重新加回来，
 * 所以 {@code TamingContractSealEvents} 每秒会对已驯服生物再调一次本方法。</p>
 */
public final class SealedBossBars {

    /** 每个生物类里「可能是血条」的字段，反射一次后缓存（含父类链）。 */
    private static final Map<Class<?>, List<Field>> BOSS_EVENT_FIELDS = new ConcurrentHashMap<>();

    private SealedBossBars() {
    }

    /** 服务端调用；非 boss 或客户端直接无操作。 */
    public static void hide(Mob mob) {
        if (mob.level().isClientSide()) {
            return;
        }
        if (mob instanceof WitherBoss wither) {
            ((WitherBossAccessor) wither).ats$bossEvent().setVisible(false);
        }
        hideModded(mob);
    }

    private static void hideModded(Mob mob) {
        List<Field> fields = BOSS_EVENT_FIELDS.computeIfAbsent(mob.getClass(), SealedBossBars::findBossEventFields);
        if (fields.isEmpty()) {
            return;
        }
        for (Field field : fields) {
            try {
                if (field.get(mob) instanceof ServerBossEvent event) {
                    event.setVisible(false);
                    event.removeAllPlayers();
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // 模组字段可能不可访问：静默跳过，血条问题绝不能影响驯服流程
            }
        }
    }

    private static List<Field> findBossEventFields(Class<?> type) {
        List<Field> fields = new ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                if (!BossEvent.class.isAssignableFrom(field.getType())) {
                    continue;
                }
                try {
                    field.setAccessible(true);
                    fields.add(field);
                } catch (RuntimeException ignored) {
                    // 同一模块内不可访问的字段直接忽略
                }
            }
        }
        return fields;
    }
}
