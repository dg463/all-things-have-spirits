package org.example.java.all_things_have_spirits.block;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** 宠物床物品：带功能说明 tooltip。 */
public class PetBedItem extends BlockItem {

    public PetBedItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.all_things_have_spirits.pet_bed.tooltip")
                .withStyle(ChatFormatting.GRAY));
    }
}
