package org.example.java.all_things_have_spirits.regression;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealPolicy;
import org.example.java.all_things_have_spirits.event.SealedRegenEvents;

/**
 * 动态捕获概率 + 无目标回血 的回归。
 * <p>覆盖：目标越残血概率越高、驯契印 ≤80%、镇王印 boss ≤90% 且普通生物额外 +20%、
 * 已驯服生物无敌对目标时回血、有目标/未驯服时不回血。</p>
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class TamingDynamicGameTests {
    private static final float EPS = 1.0E-4F;

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void dynamicChanceRisesAsTargetHealthFalls(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        Pig full = EntityType.PIG.create(h.getLevel());
        full.setHealth(full.getMaxHealth());
        Pig hurt = EntityType.PIG.create(h.getLevel());
        hurt.setHealth(hurt.getMaxHealth() * 0.2F);

        float fullChance = SealPolicy.CONTRACT.dynamicChance(full, player, false);
        float hurtChance = SealPolicy.CONTRACT.dynamicChance(hurt, player, false);
        h.assertTrue(hurtChance > fullChance, "Damaging the target should raise the contract chance");
        h.assertTrue(fullChance >= 0.0F, "Contract chance went negative");
        h.assertTrue(hurtChance <= (float) Config.contractMaxChance + EPS, "Contract chance exceeded its cap");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void royalBonusAppliesToNormalMobs(GameTestHelper h) {
        try {
            // 隔离血量优势加分，只验证镇王印 +20 本身。
            Config.healthAdvantageBonus = 0.0D;
            Player player = h.makeMockPlayer();
            Pig hurt = EntityType.PIG.create(h.getLevel());
            hurt.setHealth(hurt.getMaxHealth() * 0.1F);

            float royalNormal = SealPolicy.ROYAL.dynamicChance(hurt, player, false);
            float royalBoss = SealPolicy.ROYAL.dynamicChance(hurt, player, true);
            h.assertTrue(royalBoss <= (float) Config.royalMaxChance + EPS, "Royal boss chance exceeded its cap");
            h.assertTrue(royalNormal <= 1.0F + EPS, "Royal normal chance exceeded 100%");
            h.assertTrue(royalNormal > royalBoss, "Royal normal bonus was not applied");
            h.assertTrue(Math.abs((royalNormal - royalBoss) - (float) Config.royalNormalBonus) < 1.0E-3F,
                    "Royal normal bonus should equal the configured flat bonus");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tamedMobRegeneratesWithoutTarget(GameTestHelper h) {
        Wolf wolf = EntityType.WOLF.create(h.getLevel());
        wolf.setTame(true);
        wolf.setHealth(wolf.getMaxHealth() - 5.0F);
        wolf.setTarget(null);
        wolf.tickCount = Math.max(1, Config.sealRegenIntervalTicks);
        float before = wolf.getHealth();
        SealedRegenEvents.regen(wolf);
        h.assertTrue(wolf.getHealth() > before, "A tamed mob with no target should regenerate");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tamedMobDoesNotRegenerateWithTarget(GameTestHelper h) {
        Wolf wolf = EntityType.WOLF.create(h.getLevel());
        wolf.setTame(true);
        wolf.setHealth(wolf.getMaxHealth() - 5.0F);
        Zombie enemy = EntityType.ZOMBIE.create(h.getLevel());
        wolf.setTarget(enemy);
        wolf.tickCount = Math.max(1, Config.sealRegenIntervalTicks);
        float before = wolf.getHealth();
        SealedRegenEvents.regen(wolf);
        h.assertTrue(wolf.getHealth() == before, "A tamed mob with a hostile target must not regenerate");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wildMobDoesNotRegenerate(GameTestHelper h) {
        Pig pig = EntityType.PIG.create(h.getLevel());
        pig.setHealth(pig.getMaxHealth() - 5.0F);
        pig.tickCount = Math.max(1, Config.sealRegenIntervalTicks);
        float before = pig.getHealth();
        SealedRegenEvents.regen(pig);
        h.assertTrue(pig.getHealth() == before, "A wild mob must not regenerate");
        h.succeed();
    }

    /** 玩家当前血量高于目标时按高出比例加分，最多 15 个百分点，且不突破各印上限；玩家更低时不加分。 */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void healthAdvantageAddsCappedBonus(GameTestHelper h) {
        try {
            Player player = h.makeMockPlayer();
            player.setHealth(player.getMaxHealth());
            Pig hurt = EntityType.PIG.create(h.getLevel());
            hurt.setHealth(2.0F); // max 10

            Config.healthAdvantageBonus = 0.0D;
            float base = SealPolicy.CONTRACT.dynamicChance(hurt, player, false);
            Config.healthAdvantageBonus = 0.15D;
            float withBonus = SealPolicy.CONTRACT.dynamicChance(hurt, player, false);

            h.assertTrue(withBonus > base, "Player health advantage did not raise the chance");
            h.assertTrue(withBonus <= (float) Config.contractMaxChance + EPS,
                    "Contract chance exceeded its cap with the bonus");
            h.assertTrue((withBonus - base) <= 0.15F + EPS, "Health advantage bonus exceeded 15 percentage points");

            // 玩家血量低于目标：不加成。
            player.setHealth(1.0F);
            Pig healthy = EntityType.PIG.create(h.getLevel());
            healthy.setHealth(healthy.getMaxHealth());
            Config.healthAdvantageBonus = 0.15D;
            float weaker = SealPolicy.CONTRACT.dynamicChance(healthy, player, false);
            Config.healthAdvantageBonus = 0.0D;
            float weakerNoBonus = SealPolicy.CONTRACT.dynamicChance(healthy, player, false);
            h.assertTrue(weaker == weakerNoBonus, "Health advantage should not apply when the player is weaker");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }
}