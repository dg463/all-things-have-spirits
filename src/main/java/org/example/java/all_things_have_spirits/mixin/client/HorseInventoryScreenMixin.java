package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.inventory.Slot;

import org.example.java.all_things_have_spirits.horseshoe.HorseshoeSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在马铠槽下方画出马掌槽：
 * - 底图只用原版空槽边框（inventory.png 的 (7,83) 18x18，和玩家背包槽同款）；
 * - 空槽时在框内叠马蹄铁图标，放入马掌后只画物品本身。
 *
 * 注意：不能再引用 horse.png —— 那份 GUI 贴图在 (18,220) 带一个鞍的剪影，
 * 之前画在马掌槽上就会变成"马蹄铁材质上叠了鞍的纹理"。
 */
@Mixin(HorseInventoryScreen.class)
public abstract class HorseInventoryScreenMixin {

    private static final ResourceLocation ATS_INVENTORY_GUI =
            new ResourceLocation("textures/gui/container/inventory.png");
    private static final ResourceLocation ATS_HORSESHOE_ICON =
            new ResourceLocation("all_things_have_spirits", "textures/gui/horseshoe_slot_icon.png");

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void ats$renderHorseshoeSlot(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        HorseInventoryMenu menu = ((HorseInventoryScreen) (Object) this).getMenu();
        HorseshoeSlot horseshoe = null;
        for (Slot slot : menu.slots) {
            if (slot instanceof HorseshoeSlot found) {
                horseshoe = found;
                break;
            }
        }
        if (horseshoe == null) {
            return;
        }
        AbstractContainerScreenAccessor accessor = (AbstractContainerScreenAccessor) (Object) this;
        int x = accessor.ats$getLeftPos() + horseshoe.x;
        int y = accessor.ats$getTopPos() + horseshoe.y;
        guiGraphics.blit(ATS_INVENTORY_GUI, x - 1, y - 1, 7, 83, 18, 18);
        if (!horseshoe.hasItem()) {
            guiGraphics.blit(ATS_HORSESHOE_ICON, x, y, 0, 0, 16, 16, 16, 16);
        }
    }
}
