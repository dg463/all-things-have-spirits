package org.example.java.all_things_have_spirits.block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.items.IItemHandler;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 喂食盆的物品处理器：漏斗可以通过它把饲料搬进盆里，也可以把盆里的饲料抽走。
 * 放入时按"整簇水位一起涨"分配：一次插入会在紧贴相连的所有喂食盆之间均摊（层数少的先加），
 * 避免最近的盆被反复续满、远端的盆长期空着；整簇都满才把余量退回漏斗。
 */
public class FeedingBowlItemHandler implements IItemHandler {

    /** 单槽上限，同时也是单次抽取上限（等于喂食盆的最大层数）。 */
    public static final int SLOT_LIMIT = FeedingBowlBlock.MAX_FEED;

    /** 单次插入最多铺多少个盆（防御性上限；64 个饲料最多铺 13 个盆）。 */
    private static final int MAX_BOWLS_PER_INSERT = 64;

    private final FeedingBowlBlockEntity bowl;

    public FeedingBowlItemHandler(FeedingBowlBlockEntity bowl) {
        this.bowl = bowl;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        int layers = Math.min(SLOT_LIMIT, this.bowl.getLayers());
        return layers <= 0 ? ItemStack.EMPTY : new ItemStack(All_things_have_spirits.FEED.get(), layers);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || !isFeed(stack)) {
            return stack;
        }
        Level level = this.bowl.getLevel();
        if (level == null) {
            return stack;
        }
        BlockPos anchor = this.bowl.getBlockPos();
        List<BlockPos> cluster = new ArrayList<>(FeedingBowlBlock.connectedBowls(level, anchor));
        if (cluster.isEmpty()) {
            return stack;
        }
        if (cluster.size() > MAX_BOWLS_PER_INSERT) {
            cluster = new ArrayList<>(cluster.subList(0, MAX_BOWLS_PER_INSERT));
        }
        // 层数少的先加：整簇水位一起涨，避免最近的盆被反复续满、远端的盆长期空着。
        cluster.sort(Comparator.comparingInt(pos -> this.layersAt(level, pos)));
        Map<BlockPos, Integer> additions = new HashMap<>();
        int remaining = stack.getCount();
        for (int round = 0; round < FeedingBowlBlock.MAX_FEED && remaining > 0; round++) {
            boolean moved = false;
            for (BlockPos pos : cluster) {
                if (remaining <= 0) {
                    break;
                }
                int current = this.layersAt(level, pos) + additions.getOrDefault(pos, 0);
                if (current >= FeedingBowlBlock.MAX_FEED) {
                    continue;
                }
                additions.merge(pos, 1, Integer::sum);
                remaining--;
                moved = true;
            }
            if (!moved) {
                break;
            }
        }
        int accepted = stack.getCount() - remaining;
        if (accepted <= 0) {
            return stack;
        }
        if (!simulate && !level.isClientSide) {
            for (Map.Entry<BlockPos, Integer> entry : additions.entrySet()) {
                BlockPos pos = entry.getKey();
                int newLayers = this.layersAt(level, pos) + entry.getValue();
                if (pos.equals(anchor)) {
                    this.bowl.setLayers(newLayers);
                } else {
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof FeedingBowlBlock) {
                        level.setBlockAndUpdate(pos, state.setValue(FeedingBowlBlock.FEED, newLayers));
                    }
                }
            }
        }
        return accepted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(remaining);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        int removed = Math.min(amount, Math.min(SLOT_LIMIT, this.bowl.getLayers()));
        if (removed <= 0) {
            return ItemStack.EMPTY;
        }
        if (!simulate) {
            this.bowl.setLayers(this.bowl.getLayers() - removed);
        }
        return new ItemStack(All_things_have_spirits.FEED.get(), removed);
    }

    @Override
    public int getSlotLimit(int slot) {
        return SLOT_LIMIT;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return isFeed(stack);
    }

    private static boolean isFeed(ItemStack stack) {
        return stack.is(All_things_have_spirits.FEED.get());
    }

    /** 该位置喂食盆的层数；不是喂食盆按 0 计。 */
    private int layersAt(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof FeedingBowlBlock ? state.getValue(FeedingBowlBlock.FEED) : 0;
    }
}
