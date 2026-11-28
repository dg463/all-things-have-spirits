package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import javax.annotation.Nullable;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 驯服状态在生物转换中继承：被驯服僵尸咬死的村民会变成同一主人的驯服僵尸村民，
 * 溺尸 / 治愈成村民也保持归属；未驯服来源不继承；配置可关。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class ConversionInheritanceGameTests {
    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer owner = GenericOwnedRingGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not add owner ServerPlayer");
        owner.setInvisible(true);
        return owner;
    }

    private static void floor(GameTestHelper h) {
        for (int x = 4; x <= 12; x++) {
            for (int z = 4; z <= 12; z++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 1, z)),
                        Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static <T extends Mob> T at(GameTestHelper h, T mob, int x, int z) {
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        h.assertTrue(h.getLevel().addFreshEntity(mob), "Could not add entity: " + mob.getType());
        return mob;
    }

    /** 刚转化出的僵尸村民就在村民原地；取最近的一只，避免误选到邻近测试遗留的僵尸村民。 */
    @Nullable
    private static ZombieVillager nearestZombieVillager(GameTestHelper h, Villager villager) {
        ZombieVillager best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ZombieVillager candidate : h.getLevel().getEntitiesOfClass(
                ZombieVillager.class, villager.getBoundingBox().inflate(4.0D))) {
            double distance = candidate.distanceToSqr(villager);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void infectedVillagerBecomesTamedZombieVillager(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        h.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        Zombie zombie = at(h, EntityType.ZOMBIE.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(zombie, player);
        Villager villager = at(h, EntityType.VILLAGER.create(h.getLevel()), 9, 8);

        villager.setLastHurtByMob(zombie);
        zombie.killedEntity(h.getLevel(), villager);

        ZombieVillager converted = nearestZombieVillager(h, villager);
        h.assertTrue(converted != null, "Villager was not converted into a zombie villager");
        h.assertTrue(SealedMobData.isSealed(converted), "Converted zombie villager is not sealed");
        h.assertTrue(player.getUUID().equals(SealedMobData.getOwnerUUID(converted)),
                "Converted zombie villager belongs to the wrong owner: want=" + player.getUUID()
                        + " got=" + SealedMobData.getOwnerUUID(converted)
                        + " lastHurt=" + (villager.getLastHurtByMob() == null ? "null" : villager.getLastHurtByMob().getUUID())
                        + " killCredit=" + (villager.getKillCredit() == null ? "null" : villager.getKillCredit().getUUID()));
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wildZombieInfectionStaysWild(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        h.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
        Zombie zombie = at(h, EntityType.ZOMBIE.create(h.getLevel()), 8, 8);
        Villager villager = at(h, EntityType.VILLAGER.create(h.getLevel()), 9, 8);

        villager.setLastHurtByMob(zombie);
        zombie.killedEntity(h.getLevel(), villager);

        ZombieVillager converted = nearestZombieVillager(h, villager);
        h.assertTrue(converted != null, "Control villager was not converted into a zombie villager");
        h.assertFalse(SealedMobData.isSealed(converted),
                "Wild zombie infection must not produce a sealed mob");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void drownedKeepsOwner(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        Zombie zombie = at(h, EntityType.ZOMBIE.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(zombie, player);

        Drowned drowned = zombie.convertTo(EntityType.DROWNED, false);
        h.assertTrue(drowned != null, "Zombie did not convert into a drowned");
        h.assertTrue(SealedMobData.isSealed(drowned), "Drowned did not inherit the sealed state");
        h.assertTrue(player.getUUID().equals(SealedMobData.getOwnerUUID(drowned)),
                "Drowned inherited the wrong owner");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void curedVillagerKeepsOwner(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        ZombieVillager zombieVillager = at(h, EntityType.ZOMBIE_VILLAGER.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(zombieVillager, player);

        Villager cured = zombieVillager.convertTo(EntityType.VILLAGER, false);
        h.assertTrue(cured != null, "Zombie villager did not convert back into a villager");
        h.assertTrue(SealedMobData.isSealed(cured), "Cured villager did not inherit the sealed state");
        h.assertTrue(player.getUUID().equals(SealedMobData.getOwnerUUID(cured)),
                "Cured villager inherited the wrong owner");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void conversionInheritanceCanBeDisabled(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        Zombie zombie = at(h, EntityType.ZOMBIE.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(zombie, player);

        Config.sealInheritOwnerOnConversion = false;
        Zombie direct = at(h, EntityType.ZOMBIE.create(h.getLevel()), 10, 10);
        SealedMobData.setOwner(direct, player);
        Drowned drowned = direct.convertTo(EntityType.DROWNED, false);
        Config.sealInheritOwnerOnConversion = true;

        h.assertTrue(drowned != null, "Zombie did not convert into a drowned");
        h.assertFalse(SealedMobData.isSealed(drowned),
                "Conversion inheritance still applied while disabled");
        h.succeed();
    }
}
