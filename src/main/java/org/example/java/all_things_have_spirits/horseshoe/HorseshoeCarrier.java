package org.example.java.all_things_have_spirits.horseshoe;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/**
 * 由 {@code AbstractHorseMixin} 实现：给每匹马挂一个独立的马掌容器，
 * 并把当前马掌同步给客户端（渲染贴图要用客户端可见的副本）。
 */
public interface HorseshoeCarrier {
    SimpleContainer getHorseshoeContainer();

    /** 客户端可读的同步副本：当前装备的马掌，没装备则为空。 */
    ItemStack getSyncedHorseshoe();
}
