package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.guide.WildHuntGuideEffects;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.item.WildHuntGuideItem;

/**
 * 狂野狩猎指南：宠物每击杀一种新的敌人就记一条；带指南时宠物的伤害与最大生命按种类数提升；
 * 没有指南就没有加成；超过 10 种时列表滚动。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class WildHuntGuideGameTests {
    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer owner = GenericOwnedRingGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not insert owner ServerPlayer");
        return owner;
    }

    private static <T extends Mob> T at(GameTestHelper h, T mob, int x, int z) {
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        h.assertTrue(h.getLevel().addFreshEntity(mob), "Could not add entity: " + mob.getType());
        return mob;
    }

    private static Mob pet(GameTestHelper h, ServerPlayer owner) {
        Wolf wolf = at(h, EntityType.WOLF.create(h.getLevel()), 10, 12);
        SealedMobData.setOwner(wolf, owner);
        return wolf;
    }

    /**
     * 把指南放进主人背包，并返回背包里那一份真实堆栈。
     * <p>注意 {@code Inventory#add} 会 split 传入的堆栈（原引用直接变成 0 个），
     * 所以不能拿调用前的引用做断言。</p>
     */
    private static ItemStack giveGuide(GameTestHelper h, ServerPlayer owner) {
        owner.getInventory().add(new ItemStack(All_things_have_spirits.WILD_HUNT_GUIDE.get()));
        ItemStack guide = WildHuntGuideEffects.findGuide(owner);
        h.assertTrue(!guide.isEmpty(), "Guide did not end up in the owner's inventory");
        return guide;
    }

    private static void kill(GameTestHelper h, Mob victim, Mob killer) {
        victim.hurt(h.getLevel().damageSources().mobAttack(killer), 1000.0F);
        h.assertTrue(victim.isDeadOrDying(), "Victim survived the lethal hit");
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideRecordsDistinctEnemyTypes(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        ItemStack guide = giveGuide(h, owner);
        Mob pet = pet(h, owner);

        kill(h, at(h, EntityType.ZOMBIE.create(h.getLevel()), 11, 13), pet);
        h.assertTrue(WildHuntGuideItem.huntedCount(guide) == 1, "First zombie kill was not recorded");

        kill(h, at(h, EntityType.ZOMBIE.create(h.getLevel()), 12, 13), pet);
        h.assertTrue(WildHuntGuideItem.huntedCount(guide) == 1, "Second zombie kill was recorded again");

        kill(h, at(h, EntityType.SKELETON.create(h.getLevel()), 13, 13), pet);
        h.assertTrue(WildHuntGuideItem.huntedCount(guide) == 2, "Skeleton kill did not add a new type");

        Pig pig = at(h, EntityType.PIG.create(h.getLevel()), 9, 13);
        kill(h, pig, pet);
        h.assertTrue(WildHuntGuideItem.huntedCount(guide) == 2, "A non-enemy kill was recorded");

        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideRaisesPetMaxHealthAndClampsBack(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        ItemStack guide = giveGuide(h, owner);
        Mob pet = pet(h, owner);
        recordTenTypes(guide);
        float base = pet.getMaxHealth();

        WildHuntGuideEffects.applyToPet(pet, WildHuntGuideItem.huntedCount(guide));
        double expected = base * (1.0D + Config.wildHuntHealthPerType * 10);
        h.assertTrue(Math.abs(pet.getMaxHealth() - expected) < 0.01F,
                "Max health bonus wrong: " + pet.getMaxHealth() + " expected " + expected);

        pet.setHealth(pet.getMaxHealth());
        WildHuntGuideEffects.applyToPet(pet, 0);
        h.assertTrue(Math.abs(pet.getMaxHealth() - base) < 0.01F,
                "Max health bonus was not cleared: " + pet.getMaxHealth());
        h.assertTrue(pet.getHealth() <= pet.getMaxHealth(),
                "Current health was left above the restored maximum");

        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideScalesPetDamage(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        ItemStack guide = giveGuide(h, owner);
        Mob pet = pet(h, owner);
        recordTenTypes(guide);

        Zombie boosted = at(h, EntityType.ZOMBIE.create(h.getLevel()), 11, 13);
        float before = boosted.getHealth();
        boosted.hurt(h.getLevel().damageSources().mobAttack(pet), 6.0F);
        float withGuide = before - boosted.getHealth();

        // 把指南收走，同一只宠物再打一次：没有加成。
        owner.getInventory().removeItem(guide);
        h.assertTrue(WildHuntGuideEffects.huntedTypes(owner) == 0, "Guide was still counted after removal");
        Zombie plain = at(h, EntityType.ZOMBIE.create(h.getLevel()), 12, 13);
        float plainBefore = plain.getHealth();
        plain.hurt(h.getLevel().damageSources().mobAttack(pet), 6.0F);
        float withoutGuide = plainBefore - plain.getHealth();

        h.assertTrue(withGuide > withoutGuide,
                "Pet damage was not boosted by the guide: " + withGuide + " vs " + withoutGuide);
        h.assertTrue(Math.abs(withGuide / withoutGuide - (1.0F + (float) Config.wildHuntDamagePerType * 10)) < 0.05F,
                "Damage multiplier is off: " + withGuide + " / " + withoutGuide);

        boosted.discard();
        plain.discard();
        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tooltipScrollsPastTenTypes(GameTestHelper h) {
        h.assertTrue(WildHuntGuideItem.scrollStart(3, 123456L) == 0, "List should not scroll below the limit");
        h.assertTrue(WildHuntGuideItem.scrollStart(10, 123456L) == 0, "Exactly ten types should not scroll");
        h.assertTrue(WildHuntGuideItem.scrollStart(11, 0L) == 0, "Scroll should start at the first entry");
        h.assertTrue(WildHuntGuideItem.scrollStart(11, WildHuntGuideItem.SCROLL_STEP_MILLIS) == 1,
                "Scroll should advance by one entry");
        h.assertTrue(WildHuntGuideItem.scrollStart(11, WildHuntGuideItem.SCROLL_STEP_MILLIS * 11) == 0,
                "Scroll should wrap around at the end");
        h.succeed();
    }


    private static void recordTenTypes(ItemStack guide) {
        WildHuntGuideItem.recordHunt(guide, EntityType.ZOMBIE);
        WildHuntGuideItem.recordHunt(guide, EntityType.SKELETON);
        WildHuntGuideItem.recordHunt(guide, EntityType.CREEPER);
        WildHuntGuideItem.recordHunt(guide, EntityType.SPIDER);
        WildHuntGuideItem.recordHunt(guide, EntityType.ENDERMAN);
        WildHuntGuideItem.recordHunt(guide, EntityType.SLIME);
        WildHuntGuideItem.recordHunt(guide, EntityType.WITCH);
        WildHuntGuideItem.recordHunt(guide, EntityType.HUSK);
        WildHuntGuideItem.recordHunt(guide, EntityType.DROWNED);
        WildHuntGuideItem.recordHunt(guide, EntityType.STRAY);
    }
}
