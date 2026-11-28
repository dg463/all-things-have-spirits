package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.VillagerTrading;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 已驯服村民 / 流浪商人：不断货、流浪商人不再消失、驯服失败涨价。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class VillagerTradingGameTests {
    private static MerchantOffer offer() {
        return new MerchantOffer(new ItemStack(Items.EMERALD, 1), new ItemStack(Items.BREAD, 2), 12, 1, 0.05F);
    }

    private static MerchantOffer giveSingleOffer(AbstractVillager villager) {
        // 1.20.1 的 AbstractVillager#overrideOffers 是空实现，只能直接操作 getOffers() 返回的真实列表。
        MerchantOffers offers = villager.getOffers();
        offers.clear();
        MerchantOffer offer = offer();
        offers.add(offer);
        return offer;
    }

    private static void drain(MerchantOffer offer) {
        for (int i = 0; i < offer.getMaxUses(); i++) {
            offer.increaseUses();
        }
    }

    /** 直接写封印 NBT（isSealed 只看这两个键），避免未入世界实体的广播副作用。 */
    private static void markSealed(AbstractVillager villager) {
        villager.getPersistentData().putBoolean(SealedMobData.TAMED_KEY, true);
        villager.getPersistentData().putUUID(SealedMobData.OWNER_KEY, UUID.randomUUID());
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedVillagerNeverOutOfStock(GameTestHelper h) {
        Villager villager = EntityType.VILLAGER.create(h.getLevel());
        h.assertTrue(villager != null, "Could not create villager");
        MerchantOffer offer = giveSingleOffer(villager);
        markSealed(villager);
        drain(offer);
        h.assertTrue(offer.isOutOfStock(), "Offer should start out of stock");
        VillagerTrading.keepStocked(villager);
        h.assertFalse(offer.isOutOfStock(), "Sealed villager still ran out of stock");
        h.assertTrue(offer.getUses() == 0, "Offer uses were not reset");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedWanderingTraderKeepsStockAndStays(GameTestHelper h) {
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(h.getLevel());
        h.assertTrue(trader != null, "Could not create wandering trader");
        MerchantOffer offer = giveSingleOffer(trader);
        markSealed(trader);
        drain(offer);
        trader.setDespawnDelay(1);
        VillagerTrading.keepStocked(trader);
        h.assertFalse(offer.isOutOfStock(), "Sealed trader still ran out of stock");
        h.assertTrue(trader.getDespawnDelay() > 1, "Sealed trader despawn delay was not refreshed");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void failedTamingAngersVillager(GameTestHelper h) {
        try {
            // 强制必败：两个因子权重都为 0 → 动态概率 0。
            Config.chanceHealthWeight = 0.0D;
            Config.chanceClosenessWeight = 0.0D;
            Config.contractMaxChance = 0.0D;
            Config.royalMaxChance = 0.0D;
            Config.royalNormalBonus = 0.0D;
            Player player = h.makeMockPlayer();
            player.getAbilities().instabuild = false;
            Villager villager = EntityType.VILLAGER.create(h.getLevel());
            MerchantOffer offer = giveSingleOffer(villager);
            h.assertTrue(offer.getSpecialPriceDiff() == 0, "Offer started with a price modifier");
            ItemStack seal = new ItemStack(All_things_have_spirits.TAMING_CONTRACT_SEAL.get());
            InteractionResult result = ((TamingContractSealItem) seal.getItem()).tryTame(seal, player, villager);
            h.assertTrue(result == InteractionResult.FAIL, "Forced-0 chance did not fail");
            h.assertTrue(offer.getSpecialPriceDiff() == Config.villagerAngerPricePenalty,
                    "Failed taming did not raise the price (special price diff)");
            h.succeed();
        } finally {
            Config.resetToDefaults();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void wildVillagerStockIsLeftAlone(GameTestHelper h) {
        Villager villager = EntityType.VILLAGER.create(h.getLevel());
        MerchantOffer offer = giveSingleOffer(villager);
        drain(offer);
        h.assertTrue(offer.isOutOfStock(), "Offer should start out of stock");
        // 未驯服：keepStocked 不应补货。
        VillagerTrading.keepStocked(villager);
        h.assertTrue(offer.isOutOfStock(), "Unsealed villager should keep its depleted stock");
        h.succeed();
    }
}