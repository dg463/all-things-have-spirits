package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 宠物击杀把「玩家击杀」成就进度与击杀统计记到主人头上；无主 / 主人离线不记；与原版击杀信用不翻倍。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class PetKillCreditGameTests {
    /** 原版「怪物猎人」：使用 player_killed_entity 判据。 */
    private static final ResourceLocation MONSTER_HUNTER =
            new ResourceLocation("minecraft", "adventure/kill_a_mob");

    private static ServerPlayer owner(GameTestHelper h) {
        // 真实 ServerPlayer（构造函数会创建 PlayerAdvancements）；加入实体表，让 UUID 归属解析能找到。
        ServerPlayer owner = GenericOwnedRingGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not insert owner ServerPlayer");
        return owner;
    }

    private static <T extends Mob> T at(GameTestHelper h, T mob) {
        BlockPos pos = h.absolutePos(new BlockPos(12, 2, 15));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        mob.setNoAi(true);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Mob monster(GameTestHelper h) {
        return at(h, EntityType.ZOMBIE.<Zombie>create(h.getLevel()));
    }

    private static boolean hasMonsterHunter(GameTestHelper h, ServerPlayer player) {
        Advancement advancement = h.getLevel().getServer().getAdvancements().getAdvancement(MONSTER_HUNTER);
        h.assertTrue(advancement != null, "Missing vanilla advancement " + MONSTER_HUNTER);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    private static void kill(GameTestHelper h, Mob victim, Mob killer) {
        victim.hurt(h.getLevel().damageSources().mobAttack(killer), 1000.0F);
        h.assertTrue(victim.isDeadOrDying(), "Victim survived the lethal hit");
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedPetKillCreditsOwner(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Mob pet = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
        SealedMobData.setOwner(pet, owner);
        Mob victim = monster(h);
        h.assertFalse(hasMonsterHunter(h, owner), "Owner already had the advancement before the kill");
        kill(h, victim, pet);
        h.assertTrue(hasMonsterHunter(h, owner), "Sealed pet kill did not credit the owner");
        victim.discard();
        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void vanillaTamedWolfCreditsOwner(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Wolf wolf = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
        wolf.setTame(true);
        wolf.setOwnerUUID(owner.getUUID());
        Mob victim = monster(h);
        h.assertFalse(hasMonsterHunter(h, owner), "Owner already had the advancement before the kill");
        kill(h, victim, wolf);
        h.assertTrue(hasMonsterHunter(h, owner), "Vanilla tamed wolf kill did not credit the owner");
        victim.discard();
        wolf.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void petProjectileKillCreditsOwner(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Mob pet = at(h, EntityType.SKELETON.create(h.getLevel()));
        SealedMobData.setOwner(pet, owner);
        Arrow arrow = EntityType.ARROW.create(h.getLevel());
        h.assertTrue(arrow != null, "Could not create arrow");
        arrow.setOwner(pet);
        Mob victim = monster(h);
        victim.hurt(h.getLevel().damageSources().arrow(arrow, pet), 1000.0F);
        h.assertTrue(victim.isDeadOrDying(), "Victim survived the lethal arrow");
        h.assertTrue(hasMonsterHunter(h, owner), "Pet projectile kill did not credit the owner");
        victim.discard();
        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wildAndOfflinePetKillsDoNotCredit(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Wolf wild = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
        Mob wildVictim = monster(h);
        kill(h, wildVictim, wild);
        h.assertFalse(hasMonsterHunter(h, owner), "Wild wolf kill credited a player");
        Mob orphan = at(h, EntityType.ZOMBIE.<Zombie>create(h.getLevel()));
        SealedMobData.copyOwner(orphan, UUID.randomUUID());
        Mob orphanVictim = monster(h);
        kill(h, orphanVictim, orphan);
        h.assertFalse(hasMonsterHunter(h, owner), "Offline owner credited an unrelated player");
        wildVictim.discard();
        wild.discard();
        orphanVictim.discard();
        orphan.discard();
        owner.discard();
        h.succeed();
    }

    private static int killedZombies(ServerPlayer player) {
        return player.getStats().getValue(Stats.ENTITY_KILLED.get(EntityType.ZOMBIE));
    }

    private static int mobKills(ServerPlayer player) {
        return player.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void petKillAwardsOwnerKillStatistics(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Mob pet = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
        SealedMobData.setOwner(pet, owner);
        Mob victim = monster(h);
        int killedBefore = killedZombies(owner);
        int mobKillsBefore = mobKills(owner);
        kill(h, victim, pet);
        h.assertTrue(killedZombies(owner) == killedBefore + 1,
                "Pet kill did not add minecraft.killed:minecraft.zombie for the owner");
        h.assertTrue(mobKills(owner) == mobKillsBefore + 1,
                "Pet kill did not add minecraft.mob_kills for the owner");
        victim.discard();
        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void petFinishWithPlayerCreditDoesNotDoubleCount(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        Mob pet = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
        SealedMobData.setOwner(pet, owner);
        Mob victim = monster(h);
        int killedBefore = killedZombies(owner);
        int mobKillsBefore = mobKills(owner);
        // 主人先打过目标：原版会给主人记一次 mob_kills，这边只能补 killed:<生物>。
        victim.setLastHurtByPlayer(owner);
        kill(h, victim, pet);
        h.assertTrue(killedZombies(owner) == killedBefore + 1,
                "Pet finish did not add minecraft.killed:minecraft.zombie exactly once");
        h.assertTrue(mobKills(owner) == mobKillsBefore + 1,
                "minecraft.mob_kills was double counted for a pet finish");
        victim.discard();
        pet.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void petKillStatisticsRespectConfig(GameTestHelper h) {
        Config.petKillsCountForOwner = false;
        try {
            ServerPlayer owner = owner(h);
            Mob pet = at(h, EntityType.WOLF.<Wolf>create(h.getLevel()));
            SealedMobData.setOwner(pet, owner);
            Mob victim = monster(h);
            int killedBefore = killedZombies(owner);
            int mobKillsBefore = mobKills(owner);
            kill(h, victim, pet);
            h.assertTrue(killedZombies(owner) == killedBefore,
                    "petKillsCountForOwner=false still added minecraft.killed");
            h.assertTrue(mobKills(owner) == mobKillsBefore,
                    "petKillsCountForOwner=false still added minecraft.mob_kills");
            victim.discard();
            pet.discard();
            owner.discard();
        } finally {
            Config.resetToDefaults();
        }
        h.succeed();
    }
}
