package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 和平共处指南：一件物品同时具备小动物友谊指南与环境保护指南的效果，由这两件无序合成。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class PeaceGuideGameTests {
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

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void peaceGuideCoversAnimalPeace(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.PEACE_GUIDE.get());
        floor(h);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);

        boolean hurt = cow.hurt(h.getLevel().damageSources().playerAttack(player), 4.0F);
        h.assertFalse(hurt, "Peace guide did not block damage to animals");
        h.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Animal lost health with the peace guide");

        Wolf wolf = at(h, EntityType.WOLF.create(h.getLevel()), 7, 8);
        wolf.setTarget(player);
        h.assertTrue(wolf.getTarget() == null, "Wolf still targeted the peace guide carrier");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void peaceGuideCoversEnvironment(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.PEACE_GUIDE.get());
        floor(h);
        Creeper creeper = at(h, EntityType.CREEPER.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(creeper, player);

        BlockPos center = h.absolutePos(new BlockPos(8, 2, 8));
        h.getLevel().explode(creeper, center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5,
                3.0F, Level.ExplosionInteraction.MOB);
        h.assertTrue(h.getLevel().getBlockState(h.absolutePos(new BlockPos(8, 1, 8))).is(Blocks.STONE),
                "Peace guide did not stop the pet's explosion from destroying blocks");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void peaceGuideRecipeExists(GameTestHelper h) {
        Recipe<?> recipe = h.getLevel().getRecipeManager()
                .byKey(new ResourceLocation("all_things_have_spirits", "peace_guide")).orElse(null);
        h.assertTrue(recipe != null, "peace_guide recipe is missing");
        h.assertTrue(recipe.getResultItem(h.getLevel().registryAccess())
                        .is(All_things_have_spirits.PEACE_GUIDE.get()),
                "peace_guide recipe produces the wrong item");
        h.succeed();
    }
}
