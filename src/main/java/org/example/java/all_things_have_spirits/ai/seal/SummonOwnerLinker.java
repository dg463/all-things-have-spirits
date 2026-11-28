package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 第三方模组「召唤物 / 分裂体 / 阶段体」的主人继承。
 * <p>不依赖任何第三方模组的编译期 API：用注册名登记「子实体 -> 父实体」关系，
 * 在子实体生成时找最近的、已被驯契印驯服的父实体，把主人 UUID 复制过去。</p>
 * <p>父实体在子实体生成前就消失的情况（腐烂僵尸死后变骨架、虚空蠕虫分裂、Boss 阶段替换）
 * 由「死亡记忆」兜底：父实体死亡时记录 (维度, 类型, 主人, 位置)，子实体在 16 格内生成即继承。</p>
 */
public final class SummonOwnerLinker {
    /** 死亡记忆的条目上限（防止长期运行泄漏）。 */
    private static final int MAX_MEMORIES = 64;

    private SummonOwnerLinker() {
    }

    /** 一条「子实体 <-> 父实体」关系。 */
    private record Rule(Set<ResourceLocation> parents, double radius, boolean requiresHurt) {
    }

    /** 子实体 -> 关系表。 */
    private static final Map<ResourceLocation, Rule> RULES = new HashMap<>();

    /** 一条「父实体已死亡」的记忆。 */
    private record Memory(ResourceKey<Level> dimension, ResourceLocation parentType, UUID owner,
                          Vec3 pos, long expireGameTime) {
    }

    private static final List<Memory> MEMORIES = new ArrayList<>();

    /** 正在执行 tick 的父体快照。只在当前服务端调用栈内有效，不保存到 NBT。 */
    private record TickSource(Mob ticking, ResourceKey<Level> dimension, ResourceLocation parentType,
                              @Nullable UUID owner, Vec3 pos, long gameTime) {
    }

    private static final ThreadLocal<Deque<TickSource>> TICK_SOURCES = new ThreadLocal<>();
    private static final Map<ResourceLocation, Set<ResourceLocation>> TRANSITIONS = new HashMap<>();

    private static void transition(String parent, String... children) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (String child : children) {
            ids.add(rl(child));
        }
        TRANSITIONS.put(rl(parent), Set.copyOf(ids));
    }

    /** Mob.tick 的入口调用；即使随后父体被 discard，快照仍保持原主人。 */
    public static void beginMobTick(Mob parent) {
        if (parent.level().isClientSide()) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(parent.getType());
        UUID owner = id != null && TRANSITIONS.containsKey(id) && SealedMobData.isSealed(parent)
                ? SealedMobData.getOwnerUUID(parent) : null;
        Deque<TickSource> sources = TICK_SOURCES.get();
        if (owner == null && sources == null) {
            return;
        }
        if (sources == null) {
            sources = new ArrayDeque<>();
            TICK_SOURCES.set(sources);
        }
        // 无关嵌套生物压一个空主人栈帧，不能让其生成误用外层父体。
        sources.push(new TickSource(parent, parent.level().dimension(), id, owner,
                parent.position(), parent.level().getGameTime()));
    }

    public static void endMobTick(Mob parent) {
        if (parent.level().isClientSide()) {
            return;
        }
        Deque<TickSource> sources = TICK_SOURCES.get();
        if (sources == null) {
            return;
        }
        if (!sources.isEmpty() && sources.peek().ticking() == parent) {
            sources.pop();
        } else {
            // 异常或其它模组取消 tick 导致栈失配时，宁可不继承，也不留下错误来源。
            sources.clear();
        }
        if (sources.isEmpty()) {
            TICK_SOURCES.remove();
        }
    }

    public static void clearTickSources() {
        TICK_SOURCES.remove();
    }

    public static void clearAll() {
        clearTickSources();
        synchronized (MEMORIES) {
            MEMORIES.clear();
        }
    }

    @Nullable
    private static UUID findOwnerFromTick(Mob child, ResourceLocation childId) {
        Deque<TickSource> sources = TICK_SOURCES.get();
        TickSource source = sources == null ? null : sources.peek();
        if (source == null || source.owner() == null || source.ticking() == child
                || source.ticking().level() != child.level()
                || source.gameTime() != child.level().getGameTime()
                || !source.dimension().equals(child.level().dimension())) {
            return null;
        }
        Set<ResourceLocation> children = TRANSITIONS.get(source.parentType());
        return children != null && children.contains(childId)
                && source.pos().distanceToSqr(child.position()) <= Config.summonMemoryRadius * Config.summonMemoryRadius
                ? source.owner() : null;
    }

    /** 死亡记忆的有效时间（tick）；配置里写秒，0 表示关闭记忆。 */
    private static long memoryLifetimeTicks() {
        return (long) Math.max(0.0D, Config.summonMemorySeconds * 20.0D);
    }

    private static ResourceLocation rl(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        if (parsed == null) {
            throw new IllegalStateException("Invalid entity id: " + id);
        }
        return parsed;
    }

    private static void rule(String child, double radius, boolean requiresHurt, String... parents) {
        Set<ResourceLocation> parentSet = new HashSet<>();
        for (String parent : parents) {
            parentSet.add(rl(parent));
        }
        RULES.put(rl(child), new Rule(parentSet, radius, requiresHurt));
    }

    static {
        // 1.7.5 在 baseTick 中按血量阈值直接替换，不一定触发 LivingDeathEvent。
        transition("born_in_chaos_v1:sir_pumpkinhead",
                "born_in_chaos_v1:sir_pumpkinhead_without_horse", "born_in_chaos_v1:felsteed");
        transition("born_in_chaos_v1:sir_pumpkinhead_without_horse",
                "born_in_chaos_v1:sir_the_headless", "born_in_chaos_v1:pumpkinhead");
        transition("born_in_chaos_v1:siamese_skeletons",
                "born_in_chaos_v1:siamese_skeletonsleft", "born_in_chaos_v1:siamese_skeletonsright");
        for (String child : new String[]{"born_in_chaos_v1:siamese_skeletonsleft",
                "born_in_chaos_v1:siamese_skeletonsright"}) {
            rule(child, 16.0D, true, "born_in_chaos_v1:siamese_skeletons");
        }

        // ---------- 暮色森林：巫妖 -> 巫妖仆从（Lich Minion） ----------
        rule("twilightforest:lich_minion", 24.0D, false,
                "twilightforest:lich");

        // ---------- Alex's Mobs：虚空蠕虫不在这里处理 ----------
        // 蠕虫的「分裂」由肢节死亡触发，而肢节受伤不会把 hurtTime 传到头虫，这条「同类 + 受伤才认父」
        // 的规则在分裂时基本不触发，还会误收受伤宠物虫旁边的野生虫。
        // 现在由 {@link VoidWormSegments} 用「肢节标签 + getChildId()」精确识别，见该类说明。

        // ---------- 生于混沌：骷髅召唤师 / 高阶骷髅召唤师 -> 小骷髅 ----------
        String[] skeletonSummoners = {
                "born_in_chaos_v1:bonescaller",
                "born_in_chaos_v1:bonescaller_not_despawn",
                "born_in_chaos_v1:supreme_bonescaller",
                "born_in_chaos_v1:supreme_bonescaller_not_despawn",
                "born_in_chaos_v1:supreme_bonescaller_stage_2",
        };
        for (String child : new String[]{
                "born_in_chaos_v1:baby_skeleton",
                "born_in_chaos_v1:baby_skeleton_minion",
                "born_in_chaos_v1:controlled_baby_skeleton",
                "born_in_chaos_v1:controlled_spiritual_assistant",
        }) {
            rule(child, 24.0D, false, skeletonSummoners);
        }

        // ---------- 生于混沌：坎普斯 -> 坎普斯亲仆 ----------
        rule("born_in_chaos_v1:krampus_henchman", 24.0D, false,
                "born_in_chaos_v1:krampus");

        // ---------- 生于混沌：南瓜伯爵(骑马) / 南瓜领主(骑马) 的各阶段、坐骑与召唤物 ----------
        String[] pumpkinLords = {
                "born_in_chaos_v1:sir_pumpkinhead",
                "born_in_chaos_v1:lord_pumpkinhead",
                "born_in_chaos_v1:sir_pumpkinhead_without_horse",
                "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
                "born_in_chaos_v1:sir_the_headless",
                "born_in_chaos_v1:lord_the_headless",
        };
        for (String child : new String[]{
                // 下马阶段 / 头部阶段
                "born_in_chaos_v1:sir_pumpkinhead_without_horse",
                "born_in_chaos_v1:lord_pumpkinhead_withouta_horse",
                "born_in_chaos_v1:pumpkinhead",
                "born_in_chaos_v1:lord_pumpkinhead_head",
                // 召唤物
                "born_in_chaos_v1:pumpkin_spirit",
                "born_in_chaos_v1:pumpkin_bruiser",
                "born_in_chaos_v1:pumpkin_dunce",
                "born_in_chaos_v1:mr_pumpkin",
                "born_in_chaos_v1:mrs_pumpkin",
                "born_in_chaos_v1:senor_pumpkin",
                "born_in_chaos_v1:seared_spirit",
                "born_in_chaos_v1:pumpkin_bomb",
                // 坐骑
                "born_in_chaos_v1:felsteed",
                "born_in_chaos_v1:riding_felsteed",
                "born_in_chaos_v1:lords_felsteed",
                "born_in_chaos_v1:riding_lords_felsteed",
                // 无头阶段
                "born_in_chaos_v1:sir_the_headless",
                "born_in_chaos_v1:lord_the_headless",
        }) {
            rule(child, 16.0D, false, pumpkinLords);
        }

        // ---------- 生于混沌：骇狼首领 -> 骇狼；蜘蛛母体 -> 小蜘蛛 ----------
        rule("born_in_chaos_v1:dread_hound", 24.0D, false,
                "born_in_chaos_v1:dire_hound_leader");
        rule("born_in_chaos_v1:dread_hound_not_despawn", 24.0D, false,
                "born_in_chaos_v1:dire_hound_leader");
        rule("born_in_chaos_v1:baby_spider", 24.0D, false,
                "born_in_chaos_v1:mother_spider");
        rule("born_in_chaos_v1:baby_spider_controlled", 24.0D, false,
                "born_in_chaos_v1:mother_spider");

        // ---------- 生于混沌：腐烂僵尸死后 -> 骨架 ----------
        rule("born_in_chaos_v1:decrepit_skeleton", 16.0D, false,
                "born_in_chaos_v1:decaying_zombie",
                "born_in_chaos_v1:decaying_zombie_not_despawn");

        // ---------- 生于混沌：脓疮僵尸 -> 腐尸苍蝇 ----------
        rule("born_in_chaos_v1:corpse_fly", 24.0D, false,
                "born_in_chaos_v1:swarmer");

        // ---------- 生于混沌：传教士 -> 僵尸村民（1.7.5 里召唤的是 minecraft:zombie_villager） ----------
        rule("minecraft:zombie_villager", 12.0D, false,
                "born_in_chaos_v1:missioner",
                "born_in_chaos_v1:missionary_raider");

        // ---------- Mowzie's Mobs：太阳鸟 Umvuthi -> 乌姆塔纳族人 Umvuthana 系列 ----------
        String[] umvuthana = {
                "mowziesmobs:umvuthana",
                "mowziesmobs:umvuthana_crane",
                "mowziesmobs:umvuthana_raptor",
                "mowziesmobs:umvuthana_follower_raptor",
                "mowziesmobs:umvuthana_follower_player",
                "mowziesmobs:umvuthana_crane_player",
        };
        transition("mowziesmobs:umvuthi", umvuthana);
        for (String child : umvuthana) {
            rule(child, 24.0D, false, "mowziesmobs:umvuthi");
        }
    }

    /** 诡厄巫法的仆从实体：goety:<path>_servant。 */
    private static boolean isGoetyServant(ResourceLocation id) {
        return "goety".equals(id.getNamespace()) && id.getPath().endsWith("_servant");
    }

    private static boolean isKnownParent(ResourceLocation id) {
        for (Rule rule : RULES.values()) {
            if (rule.parents().contains(id)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 子实体刚生成时调用：若它的父实体已被驯服，则继承主人。
     *
     * @return 是否成功继承
     */
    public static boolean tryAdopt(Mob child) {
        if (child == null || child.level().isClientSide() || SealedMobData.isSealed(child)
                || org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat.isNativeServant(child)) {
            return false;
        }
        if (!(child.level() instanceof ServerLevel level)) {
            return false;
        }
        ResourceLocation childId = ForgeRegistries.ENTITY_TYPES.getKey(child.getType());
        if (childId == null) {
            return false;
        }
        Rule rule = RULES.get(childId);
        if (rule == null && !isGoetyServant(childId)) {
            return false;
        }
        // 黑白名单是这个模组「允许拥有哪些生物」的唯一权威：名单外的生物一律不认领
        if (!TamingRules.isTameable(child)) {
            return false;
        }
        UUID owner = findOwnerFromTick(child, childId);
        if (owner == null) {
            owner = findOwnerNearby(level, child, rule);
        }
        if (owner == null) {
            owner = findOwnerFromMemory(level, child, rule);
        }
        if (owner == null) {
            return false;
        }
        adopt(child, owner);
        return true;
    }

    /**
     * 父实体被驯服成功的瞬间调用：把附近「先出生、后驯服」的子实体（例如南瓜伯爵骑的马）一并继承过来。
     */
    public static void adoptNearbyChildren(Mob parent) {
        if (parent == null || parent.level().isClientSide() || !(parent.level() instanceof ServerLevel level)) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(parent);
        if (owner == null) {
            return;
        }
        ResourceLocation parentId = ForgeRegistries.ENTITY_TYPES.getKey(parent.getType());
        if (parentId == null) {
            return;
        }
        for (Mob candidate : level.getEntitiesOfClass(Mob.class, parent.getBoundingBox().inflate(Config.adoptNearbyRadius))) {
            if (candidate == parent || !candidate.isAlive() || SealedMobData.isSealed(candidate)
                    || !TamingRules.isTameable(candidate)) {
                continue;
            }
            ResourceLocation candidateId = ForgeRegistries.ENTITY_TYPES.getKey(candidate.getType());
            if (candidateId == null) {
                continue;
            }
            Rule rule = RULES.get(candidateId);
            if (rule == null || !rule.parents().contains(parentId)) {
                continue;
            }
            adopt(candidate, owner);
        }
    }

    @Nullable
    private static UUID findOwnerNearby(ServerLevel level, Mob child, @Nullable Rule rule) {
        double radius = rule != null ? rule.radius() : Config.goetyServantRadius;
        AABB area = child.getBoundingBox().inflate(radius);
        Mob best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Mob candidate : level.getEntitiesOfClass(Mob.class, area)) {
            if (candidate == child || !candidate.isAlive() || !SealedMobData.isSealed(candidate)) {
                continue;
            }
            ResourceLocation candidateId = ForgeRegistries.ENTITY_TYPES.getKey(candidate.getType());
            if (candidateId == null) {
                continue;
            }
            boolean match;
            if (rule == null) {
                // 诡厄巫法仆从：任意已驯服生物都可以是召唤者
                match = true;
            } else {
                match = rule.parents().contains(candidateId)
                        && (!rule.requiresHurt()
                        || candidate.getHealth() < candidate.getMaxHealth()
                        || candidate.hurtTime > 0);
            }
            if (!match) {
                continue;
            }
            double distance = candidate.distanceToSqr(child);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best == null ? null : SealedMobData.getOwnerUUID(best);
    }

    @Nullable
    private static UUID findOwnerFromMemory(ServerLevel level, Mob child, @Nullable Rule rule) {
        if (rule == null) {
            // 诡厄巫法仆从只做邻近判断，不消费死亡记忆
            return null;
        }
        long now = level.getGameTime();
        UUID found = null;
        double bestDistance = Config.summonMemoryRadius;
        synchronized (MEMORIES) {
            for (Memory memory : MEMORIES) {
                if (memory.expireGameTime() < now
                        || !memory.dimension().equals(level.dimension())
                        || !rule.parents().contains(memory.parentType())) {
                    continue;
                }
                double distance = Math.sqrt(memory.pos().distanceToSqr(child.position()));
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    found = memory.owner();
                }
            }
        }
        return found;
    }

    /** 父实体死亡时调用：为「父体消失后子体才生成」的模组记录一条短期记忆。 */
    public static void recordParentDeath(LivingEntity died) {
        if (!(died instanceof Mob mob) || mob.level().isClientSide() || !SealedMobData.isSealed(mob)) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(mob);
        if (owner == null) {
            return;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        if (id == null || !isKnownParent(id)) {
            return;
        }
        long now = mob.level().getGameTime();
        synchronized (MEMORIES) {
            MEMORIES.removeIf(memory -> memory.expireGameTime() < now);
            while (MEMORIES.size() >= MAX_MEMORIES) {
                MEMORIES.remove(0);
            }
            MEMORIES.add(new Memory(mob.level().dimension(), id, owner, mob.position(), now + memoryLifetimeTicks()));
        }
    }

    /** 每 20 tick 清理过期记忆。 */
    public static void cleanupMemories(long gameTime) {
        synchronized (MEMORIES) {
            MEMORIES.removeIf(memory -> memory.expireGameTime() < gameTime);
        }
    }

    /** 把主人写到子实体上，并补装 AI、清掉友军目标；{@link VoidWormSegments} 也复用这里。 */
    public static void adopt(Mob child, UUID owner) {
        SealedMobData.copyOwner(child, owner);
        SealedMobData.clearFriendlyTargets(child);
        SealedMobGoals.install(child);
    }
}
