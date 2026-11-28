package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.compat.GoetyServantCompat;

/**
 * 转换成诡厄巫法仆从时，原生物的属性（含指令加的额外血量 / 改过的基础值）与状态效果必须一起搬过去。
 * <p>用真实 Goety {@code goety:zombie_servant}，只在该可选测试套件里运行。</p>
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GoetyServantAttributeGameTests {
    private static final ResourceLocation ZOMBIE_SERVANT = new ResourceLocation("goety", "zombie_servant");

    private static Zombie zombie(GameTestHelper h) {
        Zombie zombie = EntityType.ZOMBIE.create(h.getLevel());
        h.assertTrue(zombie != null, "Could not create a zombie");
        BlockPos pos = h.absolutePos(new BlockPos(12, 2, 12));
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        zombie.setNoAi(true);
        h.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    private static Mob convert(GameTestHelper h, Zombie original) {
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(ZOMBIE_SERVANT), "Goety test dependency missing");
        Player player = h.makeMockPlayer();
        Mob servant = GoetyServantCompat.convert(original, player);
        h.assertTrue(servant != null, "Conversion to a Goety servant failed");
        h.assertTrue(ZOMBIE_SERVANT.equals(ForgeRegistries.ENTITY_TYPES.getKey(servant.getType())),
                "Unexpected servant type: " + ForgeRegistries.ENTITY_TYPES.getKey(servant.getType()));
        h.assertTrue(original.isRemoved(), "Original zombie was not replaced");
        return servant;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void servantKeepsCommandAddedHealthModifier(GameTestHelper h) {
        Zombie original = zombie(h);
        AttributeInstance maxHealth = original.getAttribute(Attributes.MAX_HEALTH);
        h.assertTrue(maxHealth != null, "Zombie has no max health attribute");
        maxHealth.addPermanentModifier(new AttributeModifier(UUID.randomUUID(),
                "ats_test_extra_health", 280.0D, AttributeModifier.Operation.ADDITION));
        original.setHealth(150.0F);
        Mob servant = convert(h, original);
        h.assertTrue(Math.abs(servant.getMaxHealth() - 300.0F) < 0.01F,
                "Servant lost the command-added extra health: " + servant.getMaxHealth());
        h.assertTrue(Math.abs(servant.getHealth() - 150.0F) < 0.01F,
                "Servant lost the absolute health: " + servant.getHealth() + "/" + servant.getMaxHealth());
        servant.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void servantKeepsCommandSetBaseHealth(GameTestHelper h) {
        Zombie original = zombie(h);
        AttributeInstance maxHealth = original.getAttribute(Attributes.MAX_HEALTH);
        h.assertTrue(maxHealth != null, "Zombie has no max health attribute");
        maxHealth.setBaseValue(300.0D);
        original.setHealth(300.0F);
        Mob servant = convert(h, original);
        h.assertTrue(Math.abs(servant.getMaxHealth() - 300.0F) < 0.01F,
                "Servant lost the command-set base health: " + servant.getMaxHealth());
        h.assertTrue(Math.abs(servant.getHealth() - 300.0F) < 0.01F,
                "Servant did not keep full health: " + servant.getHealth());
        servant.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void servantKeepsActiveEffects(GameTestHelper h) {
        Zombie original = zombie(h);
        original.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600, 1));
        original.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 600, 2));
        Mob servant = convert(h, original);
        MobEffectInstance speed = servant.getEffect(MobEffects.MOVEMENT_SPEED);
        h.assertTrue(speed != null, "Servant lost its movement speed effect");
        h.assertTrue(speed.getAmplifier() == 1, "Servant speed amplifier differs: " + speed.getAmplifier());
        h.assertTrue(speed.getDuration() > 500, "Servant speed duration differs: " + speed.getDuration());
        MobEffectInstance resistance = servant.getEffect(MobEffects.DAMAGE_RESISTANCE);
        h.assertTrue(resistance != null && resistance.getAmplifier() == 2,
                "Servant lost its resistance effect");
        servant.discard();
        h.succeed();
    }
}
