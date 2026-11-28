package org.example.java.all_things_have_spirits.regression;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.VoidWormSegments;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 真实 Alex's Mobs 虚空蠕虫回归：驯服时必须把整条肢节链一起打标签，
 * 肢节被打死分裂出的那条虫必须继承同一个主人，野生虫分裂后仍是野生。
 * 只有 {@code -PatsAlexsMobsTests} 时才会编译/运行。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class VoidWormSegmentGameTests {
    private static final ResourceLocation WORM = new ResourceLocation("alexsmobs", "void_worm");
    private static final ResourceLocation PART = new ResourceLocation("alexsmobs", "void_worm_part");

    private static EntityType<?> type(GameTestHelper h, ResourceLocation id) {
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(id), "Missing test dependency/entity: " + id);
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
        h.assertTrue(id.equals(ForgeRegistries.ENTITY_TYPES.getKey(type)), "Defaulted entity lookup: " + id);
        return type;
    }

    private static Object call(Object target, String name) {
        try {
            Method method = target.getClass().getMethod(name);
            method.setAccessible(true);
            return method.invoke(target);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            throw new IllegalStateException("Alex's Mobs method changed: " + name, ex);
        }
    }

    private static void setSegments(GameTestHelper h, Mob worm, int count) {
        try {
            worm.getClass().getMethod("setSegmentCount", int.class).invoke(worm, count);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            h.assertTrue(false, "Cannot set void worm segment count: " + ex);
        }
    }

    /** 造一条虚空蠕虫并让它按原模组逻辑长出肢节链（肢节在 EntityVoidWorm#tick 里创建）。 */
    private static Mob spawnWorm(GameTestHelper h, int segments) {
        Mob worm = (Mob) type(h, WORM).create(h.getLevel());
        BlockPos pos = h.absolutePos(new BlockPos(12, 2, 12));
        worm.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        worm.setNoAi(true);
        setSegments(h, worm, segments);
        h.getLevel().addFreshEntity(worm);
        worm.tick();
        return worm;
    }

    /** 沿原模组的 child 链收集肢节。 */
    private static List<LivingEntity> segments(GameTestHelper h, Mob worm) {
        List<LivingEntity> out = new ArrayList<>();
        Entity child = (Entity) call(worm, "getChild");
        while (child instanceof LivingEntity living && out.size() < 128) {
            if (!PART.equals(ForgeRegistries.ENTITY_TYPES.getKey(living.getType()))) {
                break;
            }
            out.add(living);
            child = (Entity) call(living, "getChild");
        }
        return out;
    }

    /**
     * 找出「接管了这条肢节」的虚空蠕虫。
     * <p>不依赖肢节的 getParent()（它按 UUID 在 ServerLevel 里查，测试环境里不稳定），
     * 直接按原模组的分裂契约反查：分裂虫的 childId 一定等于被接管肢节的 UUID。</p>
     */
    private static Mob splitWorm(GameTestHelper h, Mob original, LivingEntity heir) {
        UUID heirId = heir.getUUID();
        List<Mob> found = new ArrayList<>();
        for (Entity entity : h.getLevel().getAllEntities()) {
            if (!(entity instanceof Mob mob) || mob == original || !mob.isAlive()) {
                continue;
            }
            if (!WORM.equals(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()))) {
                continue;
            }
            if (heirId.equals((UUID) call(mob, "getChildId"))) {
                found.add(mob);
            }
        }
        h.assertTrue(found.size() == 1, "Expected exactly one split worm, got " + found.size());
        return found.get(0);
    }

    private static Player creativePlayer(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = true;
        return player;
    }

    private static void tame(GameTestHelper h, Player player, Mob worm) {
        ItemStack stack = new ItemStack(All_things_have_spirits.TAMING_CONTRACT_SEAL.get());
        InteractionResult result = ((TamingContractSealItem) stack.getItem()).tryTame(stack, player, worm);
        h.assertTrue(result == InteractionResult.SUCCESS, "Taming the void worm failed: " + result);
    }

    private static void assertOwned(GameTestHelper h, UUID owner, String what, List<LivingEntity> entities) {
        for (LivingEntity entity : entities) {
            h.assertTrue(SealedMobData.isSealed(entity), what + " not sealed: " + entity);
            h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(entity)), what + " owner mismatch: " + entity);
            h.assertTrue(entity.getTags().contains(SealedMobData.SEALED_TAG), what + " missing tag: " + entity);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void tamingSealsEverySegment(GameTestHelper h) {
        Mob worm = spawnWorm(h, 6);
        List<LivingEntity> parts = segments(h, worm);
        h.assertTrue(parts.size() >= 5, "Void worm did not build its segments: " + parts.size());
        for (LivingEntity part : parts) {
            h.assertFalse(SealedMobData.isSealed(part), "Untamed worm segment was already sealed");
        }
        Player player = creativePlayer(h);
        tame(h, player, worm);
        h.assertTrue(SealedMobData.isSealed(worm), "Void worm head not sealed");
        assertOwned(h, player.getUUID(), "Void worm segment", parts);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void killedSegmentSplitsIntoOwnedWorm(GameTestHelper h) {
        Mob worm = spawnWorm(h, 6);
        Player player = creativePlayer(h);
        tame(h, player, worm);
        List<LivingEntity> parts = segments(h, worm);
        h.assertTrue(parts.size() >= 4, "Void worm did not build enough segments: " + parts.size());
        LivingEntity victim = parts.get(1);
        LivingEntity heir = parts.get(2);
        victim.hurt(victim.damageSources().generic(), 1000.0F);
        h.assertTrue(!victim.isAlive(), "Segment survived a lethal hit");
        Mob split = splitWorm(h, worm, heir);
        h.assertTrue(SealedMobData.isSealed(split), "Split worm is not sealed");
        h.assertTrue(player.getUUID().equals(SealedMobData.getOwnerUUID(split)), "Split worm lost the owner");
        h.assertTrue(split.getTags().contains(SealedMobData.SEALED_TAG), "Split worm missing ats_sealed tag");
        List<LivingEntity> remaining = segments(h, split);
        h.assertTrue(!remaining.isEmpty(), "Split worm has no segments");
        assertOwned(h, player.getUUID(), "Split worm segment", remaining);
        assertOwned(h, player.getUUID(), "Original worm segment", segments(h, worm));
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void wildWormSplitStaysWild(GameTestHelper h) {
        Mob worm = spawnWorm(h, 6);
        List<LivingEntity> parts = segments(h, worm);
        h.assertTrue(parts.size() >= 4, "Void worm did not build enough segments: " + parts.size());
        LivingEntity victim = parts.get(1);
        LivingEntity heir = parts.get(2);
        victim.hurt(victim.damageSources().generic(), 1000.0F);
        Mob split = splitWorm(h, worm, heir);
        for (Mob candidate : List.of(worm, split)) {
            h.assertFalse(SealedMobData.isSealed(candidate), "Wild worm was adopted: " + candidate);
            for (LivingEntity part : segments(h, candidate)) {
                h.assertFalse(SealedMobData.isSealed(part), "Wild worm segment was sealed: " + part);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void lateSegmentsInheritOwner(GameTestHelper h) {
        Mob worm = spawnWorm(h, 0);
        h.assertTrue(segments(h, worm).isEmpty(), "Segment-less worm already has segments");
        Player player = creativePlayer(h);
        tame(h, player, worm);
        setSegments(h, worm, 4);
        worm.tick();
        List<LivingEntity> parts = segments(h, worm);
        h.assertTrue(parts.size() >= 4, "Segments were not rebuilt after taming: " + parts.size());
        assertOwned(h, player.getUUID(), "Rebuilt segment", parts);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void blacklistedWormIsNotTamedNorInherited(GameTestHelper h) {
        try {
            Config.tamingList = List.of(WORM.toString());
            Mob worm = spawnWorm(h, 6);
            Player player = creativePlayer(h);
            ItemStack stack = new ItemStack(All_things_have_spirits.TAMING_CONTRACT_SEAL.get());
            InteractionResult result = ((TamingContractSealItem) stack.getItem()).tryTame(stack, player, worm);
            h.assertTrue(result == InteractionResult.PASS, "Blacklisted void worm was tamed: " + result);
            h.assertFalse(SealedMobData.isSealed(worm), "Blacklisted void worm got sealed");
            List<LivingEntity> parts = segments(h, worm);
            h.assertTrue(parts.size() >= 4, "Void worm did not build enough segments: " + parts.size());
            LivingEntity victim = parts.get(1);
            LivingEntity heir = parts.get(2);
            victim.hurt(victim.damageSources().generic(), 1000.0F);
            Mob split = splitWorm(h, worm, heir);
            h.assertFalse(SealedMobData.isSealed(split), "Split worm of a blacklisted species was adopted");
        } finally {
            Config.resetToDefaults();
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sealedSegmentsAreFriendly(GameTestHelper h) {
        Mob worm = spawnWorm(h, 4);
        List<LivingEntity> parts = segments(h, worm);
        h.assertTrue(parts.size() >= 3, "Void worm did not build enough segments: " + parts.size());
        h.assertFalse(SealedMobData.isTamedMob(parts.get(0)), "Wild segment counted as friendly");
        h.assertFalse(VoidWormSegments.isVoidWorm(parts.get(0)), "Segment misdetected as a worm head");
        h.assertTrue(VoidWormSegments.isVoidWormPart(parts.get(0)), "Segment not detected");
        Player player = creativePlayer(h);
        tame(h, player, worm);
        h.assertTrue(SealedMobData.isTamedMob(parts.get(0)), "Sealed segment is not treated as friendly");
        h.assertTrue(SealedMobData.isFriendly(worm, parts.get(0)), "Worm does not treat its own segment as friendly");
        h.succeed();
    }
}
