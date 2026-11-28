package org.example.java.all_things_have_spirits.ai.seal;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.example.java.all_things_have_spirits.Config;

/**
 * 生物转换（感染 / 治愈 / 僵尸化）后的驯服状态继承。
 * <p>1.20.1 的「村民被僵尸打死变僵尸村民」走 {@code Zombie#killedEntity} 里的
 * {@code villager.convertTo(EntityType.ZOMBIE_VILLAGER, false)}，而 {@code Mob#convertTo}
 * 不触发 Forge 的 {@code LivingConversionEvent}，所以继承点放在 {@code convertTo} 本体
 * （{@code MobConvertToMixin} 在 RETURN 处回调这里）。同一个注入点同时覆盖溺尸、治愈、
 * 僵尸猪灵、僵尸疣猪兽、女巫等所有转换。</p>
 * <p>主人解析顺序：被转换生物自己的主人标签 → 杀死它 / 感染它的那只生物的主人 →
 * {@code getKillCredit()} 兜底。所以「驯服僵尸咬死的村民」会变成同一主人的驯服僵尸村民。</p>
 */
public final class ConversionInheritance {
    private ConversionInheritance() {
    }

    /** 转换完成后把主人与驯契待遇带到新生物；无需继承时静默返回。 */
    public static void inherit(Mob source, @Nullable Mob created) {
        if (created == null || created == source || !Config.sealInheritOwnerOnConversion) {
            return;
        }
        if (source.level().isClientSide() || created.level().isClientSide()) {
            return;
        }
        UUID owner = resolveOwner(source);
        if (owner == null) {
            return;
        }
        UUID existing = SealedMobData.getOwnerUUID(created);
        if (existing != null) {
            if (existing.equals(owner)) {
                // 已经带着同一个主人的标签，不重复写入。
                SealedMobGoals.install(created);
                return;
            }
            if (!"override".equals(Config.sealConversionConflict)) {
                return;
            }
        }
        SealedMobData.copyOwner(created, owner);
        SealedMobGoals.install(created);
    }

    /** 被转换生物该归谁：自身标签优先，其次感染者 / 击杀者的标签。 */
    @Nullable
    public static UUID resolveOwner(Mob source) {
        UUID own = SealedMobData.getOwnerUUID(source);
        if (own != null) {
            return own;
        }
        UUID fromKiller = ownerOf(source.getLastHurtByMob());
        if (fromKiller != null) {
            return fromKiller;
        }
        return ownerOf(source.getKillCredit());
    }

    @Nullable
    private static UUID ownerOf(@Nullable LivingEntity entity) {
        if (entity instanceof Mob mob) {
            return SealedMobData.getOwnerUUID(mob);
        }
        return null;
    }
}
