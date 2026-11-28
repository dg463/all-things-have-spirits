package org.example.java.all_things_have_spirits.ai.guide;

/**
 * 三件指南的效果组合。{@link #PEACE} 同时覆盖前两者的 flag，因此一件物品就能开启两套保护。
 * <p>效果位只描述「这本指南管什么」，具体判定（背包、主人、Config 开关）在 {@link GuideEffects}。</p>
 */
public enum GuideKind {
    ANIMAL_FRIENDSHIP(true, false),
    ENVIRONMENTAL(false, true),
    PEACE(true, true);

    /** 可独立开关的效果位，一件物品可以同时覆盖多个。 */
    public enum Flag {
        ANIMAL_PEACE,
        ENVIRONMENT_PROTECTION
    }

    private final boolean animalPeace;
    private final boolean environmentProtection;

    GuideKind(boolean animalPeace, boolean environmentProtection) {
        this.animalPeace = animalPeace;
        this.environmentProtection = environmentProtection;
    }

    /** 这件指南是否覆盖该效果位。 */
    public boolean covers(Flag flag) {
        return switch (flag) {
            case ANIMAL_PEACE -> animalPeace;
            case ENVIRONMENT_PROTECTION -> environmentProtection;
        };
    }
}
