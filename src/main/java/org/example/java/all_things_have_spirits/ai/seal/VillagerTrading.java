package org.example.java.all_things_have_spirits.ai.seal;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

import org.example.java.all_things_have_spirits.Config;

/**
 * 已驯服村民 / 流浪商人的交易行为：
 * <ul>
 *   <li><b>不会断货</b>：定期把每个交易项的 uses 清零（{@link MerchantOffer#resetUses()}），
 *       并让已驯服的流浪商人不再按 despawnDelay 自然消失；</li>
 *   <li><b>驯服失败会涨价</b>：对每个交易项叠加 {@link MerchantOffer#addToSpecialPriceDiff(int)}
 *       （{@code getCostA()} 会应用这个差值），价格随之提高。</li>
 * </ul>
 * 只对 {@link AbstractVillager}（村民、流浪商人）生效；普通生物不受影响。
 */
public final class VillagerTrading {
    /** 流浪商人刷新用的较大存活时长（tick）。 */
    private static final int TRADER_DESPAWN_RESET = 48000;

    private VillagerTrading() {
    }

    /** 已驯服的村民 / 流浪商人：补满库存、阻止流浪商人自然消失。由服务端每秒调用一次。 */
    public static void keepStocked(Mob mob) {
        if (!(mob instanceof AbstractVillager villager) || !SealedMobData.isSealed(mob)) {
            return;
        }
        if (Config.villagerNeverOutOfStock) {
            MerchantOffers offers = villager.getOffers();
            if (offers != null) {
                for (MerchantOffer offer : offers) {
                    if (offer.getUses() != 0) {
                        offer.resetUses();
                    }
                }
            }
        }
        if (Config.villagerPreventDespawn && mob instanceof WanderingTrader trader) {
            trader.setDespawnDelay(TRADER_DESPAWN_RESET);
        }
    }

    /** 驯服失败：给村民 / 流浪商人的每个交易项涨价（特殊价格差叠加）。服务端调用。 */
    public static void angerOnFail(AbstractVillager villager, Player player) {
        if (!Config.villagerAngerOnFail) {
            return;
        }
        int penalty = Config.villagerAngerPricePenalty;
        if (penalty <= 0) {
            return;
        }
        MerchantOffers offers = villager.getOffers();
        if (offers == null) {
            return;
        }
        for (MerchantOffer offer : offers) {
            offer.addToSpecialPriceDiff(penalty);
        }
    }
}