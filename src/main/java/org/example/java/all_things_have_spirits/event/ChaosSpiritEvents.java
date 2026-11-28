package org.example.java.all_things_have_spirits.event;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.BornInChaosCompat;

/**
 * 生于混沌（Born in Chaos）兼容：
 * <ul>
 *   <li><b>主动附身</b>：已驯服的混沌恶灵每轮（每秒服务端 tick）就近把「自己主人的、其它已驯服宠物」
 *       挂上执念效果（不造成伤害），让这些宠物死亡时会诞生新的恶灵；</li>
 *   <li><b>继承主人</b>：被附身宠物死亡时，拦截原版「生成未驯服恶灵」，改由本模组在原地生成一只
 *       继承宿主主人的恶灵（保持已驯服）。</li>
 * </ul>
 * 未安装 Born in Chaos 时所有查询返回空，逻辑自动跳过。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class ChaosSpiritEvents {
    private ChaosSpiritEvents() {
    }

    /** 由每秒服务端 tick 对每个已封印生物调用：恶灵则尝试附身主人最近的宠物。 */
    public static void tryActivePossession(Mob spirit) {
        if (!Config.chaosActivePossession) {
            return;
        }
        if (!BornInChaosCompat.isChaosSpirit(spirit) || !SealedMobData.isSealed(spirit)) {
            return;
        }
        if (spirit.level().isClientSide()) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(spirit);
        if (owner == null) {
            return;
        }
        double radius = Math.max(1.0D, Config.chaosPossessionRadius);
        List<Mob> candidates = spirit.level().getEntitiesOfClass(Mob.class, spirit.getBoundingBox().inflate(radius),
                candidate -> candidate != spirit
                        && SealedMobData.isSealed(candidate)
                        && owner.equals(SealedMobData.getOwnerUUID(candidate))
                        && !BornInChaosCompat.isChaosSpirit(candidate)
                        && !BornInChaosCompat.isPossessed(candidate));
        Mob target = null;
        double best = Double.MAX_VALUE;
        for (Mob candidate : candidates) {
            double distance = spirit.distanceToSqr(candidate);
            if (distance < best) {
                best = distance;
                target = candidate;
            }
        }
        if (target == null) {
            return;
        }
        if (!BornInChaosCompat.possess(target, Config.chaosPossessionDurationTicks)) {
            return;
        }
        if (spirit.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.WITCH,
                    target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                    8, 0.3D, 0.3D, 0.3D, 0.0D);
        }
    }

    /**
     * 被附身的「有主」生物死亡时：先移除执念（让原版不再生成未驯服恶灵），
     * 再由我们生成一只继承该主人的恶灵（已驯服）。最高优先级保证早于原版的死亡处理。
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPossessedDeath(LivingDeathEvent event) {
        if (!Config.chaosTransferOwner) {
            return;
        }
        LivingEntity host = event.getEntity();
        if (host == null || host.level().isClientSide()) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(host);
        if (owner == null) {
            return;
        }
        if (!BornInChaosCompat.isPossessed(host)) {
            return;
        }
        BornInChaosCompat.clearPossession(host);
        if (host.level() instanceof ServerLevel serverLevel) {
            BornInChaosCompat.spawnOwnedSpirit(serverLevel, host.getX(), host.getY(), host.getZ(), owner);
        }
    }
}