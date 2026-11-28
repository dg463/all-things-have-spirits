package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import org.example.java.all_things_have_spirits.horseshoe.HorseshoeCarrier;
import org.example.java.all_things_have_spirits.horseshoe.HorseshoeItem;
import org.example.java.all_things_have_spirits.horseshoe.HorseshoeSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 在马铠槽下方追加马掌槽，并支持 shift+左键快捷移动：
 * - 背包里的任意马掌（铁/金/钻石/下界合金）→ 马掌槽（槽空时）；
 * - 马掌槽里的马掌 → 玩家背包。
 *
 * 马掌槽用 instanceof 定位，玩家区间取 [马容器大小, 马掌槽下标)：
 * 驴/骡/羊驼的额外箱子格子属于马容器，不会被当成玩家背包。
 */
@Mixin(HorseInventoryMenu.class)
public abstract class HorseInventoryMenuMixin {

    @Shadow
    @Final
    private Container horseContainer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ats$addHorseshoeSlot(int containerId, Inventory playerInventory, Container horseContainer,
                                      AbstractHorse horse, CallbackInfo ci) {
        if (horse instanceof HorseshoeCarrier carrier) {
            ((AbstractContainerMenuInvoker) (Object) this).ats$addSlot(new HorseshoeSlot(
                    carrier.getHorseshoeContainer(), 0, HorseshoeSlot.SLOT_X, HorseshoeSlot.SLOT_Y));
        }
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void ats$quickMoveHorseshoe(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        if (index < 0 || index >= self.slots.size()) {
            return;
        }
        int horseshoeIndex = -1;
        for (int i = 0; i < self.slots.size(); i++) {
            if (self.slots.get(i) instanceof HorseshoeSlot) {
                horseshoeIndex = i;
                break;
            }
        }
        if (horseshoeIndex < 0) {
            return;
        }
        Slot clicked = self.slots.get(index);
        int playerStart = this.horseContainer.getContainerSize();
        int playerEnd = horseshoeIndex;

        // 马掌槽 → 玩家背包
        if (clicked instanceof HorseshoeSlot) {
            ItemStack stack = clicked.getItem();
            if (stack.isEmpty() || playerEnd <= playerStart) {
                return;
            }
            ItemStack original = stack.copy();
            boolean moved = ((AbstractContainerMenuInvoker) (Object) this)
                    .ats$moveItemStackTo(stack, playerStart, playerEnd, true);
            if (moved && stack.isEmpty()) {
                clicked.set(ItemStack.EMPTY);
            } else {
                clicked.setChanged();
            }
            cir.setReturnValue(original);
            return;
        }

        // 玩家背包 → 马掌槽（任意材质马掌；槽已占用则交回原版逻辑）
        ItemStack stack = clicked.getItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof HorseshoeItem)) {
            return;
        }
        Slot target = self.slots.get(horseshoeIndex);
        if (target.hasItem()) {
            return;
        }
        ItemStack original = stack.copy();
        target.set(stack.split(1));
        if (stack.isEmpty()) {
            clicked.set(ItemStack.EMPTY);
        } else {
            clicked.setChanged();
        }
        cir.setReturnValue(original);
    }
}
