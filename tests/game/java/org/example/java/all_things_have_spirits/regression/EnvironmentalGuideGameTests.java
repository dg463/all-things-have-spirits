package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.WitherSkull;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 环境保护指南：主人携带时，这只驯服生物不再破坏方块（苦力怕爆炸 / 凋零头颅 / 其它 mobGriefing），
 * 但实体伤害照常。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class EnvironmentalGuideGameTests {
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

    private static void give(ServerPlayer player, Item item) {
        player.getInventory().add(new ItemStack(item));
    }

    private static boolean stone(GameTestHelper h, int x, int y, int z) {
        return h.getLevel().getBlockState(h.absolutePos(new BlockPos(x, y, z))).is(Blocks.STONE);
    }

    private static void explode(GameTestHelper h, net.minecraft.world.entity.Entity source, float radius) {
        BlockPos center = h.absolutePos(new BlockPos(8, 2, 8));
        h.getLevel().explode(source, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                radius, Level.ExplosionInteraction.MOB);
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideBlocksSealedCreeperExplosion(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ENVIRONMENTAL_GUIDE.get());
        floor(h);
        Creeper creeper = at(h, EntityType.CREEPER.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(creeper, player);

        explode(h, creeper, 3.0F);
        h.assertTrue(stone(h, 8, 1, 8), "Sealed creeper destroyed blocks despite the Environmental Guide");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void withoutGuideSealedCreeperDestroysBlocks(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        Creeper creeper = at(h, EntityType.CREEPER.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(creeper, player);

        explode(h, creeper, 3.0F);
        h.assertFalse(stone(h, 8, 1, 8), "Control creeper did not destroy blocks");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideBlocksSealedWitherSkull(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ENVIRONMENTAL_GUIDE.get());
        floor(h);
        Zombie pet = at(h, EntityType.ZOMBIE.create(h.getLevel()), 6, 8);
        SealedMobData.setOwner(pet, player);
        WitherSkull skull = new WitherSkull(h.getLevel(), pet, 0.0D, 0.0D, 0.0D);
        skull.setDangerous(true);

        explode(h, skull, 2.0F);
        h.assertTrue(stone(h, 8, 1, 8), "Sealed mob's wither skull destroyed blocks despite the guide");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideKeepsExplosionDamage(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ENVIRONMENTAL_GUIDE.get());
        floor(h);
        Creeper creeper = at(h, EntityType.CREEPER.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(creeper, player);
        Pig pig = at(h, EntityType.PIG.create(h.getLevel()), 9, 8);
        pig.setNoAi(true);

        explode(h, creeper, 3.0F);
        h.assertTrue(pig.getHealth() < pig.getMaxHealth(), "Explosion no longer damages entities");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void griefingDeniedOnlyForCarrierPet(GameTestHelper h) {
        ServerPlayer carrier = owner(h);
        give(carrier, All_things_have_spirits.ENVIRONMENTAL_GUIDE.get());
        ServerPlayer other = owner(h);
        floor(h);
        Creeper guided = at(h, EntityType.CREEPER.create(h.getLevel()), 7, 7);
        SealedMobData.setOwner(guided, carrier);
        Creeper plain = at(h, EntityType.CREEPER.create(h.getLevel()), 9, 9);
        SealedMobData.setOwner(plain, other);

        EntityMobGriefingEvent allowed = new EntityMobGriefingEvent(guided);
        MinecraftForge.EVENT_BUS.post(allowed);
        h.assertTrue(allowed.getResult() == Event.Result.DENY, "Griefing was not denied for the carrier's pet");

        EntityMobGriefingEvent unchanged = new EntityMobGriefingEvent(plain);
        MinecraftForge.EVENT_BUS.post(unchanged);
        h.assertTrue(unchanged.getResult() == Event.Result.DEFAULT, "Griefing was denied without the guide");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void untamedCreeperStillDestroysBlocks(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ENVIRONMENTAL_GUIDE.get());
        floor(h);
        Creeper wild = at(h, EntityType.CREEPER.create(h.getLevel()), 8, 8);

        explode(h, wild, 3.0F);
        h.assertFalse(stone(h, 8, 1, 8), "Untamed creeper stopped destroying blocks");
        h.succeed();
    }
}
