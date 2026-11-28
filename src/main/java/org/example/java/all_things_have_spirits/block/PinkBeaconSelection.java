package org.example.java.all_things_have_spirits.block;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;

/**
 * 满级粉色信标的 3 个选择槽规则（客户端待确认面板与服务端 fallback 共用）：
 * <ul>
 *     <li>点一个没选过的效果 → 填进第一个空格（1→2→3）；</li>
 *     <li>3 个满了再点新效果 → 按 1→2→3 的顺序轮换覆盖；</li>
 *     <li>重复点已经选中的效果 → 无操作（不取消选择）；</li>
 *     <li>生命恢复是固定附带的，永远不进选择槽。</li>
 * </ul>
 */
public final class PinkBeaconSelection {

    public static final int MAX_PICKS = 3;

    private PinkBeaconSelection() {
    }

    /**
     * 把 effect 放进 picks。
     *
     * @param replaceIndex 满 3 个后下一次要覆盖的槽位
     * @return 新的 replaceIndex
     */
    public static int addPick(MobEffect[] picks, int replaceIndex, MobEffect effect) {
        if (effect == null || effect == MobEffects.REGENERATION) {
            return replaceIndex;
        }
        for (MobEffect existing : picks) {
            if (existing == effect) {
                return replaceIndex;
            }
        }
        for (int i = 0; i < picks.length; i++) {
            if (picks[i] == null) {
                picks[i] = effect;
                return replaceIndex;
            }
        }
        int index = Math.floorMod(replaceIndex, picks.length);
        picks[index] = effect;
        return (index + 1) % picks.length;
    }
}
