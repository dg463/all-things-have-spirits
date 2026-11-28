package org.example.java.all_things_have_spirits.item;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.example.java.all_things_have_spirits.ai.guide.GuideKind;

/**
 * 三件指南共用的物品类。
 * <p>物品本身不写任何逻辑：放在背包里的判定与保护都在事件层，这里只负责堆叠、品质与说明文字。</p>
 */
public class GuideItem extends Item {
    private final GuideKind kind;

    public GuideItem(GuideKind kind) {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
        this.kind = kind;
    }

    public GuideKind kind() {
        return kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (kind.covers(GuideKind.Flag.ANIMAL_PEACE)) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.guide.animal_peace")
                    .withStyle(ChatFormatting.GREEN));
        }
        if (kind.covers(GuideKind.Flag.ENVIRONMENT_PROTECTION)) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.guide.environment")
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
