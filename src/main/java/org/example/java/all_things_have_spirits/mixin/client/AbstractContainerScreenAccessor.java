package org.example.java.all_things_have_spirits.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取 AbstractContainerScreen 的 leftPos/topPos，用于在马 GUI 上补画槽位底图。
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {

    @Accessor("leftPos")
    int ats$getLeftPos();

    @Accessor("topPos")
    int ats$getTopPos();
}
