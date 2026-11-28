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
import org.example.java.all_things_have_spirits.ai.seal.PetOwnership;

/**
 * 被驯服生物击杀怪物时，把「玩家击杀」成就的进度记到主人头上。
 * <p>原版只在 {@code LivingEntity#die} 里用 {@code getKillCredit()}（最近的 lastHurtByPlayer）触发
 * {@link CriteriaTriggers#PLAYER_KILLED_ENTITY}；宠物单独击杀时伤害来源实体是宠物，玩家没有击杀信用，
 * 所以「怪物猎人」（{@code minecraft:adventure/kill_a_mob}）、「怪物猎人·全部」
 * （{@code kill_all_mobs}）等使用该判据的成就永远不会完成。这里在死亡事件里补一次相同的判据触发。</p>
 * <p><b>只补成就</b>：不动 {@code Stats.ENTITY_KILLED}、计分板、经验与掉落
 * （{@code killed_by_player} 的 loot 条件）。原版在主人最近打过目标时会自行记一次信用，再补会双倍；
 * 而给宠物农场开放「玩家击杀」掉落属于超出成就修复的玩法改动。</p>
 * <p>主人不在线时不补（无法写离线进度）；宠物击杀玩家时跳过；其它模组取消
 * {@link LivingDeathEvent} 时也不补。触发本身幂等：同一击杀多只宠物补刀不会重复发奖励。</p>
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
        CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(owner, victim, event.getSource());
    }
}
