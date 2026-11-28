package org.example.java.all_things_have_spirits.horseshoe;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 马铠下方的马掌槽：只接受四种马掌物品，最多 1 个。
 */
public class HorseshoeSlot extends Slot {
    public static final int SLOT_X = 8;
    public static final int SLOT_Y = 54;

    public HorseshoeSlot(Container container, int index, int x, int y) {
        super(container, index, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.getItem() instanceof HorseshoeItem;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }
}
