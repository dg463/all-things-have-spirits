package org.example.java.all_things_have_spirits.ai.seal;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Rarity;

import org.example.java.all_things_have_spirits.Config;

/**
 * 驯服印的成功率、品质与可尝试条件。
 * <p>
 * 所有数值都来自配置（{@code taming.contract.*} / {@code taming.royal.*}），每次调用现取，
 * 所以配置热重载后立刻生效。默认值与历史行为逐条等价：
 * {@link #CONTRACT} 是驯契印（50%、boss 免疫、稀有），{@link #ROYAL} 是镇王印
 * （普通 100% 且额外接受「低于最大生命值 30%」、boss 75%、史诗）。</p>
 * <p>生命条件是「或」关系：只要有一条启用的规则通过就算合格；三条全关 = 不做生命限制。</p>
 */
public enum SealPolicy {
    CONTRACT(Rarity.RARE),
    ROYAL(Rarity.EPIC);

    private final Rarity rarity;

    SealPolicy(Rarity rarity) {
        this.rarity = rarity;
    }

    /** 物品品质：驯契印稀有、镇王印史诗（注册期读取，不可配置）。 */
    public Rarity rarity() {
        return this.rarity;
    }

    private boolean royal() {
        return this == ROYAL;
    }

    /** 是否允许对 boss 使用。 */
    public boolean canTameBoss() {
        return this.royal() ? Config.royalAllowBoss : Config.contractAllowBoss;
    }

    /** 该印对这类目标的最高动态成功率（工具提示用，实际数值见 {@link #dynamicChance}）。 */
    public float chanceFor(boolean boss) {
        return this.maxChance(boss);
    }

    /**
     * 动态成功率上限：驯契印 {@code contractMaxChance}（默认 80%）；
     * 镇王印对 boss {@code royalMaxChance}（默认 90%），对普通生物再叠加
     * {@code royalNormalBonus}（默认 +20 个百分点，封顶 100%）。
     */
    public float maxChance(boolean boss) {
        double cap = this.royal() ? Config.royalMaxChance : Config.contractMaxChance;
        return (float) clamp01(cap);
    }

    /**
     * 动态捕获成功率。
     * <ul>
     *   <li>血量因子 = {@code 1 - 目标当前血量/目标最大血量}：目标越残血越高；</li>
     *   <li>接近度因子 = {@code 1 - |玩家生命上限 - 目标最大血量| / 两者较大值}：两者越接近越高；</li>
     *   <li>两因子按 {@code healthWeight}/{@code closenessWeight} 归一化加权（默认 0.7 / 0.3）；</li>
     *   <li>乘以本印上限后，镇王印对普通生物再 +{@code royalNormalBonus} 个百分点；</li>
     *   <li>玩家当前血量高于目标当前血量时，按高出比例再 +{@code healthAdvantageBonus}（默认最多 +15 个百分点）；</li>
     *   <li>最后受各自上限约束：驯契印 ≤ 其上限、镇王印 boss ≤ 其上限、镇王印普通 ≤ 100%。</li>
     * </ul>
     * 生命值只作为「质」影响概率，不再作为能否尝试的硬门槛（可尝试条件已取消）。
     */
    public float dynamicChance(Mob target, Player player, boolean boss) {
        double maxHp = Math.max(1.0D, target.getMaxHealth());
        double curFraction = clamp01(target.getHealth() / maxHp);
        double hpFactor = 1.0D - curFraction;

        double playerMax = Math.max(1.0D, player.getMaxHealth());
        double closeness = 1.0D - Math.abs(playerMax - maxHp) / Math.max(playerMax, maxHp);
        closeness = clamp01(closeness);

        double wHealth = Math.max(0.0D, Config.chanceHealthWeight);
        double wClose = Math.max(0.0D, Config.chanceClosenessWeight);
        double sum = wHealth + wClose;
        if (sum <= 1.0E-6D) {
            sum = 1.0D;
        }
        double dynamic = (wHealth * hpFactor + wClose * closeness) / sum;

        double cap = this.royal() ? Config.royalMaxChance : Config.contractMaxChance;
        double chance = dynamic * Math.max(0.0D, cap);
        if (this.royal() && !boss) {
            chance += Math.max(0.0D, Config.royalNormalBonus);
        }

        // 玩家当前血量高于目标当前血量：按「高出比例」最多再 +healthAdvantageBonus（默认 15 个百分点）。
        double playerCur = Math.max(1.0E-4D, player.getHealth());
        double targetCur = Math.max(0.0D, target.getHealth());
        double advantageEdge = 1.0D - Math.min(1.0D, targetCur / playerCur);
        if (advantageEdge > 0.0D) {
            chance += advantageEdge * Math.max(0.0D, Config.healthAdvantageBonus);
        }

        // 受各自上限约束（用户选择）：不突破各印原来的最高值。
        double hardMax = this.royal() ? (boss ? Config.royalMaxChance : 1.0D) : Config.contractMaxChance;
        return (float) clamp01(Math.min(chance, Math.max(0.0D, hardMax)));
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    /** 是否要求目标生命值低于玩家。 */
    public boolean requireHealthBelowPlayer() {
        return this.royal() ? Config.royalRequireHealthBelowPlayer : Config.contractRequireHealthBelowPlayer;
    }

    /** 「低于最大生命值百分比」阈值；0 表示关闭。 */
    public double maxHealthFraction(boolean boss) {
        if (this.royal()) {
            return boss ? Config.royalBossMaxHealthFraction : Config.royalMaxHealthFraction;
        }
        return boss ? Config.contractBossMaxHealthFraction : Config.contractMaxHealthFraction;
    }

    /** 「低于固定生命值」阈值；&lt;=0 表示关闭。 */
    public double maxHealthAbsolute() {
        return this.royal() ? Config.royalMaxHealthAbsolute : Config.contractMaxHealthAbsolute;
    }

    /** 普通生物是否满足条件。 */
    public boolean isWeakEnough(Mob target, Player player) {
        return isWeakEnough(target, player, false);
    }

    /** boss 是否满足条件（用 boss 专属的百分比阈值，其它规则相同）。 */
    public boolean isBossWeakEnough(Mob target, Player player) {
        return isWeakEnough(target, player, true);
    }

    private boolean isWeakEnough(Mob target, Player player, boolean boss) {
        boolean belowPlayer = this.requireHealthBelowPlayer();
        double fraction = this.maxHealthFraction(boss);
        double absolute = this.maxHealthAbsolute();
        if (!belowPlayer && fraction <= 0.0D && absolute <= 0.0D) {
            // 三条规则全关 = 不做生命值限制
            return true;
        }
        if (belowPlayer && target.getHealth() < player.getHealth()) {
            return true;
        }
        if (fraction > 0.0D && target.getHealth() < target.getMaxHealth() * (float) fraction) {
            return true;
        }
        return absolute > 0.0D && target.getHealth() < (float) absolute;
    }
}
