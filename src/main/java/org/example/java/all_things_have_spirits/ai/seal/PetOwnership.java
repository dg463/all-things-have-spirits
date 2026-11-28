package org.example.java.all_things_have_spirits.ai.seal;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.Level;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;

/**
 * 「这只生物的主人是哪个玩家」的只读解析，供击杀成就归属这类纯读场景使用。
 * <p>与 {@link TamingOwnership} 的区别：那里是工具交互（驯服 / 同步）的权威判定，会返回
 * SELF/OTHER/NONE/UNKNOWN 并在冲突时拒绝；这里只回答「谁算主人」，没有副作用，也不改变任何
 * 驯服数据。原生 Goety 实体（仆从 / 原生生物）以 Goety 自己的归属为唯一权威，只认「友好且能解析到
 * 具体玩家」的主人，敌对标志的不算宠物；其余实体按「原版驯服数据 &gt; 驯契印标签」解析。</p>
 * <p>任何异常都返回 null：本类在 {@code LivingDeathEvent} 里调用，绝不能因为一个读不懂的
 * 第三方主人实现打断死亡结算。</p>
 */
public final class PetOwnership {

    private PetOwnership() {
    }

    /** 已驯服生物的主人 UUID；未驯服、主人不可解析或在客户端时返回 null。 */
    @Nullable
    public static UUID ownerUUID(@Nullable LivingEntity entity) {
        if (entity == null) {
            return null;
        }
        try {
            Level level = entity.level();
            if (level == null || level.isClientSide()) {
                return null;
            }
            if (!(entity instanceof Mob mob)) {
                // 多体生物的肢节只继承 LivingEntity（例如虚空蠕虫），但同样带封印主人标签。
                return SealedMobData.getOwnerUUID(entity);
            }
            // 原生 Goety 实体以 Goety 自己的归属为准（只认友好、可解析到具体玩家的主人）。
            // 敌对标志的仆从/原生生物不算宠物，即使它带着主人数据也不记击杀。
            if (GoetyOwnershipCompat.isNativeServant(mob)) {
                return GoetyOwnershipCompat.playerOwner(mob);
            }
            if (GoetyOwnershipCompat.isNativeOwnedMob(mob)) {
                return GoetyOwnershipCompat.ownedPlayerOwner(mob);
            }
            UUID owner = null;
            if (mob instanceof TamableAnimal pet) {
                owner = pet.getOwnerUUID();
            } else if (mob instanceof AbstractHorse horse) {
                owner = horse.getOwnerUUID();
            } else if (mob instanceof OwnableEntity ownable) {
                // MobOwnableEntityMixin 让已驯契的 Mob 命中这里；未驯契时返回 null。
                owner = ownable.getOwnerUUID();
            }
            return owner != null ? owner : SealedMobData.getOwnerUUID(mob);
        } catch (RuntimeException | LinkageError ex) {
            // 第三方主人实现可能在加载顺序/数据损坏时抛错，击杀归属不是必须的功能。
            return null;
        }
    }
}
