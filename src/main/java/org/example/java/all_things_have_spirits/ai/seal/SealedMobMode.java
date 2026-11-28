package org.example.java.all_things_have_spirits.ai.seal;

import java.util.Locale;

/**
 * 已驯服生物的当前模式，右键循环：{@link #FOLLOW} → {@link #STAY} → {@link #WANDER} → 回到 {@link #FOLLOW}。
 * <ul>
 *   <li>{@link #FOLLOW} 跟随：空闲时靠近主人（{@link SealedFollowOwnerGoal}）；</li>
 *   <li>{@link #STAY} 待命：原地不动（可驯服宠物会坐下）；</li>
 *   <li>{@link #WANDER} 游荡：不跟随主人，走生物自身的随机游荡 AI。</li>
 * </ul>
 */
public enum SealedMobMode {
    FOLLOW,
    STAY,
    WANDER;

    public SealedMobMode next() {
        return switch (this) {
            case FOLLOW -> STAY;
            case STAY -> WANDER;
            case WANDER -> FOLLOW;
        };
    }

    /** 用于语言键后缀：follow / stay / wander。 */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static SealedMobMode byNameOrDefault(String name) {
        if (name != null) {
            for (SealedMobMode mode : values()) {
                if (mode.name().equalsIgnoreCase(name)) {
                    return mode;
                }
            }
        }
        return FOLLOW;
    }
}