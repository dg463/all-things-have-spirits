package org.example.java.all_things_have_spirits.block;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

/**
 * 小鸡喂食器的物品处理器：让漏斗可以直接往喂食器里塞种子、也可以把种子抽出来。
 * <ul>
 *   <li>单槽，槽位上限 {@link #SLOT_LIMIT}（漏斗一次最多搬 64 个）。</li>
 *   <li>只接受原版鸡能吃的种子，且必须和罐里已有的种类一致（和右键放入的规则相同）。</li>
 *   <li>总容量仍是 {@link ChickenFeederBlockEntity#CAPACITY}（128 个 = 8 层）。</li>
 * </ul>
 */
public class ChickenFeederItemHandler implements IItemHandler {

    /** 槽位上限，同时是单次抽取上限。 */
    public static final int SLOT_LIMIT = 64;

    private final ChickenFeederBlockEntity feeder;

    public ChickenFeederItemHandler(ChickenFeederBlockEntity feeder) {
        this.feeder = feeder;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        int count = Math.min(SLOT_LIMIT, this.feeder.getSeedCount());
        return count <= 0 ? ItemStack.EMPTY : this.feeder.getSeeds().copyWithCount(count);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !ChickenFeederBlockEntity.isSeed(stack)) {
            return stack;
        }
        ItemStack stored = this.feeder.getSeeds();
        if (!stored.isEmpty() && !ItemStack.isSameItemSameTags(stored, stack)) {
            return stack;
        }
        int space = ChickenFeederBlockEntity.CAPACITY - this.feeder.getSeedCount();
        int moved = Math.min(stack.getCount(), space);
        if (moved <= 0) {
            return stack;
        }
        if (!simulate) {
            this.feeder.addSeeds(stack.copyWithCount(moved));
        }
        return moved >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - moved);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int removed = Math.min(amount, Math.min(SLOT_LIMIT, this.feeder.getSeedCount()));
        if (removed <= 0) {
            return ItemStack.EMPTY;
        }
        return simulate ? this.feeder.getSeeds().copyWithCount(removed) : this.feeder.removeSeeds(removed);
    }

    @Override
    public int getSlotLimit(int slot) {
        return SLOT_LIMIT;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        if (!ChickenFeederBlockEntity.isSeed(stack)) {
            return false;
        }
        ItemStack stored = this.feeder.getSeeds();
        return stored.isEmpty() || ItemStack.isSameItemSameTags(stored, stack);
    }
}
