package org.example.java.all_things_have_spirits.event;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.server.ServerLifecycleHooks;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SummonOwnerLinker;
import org.example.java.all_things_have_spirits.ai.seal.VoidWormSegments;

/**
 * 第三方模组召唤物 / 分裂体 / 阶段体的「主人继承」入口。
 * <ul>
 *   <li>子实体生成：找附近已驯服的父实体（或父实体刚死亡留下的记忆），直接把主人 UUID 复制过去；</li>
 *   <li>父实体死亡：记录一条短期死亡记忆，供「父体先消失、子体后生成」的模组（腐烂僵尸变骨架、Boss 阶段替换）使用；</li>
 *   <li>每 20 tick 清理过期记忆。</li>
 * </ul>
 * 未安装对应模组时，注册名表不命中，全部逻辑空转，不影响原版与其它模组。
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class SummonAdoptionEvents {
    private SummonAdoptionEvents() {
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk()) {
            return;
        }
        // 虚空蠕虫的肢节不是 Mob（只继承 LivingEntity），必须先单独处理
        if (VoidWormSegments.onPartJoin(event.getEntity())) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        // 分裂出来的虚空蠕虫：按肢节标签 / 分裂来源精确继承主人，成功就不走通用规则
        if (VoidWormSegments.onWormJoin(mob)) {
            return;
        }
        SummonOwnerLinker.tryAdopt(mob);
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        SummonOwnerLinker.recordParentDeath(event.getEntity());
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        SummonOwnerLinker.clearTickSources();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) {
            return;
        }
        SummonOwnerLinker.cleanupMemories(server.overworld().getGameTime());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SummonOwnerLinker.clearAll();
    }
}
