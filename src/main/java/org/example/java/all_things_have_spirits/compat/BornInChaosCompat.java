package org.example.java.all_things_have_spirits.compat;

import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 生于混沌（Born in Chaos）兼容，全部按注册表 id 查询，不硬依赖该模组。
 * <p>
 * 「混沌恶灵」{@code born_in_chaos_v1:spiritof_chaos} 的附身机制：给目标挂
 * {@code born_in_chaos_v1:obsession}（执念）效果；目标带该效果死亡时，原版会在原地 spawn
 * 一只全新（未驯服）的恶灵。
 */
public final class BornInChaosCompat {
    public static final ResourceLocation SPIRIT_OF_CHAOS_ID =
            new ResourceLocation("born_in_chaos_v1", "spiritof_chaos");
    public static final ResourceLocation OBSESSION_EFFECT_ID =
            new ResourceLocation("born_in_chaos_v1", "obsession");

    private BornInChaosCompat() {
    }

    @Nullable
    public static EntityType<?> spiritType() {
        return ForgeRegistries.ENTITY_TYPES.getValue(SPIRIT_OF_CHAOS_ID);
    }

    @Nullable
    public static MobEffect obsessionEffect() {
        return ForgeRegistries.MOB_EFFECTS.getValue(OBSESSION_EFFECT_ID);
    }

    /** 是否装了 Born in Chaos（恶灵与执念效果都能查到）。 */
    public static boolean isLoaded() {
        return spiritType() != null && obsessionEffect() != null;
    }

    public static boolean isChaosSpirit(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        EntityType<?> type = spiritType();
        return type != null && entity.getType() == type;
    }

    public static boolean isPossessed(@Nullable LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        MobEffect effect = obsessionEffect();
        return effect != null && entity.hasEffect(effect);
    }

    /** 给目标挂上执念（不造成伤害）。 */
    public static boolean possess(LivingEntity host, int durationTicks) {
        MobEffect effect = obsessionEffect();
        if (effect == null || durationTicks <= 0) {
            return false;
        }
        return host.addEffect(new MobEffectInstance(effect, durationTicks, 0));
    }

    /** 移除执念（用于拦截原版死亡生成、改由我们生成已驯服的恶灵）。 */
    public static void clearPossession(LivingEntity host) {
        MobEffect effect = obsessionEffect();
        if (effect != null && host.hasEffect(effect)) {
            host.removeEffect(effect);
        }
    }

    /**
     * 在指定坐标生成一只混沌恶灵，并写入主人（= 已驯服）。
     *
     * @return 生成的恶灵；模组未加载或生成失败时为 null
     */
    @Nullable
    public static Mob spawnOwnedSpirit(ServerLevel level, double x, double y, double z, UUID owner) {
        EntityType<?> type = spiritType();
        if (type == null) {
            return null;
        }
        Entity created = type.create(level);
        if (!(created instanceof Mob spirit)) {
            return null;
        }
        spirit.moveTo(x, y, z, spirit.getYRot(), spirit.getXRot());
        if (!level.addFreshEntity(spirit)) {
            return null;
        }
        SealedMobData.copyOwner(spirit, owner);
        return spirit;
    }
}