package org.example.java.all_things_have_spirits.event;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 状态效果的战斗结算：
 * <ul>
 *   <li>健壮：攻击者每级使造成的全部伤害 +10%（近战、箭、投掷物都算，箭的 getEntity() 是发射者）；</li>
 *   <li>活力：只用属性修饰符，不需要事件。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EffectEvents {
    private static final float ROBUST_PER_LEVEL = 0.1F;

    private EffectEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof LivingEntity living)) {
            return;
        }
        MobEffectInstance instance = living.getEffect(All_things_have_spirits.ROBUST_EFFECT.get());
        if (instance == null) {
            return;
        }
        float multiplier = 1.0F + ROBUST_PER_LEVEL * (instance.getAmplifier() + 1);
        event.setAmount(event.getAmount() * multiplier);
    }
}
