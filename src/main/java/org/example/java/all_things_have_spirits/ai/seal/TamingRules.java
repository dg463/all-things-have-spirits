package org.example.java.all_things_have_spirits.ai.seal;

import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.Config;

/**
 * 驯服黑白名单：回答「这个模组允许拥有哪些生物」。
 * <p>
 * 配置见 {@code config/all_things_have_spirits-common.toml} 的 {@code tamingListMode} 与 {@code tamingList}：
 * <ul>
 *   <li>{@code blacklist}（默认）：除了名单里的生物，其它都能驯服；空名单 = 全放行。</li>
 *   <li>{@code whitelist}：只有名单里的生物能驯服；空名单 = 全拦（加载时会打 WARN）。</li>
 * </ul>
 * 名单条目是实体 id，支持 {@code namespace:*} 通配。每次判定都直接解析配置（不缓存），
 * 所以配置热重载立刻生效，也不会有缓存失效问题。</p>
 */
public final class TamingRules {
    public static final String MODE_BLACKLIST = "blacklist";
    public static final String MODE_WHITELIST = "whitelist";

    private TamingRules() {
    }

    public static boolean isWhitelist() {
        return MODE_WHITELIST.equals(Config.tamingListMode);
    }

    /** 创造模式是否无视名单。 */
    public static boolean ignoresCreative() {
        return Config.tamingListIgnoresCreative;
    }

    /** 名单是否允许驯服这个类型。未知类型按「未列出」处理。 */
    public static boolean isTameable(@Nullable EntityType<?> type) {
        if (type == null) {
            return true;
        }
        return isWhitelist() == isListed(type);
    }

    public static boolean isTameable(@Nullable Entity entity) {
        return entity == null || isTameable(entity.getType());
    }

    /** 该类型是否命中名单条目。 */
    public static boolean isListed(EntityType<?> type) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null) {
            return false;
        }
        for (String pattern : Config.tamingList) {
            if (matches(pattern, id)) {
                return true;
            }
        }
        return false;
    }

    public static int size() {
        return Config.tamingList.size();
    }

    private static boolean matches(@Nullable String rawPattern, ResourceLocation id) {
        if (rawPattern == null) {
            return false;
        }
        String pattern = rawPattern.trim().toLowerCase(Locale.ROOT);
        int split = pattern.indexOf(':');
        if (split <= 0 || split == pattern.length() - 1) {
            return false;
        }
        if (!pattern.substring(0, split).equals(id.getNamespace())) {
            return false;
        }
        String path = pattern.substring(split + 1);
        return "*".equals(path) || path.equals(id.getPath());
    }
}
