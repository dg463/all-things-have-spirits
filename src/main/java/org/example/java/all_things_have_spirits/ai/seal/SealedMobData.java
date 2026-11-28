package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.ElderGuardian;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraftforge.common.Tags;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;

/**
 * 驯契印在生物身上留下的「主人标签」。
 * 数据存在 Forge 的持久化 NBT 里（和本项目小鸡喂食器的 AtsFeederLastFed 同样思路），
 * 不需要新增 capability，也不会改动原版实体的序列化结构。
 */
public final class SealedMobData {
    /** 主人 UUID。 */
    public static final String OWNER_KEY = "AtsSealOwner";
    /** 是否已被驯契印驯服。 */
    public static final String TAMED_KEY = "AtsSealTamed";
    /** 便于 /tag 查看的实体标签。 */
    public static final String SEALED_TAG = "ats_sealed";
    /** 当前模式（FOLLOW / STAY / WANDER）。 */
    public static final String MODE_KEY = "AtsSealMode";

    private SealedMobData() {
    }

    /**
     * 任意 LivingEntity 的封印判定。
     * <p>不能只看 {@code instanceof Mob}：多体生物（例如 Alex's Mobs 虚空蠕虫的
     * {@code EntityVoidWormPart}）只继承 {@link LivingEntity}，肢节同样要能被标成「已驯服友军」。</p>
     */
    public static boolean isSealed(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        return data.getBoolean(TAMED_KEY) && data.hasUUID(OWNER_KEY);
    }

    public static boolean isSealed(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        return data.getBoolean(TAMED_KEY) && data.hasUUID(OWNER_KEY);
    }

    /** 当前模式；未设置时默认跟随。 */
    public static SealedMobMode getMode(Mob mob) {
        return SealedMobMode.byNameOrDefault(mob.getPersistentData().getString(MODE_KEY));
    }

    /** 切换模式，并同步可驯服宠物（狼/猫等）的坐姿与寻路。 */
    public static void setMode(Mob mob, SealedMobMode mode) {
        mob.getPersistentData().putString(MODE_KEY, mode.name());
        if (mob instanceof TamableAnimal pet && pet.isTame()) {
            pet.setOrderedToSit(mode == SealedMobMode.STAY);
        }
        if (mode == SealedMobMode.STAY && mob.getNavigation() != null) {
            mob.getNavigation().stop();
        }
    }

    @Nullable
    public static UUID getOwnerUUID(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        return data.hasUUID(OWNER_KEY) ? data.getUUID(OWNER_KEY) : null;
    }

    /** 非 Mob 实体（多体生物的肢节）读取主人；语义与 {@link #getOwnerUUID(Mob)} 一致。 */
    @Nullable
    public static UUID getOwnerUUID(LivingEntity entity) {
        CompoundTag data = entity.getPersistentData();
        return data.hasUUID(OWNER_KEY) ? data.getUUID(OWNER_KEY) : null;
    }

    /** 写入主人标签：持久化、防刷怪消失、同时打上 /tag 可见的标记。 */
    public static void setOwner(Mob mob, Player owner) {
        copyOwner(mob, owner.getUUID());
    }

    /**
     * 只按 UUID 写入主人标签，不要求主人在线。
     * <p>第三方模组的召唤物/分裂体在原主人离线时也要能继承主人，所以把「写标签」和「玩家对象」拆开；
     * 行为与 {@link #setOwner(Mob, Player)} 完全一致。</p>
     */
    public static void copyOwner(Mob mob, UUID ownerUUID) {
        writeOwnerTag(mob, ownerUUID);
        // 马/驴/骡自己实现了 OwnableEntity（getOwnerUUID 读原版 Tame / Owner 字段），
        // 只写我们的 NBT 会被它的实现覆盖，所以要同步写一份原版驯服数据。
        if (mob instanceof AbstractHorse horse) {
            if (!horse.isTamed()) {
                horse.setTamed(true);
            }
            if (!ownerUUID.equals(horse.getOwnerUUID())) {
                horse.setOwnerUUID(ownerUUID);
            }
        }
        // 已驯服的 boss 不再显示 boss 血条（凋灵；末影龙由 EndDragonFightMixin 在 tick 里处理）
        SealedBossBars.hide(mob);
        // 立刻应用「驯服后不再变回敌对状态」的原版补丁（不僵尸化、不加入袭击）
        applyTamedPolicies(mob);
        // 多体生物（虚空蠕虫）：整条肢节链一起打标签，否则肢节被砍断后分裂出的那条是野生的
        VoidWormSegments.syncSegments(mob);
    }

    /**
     * 只写「主人标签」本身：持久化 NBT、/tag 可见标记、防刷怪消失、客户端主人同步。
     * <p>给不是 {@link Mob} 的实体用（多体生物的肢节只继承 LivingEntity）；
     * 马/血条/驯服策略等 Mob 专属处理仍由 {@link #copyOwner(Mob, UUID)} 负责。</p>
     */
    public static void writeOwnerTag(LivingEntity entity, UUID ownerUUID) {
        CompoundTag data = entity.getPersistentData();
        data.putUUID(OWNER_KEY, ownerUUID);
        data.putBoolean(TAMED_KEY, true);
        entity.addTag(SEALED_TAG);
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        // 把主人 UUID 发给正在追踪该生物的客户端（好感度放大镜 / 梳子要在客户端判断主人）
        SealOwnerNetwork.broadcast(entity, ownerUUID);
    }

    /**
     * 驯服后需要一次性打上的原版状态补丁，读档/戒指放出时也会经由 {@link SealedMobGoals#install(Mob)} 重复调用：
     * <ul>
     *   <li>猪灵、猪灵蛮兵、疣猪兽：主世界不再僵尸化（原版只对「非敌对状态」的个体永久免疫）；</li>
     *   <li>灾厄村民：不再加入袭击，并从当前袭击中除名。</li>
     * </ul>
     */
    public static void applyTamedPolicies(Mob mob) {
        if (mob.level().isClientSide) {
            return;
        }
        if (mob instanceof AbstractPiglin piglin) {
            piglin.setImmuneToZombification(true);
        }
        if (mob instanceof Hoglin hoglin) {
            hoglin.setImmuneToZombification(true);
        }
        if (mob instanceof Raider raider) {
            raider.setCanJoinRaid(false);
            Raid raid = raider.getCurrentRaid();
            if (raid != null) {
                raid.removeFromRaid(raider, false);
            }
            raider.setCurrentRaid(null);
        }
    }

    /** 按 UUID 在玩家列表里找主人，跨维度可用；主人不在线时返回 null。 */
    @Nullable
    public static ServerPlayer findOwner(Mob mob) {
        if (!isSealed(mob) || !(mob.level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        UUID ownerUUID = getOwnerUUID(mob);
        if (ownerUUID == null) {
            return null;
        }
        ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerUUID);
        if (owner != null) {
            return owner;
        }
        // GameTest / 模组召唤出的 ServerPlayer 可能不在玩家列表里，退回实体表再找一次；
        // 真实玩家始终能在 PlayerList 命中，不会走到这里。
        return serverLevel.getEntity(ownerUUID) instanceof ServerPlayer serverPlayer ? serverPlayer : null;
    }

    /** 主人显示名：在线时取游戏名，离线回退 UUID 前 8 位（Jade 在查不到名字时自己显示 ???）。 */
    public static String describeOwner(Mob mob) {
        ServerPlayer owner = findOwner(mob);
        if (owner != null) {
            return owner.getGameProfile().getName();
        }
        UUID ownerUUID = getOwnerUUID(mob);
        return ownerUUID == null ? "-" : ownerUUID.toString().substring(0, 8);
    }

    public static boolean isOwner(Mob mob, @Nullable Entity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        UUID ownerUUID = getOwnerUUID(mob);
        return ownerUUID != null && ownerUUID.equals(player.getUUID());
    }

    /** 战斗保护用的主人识别；不写入或替换任何原生主人数据。 */
    public static boolean isTamedOwner(Mob mob, @Nullable Entity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        if (GoetyOwnershipCompat.isNativeServant(mob)) {
            return GoetyOwnershipCompat.isOwnedBy(mob, player);
        }
        if (isSealed(mob) && isOwner(mob, player)) {
            return true;
        }
        if (mob instanceof TamableAnimal pet && pet.isTame() && player.getUUID().equals(pet.getOwnerUUID())) {
            return true;
        }
        if (mob instanceof AbstractHorse horse && horse.isTamed() && player.getUUID().equals(horse.getOwnerUUID())) {
            return true;
        }
        return GoetyOwnershipCompat.isOwnedBy(mob, player);
    }

    /** 原版宠物、封印生物和非敌对有主Goety仆从统一参与友军保护。 */
    public static boolean isTamedMob(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        if (GoetyOwnershipCompat.isNativeServant(entity)) {
            return GoetyOwnershipCompat.isFriendlyServant(entity);
        }
        if (isSealed(entity)) {
            return true;
        }
        if (entity instanceof TamableAnimal tamable && tamable.isTame()) {
            return true;
        }
        return (entity instanceof AbstractHorse horse && horse.isTamed())
                || GoetyOwnershipCompat.isFriendlyServant(entity);
    }

    /** 任意已驯服生物（不同主人、原版驯服宠物都算）都视为友军，避免宠物之间内耗。 */
    public static boolean isFriendly(Mob mob, @Nullable LivingEntity other) {
        return other != null && other != mob && isTamedMob(other);
    }

    /**
     * 驯服成功的瞬间调用：清掉附近正锁定这只生物的友军目标，
     * 避免「A 先锁定 B、B 随后被驯服」导致的持续互殴；距离外的漏网目标由伤害事件兜底。
     */
    public static void clearFriendlyTargets(Mob newlyTamed) {
        if (newlyTamed.level().isClientSide) {
            return;
        }
        if (newlyTamed.getTarget() != null) {
            newlyTamed.setTarget(null);
        }
        for (Mob other : newlyTamed.level().getEntitiesOfClass(Mob.class,
                newlyTamed.getBoundingBox().inflate(Config.protectRange))) {
            if (other != newlyTamed && isTamedMob(other) && other.getTarget() == newlyTamed) {
                other.setTarget(null);
            }
        }
    }

    /** 每个生物更新后只清理无效友军目标；没有目标/仇恨时不做兼容反射。 */
    public static void clearFriendlyAggression(Mob mob) {
        if (mob.level().isClientSide()) {
            return;
        }
        LivingEntity target = SealedWardenTargeting.currentTarget(mob);
        LivingEntity revenge = mob.getLastHurtByMob();
        if ((target == null && revenge == null) || !isTamedMob(mob)) {
            return;
        }
        if (target != null && (isTamedOwner(mob, target) || isFriendly(mob, target))) {
            SealedWardenTargeting.clear(mob);
        }
        if (revenge != null && (isTamedOwner(mob, revenge) || isFriendly(mob, revenge))) {
            mob.setLastHurtByMob(null);
        }
    }

    /** 目标是否可以被这只驯契生物攻击：存活、同维度、不是主人、不是任何驯契生物。 */
    public static boolean isAttackable(Mob mob, @Nullable LivingEntity candidate) {
        if (candidate == null || candidate == mob || !candidate.isAlive()) {
            return false;
        }
        if (candidate.level() != mob.level()) {
            return false;
        }
        return !isTamedOwner(mob, candidate) && !isFriendly(mob, candidate);
    }

    /** boss 判定：Forge 的 forge:bosses 标签 + 原版 boss 类兜底 + 两个 boss 血条生物。 */
    public static boolean isBoss(Mob mob) {
        return mob.getType().is(Tags.EntityTypes.BOSSES)
                || mob instanceof EnderDragon
                || mob instanceof WitherBoss
                || mob instanceof Warden
                || mob instanceof ElderGuardian;
    }

    /** 原版「敌对生物」接口。 */
    public static boolean isHostile(LivingEntity entity) {
        return entity instanceof Enemy;
    }
}
