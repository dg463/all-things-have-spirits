package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.BornInChaosCompat;
import org.example.java.all_things_have_spirits.event.ChaosSpiritEvents;

/**
 * 生于混沌兼容：驯服的混沌恶灵主动附身自己主人的宠物；被附身宠物死亡后生成的恶灵继承主人。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class ChaosSpiritGameTests {
    private static final ResourceLocation SPIRIT = new ResourceLocation("born_in_chaos_v1", "spiritof_chaos");

    private static <T extends Mob> T place(GameTestHelper h, T mob, int x, int z) {
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        // 关掉 AI，避免测试实体在并发批次里游荡、去攻击别的测试用例。
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Mob spirit(GameTestHelper h) {
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(SPIRIT);
        h.assertTrue(type != null, "Born in Chaos (spirit of chaos) is not loaded");
        Mob mob = (Mob) type.create(h.getLevel());
        h.assertTrue(mob != null, "Could not create a Spirit of Chaos");
        return mob;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tamedSpiritPossessesOwnPet(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        Mob spirit = place(h, spirit(h), 6, 6);
        SealedMobData.copyOwner(spirit, owner);
        Pig pet = place(h, EntityType.PIG.create(h.getLevel()), 7, 6);
        SealedMobData.copyOwner(pet, owner);

        h.assertFalse(BornInChaosCompat.isPossessed(pet), "Pet should start unpossessed");
        ChaosSpiritEvents.tryActivePossession(spirit);
        h.assertTrue(BornInChaosCompat.isPossessed(pet), "Tamed spirit did not possess the owner's pet");
        spirit.discard();
        pet.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tamedSpiritIgnoresOtherOwnersPet(GameTestHelper h) {
        Mob spirit = place(h, spirit(h), 6, 6);
        SealedMobData.copyOwner(spirit, UUID.randomUUID());
        Pig pet = place(h, EntityType.PIG.create(h.getLevel()), 7, 6);
        SealedMobData.copyOwner(pet, UUID.randomUUID()); // different owner

        ChaosSpiritEvents.tryActivePossession(spirit);
        h.assertFalse(BornInChaosCompat.isPossessed(pet), "Spirit must not possess a pet of another owner");
        spirit.discard();
        pet.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void possessedPetDeathSpawnsOwnedSpirit(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        Pig pet = place(h, EntityType.PIG.create(h.getLevel()), 6, 6);
        SealedMobData.copyOwner(pet, owner);
        h.assertTrue(BornInChaosCompat.possess(pet, 600), "Setup: could not apply Obsession");

        LivingDeathEvent event = new LivingDeathEvent(pet, pet.damageSources().generic());
        ChaosSpiritEvents.onPossessedDeath(event);

        h.assertFalse(BornInChaosCompat.isPossessed(pet), "Possession should be cleared to suppress the mod spawn");
        Mob spawned = h.getLevel()
                .getEntitiesOfClass(Mob.class, pet.getBoundingBox().inflate(6.0D), BornInChaosCompat::isChaosSpirit)
                .stream().findFirst().orElse(null);
        h.assertTrue(spawned != null, "No Spirit of Chaos spawned from the possessed pet");
        h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(spawned)), "Spawned spirit did not inherit the owner");
        if (spawned != null) {
            spawned.setNoAi(true);
            spawned.discard();
        }
        pet.discard();
        h.succeed();
    }
}