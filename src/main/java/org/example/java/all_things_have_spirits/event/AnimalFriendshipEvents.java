package org.example.java.all_things_have_spirits.event;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.guide.GuideEffects;

/**
 * 小动物友谊指南（以及和平共处指南）的动物和平逻辑。
 * <p>三层拦截：攻击入口（{@link LivingAttackEvent} / {@link LivingHurtEvent} 双向取消）、
 * 选目标入口（{@link LivingChangeTargetEvent}）、以及每 {@code scanIntervalTicks} 一次的
 * Brain 目标清理（疣猪兽等 Brain 生物不经过 {@code Mob#setTarget}，只能擦记忆）。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class AnimalFriendshipEvents {
    private AnimalFriendshipEvents() {
    }

    /** 玩家打动物、动物打玩家都在最早的攻击入口取消。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (shouldBlock(event.getEntity(), event.getSource().getEntity())) {
            event.setCanceled(true);
        }
    }

    /** 某些模组会跳过 LivingAttackEvent 直接进伤害结算，这里再兜一层。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (shouldBlock(event.getEntity(), event.getSource().getEntity())) {
            event.setCanceled(true);
        }
    }

    /** 动物选目标时直接拒绝携带指南的玩家。 */
    @SubscribeEvent
    public static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewTarget() instanceof Player player)) {
            return;
        }
        if (GuideEffects.isAnimal(mob) && GuideEffects.blocksAnimalHostility(player)) {
            event.setCanceled(true);
        }
    }

    /** Brain 生物（疣猪兽等）不走 setTarget，节流扫描把锁定携带者的记忆擦掉。 */
    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        int interval = Math.max(1, Config.guideScanIntervalTicks);
        if (level.getGameTime() % interval != 0) {
            return;
        }
        double range = Config.guideScanRange;
        for (ServerPlayer player : level.players()) {
            if (!GuideEffects.blocksAnimalHostility(player)) {
                continue;
            }
            for (Mob mob : level.getEntitiesOfClass(Mob.class,
                    player.getBoundingBox().inflate(range), GuideEffects::isAnimal)) {
                forgetTarget(mob, player);
            }
        }
    }

    private static boolean shouldBlock(LivingEntity victim, @Nullable Entity source) {
        if (source == null) {
            return false;
        }
        LivingEntity attacker = GuideEffects.responsibleLiving(source);
        // 玩家 -> 动物（带提示）
        if (GuideEffects.isAnimal(victim) && attacker instanceof Player player
                && GuideEffects.blocksPlayerDamageToAnimals(player)) {
            GuideEffects.sendBlockedHint(player);
            return true;
        }
        // 动物 -> 玩家
        if (victim instanceof Player player && attacker != null
                && GuideEffects.isAnimal(attacker) && GuideEffects.blocksAnimalHostility(player)) {
            forgetTarget(attacker, player);
            return true;
        }
        // 宠物 -> 动物（无提示，静默拦截）
        if (attacker != null && GuideEffects.isAnimal(victim)
                && GuideEffects.blocksPetDamageToAnimals(attacker)) {
            forgetAnimalTarget(attacker);
            return true;
        }
        return false;
    }

    private static void forgetAnimalTarget(LivingEntity attacker) {
        if (!(attacker instanceof Mob mob)) {
            return;
        }
        if (mob.getTarget() != null && GuideEffects.isAnimal(mob.getTarget())) {
            mob.setTarget(null);
        }
        Brain<?> brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
            LivingEntity target = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
            if (target != null && GuideEffects.isAnimal(target)) {
                brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
        }
    }

    private static void forgetTarget(LivingEntity attacker, Player player) {
        if (!(attacker instanceof Mob mob)) {
            return;
        }
        if (mob.getTarget() == player) {
            mob.setTarget(null);
        }
        Brain<?> brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
                && brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == player) {
            brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }
}
