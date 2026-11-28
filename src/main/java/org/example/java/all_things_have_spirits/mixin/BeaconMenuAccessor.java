package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 客户端信标界面读取同步过来的 data slots（0=层数，1=打包的三个选择，2=第三个）。 */
@Mixin(BeaconMenu.class)
public interface BeaconMenuAccessor {

    @Accessor("beaconData")
    ContainerData ats$getData();

    /** 服务端提交包用它定位方块实体。 */
    @Accessor("access")
    ContainerLevelAccess ats$getAccess();
}
