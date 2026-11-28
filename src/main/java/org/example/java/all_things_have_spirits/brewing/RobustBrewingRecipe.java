package org.example.java.all_things_have_spirits.brewing;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.IBrewingRecipe;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 粗制（Awkward）药水 + 狼牙 → 健壮药水。
 * <p>普通/喷溅/滞留粗制药水都能酿，输出保留原容器类型；不改动原版任何酿造配方。</p>
 */
public class RobustBrewingRecipe implements IBrewingRecipe {

    @Override
    public boolean isInput(ItemStack input) {
        return input.getItem() instanceof PotionItem && PotionUtils.getPotion(input) == Potions.AWKWARD;
    }

    @Override
    public boolean isIngredient(ItemStack ingredient) {
        return ingredient.is(All_things_have_spirits.WOLF_FANG.get());
    }

    @Override
    public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
        if (!this.isInput(input) || !this.isIngredient(ingredient)) {
            return ItemStack.EMPTY;
        }
        return PotionUtils.setPotion(new ItemStack(input.getItem()), All_things_have_spirits.ROBUST_POTION.get());
    }
}
