package org.example.java.all_things_have_spirits.regression;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 数据包配方是否真的被加载：小鸡喂食器存在一条产出它的合成配方。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class RecipeLoadedGameTests {
    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chickenFeederRecipeLoaded(GameTestHelper h) {
        boolean found = h.getLevel().getRecipeManager()
                .getAllRecipesFor(RecipeType.CRAFTING)
                .stream()
                .anyMatch(recipe -> recipe.getResultItem(h.getLevel().registryAccess())
                        .is(All_things_have_spirits.CHICKEN_FEEDER_ITEM.get()));
        h.assertTrue(found, "chicken_feeder crafting recipe was not loaded");
        h.succeed();
    }
}