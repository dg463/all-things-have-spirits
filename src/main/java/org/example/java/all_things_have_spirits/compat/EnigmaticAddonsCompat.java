package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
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
 *   <li>书袋内容存在<b>玩家</b>的能力里（{@code AntiqueBagCapability.INVENTORY} 由
 *       {@code createProvider(LivingEntity)} 提供，每个玩家一份 {@code Wrapper}），
 *       <b>不在</b>书袋物品栈上；把袋子丢到地上、放进箱子或死亡掉落都不会清空这份数据；</li>
 *   <li>因此「书袋里的指南算携带」必须先由物品本身确认玩家确实有书袋。优先调用该模组自己的
 *       {@code SuperAddonHandler.findBookInBag}（它内部已经是「背包或末影箱里有书袋」才继续），
 *       反射不到该方法时再退化成自己扫背包 / 末影箱 + 读能力。</li>
 * </ul>
 */
public final class EnigmaticAddonsCompat {
    public static final ResourceLocation ANTIQUE_BAG_ID =
            new ResourceLocation("enigmaticaddons", "antique_bag");

    private static final String ANTIQUE_BAG_CLASS = "auviotre.enigmatic.addon.contents.items.AntiqueBag";
    private static final String CAPABILITY_CLASS = "auviotre.enigmatic.addon.contents.objects.bookbag.AntiqueBagCapability";
    private static final String SUPER_HANDLER_CLASS = "auviotre.enigmatic.addon.handlers.SuperAddonHandler";

    /** 注册给书袋的三件指南，兜底逻辑与官方 API 共用。 */
    private static final List<Item> GUIDES = new ArrayList<>(3);

    private static boolean capabilityChecked;
    private static Object bagCapability;

    private static boolean findBookChecked;
    private static Method findBookMethod;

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
        GUIDES.clear();
        for (Item item : items) {
            if (item != null) {
                GUIDES.add(item);
            }
        }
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

    /** 该模组自带的「书袋里找这本书」，反射不到时返回 null。 */
    @Nullable
    private static Method findBookMethod() {
        if (!findBookChecked) {
            findBookChecked = true;
            try {
                Class<?> handler = Class.forName(SUPER_HANDLER_CLASS);
                findBookMethod = handler.getMethod("findBookInBag", Player.class, Item.class);
            } catch (Throwable t) {
                findBookMethod = null;
            }
        }
        return findBookMethod;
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

    /**
     * 书袋里指定物品的第一个槽位内容（没有就是 {@link ItemStack#EMPTY}）。
     * <p>前提与另外三本指南一致：书袋本身要在背包或末影箱里（该模组自己的
     * {@code findBookInBag} 已经带这条判断）。返回的是书袋处理器里那一份真实堆栈，
     * 直接改它的 NBT 就是改书袋里的物品。</p>
     */
    public static ItemStack findItemInBag(Player player, Item item) {
        if (!isLoaded() || player == null || item == null) {
            return ItemStack.EMPTY;
        }
        Method find = findBookMethod();
        if (find != null) {
            try {
                return find.invoke(null, player, item) instanceof ItemStack stack ? stack : ItemStack.EMPTY;
            } catch (Throwable t) {
                return ItemStack.EMPTY;
            }
        }
        if (!holdsBag(player)) {
            return ItemStack.EMPTY;
        }
        return findInHandler(handler(player), item);
    }

    /** 兜底：直接遍历书袋处理器的槽位。 */
    private static ItemStack findInHandler(Object handler, Item item) {
        if (handler == null) {
            return ItemStack.EMPTY;
        }
        try {
            Method getSlots = handler.getClass().getMethod("getSlots");
            int slots = (int) getSlots.invoke(handler);
            Method getBook = handler.getClass().getMethod("getBook", int.class);
            for (int i = 0; i < slots; i++) {
                if (getBook.invoke(handler, i) instanceof ItemStack stack && !stack.isEmpty() && stack.is(item)) {
                    return stack;
                }
            }
        } catch (Throwable ignored) {
            // 能力实现不匹配时静默
        }
        return ItemStack.EMPTY;
    }

    private static boolean containsBag(NonNullList<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            if (isBookBag(stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 玩家身上（主背包 / 护甲槽 / 副手 / 末影箱）是否真的有书袋物品。
     * <p>口径与该模组自己的 {@code SuperAddonHandler.findBookInBag} 一致：书袋在背包<b>或</b>末影箱里都算。</p>
     */
    private static boolean holdsBag(Player player) {
        Inventory inventory = player.getInventory();
        if (containsBag(inventory.items) || containsBag(inventory.armor) || containsBag(inventory.offhand)) {
            return true;
        }
        Container enderChest = player.getEnderChestInventory();
        for (int i = 0; i < enderChest.getContainerSize(); i++) {
            if (isBookBag(enderChest.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    /** 古旧书袋里是否存放着覆盖该效果位的指南。 */
    public static boolean carriedGuideInBag(Player player, GuideKind.Flag flag) {
        if (!isLoaded() || player == null) {
            return false;
        }
        Boolean official = officialFind(player, flag);
        if (official != null) {
            return official;
        }
        return scanPlayerBag(player, flag);
    }

    /**
     * 走该模组自己的 {@code SuperAddonHandler.findBookInBag}：
     * 它先确认书袋在背包或末影箱里，再读玩家身上的书袋能力，正好是要的语义。
     * 返回 null 表示这个方法用不了（版本不一致），交给兜底实现。
     */
    @Nullable
    private static Boolean officialFind(Player player, GuideKind.Flag flag) {
        Method find = findBookMethod();
        if (find == null || GUIDES.isEmpty()) {
            return null;
        }
        for (Item item : GUIDES) {
            if (!(item instanceof GuideItem guide) || !guide.kind().covers(flag)) {
                continue;
            }
            try {
                if (find.invoke(null, player, item) instanceof ItemStack found && !found.isEmpty()) {
                    return Boolean.TRUE;
                }
            } catch (Throwable t) {
                return null;
            }
        }
        return Boolean.FALSE;
    }

    /**
     * 兜底：先确认玩家身上（背包 / 末影箱）确实有书袋，再读书袋能力里的书。
     * <p>不能省掉这一步：书袋能力挂在玩家身上、丢掉袋子也不会清空，只看能力会让
     * 「把指南放进书袋、再把袋子扔掉」之后指南永久生效。</p>
     */
    private static boolean scanPlayerBag(Player player, GuideKind.Flag flag) {
        if (!holdsBag(player)) {
            return false;
        }
        if (containsGuide(handler(player), flag)) {
            return true;
        }
        // 万一某个版本把能力挂在书袋物品栈上。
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
