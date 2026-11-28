package org.example.java.all_things_have_spirits.attribute;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * 好感度的读写、等级换算与属性加成。
 * 好感等级永远由好感度推导：0 -> 0 级，1-200 -> 1 级，201-400 -> 2 级，……，801-1000 -> 5 级。
 * 每级：+5% 攻击伤害、+5% 最大生命、+2 护甲、+3% 移动速度。
 * 满好感（1000）时额外：再 +10% 攻击伤害、+10% 最大生命、+3 护甲，并免疫不大于 1 点的伤害。
 */
public final class FavorAttributes {

    public static final double DAMAGE_PER_LEVEL = 0.05D;
    public static final double HEALTH_PER_LEVEL = 0.05D;
    public static final double ARMOR_PER_LEVEL = 2.0D;
    public static final double SPEED_PER_LEVEL = 0.03D;

    /** 好感度满值（1000）时的额外加成。 */
    public static final double MAX_DAMAGE_BONUS = 0.10D;
    public static final double MAX_HEALTH_BONUS = 0.10D;
    public static final double MAX_ARMOR_BONUS = 3.0D;

    /** 满好感时完全免疫的伤害上限（含等于）。 */
    public static final float MAX_IMMUNE_DAMAGE = 1.0F;

    /** 固定 UUID：同一条加成反复刷新时靠它替换，不会叠加。 */
    private static final UUID DAMAGE_ID = UUID.fromString("3f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e6f");
    private static final UUID HEALTH_ID = UUID.fromString("4f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e70");
    private static final UUID ARMOR_ID = UUID.fromString("5f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e71");
    private static final UUID SPEED_ID = UUID.fromString("6f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e72");
    private static final UUID MAX_DAMAGE_ID = UUID.fromString("7f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e73");
    private static final UUID MAX_HEALTH_ID = UUID.fromString("8f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e74");
    private static final UUID MAX_ARMOR_ID = UUID.fromString("9f1c8a3e-9c1e-4d5b-a0a1-1a2b3c4d5e75");

    private FavorAttributes() {
    }

    /** 好感度 -> 好感等级。0 点没有等级；每 200 点进一级，封顶 5。 */
    public static double levelFor(double favor) {
        if (favor <= 0.0D) {
            return 0.0D;
        }
        double level = Math.ceil(favor / ModAttributes.FAVOR_PER_LEVEL);
        return Math.min(level, ModAttributes.LEVEL_MAX);
    }

    public static double getFavor(LivingEntity entity) {
        AttributeInstance instance = entity.getAttribute(ModAttributes.FAVOR.get());
        return instance == null ? 0.0D : instance.getValue();
    }

    public static double getLevel(LivingEntity entity) {
        AttributeInstance instance = entity.getAttribute(ModAttributes.FAVOR_LEVEL.get());
        return instance == null ? 0.0D : instance.getValue();
    }

    /** 直接设定好感度，并立刻同步等级与加成。 */
    public static void setFavor(LivingEntity entity, double favor) {
        if (entity instanceof Player) {
            return;
        }
        AttributeInstance favorInstance = entity.getAttribute(ModAttributes.FAVOR.get());
        if (favorInstance == null) {
            return;
        }
        favorInstance.setBaseValue(Mth.clamp(favor, 0.0D, ModAttributes.FAVOR_MAX));
        refresh(entity);
    }

    public static void addFavor(LivingEntity entity, double delta) {
        setFavor(entity, getFavor(entity) + delta);
    }

    /** 按当前好感度重算等级并重挂加成。幂等。 */
    public static void refresh(LivingEntity entity) {
        if (entity instanceof Player) {
            return;
        }
        double level = levelFor(getFavor(entity));

        AttributeInstance levelInstance = entity.getAttribute(ModAttributes.FAVOR_LEVEL.get());
        if (levelInstance != null && levelInstance.getBaseValue() != level) {
            levelInstance.setBaseValue(level);
        }

        apply(entity, Attributes.ATTACK_DAMAGE, DAMAGE_ID, "favor_damage",
                level * DAMAGE_PER_LEVEL, AttributeModifier.Operation.MULTIPLY_BASE);
        apply(entity, Attributes.MAX_HEALTH, HEALTH_ID, "favor_health",
                level * HEALTH_PER_LEVEL, AttributeModifier.Operation.MULTIPLY_BASE);
        apply(entity, Attributes.ARMOR, ARMOR_ID, "favor_armor",
                level * ARMOR_PER_LEVEL, AttributeModifier.Operation.ADDITION);
        apply(entity, Attributes.MOVEMENT_SPEED, SPEED_ID, "favor_speed",
                level * SPEED_PER_LEVEL, AttributeModifier.Operation.MULTIPLY_BASE);

        double maxScale = isMaxFavor(entity) ? 1.0D : 0.0D;
        apply(entity, Attributes.ATTACK_DAMAGE, MAX_DAMAGE_ID, "favor_max_damage",
                maxScale * MAX_DAMAGE_BONUS, AttributeModifier.Operation.MULTIPLY_BASE);
        apply(entity, Attributes.MAX_HEALTH, MAX_HEALTH_ID, "favor_max_health",
                maxScale * MAX_HEALTH_BONUS, AttributeModifier.Operation.MULTIPLY_BASE);
        apply(entity, Attributes.ARMOR, MAX_ARMOR_ID, "favor_max_armor",
                maxScale * MAX_ARMOR_BONUS, AttributeModifier.Operation.ADDITION);

        if (entity.getHealth() > entity.getMaxHealth()) {
            entity.setHealth(entity.getMaxHealth());
        }
    }

    /** 好感度是否已满（1000 点），满好感才有额外加成与伤害免疫。 */
    public static boolean isMaxFavor(LivingEntity entity) {
        return getFavor(entity) >= ModAttributes.FAVOR_MAX;
    }

    /** 等级与加成是否已经和好感度一致（不需要刷新）。 */
    public static boolean isInSync(LivingEntity entity) {
        double expected = levelFor(getFavor(entity));
        if (getLevel(entity) != expected) {
            return false;
        }
        AttributeInstance damage = entity.getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null && (damage.getModifier(DAMAGE_ID) != null) != (expected != 0.0D)) {
            return false;
        }
        if (damage != null && (damage.getModifier(MAX_DAMAGE_ID) != null) != isMaxFavor(entity)) {
            return false;
        }
        return true;
    }

    private static void apply(LivingEntity entity, Attribute attribute, UUID id, String name,
                              double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(id);
        if (amount != 0.0D) {
            instance.addTransientModifier(new AttributeModifier(id, name, amount, operation));
        }
    }
}
