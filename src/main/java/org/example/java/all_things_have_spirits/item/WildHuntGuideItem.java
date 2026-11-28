package org.example.java.all_things_have_spirits.item;

import java.util.List;
import java.util.Locale;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.Config;

/**
 * 狂野狩猎指南：放在物品栏（或「古旧书袋」）里生效。
 * <p>宠物每击杀一种新的敌人，这本书就多记一条；每一种给这只宠物 +全伤害与 +最大生命
 * （数值见 {@code [guide] wildHuntDamagePerType / wildHuntHealthPerType}）。记录写在物品自身的 NBT
 * （{@link #TAG_HUNTED}），所以同一本书跟着玩家走，放进书袋也不会丢进度。</p>
 * <p>按住 Shift 列出已狩猎的生物；超过 {@link #VISIBLE_TYPES} 种时按
 * {@link #scrollStart(int, long)} 缓慢向下滚动（浮动提示每帧重建，可以动画）。</p>
 */
public class WildHuntGuideItem extends Item {
    /** 已记录的敌人种类 id 列表（String 的 ListTag，按首次击杀顺序）。 */
    public static final String TAG_HUNTED = "AtsHuntedTypes";
    /** 浮动提示里一次显示的条目数，超过就滚动。 */
    public static final int VISIBLE_TYPES = 10;
    /** 滚动一格的时间（毫秒）。 */
    public static final long SCROLL_STEP_MILLIS = 700L;

    public WildHuntGuideItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE));
    }

    /** 只读拿已记录列表；没有就返回空表（不会在客户端堆栈上创建 NBT）。 */
    public static ListTag huntedList(ItemStack stack) {
        if (stack.isEmpty()) {
            return new ListTag();
        }
        CompoundTag tag = stack.getTag();
        return tag == null ? new ListTag() : tag.getList(TAG_HUNTED, Tag.TAG_STRING);
    }

    public static int huntedCount(ItemStack stack) {
        return huntedList(stack).size();
    }

    /** 记录一种敌人；返回 true 表示这是新种类（此时加成会 +1 档）。 */
    public static boolean recordHunt(ItemStack stack, EntityType<?> type) {
        if (stack.isEmpty() || type == null) {
            return false;
        }
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (id == null) {
            return false;
        }
        String value = id.toString();
        ListTag list = huntedList(stack);
        for (int i = 0; i < list.size(); i++) {
            if (value.equals(list.getString(i))) {
                return false;
            }
        }
        list.add(StringTag.valueOf(value));
        stack.getOrCreateTag().put(TAG_HUNTED, list);
        return true;
    }

    /**
     * 这一帧从第几种开始显示：不超过 {@link #VISIBLE_TYPES} 种时不滚动（返回 0），
     * 超过时每 {@link #SCROLL_STEP_MILLIS} 毫秒下移一格，到末尾绕回开头。
     */
    public static int scrollStart(int count, long millis) {
        if (count <= VISIBLE_TYPES) {
            return 0;
        }
        return (int) ((Math.max(0L, millis) / SCROLL_STEP_MILLIS) % count);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int count = huntedCount(stack);
        double perTypeDamage = Config.wildHuntDamagePerType * 100.0D;
        double perTypeHealth = Config.wildHuntHealthPerType * 100.0D;
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.wild_hunt.rule",
                percent(perTypeDamage), percent(perTypeHealth)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.wild_hunt.progress",
                count, percent(perTypeDamage * count), percent(perTypeHealth * count))
                .withStyle(ChatFormatting.AQUA));
        if (!shiftDown()) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.wild_hunt.shift")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        if (count == 0) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.wild_hunt.empty")
                    .withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        ListTag list = huntedList(stack);
        int start = scrollStart(count, Util.getMillis());
        int shown = Math.min(VISIBLE_TYPES, count);
        for (int i = 0; i < shown; i++) {
            tooltip.add(Component.literal("• ")
                    .append(entityName(list.getString((start + i) % count)))
                    .withStyle(ChatFormatting.GREEN));
        }
        if (count > VISIBLE_TYPES) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.wild_hunt.scroll",
                    start + 1, count).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    private static Component entityName(String rawId) {
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        if (id == null) {
            return Component.literal(rawId);
        }
        return Component.translatable("entity." + id.getNamespace() + "." + id.getPath());
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    /** 按住 Shift：把客户端调用隔离在 {@link WildHuntGuideClient} 里，服务端不会加载客户端类。 */
    private static boolean shiftDown() {
        return FMLEnvironment.dist.isClient() && WildHuntGuideClient.shiftDown();
    }
}
