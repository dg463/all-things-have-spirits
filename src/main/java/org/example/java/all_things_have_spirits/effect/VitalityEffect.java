package org.example.java.all_things_have_spirits.effect;

import java.util.UUID;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * 活力：每级使生命上限提高 20%（叠加在原版最大生命值上）。
 * MULTIPLY_TOTAL 会按效果等级线性放大：I 级 x1.2，II 级 x1.4。
 */
public class VitalityEffect extends MobEffect {
    private static final UUID HEALTH_MODIFIER_ID = UUID.fromString("b3f1f0f2-7a6a-4a1a-9d2e-1b1f7d4c5e60");

    public VitalityEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xE53935);
        this.addAttributeModifier(Attributes.MAX_HEALTH, HEALTH_MODIFIER_ID.toString(), 0.2D,
                AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}
