package org.example.java.all_things_have_spirits.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 宠物（粉色）信标的规则：
 * <ul>
 *     <li>满级（4 层）最多可选 3 个效果，固定的生命恢复不占名额、满级时始终自动附加；</li>
 *     <li>只给“有主人”的生物上效果，玩家与野生生物都不吃效果；</li>
 *     <li>效果表与原版共用 {@code BeaconBlockEntity.BEACON_EFFECTS}，本类不再全局改写它，
 *         粉色界面上的“活力/健壮”由客户端 mixin 单独替换按钮显示，普通信标保持原版。</li>
 * </ul>
 */
public final class PinkBeaconEffects {

    /** data slot 1 的最高位，用来让客户端区分“粉色信标”和“原版信标”。 */
    public static final int PINK_DATA_MARKER = 0x8000_0000;
    private static final int NONE_ID = 0x7FFF;
    /** 原版信标「没有主效果」时 data slot 1 的值：MobEffect.getIdFromNullable(null) = -1（0xFFFFFFFF）。 */
    private static final int VANILLA_NO_EFFECT = -1;

    private PinkBeaconEffects() {
    }

    /** data slot 1：标记位 + 前两个选择的 15 位 id。 */
    public static int encodeSelection(MobEffect first, MobEffect second) {
        return PINK_DATA_MARKER | encodeEffect(first) | (encodeEffect(second) << 16);
    }

    private static int encodeEffect(MobEffect effect) {
        if (effect == null) {
            return NONE_ID;
        }
        int id = BuiltInRegistries.MOB_EFFECT.getId(effect);
        return id < 0 || id > NONE_ID ? NONE_ID : id;
    }

    /**
     * 区分“粉色信标数据”和原版信标数据。必须排除原版的 -1 哨兵：原版未选主效果时 slot 1 = -1
     * （最高位同样是 1），只判 marker 会把 4 层、未选效果的原版信标误认成粉色信标，
     * 导致原版界面被画上 2×2 面板并换表。粉色空选择的编码是 0xFFFF7FFF（两个 0x7FFF），不会是 -1。
     */
    public static boolean isPinkBeaconData(int data) {
        return data != VANILLA_NO_EFFECT && (data & PINK_DATA_MARKER) != 0;
    }

    /** 粉色信标满级可选的效果：速度、活力、抗性提升、健壮、力量（生命恢复固定附带，不可选）。 */
    public static boolean isAllowedPetBeaconEffect(MobEffect effect) {
        return effect == MobEffects.MOVEMENT_SPEED
                || effect == MobEffects.DAMAGE_RESISTANCE
                || effect == MobEffects.DAMAGE_BOOST
                || effect == All_things_have_spirits.VITALITY_EFFECT.get()
                || effect == All_things_have_spirits.ROBUST_EFFECT.get();
    }

    /** 把网络包里的效果 id 解析成合法的 3 个选择（去重、截断、忽略空/生命恢复/未知 id）。 */
    public static List<MobEffect> resolveSelection(int[] ids) {
        List<MobEffect> result = new ArrayList<>(PinkBeaconSelection.MAX_PICKS);
        for (int id : ids) {
            MobEffect effect = MobEffect.byId(id);
            if (effect != null && isAllowedPetBeaconEffect(effect) && !result.contains(effect)) {
                result.add(effect);
                if (result.size() >= PinkBeaconSelection.MAX_PICKS) {
                    break;
                }
            }
        }
        return result;
    }

    /** data slot 1/2 → 最多 3 个效果；非粉色信标数据返回空表。 */
    public static List<MobEffect> decodeSelection(int data1, int data2) {
        List<MobEffect> result = new ArrayList<>(PinkBeaconSelection.MAX_PICKS);
        if (!isPinkBeaconData(data1)) {
            return result;
        }
        addDecoded(result, data1 & 0x7FFF);
        addDecoded(result, (data1 >>> 16) & 0x7FFF);
        addDecoded(result, data2);
        return result;
    }

    private static void addDecoded(List<MobEffect> result, int id) {
        if (id == NONE_ID || id < 0) {
            return;
        }
        MobEffect effect = MobEffect.byId(id);
        if (effect != null && !result.contains(effect)) {
            result.add(effect);
        }
    }

    /**
     * 复刻原版范围（层数×10+10）与时长（(9+层数×2)×20 秒），只对有主生物生效：
     * 满级时附加所有已选效果 + 固定生命恢复；1~3 层只附加第一个选择。
     */
    public static void applyOwnedMobEffects(Level level, BlockPos pos, int beaconLevel, List<MobEffect> selected) {
        if (level.isClientSide) {
            return;
        }
        List<MobEffect> effects = new ArrayList<>(4);
        if (selected != null) {
            for (MobEffect effect : selected) {
                if (effect != null && !effects.contains(effect)) {
                    effects.add(effect);
                }
            }
        }
        if (beaconLevel >= 4) {
            if (!effects.contains(MobEffects.REGENERATION)) {
                effects.add(MobEffects.REGENERATION);
            }
        } else if (effects.size() > 1) {
            effects = new ArrayList<>(effects.subList(0, 1));
        }
        if (effects.isEmpty()) {
            return;
        }
        double range = beaconLevel * 10 + 10;
        int duration = (9 + beaconLevel * 2) * 20;
        AABB area = new AABB(pos).inflate(range).expandTowards(0.0D, level.getHeight(), 0.0D);
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, area,
                mob -> mob instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null);
        for (Mob mob : mobs) {
            for (MobEffect effect : effects) {
                mob.addEffect(new MobEffectInstance(effect, duration, 0, true, true));
            }
        }
    }
}
