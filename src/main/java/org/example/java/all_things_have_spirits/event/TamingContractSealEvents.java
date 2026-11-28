package org.example.java.all_things_have_spirits.event;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedBossBars;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;
import org.example.java.all_things_have_spirits.ai.seal.VoidWormSegments;
import org.example.java.all_things_have_spirits.ai.seal.VillagerTrading;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 驯契印的全部服务端逻辑：右键驯服、读档后补装 AI、禁止对主人 / 友军出手。
 * 选目标本身通过 Forge 的 {@link LivingChangeTargetEvent} 拦截，因此不需要 Mixin。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class TamingContractSealEvents {
    private TamingContractSealEvents() {
    }

    /** 手持驯契印右键生物。 */
    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof TamingContractSealItem seal) || !(event.getTarget() instanceof Mob target)) {
            return;
        }
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        InteractionResult result = seal.tryTame(stack, player, target);
        if (result == InteractionResult.PASS) {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(result);
    }

    /** 区块加载 / 读档后补装三个目标 AI，并保持不消失（幂等）。 */
    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!SealedMobData.isSealed(mob)) {
            return;
        }
        mob.setPersistenceRequired();
        SealedMobGoals.install(mob);
        SealedBossBars.hide(mob);
        // 虚空蠕虫：读档后头虫与肢节的加载顺序不确定，这里幂等补一次肢节标签
        VoidWormSegments.syncSegments(mob);
    }

    /**
     * 模组 boss 会在 {@code startSeenByPlayer} / 每 tick {@code setVisible(true)} 时把血条重新加回来，
     * 一次隐藏不够，所以每秒对附近所有已驯服生物再压一遍（由 {@link SealedBossBars} 反射处理）。
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            Set<Mob> sealed = Collections.newSetFromMap(new IdentityHashMap<>());
            for (ServerPlayer player : level.players()) {
                sealed.addAll(level.getEntitiesOfClass(Mob.class,
                        player.getBoundingBox().inflate(96.0D), SealedMobData::isSealed));
            }
            for (Mob mob : sealed) {
                SealedBossBars.hide(mob);
                // 已驯服村民/流浪商人：不断货，流浪商人不再自然消失。
                VillagerTrading.keepStocked(mob);
                // 已驯服的混沌恶灵：就近附身自己主人的其它宠物。
                ChaosSpiritEvents.tryActivePossession(mob);
            }
        }
    }

    /** 玩家开始追踪实体（登录 / 重登 / 重新进入视野 / 读档）时补发主人 UUID。 */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getTarget() instanceof Mob mob) || !SealedMobData.isSealed(mob)) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(mob);
        if (owner != null) {
            SealOwnerNetwork.sendTo(player, mob, owner);
        }
    }

    /** 驯契生物永远不锁主人、也不锁任何驯契生物（含其他玩家的）。 */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !SealedMobData.isTamedMob(mob)) {
            return;
        }
        LivingEntity newTarget = event.getNewTarget();
        if (newTarget == null) {
            return;
        }
        if (SealedMobData.isTamedOwner(mob, newTarget) || SealedMobData.isFriendly(mob, newTarget)) {
            event.setCanceled(true);
        }
    }

    /**
     * 被驯服生物打到的生物会强制还手。
     * 原版掠夺者/卫道士的 HurtByTargetGoal 把同阵营（Raider/AbstractIllager）伤害放进忽略名单，
     * 被驯契的卫道士打掠夺者时对方不会重新锁定，这里补一次目标设置。
     */
    @SubscribeEvent
    public static void onVictimHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Mob attacker = attackMob(event.getSource());
        if (victim.level().isClientSide() || attacker == null) {
            return;
        }
        if (!SealedMobData.isTamedMob(attacker)) {
            return;
        }
        if (!(victim instanceof Mob victimMob) || SealedMobData.isTamedMob(victimMob)) {
            return;
        }
        if (victimMob.getTarget() == attacker || !attacker.isAlive() || victimMob.level() != attacker.level()) {
            return;
        }
        victimMob.setTarget(attacker);
    }

    /** 优先使用伤害来源的真实生物；魔法/投射物来源改写后再检查投射物拥有者。 */
    private static Mob attackMob(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile) {
            Entity owner = projectile.getOwner();
            if (owner != null) {
                return owner instanceof Mob caster ? caster : null;
            }
        }
        return source.getEntity() instanceof Mob mob ? mob : null;
    }

    private static boolean protectFriend(Mob attacker, LivingEntity victim) {
        if (!SealedMobData.isTamedMob(attacker)) {
            return false;
        }
        if (SealedMobData.isTamedOwner(attacker, victim) || SealedMobData.isFriendly(attacker, victim)) {
            SealedMobData.clearFriendlyAggression(attacker);
            return true;
        }
        return false;
    }

    /** 兜底：双向友军伤害在最早的攻击入口取消，保留玩家主动攻击及环境伤害。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        Mob attacker = attackMob(event.getSource());
        if (attacker != null && protectFriend(attacker, event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** 某些原生法术会直接进入伤害结算，仍需保护已归属的友军。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onFriendlyHurt(LivingHurtEvent event) {
        Mob attacker = attackMob(event.getSource());
        if (attacker != null && protectFriend(attacker, event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
