package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 小动物友谊指南：携带者打不伤动物，动物也不主动攻击携带者（含疣猪兽这类 Brain 生物）。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class AnimalFriendshipGameTests {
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

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void guideBlocksPlayerMeleeDamageToAnimal(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);

        boolean hurt = cow.hurt(h.getLevel().damageSources().playerAttack(player), 4.0F);
        h.assertFalse(hurt, "Animal Friendship Guide did not block a melee hit");
        h.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Animal lost health despite the guide");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void withoutGuidePlayerDamagesAnimal(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);

        boolean hurt = cow.hurt(h.getLevel().damageSources().playerAttack(player), 4.0F);
        h.assertTrue(hurt, "Control hit was not applied without the guide");
        h.assertTrue(cow.getHealth() < cow.getMaxHealth(), "Control animal did not lose health");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void guideBlocksArrowDamageToAnimal(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);
        Arrow arrow = EntityType.ARROW.create(h.getLevel());
        h.assertTrue(arrow != null, "Could not create arrow");
        arrow.setOwner(player);

        boolean hurt = cow.hurt(h.getLevel().damageSources().arrow(arrow, player), 4.0F);
        h.assertFalse(hurt, "Arrow from the guide carrier still damaged the animal");
        h.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Animal lost health to an arrow");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void guideStopsAnimalTargetingCarrier(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Wolf wolf = at(h, EntityType.WOLF.create(h.getLevel()), 9, 8);
        wolf.setNoAi(true);

        wolf.setTarget(player);
        h.assertTrue(wolf.getTarget() == null, "Wolf still locked onto the guide carrier");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void guideClearsHoglinBrainTarget(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Hoglin hoglin = at(h, EntityType.HOGLIN.create(h.getLevel()), 9, 8);
        hoglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, player);

        h.runAfterDelay(25, () -> {
            h.assertTrue(hoglin.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) != player,
                    "Hoglin brain still targets the guide carrier");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void guideBlocksAnimalDamageToCarrierOnly(GameTestHelper h) {
        ServerPlayer carrier = owner(h);
        ServerPlayer other = owner(h);
        give(carrier, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Hoglin hoglin = at(h, EntityType.HOGLIN.create(h.getLevel()), 9, 8);

        // ServerPlayer 出生自带 60 tick 无敌，等它过期后再验证拦截。
        h.runAfterDelay(70, () -> {
            boolean blocked = carrier.hurt(h.getLevel().damageSources().mobAttack(hoglin), 4.0F);
            h.assertFalse(blocked, "Hoglin still damaged the guide carrier");
            h.assertTrue(carrier.getHealth() == carrier.getMaxHealth(), "Guide carrier lost health");

            boolean applied = other.hurt(h.getLevel().damageSources().mobAttack(hoglin), 4.0F);
            h.assertTrue(applied, "Hoglin did not damage a player without the guide");
            h.assertTrue(other.getHealth() < other.getMaxHealth(), "Player without the guide took no damage");
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void guideSilentlyBlocksPetDamageToAnimal(GameTestHelper h) {
        ServerPlayer player = owner(h);
        give(player, All_things_have_spirits.ANIMAL_FRIENDSHIP_GUIDE.get());
        floor(h);
        Wolf pet = at(h, EntityType.WOLF.create(h.getLevel()), 8, 8);
        pet.setTame(true);
        pet.setOwnerUUID(player.getUUID());
        pet.setNoAi(true);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);

        boolean hurt = cow.hurt(h.getLevel().damageSources().mobAttack(pet), 4.0F);
        h.assertFalse(hurt, "Owner's pet damaged an animal while the guide was carried");
        h.assertTrue(cow.getHealth() == cow.getMaxHealth(), "Animal lost health to a pet");
        cow.discard();
        pet.discard();
        player.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void petDamagesAnimalWithoutGuide(GameTestHelper h) {
        ServerPlayer player = owner(h);
        floor(h);
        Wolf pet = at(h, EntityType.WOLF.create(h.getLevel()), 8, 8);
        pet.setTame(true);
        pet.setOwnerUUID(player.getUUID());
        pet.setNoAi(true);
        Cow cow = at(h, EntityType.COW.create(h.getLevel()), 9, 8);
        cow.setNoAi(true);

        boolean hurt = cow.hurt(h.getLevel().damageSources().mobAttack(pet), 4.0F);
        h.assertTrue(hurt, "Control: pet should damage an animal without the guide");
        cow.discard();
        pet.discard();
        player.discard();
        h.succeed();
    }
}
