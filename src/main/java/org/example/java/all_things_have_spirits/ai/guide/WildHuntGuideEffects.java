package org.example.java.all_things_have_spirits.ai.guide;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.EnigmaticAddonsCompat;
import org.example.java.all_things_have_spirits.item.WildHuntGuideItem;

/**
 * 狂野狩猎指南的判定与宠物加成。
 * <ul>
 *   <li>「带着指南」= 主背包 / 副手 / 「古旧书袋」（书袋口径与另外三本指南一致）；</li>
 *   <li>记录：宠物击杀的<b>敌人</b>（{@code Enemy}：僵尸、骷髅、蜘蛛、史莱姆……）各算一种，
 *       记在指南物品自身的 NBT 里；</li>
 *   <li>加成只作用在<b>携带者的宠物</b>身上：伤害走 {@link #damageMultiplier} 在
 *       {@code LivingDamageEvent} 里按比例放大（投射物 / 爆炸 / 近战都算），
 *       最大生命走 {@link #applyToPet} 给宠物挂一个 {@code MULTIPLY_TOTAL} 修饰符。</li>
 * </ul>
 * <p>加成的种类数从指南的 NBT 现读，指南被丢掉 / 收起时下一次刷新就会清掉修饰符。</p>
 */
public final class WildHuntGuideEffects {
    private static final UUID HEALTH_MODIFIER_ID = UUID.fromString("2c8e6b17-4a52-4d3f-9f6e-8b1d7c4a2e93");
    private static final String HEALTH_MODIFIER_NAME = "ats_wild_hunt_health";

    private WildHuntGuideEffects() {
    }

    /** 玩家身上第一个狂野狩猎指南（含书袋）；没有返回 {@link ItemStack#EMPTY}。 */
    public static ItemStack findGuide(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (stack.getItem() instanceof WildHuntGuideItem) {
                return stack;
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (stack.getItem() instanceof WildHuntGuideItem) {
                return stack;
            }
        }
        ItemStack inBag = EnigmaticAddonsCompat.findItemInBag(player, All_things_have_spirits.WILD_HUNT_GUIDE.get());
        return inBag == null ? ItemStack.EMPTY : inBag;
    }

    /** 指南里已经记了多少种敌人（没有指南 = 0）。 */
    public static int huntedTypes(Player player) {
        if (!Config.guideEnabled || !Config.wildHuntGuideEnabled) {
            return 0;
        }
        ItemStack guide = findGuide(player);
        return guide.isEmpty() ? 0 : WildHuntGuideItem.huntedCount(guide);
    }

    /** 宠物击杀的敌人记进主人的指南；返回 true 表示新增了一种。 */
    public static boolean recordKill(Player owner, EntityType<?> type) {
        if (owner == null || type == null || !Config.guideEnabled || !Config.wildHuntGuideEnabled) {
            return false;
        }
        ItemStack guide = findGuide(owner);
        return !guide.isEmpty() && WildHuntGuideItem.recordHunt(guide, type);
    }

    /** 这一击的伤害倍率：动手的是「带着指南的玩家的宠物」时才放大，否则 1.0。 */
    public static double damageMultiplier(@Nullable DamageSource source, @Nullable LivingEntity victim) {
        if (source == null || !Config.guideEnabled || !Config.wildHuntGuideEnabled) {
            return 1.0D;
        }
        LivingEntity pet = GuideEffects.responsibleLiving(source.getEntity());
        if (pet == null || pet == victim || pet instanceof Player) {
            return 1.0D;
        }
        if (!SealedMobData.isTamedMob(pet)) {
            return 1.0D;
        }
        ServerPlayer owner = GuideEffects.onlineOwner(pet);
        if (owner == null || owner == victim) {
            return 1.0D;
        }
        int types = huntedTypes(owner);
        return types <= 0 ? 1.0D : 1.0D + Config.wildHuntDamagePerType * types;
    }

    /**
     * 把这只宠物的最大生命加成同步到 {@code huntedTypes} 档（幂等；{@code 0} 表示清掉）。
     * 生命上限变小时把当前血量夹回去，避免留下超过上限的血。
     */
    public static void applyToPet(Mob pet, int huntedTypes) {
        if (pet == null) {
            return;
        }
        double amount = huntedTypes <= 0 ? 0.0D : Config.wildHuntHealthPerType * huntedTypes;
        AttributeInstance maxHealth = pet.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth != null) {
            AttributeModifier existing = maxHealth.getModifier(HEALTH_MODIFIER_ID);
            if (amount <= 0.0D) {
                if (existing != null) {
                    maxHealth.removeModifier(HEALTH_MODIFIER_ID);
                }
            } else if (existing == null
                    || existing.getOperation() != AttributeModifier.Operation.MULTIPLY_TOTAL
                    || Math.abs(existing.getAmount() - amount) > 1.0E-6D) {
                maxHealth.removeModifier(HEALTH_MODIFIER_ID);
                maxHealth.addPermanentModifier(new AttributeModifier(HEALTH_MODIFIER_ID, HEALTH_MODIFIER_NAME,
                        amount, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
        if (pet.getHealth() > pet.getMaxHealth()) {
            pet.setHealth(pet.getMaxHealth());
        }
    }

    /** 敌人口径：{@code Enemy}（怪物 / 史莱姆 / 恶魂 / 幻翼等），玩家与动物都不算。 */
    public static boolean isHuntTarget(@Nullable LivingEntity victim) {
        return victim instanceof net.minecraft.world.entity.monster.Enemy && !(victim instanceof Player);
    }

    /** 便于日志与测试：把实体类型写成 {@code namespace:path}。 */
    @Nullable
    public static ResourceLocation idOf(EntityType<?> type) {
        return type == null ? null : ForgeRegistries.ENTITY_TYPES.getKey(type);
    }
}
