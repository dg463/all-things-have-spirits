package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobMode;
import org.example.java.all_things_have_spirits.ai.seal.SealedStayGoal;
import org.example.java.all_things_have_spirits.event.SealedModeEvents;

/**
 * 驯服生物的模式切换：空手右键循环 跟随 → 待命 → 游荡。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class SealedModeGameTests {
    private static <T extends Mob> T at(GameTestHelper h, T mob, int x, int z) {
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static void rightClick(GameTestHelper h, Player player, Mob mob) {
        PlayerInteractEvent.EntityInteract event =
                new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, mob);
        SealedModeEvents.onEntityInteract(event);
        h.assertTrue(event.isCanceled(), "right-click was not consumed by the mode switch");
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rightClickCyclesPetMode(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        Wolf wolf = at(h, EntityType.WOLF.create(h.getLevel()), 6, 6);
        wolf.setTame(true);
        SealedMobData.copyOwner(wolf, player.getUUID());

        h.assertTrue(SealedMobData.getMode(wolf) == SealedMobMode.FOLLOW, "default mode should be follow");
        rightClick(h, player, wolf);
        h.assertTrue(SealedMobData.getMode(wolf) == SealedMobMode.STAY, "1st click should switch to stay");
        h.assertTrue(wolf.isOrderedToSit(), "stay should make a tamable pet sit");

        rightClick(h, player, wolf);
        h.assertTrue(SealedMobData.getMode(wolf) == SealedMobMode.WANDER, "2nd click should switch to wander");
        h.assertFalse(wolf.isOrderedToSit(), "wander should make the pet stand up");

        rightClick(h, player, wolf);
        h.assertTrue(SealedMobData.getMode(wolf) == SealedMobMode.FOLLOW, "3rd click should switch back to follow");
        wolf.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void stayGoalInstalledOnSeal(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        Pig pig = at(h, EntityType.PIG.create(h.getLevel()), 6, 6);
        SealedMobData.copyOwner(pig, player.getUUID());
        SealedMobGoals.install(pig);

        boolean hasStay = pig.goalSelector.getAvailableGoals().stream()
                .anyMatch(wrapped -> wrapped.getGoal() instanceof SealedStayGoal);
        h.assertTrue(hasStay, "stay goal was not installed on the sealed mob");
        pig.discard();
        h.succeed();
    }
}