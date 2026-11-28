package org.example.java.all_things_have_spirits.brewing;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.common.brewing.IBrewingRecipe;

/**
 * 通用「药水 + 材料 → 药水」升级配方，用于原版的 长效 / 强化 两条线：
 * 健壮药水 + 红石粉 → 长效健壮药水；健壮药水 + 荧石粉 → 强化健壮药水。
 * <p>只匹配指定的输入药水，所以「长效 + 荧石」「强化 + 红石」都不会匹配（和原版规则一致）；
 * 输出保留输入的容器类型（普通 / 喷溅 / 滞留），喷溅、滞留版的升级同样能直接酿。</p>
 */
public class PotionUpgradeRecipe implements IBrewingRecipe {

    private final Potion from;
    private final Item ingredient;
    private final Potion to;

    public PotionUpgradeRecipe(Potion from, Item ingredient, Potion to) {
        this.from = from;
        this.ingredient = ingredient;
        this.to = to;
    }

    @Override
    public boolean isInput(ItemStack input) {
        return input.getItem() instanceof PotionItem && PotionUtils.getPotion(input) == this.from;
    }

    @Override
    public boolean isIngredient(ItemStack stack) {
        return stack.is(this.ingredient);
    }

    @Override
    public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        if (!this.isInput(input) || !this.isIngredient(ingredient)) {
            return ItemStack.EMPTY;
        }
        return PotionUtils.setPotion(new ItemStack(input.getItem()), this.to);
    }
}
