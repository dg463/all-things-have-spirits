package org.example.java.all_things_have_spirits.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 健壮：每级使造成的全部伤害提高 10%。
 * 伤害乘算在 {@link org.example.java.all_things_have_spirits.event.EffectEvents} 里完成。
 */
public class RobustEffect extends MobEffect {
    public RobustEffect() {
        super(MobEffectCategory.BENEFICIAL, 0xFFB300);
    }
}
