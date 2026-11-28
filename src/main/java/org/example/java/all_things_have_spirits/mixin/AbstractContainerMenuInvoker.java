package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 暴露 AbstractContainerMenu 的 protected addSlot / moveItemStackTo，
 * 供马菜单 mixin 追加槽位与实现 shift 快捷移动。
 */
@Mixin(AbstractContainerMenu.class)
public interface AbstractContainerMenuInvoker {

    @Invoker("addSlot")
    Slot ats$addSlot(Slot slot);

    @Invoker("moveItemStackTo")
    boolean ats$moveItemStackTo(ItemStack stack, int startIndex, int endIndex, boolean reverseDirection);
}
