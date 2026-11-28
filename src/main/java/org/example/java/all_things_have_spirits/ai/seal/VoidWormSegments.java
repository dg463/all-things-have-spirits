package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Alex's Mobs「虚空蠕虫」的肢节主人同步。
 * <p>
 * 虚空蠕虫由一串**独立实体**组成：头是 {@code alexsmobs:void_worm}（Mob），身上每一节是
 * {@code alexsmobs:void_worm_part}（只继承 {@link LivingEntity}，不是 Mob），用 child id 串成一条链。
 * 原模组的分裂逻辑在 {@code EntityVoidWormPart#die}：某一节被打死时，把它的子节改挂到一条**新建的**
 * {@code EntityVoidWorm} 上，于是「一虫变两虫」。新虫是全新实体，不会带着本模组写在头虫上的主人标签，
 * 于是断开的那条就成了野生的。</p>
 * <p>本类做两件事，全部通过注册名 + 反射（没有编译期依赖，未安装 Alex's Mobs 时完全空转）：</p>
 * <ol>
 *   <li><b>驯服时把整条肢节链一起打标签</b>（{@link #syncSegments(LivingEntity)}，由
 *       {@link SealedMobData#copyOwner} 统一触发）；肢节进世界时也会自己继承父链上的主人
 *       （{@link #onPartJoin(Entity)}），所以之后重新长出来的肢节同样是「已驯服」。</li>
 *   <li><b>分裂出来的新虫继承主人</b>（{@link #onWormJoin(Entity)}）：分裂时新虫会接管被打死那一节的子节，
 *       而 {@code addFreshEntity} 发生在 {@code setSplitter/setSplitFromUuid} 之前，所以 join 事件里
 *       唯一可靠的线索就是「子肢节身上已有的主人标签」（这也正是必须先同步肢节的原因）；
 *       另外还保留两条兜底：原模组记录的分裂来源 UUID、附近最近的已封印虚空蠕虫。</li>
 * </ol>
 */
public final class VoidWormSegments {
    private static final ResourceLocation WORM_ID = new ResourceLocation("alexsmobs", "void_worm");
    private static final ResourceLocation PART_ID = new ResourceLocation("alexsmobs", "void_worm_part");
    /** 遍历肢节链的安全上限，防止异常数据造成死循环。 */
    private static final int MAX_SEGMENTS = 128;

    private static final Map<String, Method> METHODS = new HashMap<>();
    private static final Set<String> MISSING = new HashSet<>();

    private VoidWormSegments() {
    }

    public static boolean isVoidWorm(@Nullable Entity entity) {
        return hasType(entity, WORM_ID);
    }

    public static boolean isVoidWormPart(@Nullable Entity entity) {
        return hasType(entity, PART_ID);
    }

    private static boolean hasType(@Nullable Entity entity, ResourceLocation id) {
        return entity != null && id.equals(ForgeRegistries.ENTITY_TYPES.getKey(entity.getType()));
    }

    /**
     * 给整条肢节链打上主人的封印标签（幂等）。由 {@link SealedMobData#copyOwner} 在每次封印时调用，
     * 读档修复也复用：只对「已封印的虚空蠕虫」生效，其它生物直接返回。
     */
    public static void syncSegments(@Nullable LivingEntity worm) {
        if (!(worm instanceof Mob mob) || mob.level().isClientSide() || !isVoidWorm(mob)) {
            return;
        }
        if (!Config.voidWormSegmentSync) {
            return;
        }
        UUID owner = SealedMobData.getOwnerUUID(mob);
        if (owner == null) {
            return;
        }
        // 主路径：沿 child 链走完整条虫身（肢节可能离头很远，AABB 扫不到）
        Entity child = child(mob);
        for (int guard = 0; child != null && guard < MAX_SEGMENTS; guard++) {
            if (!(child instanceof LivingEntity part) || !isVoidWormPart(part)) {
                break;
            }
            sealSegment(part, owner);
            child = child(part);
        }
        // 兜底：断链残留的肢节（父链指向这只虫，但不在 child 链上）
        if (mob.level() instanceof ServerLevel level) {
            for (LivingEntity candidate : level.getEntitiesOfClass(LivingEntity.class,
                    mob.getBoundingBox().inflate(Config.voidWormSegmentScanRadius))) {
                if (candidate != mob && isVoidWormPart(candidate) && wormOf(candidate) == mob) {
                    sealSegment(candidate, owner);
                }
            }
        }
    }

    /**
     * 肢节刚进世界时调用：父链上的头虫若已被封印，这一节也继承主人。
     * 覆盖「先驯服、后长肢节」和「读档时肢节晚于头虫加载」两种情况。
     */
    public static boolean onPartJoin(@Nullable Entity entity) {
        if (!(entity instanceof LivingEntity part) || part.level().isClientSide() || !isVoidWormPart(part)) {
            return false;
        }
        if (SealedMobData.isSealed(part)) {
            return true;
        }
        LivingEntity worm = wormOf(part);
        if (worm == null) {
            return false;
        }
        UUID owner = SealedMobData.getOwnerUUID(worm);
        if (owner == null) {
            return false;
        }
        sealSegment(part, owner);
        return true;
    }

    /**
     * 虚空蠕虫刚进世界时调用。
     * <ul>
     *   <li>已经封印：顺手修复一次肢节（读档后头虫与肢节加载顺序不确定）；</li>
     *   <li>还没有肢节链：自然生成的虫，不管；</li>
     *   <li>已有肢节链但不是我们封印的：这是分裂出来的新虫，按下面的优先级找原主人。</li>
     * </ul>
     *
     * @return 是否把它认成了某位玩家的宠物
     */
    public static boolean onWormJoin(@Nullable Entity entity) {
        if (!(entity instanceof Mob worm) || worm.level().isClientSide() || !isVoidWorm(worm)) {
            return false;
        }
        if (SealedMobData.isSealed(worm)) {
            syncSegments(worm);
            return true;
        }
        // 黑白名单：被拉黑的生物不认领（肢节是附属实体，不受名单影响）
        if (!TamingRules.isTameable(worm)) {
            return false;
        }
        // 自然生成的虫在 join 时还没有肢节链；有链说明是分裂出来的
        if (childId(worm) == null && child(worm) == null) {
            return false;
        }
        UUID owner = ownerOfSplitWorm(worm);
        if (owner == null) {
            return false;
        }
        SummonOwnerLinker.adopt(worm, owner);
        return true;
    }

    @Nullable
    private static UUID ownerOfSplitWorm(Mob worm) {
        // ① 接管过来的那条肢节身上的封印标签：分裂时它原本属于已封印的母虫
        Entity child = child(worm);
        if (child instanceof LivingEntity part && isVoidWormPart(part)) {
            UUID owner = SealedMobData.getOwnerUUID(part);
            if (owner != null) {
                return owner;
            }
        }
        // ② 原模组记录的母虫 UUID（部分版本在 addFreshEntity 之前就写好了）
        UUID splitFrom = splitFromUUID(worm);
        if (splitFrom != null && worm.level() instanceof ServerLevel level) {
            Entity parent = level.getEntity(splitFrom);
            if (parent instanceof Mob mob) {
                UUID owner = SealedMobData.getOwnerUUID(mob);
                if (owner != null) {
                    return owner;
                }
            }
        }
        // ③ 兜底：最近一只已封印的虚空蠕虫（只有「确实是分裂虫」才会走到这里）
        if (worm.level() instanceof ServerLevel level) {
            Mob best = null;
            double bestDistance = Config.voidWormSplitInheritRadius * Config.voidWormSplitInheritRadius;
            for (Mob candidate : level.getEntitiesOfClass(Mob.class,
                    worm.getBoundingBox().inflate(Config.voidWormSplitInheritRadius))) {
                if (candidate == worm || !isVoidWorm(candidate) || !SealedMobData.isSealed(candidate)) {
                    continue;
                }
                double distance = candidate.distanceToSqr(worm);
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    best = candidate;
                }
            }
            if (best != null) {
                return SealedMobData.getOwnerUUID(best);
            }
        }
        return null;
    }

    private static void sealSegment(LivingEntity part, UUID owner) {
        if (SealedMobData.isSealed(part) && owner.equals(SealedMobData.getOwnerUUID(part))) {
            return;
        }
        SealedMobData.writeOwnerTag(part, owner);
    }

    // ---------- 反射：Alex's Mobs 自己的公开方法（未被混淆），装不上就静默降级 ----------

    @Nullable
    private static Entity child(Entity entity) {
        return call(entity, "getChild") instanceof Entity child ? child : null;
    }

    @Nullable
    private static UUID childId(Entity entity) {
        return call(entity, "getChildId") instanceof UUID id ? id : null;
    }

    @Nullable
    private static UUID splitFromUUID(Entity entity) {
        return call(entity, "getSplitFromUUID") instanceof UUID id ? id : null;
    }

    /** 肢节所属的头虫；父链断了（比如父体已卸载）时返回 null。 */
    @Nullable
    private static LivingEntity wormOf(LivingEntity part) {
        return call(part, "getWorm") instanceof LivingEntity worm && isVoidWorm(worm) ? worm : null;
    }

    @Nullable
    private static Object call(Object target, String name) {
        Method method = method(target.getClass(), name);
        if (method == null) {
            return null;
        }
        try {
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }

    @Nullable
    private static Method method(Class<?> type, String name) {
        String key = type.getName() + '#' + name;
        Method cached = METHODS.get(key);
        if (cached != null || MISSING.contains(key)) {
            return cached;
        }
        try {
            Method found = type.getMethod(name);
            found.setAccessible(true);
            METHODS.put(key, found);
            return found;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            MISSING.add(key);
            return null;
        }
    }
}
