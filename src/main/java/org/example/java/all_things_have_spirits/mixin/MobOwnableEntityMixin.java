package org.example.java.all_things_have_spirits.mixin;

import java.util.UUID;

import javax.annotation.Nullable;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;
import org.spongepowered.asm.mixin.Mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.Level;

/**
 * 让所有 Mob 都「可能是」{@link OwnableEntity}：已驯契的生物返回主人 UUID，未驯契返回 null。
 * <p>
 * Jade / WTHIT 一类信息面板正是对 {@code entity instanceof OwnableEntity} 调用 {@code getOwnerUUID()}
 * 来显示「主人：X」，而原版 1.20.1 只有 {@code TamableAnimal} 与 {@code AbstractHorse} 实现该接口，
 * 所以僵尸、掠夺者等被驯契印驯服后原本没有主人可显示。
 * <p>
 * 服务端读持久化 NBT（权威数据，梳子 / 击杀加好感 / Jade 服务端数据都用它）；
 * 客户端读 {@link SealOwnerNetwork} 的 S2C 缓存（NBT 不会下发，客户端独立一份镜像）。
 * <p>
 * 特别注意：这里**不要**再用 {@code SynchedEntityData.defineId} 新开实体数据字段。1.20.1 的 id 按类继承链
 * 连续分配，子类 id 在类初始化时就固定；在 Mob 构造期才补一个字段会与所有子类占用的 id 冲突，
 * 抛 {@code Duplicate id value}，导致所有生物无法生成（已经踩过一次的坑）。
 * <b>不要把 {@link OwnableEntity#getOwner()} 留给接口的 default 实现。</b>
 * 该 default 方法内部是 {@code invokeinterface OwnableEntity.level()}
 * （描述符 {@code ()Lnet/minecraft/world/level/EntityGetter;}），而 1.20.1 的 {@code Entity#level()}
 * 返回的是 {@code Level}；原版 Entity 不实现 OwnableEntity，所以 javac 从没给 Entity 生成过返回
 * {@code EntityGetter} 的协变桥接方法。接口是靠 mixin 后加进来的，JVM 在类层级里找不到这个描述符的实现，
 * default 的 {@code getOwner()} 就会抛
 * {@code AbstractMethodError: ... does not define or inherit ... 'EntityGetter level()'}——
 * Goety 的 {@code MobUtil.getOwner} 在 Mowzie 生物身上踩到过（Ticking entity 崩服）。
 * 因此这里必须自己实现 getOwner，完全绕开那个 default。
 */
@Mixin(Mob.class)
public abstract class MobOwnableEntityMixin implements OwnableEntity {
    @Override
    @Nullable
    public UUID getOwnerUUID() {
        Mob self = (Mob) (Object) this;
        UUID owner = SealedMobData.getOwnerUUID(self);
        return owner != null ? owner : SealOwnerNetwork.getClientOwner(self.getId());
    }

    /**
     * 覆盖接口 default，自己按 UUID 找主人实体。
     * <p>服务端走 {@code ServerLevel#getEntity(UUID)}（主人离线 / 跨维度时返回 null）；
     * 客户端没有服务端实体表，退化为在已同步的玩家列表里找，找不到就返回 null
     * （本模组的客户端判断都只用 {@link #getOwnerUUID()}，这里只是给第三方 mod 一个安全实现）。</p>
     */
    @Override
    @Nullable
    public LivingEntity getOwner() {
        UUID ownerUUID = this.getOwnerUUID();
        if (ownerUUID == null) {
            return null;
        }
        Mob self = (Mob) (Object) this;
        Level level = self.level();
        if (level instanceof ServerLevel serverLevel) {
            Entity entity = serverLevel.getEntity(ownerUUID);
            return entity instanceof LivingEntity living ? living : null;
        }
        for (net.minecraft.world.entity.player.Player player : level.players()) {
            if (player.getUUID().equals(ownerUUID)) {
                return player;
            }
        }
        return null;
    }

    /**
     * 补上 {@link OwnableEntity#level()} 的协变桥。
     * <p>{@code OwnableEntity} 要求的是 {@code EntityGetter level()}，而 1.20.1 的 {@code Entity#level()}
     * 返回 {@code Level}；原版 {@code TamableAnimal} / {@code AbstractHorse} 由 javac 生成了这个桥，
     * 本接口是 Mixin 后加进 {@link Mob} 的，不自己补的话第三方模组直接调用
     * {@code ((OwnableEntity) mob).level()} 会抛
     * {@code AbstractMethodError: ... does not define or inherit ... 'EntityGetter level()'}（整合包 Tick 崩溃）。</p>
     */
    @Override
    public EntityGetter level() {
        return ((Mob) (Object) this).level();
    }
}
