package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;

import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;

/**
 * 驯养革新（Domestication Innovation）项圈标签兼容的判定层。
 * <p>
 * DI 把「项圈标签」存成宠物附魔（Citadel 实体数据 {@code StoredPetEnchantments}/{@code HasPetCollar}），
 * 但它的宠物判定 {@code TameableUtils} 只认原版 {@code TamableAnimal} 与 DI 自己给狐狸/兔子/青蛙/美西螈/马
 * 注入的 {@code ModifedToBeTameable}，不读本模组的封印 NBT。这里只负责把「封印主人」翻译成 DI 能理解的
 * 查询结果，实际附魔写入/效果 tick 仍完全由 DI 负责。
 * <p>
 * 全部走 {@link Mob#getPersistentData()} 与 {@link SealOwnerNetwork} 的既有数据，不新增实体数据字段、
 * 不改网络协议、不直接碰 Citadel/DI 的类；未安装 DI 时也不会被加载执行。
 */
public final class DomesticationCompat {
    /** DI 的模组 id（见其 mods.toml）。 */
    public static final String MOD_ID = "domesticationinnovation";
    private static final String TAMEABLE_UTILS =
            "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils";
    private static final String[] REQUIRED_METHODS = {
            "isTamed", "couldBeTamed", "isPetOf", "getOwnerOf", "getOwnerUUIDOf", "setOwnerUUIDOf"
    };
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean apiWarningLogged;

    private DomesticationCompat() {
    }

    public static boolean isDiLoaded() {
        return ModList.get() != null && ModList.get().isLoaded(MOD_ID);
    }

    /** 通用配置开关；未加载配置时保持默认开启。 */
    public static boolean isEnabled() {
        return Config.domesticationInnovationCompat;
    }

    /** 是否应被 DI 视为「已驯服宠物」：仅本模组封印、且兼容开关开启的生物。 */
    public static boolean isSealTamed(@Nullable Entity entity) {
        return isEnabled() && entity instanceof Mob mob && getSealOwner(mob) != null;
    }

    /**
     * 封印主人 UUID。服务端读持久化 NBT（权威）；客户端读 {@link SealOwnerNetwork} 的 S2C 缓存
     * （NBT 不下发，未收到同步包时返回 null，只影响 DI 的客户端表现，服务端效果不受影响）。
     */
    @Nullable
    public static UUID getSealOwner(Mob mob) {
        if (mob.level().isClientSide()) {
            return SealOwnerNetwork.getClientOwner(mob.getId());
        }
        return SealedMobData.isSealed(mob) ? SealedMobData.getOwnerUUID(mob) : null;
    }

    public static boolean isSealPetOf(@Nullable Player player, @Nullable Entity entity) {
        if (player == null || !(entity instanceof Mob mob)) {
            return false;
        }
        UUID owner = getSealOwner(mob);
        return owner != null && owner.equals(player.getUUID());
    }

    /** 解析封印主人实体：服务端查实体表（离线/跨维度返回 null），客户端在玩家列表里找。 */
    @Nullable
    public static LivingEntity getSealOwnerEntity(@Nullable Entity entity) {
        if (!(entity instanceof Mob mob)) {
            return null;
        }
        UUID owner = getSealOwner(mob);
        if (owner == null) {
            return null;
        }
        Level level = mob.level();
        if (level instanceof ServerLevel serverLevel) {
            Entity found = serverLevel.getEntity(owner);
            return found instanceof LivingEntity living ? living : null;
        }
        for (Player player : level.players()) {
            if (player.getUUID().equals(owner)) {
                return player;
            }
        }
        return null;
    }

    /**
     * 只对已封印生物转移主人（DI 的 Deed of Ownership 条目）。复用 {@link SealedMobData#copyOwner(Mob, UUID)}：
     * 写 NBT、广播客户端、同步原版马主人、Boss 血条与驯服策略。客户端/非封印生物直接忽略。
     */
    public static void transferSealOwner(@Nullable Entity entity, @Nullable UUID owner) {
        if (owner == null || entity == null || entity.level().isClientSide()) {
            return;
        }
        if (entity instanceof Mob mob && SealedMobData.isSealed(mob)) {
            SealedMobData.copyOwner(mob, owner);
        }
    }

    /**
     * 启动自检：DI 已安装时用反射确认 {@code TameableUtils} 的六个方法还在，供整合包排查版本不匹配。
     * 反射只读、不初始化目标类；缺失时只警告一次，Mixin 侧仍按 {@code require = 0} 静默降级。
     */
    public static void initApiCheck() {
        if (!isDiLoaded() || apiWarningLogged) {
            return;
        }
        try {
            Class<?> type = Class.forName(TAMEABLE_UTILS, false, DomesticationCompat.class.getClassLoader());
            for (String name : REQUIRED_METHODS) {
                if (!hasStaticMethod(type, name)) {
                    apiWarningLogged = true;
                    LOGGER.warn("Domestication Innovation is installed but {}#{} is missing; "
                            + "collar-tag compatibility is partially disabled", TAMEABLE_UTILS, name);
                    return;
                }
            }
            LOGGER.info("Domestication Innovation detected: sealed pets are treated as DI pets "
                    + "(collar tags and their enchantments are enabled)");
        } catch (Throwable cause) {
            apiWarningLogged = true;
            LOGGER.warn("Domestication Innovation is installed but its pet API could not be inspected; "
                    + "collar-tag compatibility may be unavailable", cause);
        }
    }

    private static boolean hasStaticMethod(Class<?> type, String name) {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name) && Modifier.isStatic(method.getModifiers())) {
                return true;
            }
        }
        return false;
    }
}
