package org.example.java.all_things_have_spirits.regression;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SummonOwnerLinker;
import org.example.java.all_things_have_spirits.ai.seal.TamingRules;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 配置文件回归：驯服黑白名单、生命值条件、成功率、消耗开关、boss 门禁。
 * <p>这些用例直接改 {@link Config} 的运行时快照字段（游戏逻辑只读它们），并在 finally 里
 * {@link Config#resetToDefaults()} 复原，因此不影响同批次其它用例。</p>
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class TamingConfigGameTests {
    private static final ResourceLocation PIG = new ResourceLocation("minecraft", "pig");

    private static ItemStack contract() {
        return new ItemStack(All_things_have_spirits.TAMING_CONTRACT_SEAL.get(), 8);
    }

    private static ItemStack kingSeal() {
        return new ItemStack(All_things_have_spirits.KING_SEAL.get(), 8);
    }

    private static InteractionResult use(ItemStack stack, Player player, Mob target) {
        return ((TamingContractSealItem) stack.getItem()).tryTame(stack, player, target);
    }

    private static Player creative(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = true;
        return player;
    }

    private static Player survivor(GameTestHelper h, float health) {
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = false;
        player.setHealth(health);
        return player;
    }

    private static <T extends Mob> T place(GameTestHelper h, T mob) {
        BlockPos pos = h.absolutePos(new BlockPos(6, 2, 6));
        mob.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 0.0F, 0.0F);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    private static Pig pig(GameTestHelper h) {
        return place(h, EntityType.PIG.create(h.getLevel()));
    }

    /** 造一个最大生命可调的目标：配合 forceCertain 时让目标最大生命等于 20 血玩家，接近度因子 = 1。 */
    private static <T extends Mob> T withMaxHealth(GameTestHelper h, T mob, float max) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(max);
        mob.setHealth(max);
        return place(h, mob);
    }

    /** 强制必成：用接近度因子（权重 1，目标最大生命=玩家上限 20）把动态因子顶到 1，上限设 1。 */
    private static void forceCertain() {
        Config.chanceHealthWeight = 0.0D;
        Config.chanceClosenessWeight = 1.0D;
        Config.contractMaxChance = 1.0D;
        Config.royalMaxChance = 1.0D;
        Config.royalNormalBonus = 0.0D;
    }

    /** 强制必败：两个因子权重都为 0，动态因子=0，概率=0。 */
    private static void forceImpossible() {
        Config.chanceHealthWeight = 0.0D;
        Config.chanceClosenessWeight = 0.0D;
        Config.contractMaxChance = 0.0D;
        Config.royalMaxChance = 0.0D;
        Config.royalNormalBonus = 0.0D;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void defaultsMatchDocumentedBehaviour(GameTestHelper h) {
        try {
            h.assertTrue("blacklist".equals(Config.tamingListMode), "Default mode is not blacklist");
            h.assertTrue(Config.tamingList.isEmpty(), "Default taming list is not empty");
            h.assertTrue(!TamingRules.isWhitelist(), "TamingRules disagrees with the default mode");
            h.assertTrue(TamingRules.isTameable(EntityType.PIG), "Empty blacklist must allow everything");
            h.assertTrue(Config.contractChance == 0.5D && Config.contractBossChance == 0.0D
                    && !Config.contractAllowBoss, "Contract defaults changed");
            h.assertTrue(Config.royalChance == 1.0D && Config.royalBossChance == 0.75D
                    && Config.royalAllowBoss, "Royal defaults changed");
            h.assertTrue(Config.contractRequireHealthBelowPlayer && Config.royalMaxHealthFraction == 0.3D,
                    "Health rule defaults changed");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void blacklistBlocksListedEntity(GameTestHelper h) {
        try {
            Config.tamingList = List.of(PIG.toString());
            Player player = creative(h);
            Pig pig = pig(h);
            ItemStack stack = contract();
            h.assertTrue(use(stack, player, pig) == InteractionResult.PASS, "Blacklisted pig was tamed");
            h.assertFalse(SealedMobData.isSealed(pig), "Blacklisted pig got sealed");
            h.assertTrue(stack.getCount() == 8, "Blacklisted attempt consumed a seal");
            Chicken chicken = place(h, EntityType.CHICKEN.create(h.getLevel()));
            h.assertTrue(use(contract(), player, chicken) == InteractionResult.SUCCESS,
                    "Blacklist blocked an unlisted entity");
            h.assertTrue(SealedMobData.isSealed(chicken), "Unlisted chicken was not sealed");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void blacklistSupportsNamespaceWildcard(GameTestHelper h) {
        try {
            Config.tamingList = List.of("minecraft:*");
            h.assertFalse(TamingRules.isTameable(EntityType.PIG), "Wildcard did not block pig");
            h.assertFalse(TamingRules.isTameable(EntityType.COW), "Wildcard did not block cow");
            Config.tamingList = List.of("born_in_chaos_v1:*");
            h.assertTrue(TamingRules.isTameable(EntityType.PIG), "Foreign namespace blocked vanilla");
            h.assertFalse(TamingRules.isListed(EntityType.PIG), "Pig listed by a foreign namespace");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void whitelistOnlyAllowsListed(GameTestHelper h) {
        try {
            Config.tamingListMode = "whitelist";
            Config.tamingList = List.of(PIG.toString());
            h.assertTrue(TamingRules.isWhitelist(), "Whitelist mode not applied");
            Player player = creative(h);
            h.assertTrue(use(contract(), player, pig(h)) == InteractionResult.SUCCESS,
                    "Whitelisted pig was not tamed");
            h.assertTrue(use(contract(), player, place(h, EntityType.CHICKEN.create(h.getLevel())))
                    == InteractionResult.PASS, "Whitelist allowed an unlisted chicken");
            Config.tamingList = List.of();
            h.assertFalse(TamingRules.isTameable(EntityType.PIG), "Empty whitelist must block everything");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void creativeBypassToggle(GameTestHelper h) {
        try {
            Config.tamingList = List.of(PIG.toString());
            Config.tamingListIgnoresCreative = true;
            h.assertTrue(TamingRules.ignoresCreative(), "Creative bypass flag not applied");
            h.assertTrue(use(contract(), creative(h), pig(h)) == InteractionResult.SUCCESS,
                    "Creative bypass did not work");
            Config.tamingListIgnoresCreative = false;
            h.assertTrue(use(contract(), creative(h), pig(h)) == InteractionResult.PASS,
                    "Blacklist stopped applying to creative players");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void healthValueNoLongerGates(GameTestHelper h) {
        try {
            // 生命门槛已取消：满血目标也能尝试；强制必成，证明不会再被「生命值过高」拦截。
            forceCertain();
            Pig full = withMaxHealth(h, EntityType.PIG.create(h.getLevel()), 20.0F);
            full.setHealth(full.getMaxHealth());
            h.assertTrue(use(contract(), survivor(h, 1.0F), full) == InteractionResult.SUCCESS,
                    "A full-health target should be attemptable now that the health gate is gone");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void impossibleFailsCertainSucceeds(GameTestHelper h) {
        try {
            forceImpossible();
            ItemStack failing = contract();
            h.assertTrue(use(failing, survivor(h, 20.0F), withMaxHealth(h, EntityType.PIG.create(h.getLevel()), 20.0F)) == InteractionResult.FAIL,
                    "Forced-0 chance did not fail");
            h.assertTrue(failing.getCount() == 7, "Failed attempt did not consume a seal");
            forceCertain();
            h.assertTrue(use(contract(), survivor(h, 20.0F), withMaxHealth(h, EntityType.PIG.create(h.getLevel()), 20.0F)) == InteractionResult.SUCCESS,
                    "Forced-1 chance did not succeed");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void consumeFlagsRespected(GameTestHelper h) {
        try {
            forceImpossible();
            Config.tamingConsumeOnFailure = false;
            ItemStack keepOnFail = contract();
            h.assertTrue(use(keepOnFail, survivor(h, 20.0F), withMaxHealth(h, EntityType.PIG.create(h.getLevel()), 20.0F)) == InteractionResult.FAIL,
                    "Forced-0 chance did not fail");
            h.assertTrue(keepOnFail.getCount() == 8, "consumeOnFailure=false still consumed a seal");
            forceCertain();
            Config.tamingConsumeOnSuccess = false;
            ItemStack keepOnSuccess = contract();
            h.assertTrue(use(keepOnSuccess, survivor(h, 20.0F), withMaxHealth(h, EntityType.PIG.create(h.getLevel()), 20.0F)) == InteractionResult.SUCCESS,
                    "Forced-1 chance did not succeed");
            h.assertTrue(keepOnSuccess.getCount() == 8, "consumeOnSuccess=false still consumed a seal");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void bossGateFollowsConfig(GameTestHelper h) {
        try {
            Config.contractAllowBoss = false;
            WitherBoss blocked = place(h, EntityType.WITHER.create(h.getLevel()));
            h.assertTrue(use(contract(), survivor(h, 20.0F), blocked) == InteractionResult.PASS,
                    "Contract seal tamed a boss while bosses are disabled");
            blocked.discard();
            Config.contractAllowBoss = true;
            forceCertain();
            WitherBoss allowed = withMaxHealth(h, EntityType.WITHER.create(h.getLevel()), 20.0F);
            h.assertTrue(use(contract(), survivor(h, 20.0F), allowed) == InteractionResult.SUCCESS,
                    "Contract seal refused a boss after enabling allowBoss");
            h.assertTrue(SealedMobData.isSealed(allowed), "Boss was not sealed");
            allowed.discard();
            Config.royalAllowBoss = false;
            WitherBoss royal = place(h, EntityType.WITHER.create(h.getLevel()));
            h.assertTrue(use(kingSeal(), survivor(h, 20.0F), royal) == InteractionResult.PASS,
                    "Sovereign seal ignored allowBoss=false");
            royal.discard();
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void listAppliesToSummonInheritance(GameTestHelper h) {
        ResourceLocation parentId = new ResourceLocation("born_in_chaos_v1", "siamese_skeletons");
        ResourceLocation childId = new ResourceLocation("born_in_chaos_v1", "siamese_skeletonsleft");
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(childId), "Missing test dependency/entity: " + childId);
        try {
            UUID owner = UUID.randomUUID();
            // 先把孩子加入黑名单，再放置，避免「生成时自动认领」抢先一步把它封印。
            Config.tamingList = List.of(childId.toString());
            Mob parent = place(h, (Mob) ForgeRegistries.ENTITY_TYPES.getValue(parentId).create(h.getLevel()));
            SealedMobData.copyOwner(parent, owner);
            Mob child = place(h, (Mob) ForgeRegistries.ENTITY_TYPES.getValue(childId).create(h.getLevel()));
            SummonOwnerLinker.beginMobTick(parent);
            try {
                h.assertFalse(SummonOwnerLinker.tryAdopt(child), "Blacklisted child was adopted");
                h.assertFalse(SealedMobData.isSealed(child), "Blacklisted child got sealed");
                Config.tamingList = List.of();
                h.assertTrue(SummonOwnerLinker.tryAdopt(child), "Unlisted child was not adopted");
                h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(child)), "Adopted child lost the owner");
            } finally {
                SummonOwnerLinker.endMobTick(parent);
            }
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }
}
