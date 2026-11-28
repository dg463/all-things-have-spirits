package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.advancements.Advancement;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.ai.seal.PetOwnership;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;

/** 原生 Goety 友好仆从的击杀归属；敌对/无主仆从不记。 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GoetyKillCreditGameTests {
    private static final ResourceLocation MONSTER_HUNTER =
            new ResourceLocation("minecraft", "adventure/kill_a_mob");
    private static final String SERVANT = "goety:zombie_servant";

    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer owner = GoetyRingAndFriendGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not insert owner ServerPlayer");
        return owner;
    }

    private static Mob victim(GameTestHelper h) {
        Mob victim = GoetyRingAndFriendGameTests.create(h, "minecraft:zombie", 13, 15);
        victim.setNoAi(true);
        h.getLevel().addFreshEntity(victim);
        return victim;
    }

    private static boolean hasMonsterHunter(GameTestHelper h, ServerPlayer player) {
        Advancement advancement = h.getLevel().getServer().getAdvancements().getAdvancement(MONSTER_HUNTER);
        h.assertTrue(advancement != null, "Missing vanilla advancement " + MONSTER_HUNTER);
        return player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeServantKillCreditsOwner(GameTestHelper h) throws Exception {
        ServerPlayer owner = owner(h);
        Mob servant = GoetyRingAndFriendGameTests.nativePet(h, SERVANT, owner);
        servant.setNoAi(true);
        Mob victim = victim(h);
        h.assertFalse(hasMonsterHunter(h, owner), "Owner already had the advancement before the kill");
        victim.hurt(h.getLevel().damageSources().mobAttack(servant), 1000.0F);
        h.assertTrue(victim.isDeadOrDying(), "Victim survived the lethal hit");
        h.assertTrue(hasMonsterHunter(h, owner), "Native servant kill did not credit the owner");
        victim.discard();
        servant.discard();
        owner.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hostileNativeServantDoesNotCredit(GameTestHelper h) throws Exception {
        ServerPlayer owner = owner(h);
        Mob servant = GoetyRingAndFriendGameTests.create(h, SERVANT, 12, 15);
        Class<?> owned = Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        owned.getMethod("setTrueOwner", LivingEntity.class).invoke(servant, owner);
        owned.getMethod("setHostile", boolean.class).invoke(servant, true);
        h.getLevel().addFreshEntity(servant);
        servant.setNoAi(true);
        h.assertFalse(GoetyOwnershipCompat.isFriendlyServant(servant), "Hostile servant still counted as friendly");
        // Goety 自己的 ServantEvents 也可能给主人记击杀，所以这里断言的是本模组的归属解析层：
        // 敌对标志的原生仆从不能被 PetOwnership 解析成「玩家的宠物」。
        UUID resolved = PetOwnership.ownerUUID(servant);
        h.assertTrue(resolved == null, "Hostile servant still resolved to owner=" + resolved
                + " servant=" + GoetyOwnershipCompat.isNativeServant(servant)
                + " owned=" + GoetyOwnershipCompat.isNativeOwnedMob(servant)
                + " friendly=" + GoetyOwnershipCompat.isFriendlyServant(servant));
        Mob victim = victim(h);
        victim.hurt(h.getLevel().damageSources().mobAttack(servant), 1000.0F);
        h.assertTrue(victim.isDeadOrDying(), "Victim survived the lethal hit");
        victim.discard();
        servant.discard();
        owner.discard();
        h.succeed();
    }
}
