package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.VoidWormSegments;

/**
 * 虚空蠕虫肢节同步的「无第三方模组」安全网：新加的 LivingEntity 级封印读写不能影响普通生物，
 * 肢节助手在没有 Alex's Mobs 时必须完全空转（不写入任何标签、不抛异常）。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class VoidWormSegmentSafetyGameTests {

    private static <T extends LivingEntity> T place(GameTestHelper h, T entity) {
        BlockPos pos = h.absolutePos(new BlockPos(8, 2, 8));
        entity.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        h.getLevel().addFreshEntity(entity);
        return entity;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void livingEntitySealHelpersStayInert(GameTestHelper h) {
        ArmorStand stand = place(h, EntityType.ARMOR_STAND.create(h.getLevel()));
        h.assertFalse(SealedMobData.isSealed(stand), "Plain living entity reported as sealed");
        h.assertFalse(SealedMobData.isTamedMob(stand), "Plain living entity reported as friendly");
        h.assertTrue(SealedMobData.getOwnerUUID(stand) == null, "Plain living entity has an owner");
        h.assertFalse(VoidWormSegments.isVoidWorm(stand), "Armor stand misdetected as a void worm");
        h.assertFalse(VoidWormSegments.isVoidWormPart(stand), "Armor stand misdetected as a void worm segment");
        VoidWormSegments.syncSegments(stand);
        h.assertFalse(VoidWormSegments.onPartJoin(stand), "Armor stand adopted as a segment");
        h.assertFalse(VoidWormSegments.onWormJoin(stand), "Armor stand adopted as a worm");
        h.assertFalse(SealedMobData.isSealed(stand), "Inert helper wrote seal data");
        h.assertFalse(stand.getTags().contains(SealedMobData.SEALED_TAG), "Inert helper wrote the seal tag");

        UUID owner = UUID.randomUUID();
        SealedMobData.writeOwnerTag(stand, owner);
        h.assertTrue(SealedMobData.isSealed(stand), "Non-mob entity could not be sealed");
        h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(stand)), "Non-mob entity lost its owner");
        h.assertTrue(stand.getTags().contains(SealedMobData.SEALED_TAG), "Non-mob entity missing the seal tag");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void mobSealingStillWorks(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        Pig pig = place(h, EntityType.PIG.create(h.getLevel()));
        h.assertFalse(SealedMobData.isSealed(pig), "Wild pig was sealed");
        SealedMobData.setOwner(pig, player);
        h.assertTrue(SealedMobData.isSealed(pig), "Pig was not sealed");
        h.assertTrue(player.getUUID().equals(SealedMobData.getOwnerUUID(pig)), "Pig owner mismatch");
        h.assertTrue(pig.isPersistenceRequired(), "Sealed pig may despawn");
        h.assertTrue(SealedMobData.isTamedMob(pig), "Sealed pig is not friendly");
        h.succeed();
    }
}
