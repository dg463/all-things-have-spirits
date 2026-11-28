package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.ai.guide.GuideKind;
import org.example.java.all_things_have_spirits.item.GuideItem;

/**
 * 神秘遗物扩展（Enigmatic Addons）的「古旧书袋」{@code enigmaticaddons:antique_bag} 兼容。
 * <p>全部用反射访问，未安装该模组时静默跳过：</p>
 * <ul>
 *   <li>反射把三本指南的注册名追加到 {@code AntiqueBag.extraBookList}，让书袋允许存放它们；</li>
 *   <li>通过 {@code AntiqueBagCapability.INVENTORY} 读取书袋内容。注意该能力挂在<b>玩家</b>
 *       （{@code createProvider(LivingEntity)}）而不是书袋物品栈上，所以要从玩家取；</li>
 *   <li>书袋里存的指南被视为「携带」，从而使三本指南照常生效。</li>
 * </ul>
 */
public final class EnigmaticAddonsCompat {
    public static final ResourceLocation ANTIQUE_BAG_ID =
            new ResourceLocation("enigmaticaddons", "antique_bag");

    private static final String ANTIQUE_BAG_CLASS = "auviotre.enigmatic.addon.contents.items.AntiqueBag";
    private static final String CAPABILITY_CLASS = "auviotre.enigmatic.addon.contents.objects.bookbag.AntiqueBagCapability";

    private static boolean capabilityChecked;
    private static Object bagCapability;
    private static Method getCapabilityMethod;

    private EnigmaticAddonsCompat() {
    }

    public static boolean isLoaded() {
        return ForgeRegistries.ITEMS.containsKey(ANTIQUE_BAG_ID);
    }

    public static boolean isBookBag(ItemStack stack) {
        return stack != null && !stack.isEmpty() && ANTIQUE_BAG_ID.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    /** 把指定物品加入书袋可存放列表（反射追加到 AntiqueBag.extraBookList）。 */
    public static void installBagWhitelist(Item... items) {
        try {
            Class<?> bag = Class.forName(ANTIQUE_BAG_CLASS);
            Field field = bag.getField("extraBookList");
            if (field.get(null) instanceof List<?> list) {
                @SuppressWarnings("unchecked")
                List<ResourceLocation> ids = (List<ResourceLocation>) list;
                for (Item item : items) {
                    ResourceLocation id = item == null ? null : ForgeRegistries.ITEMS.getKey(item);
                    if (id != null && !ids.contains(id)) {
                        ids.add(id);
                    }
                }
            }
        } catch (Throwable ignored) {
            // 未安装神秘遗物扩展
        }
    }

    @Nullable
    private static Object bagCapability() {
        if (!capabilityChecked) {
            capabilityChecked = true;
            try {
                Class<?> type = Class.forName(CAPABILITY_CLASS);
                bagCapability = type.getField("INVENTORY").get(null);
            } catch (Throwable t) {
                bagCapability = null;
            }
        }
        return bagCapability;
    }

    /** 从任意 ICapabilityProvider（玩家或物品栈）上取书袋能力处理器。 */
    @Nullable
    private static Object handler(Object holder) {
        Object capability = bagCapability();
        if (capability == null || holder == null) {
            return null;
        }
        try {
            Method method = holder.getClass().getMethod("getCapability", Capability.class, Direction.class);
            Object lazy = method.invoke(holder, capability, null);
            if (lazy == null) {
                return null;
            }
            Method orElse = lazy.getClass().getMethod("orElse", Object.class);
            return orElse.invoke(lazy, (Object) null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean containsGuide(Object handler, GuideKind.Flag flag) {
        if (handler == null) {
            return false;
        }
        try {
            Method getSlots = handler.getClass().getMethod("getSlots");
            int slots = (int) getSlots.invoke(handler);
            Method getBook = handler.getClass().getMethod("getBook", int.class);
            for (int i = 0; i < slots; i++) {
                if (getBook.invoke(handler, i) instanceof ItemStack book && !book.isEmpty()
                        && book.getItem() instanceof GuideItem guide && guide.kind().covers(flag)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
            // 能力实现不匹配时静默
        }
        return false;
    }

    /** 古旧书袋里是否存放着覆盖该效果位的指南。 */
    public static boolean carriedGuideInBag(Player player, GuideKind.Flag flag) {
        if (!isLoaded()) {
            return false;
        }
        // 主流版本：能力在玩家身上。
        if (containsGuide(handler(player), flag)) {
            return true;
        }
        // 兜底：万一某个版本把能力挂在书袋物品栈上。
        for (ItemStack stack : player.getInventory().items) {
            if (isBookBag(stack) && containsGuide(handler(stack), flag)) {
                return true;
            }
        }
        for (ItemStack stack : player.getInventory().offhand) {
            if (isBookBag(stack) && containsGuide(handler(stack), flag)) {
                return true;
            }
        }
        return false;
    }
}