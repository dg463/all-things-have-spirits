package org.example.java.all_things_have_spirits.event;

import java.util.UUID;

import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.guide.WildHuntGuideEffects;
import org.example.java.all_things_have_spirits.ai.seal.PetOwnership;
import org.example.java.all_things_have_spirits.compat.FtbQuestsCompat;

/**
 * 被驯服生物击杀怪物时，把这次击杀算到主人头上。
 * <p>原版只把击杀记给「直接击杀者」（{@code Entity#killedEntity} → {@code minecraft.killed:<生物>}）
 * 和「最后伤害过目标的玩家的击杀信用」（{@code LivingEntity#awardKillScore} →
 * {@code minecraft:mob_kills}、计分板击杀数、{@code player_killed_entity} 成就判据）。
 * 宠物单独击杀时两者都不成立，于是玩家的统计、计分板、击杀成就和 FTB Quests 的「击杀任务」
 * 全都停在原地。这里在死亡事件里补一次同样的记账：</p>
 * <ul>
 *   <li>{@link CriteriaTriggers#PLAYER_KILLED_ENTITY}：成就判据；</li>
 *   <li>{@code owner.killedEntity(...)}：{@code minecraft.killed:<生物>} 统计；</li>
 *   <li>{@code owner.awardKillScore(...)}：{@code minecraft:mob_kills}、计分板击杀数；</li>
 *   <li>{@link FtbQuestsCompat#creditKillTask}：FTB Quests 的击杀任务进度（反射，可选）。</li>
 * </ul>
 * <p><b>不重复记账</b>：原版 {@code LivingEntity#die} 把 {@code awardKillScore}（{@code mob_kills}、
 * 计分板击杀数、{@code player_killed_entity} 判据）发给 {@code getKillCredit()}，而
 * {@code getKillCredit()} 在没有玩家伤害过目标时会回落到 {@code lastHurtByMob}（也就是宠物本身）。
 * 所以这里只在「击杀信用不是玩家」时补一次，主人自己补过刀的那次仍由原版记，不会翻倍；
 * {@code minecraft.killed:<生物>} 则永远只由这里补，因为原版只认玩家本体为击杀者。</p>
 * <p><b>不动掉落与经验</b>：{@code killed_by_player} 的 loot 条件、经验掉落保持原版行为
 * ——给宠物农场开放「玩家击杀」掉落属于玩法改动，不在本功能范围内。整段可以用配置
 * {@code petKillsCountForOwner} 关掉。主人不在线时不记（无法写离线数据）；宠物击杀玩家时跳过；
 * 其它模组取消 {@link LivingDeathEvent} 时也不记。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class PetKillCreditEvents {

    private PetKillCreditEvents() {
    }

    /** LOWEST：让可能取消死亡的模组先处理，取消时这里就不补发。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.isCanceled()) {
            return;
        }
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || victim instanceof Player) {
            return;
        }
        // 投射物 / 法术的 getEntity() 就是发射者（宠物本身），不要用 getDirectEntity()。
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof LivingEntity killer) || killer instanceof Player) {
            return;
        }
        UUID ownerUUID = PetOwnership.ownerUUID(killer);
        if (ownerUUID == null) {
            return;
        }
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        // 先查在线玩家表（跨维度可用）；同维度实体表兜底，兼容测试里的 detached mock ServerPlayer。
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner == null && level.getEntity(ownerUUID) instanceof ServerPlayer sameLevel) {
            owner = sameLevel;
        }
        if (owner == null) {
            return;
        }

        // 狂野狩猎指南：宠物击杀的敌人都记进主人的指南（每种只记一次）。
        if (WildHuntGuideEffects.isHuntTarget(victim)) {
            WildHuntGuideEffects.recordKill(owner, victim.getType());
        }

        boolean killScoreAwarded = false;
        if (Config.petKillsCountForOwner) {
            // minecraft.killed:<生物>：原版只发给「直接击杀者」，宠物击杀永远落不到玩家身上。
            owner.killedEntity(level, victim);
            // minecraft:mob_kills / 计分板 / 成就判据：原版发给「击杀信用」。
            // getKillCredit() 在没有玩家伤害过目标时会回落到 lastHurtByMob（宠物本身），
            // 所以判据是「击杀信用不是玩家」而不是「击杀信用为 null」。
            if (!(victim.getKillCredit() instanceof Player)) {
                owner.awardKillScore(victim, 0, event.getSource());
                killScoreAwarded = true;
            }
            // FTB Quests 的击杀任务只认「直接击杀者是玩家」，需要单独补进度。
            FtbQuestsCompat.creditKillTask(owner, victim);
        }
        if (!killScoreAwarded) {
            CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(owner, victim, event.getSource());
        }
    }
}
