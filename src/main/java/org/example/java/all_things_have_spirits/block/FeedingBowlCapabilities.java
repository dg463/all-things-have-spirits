package org.example.java.all_things_have_spirits.block;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 给喂食盆挂上 Forge 的 IItemHandler 能力：漏斗（原版或模组）按能力查找相邻容器，
 * 挂上以后就能把饲料搬进喂食盆，也能从喂食盆里把饲料抽走。
 * 挂载方式与小鸡喂食器一致：FORGE 总线上的 {@link AttachCapabilitiesEvent}。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FeedingBowlCapabilities {

    private static final ResourceLocation ID = new ResourceLocation(All_things_have_spirits.MODID, "feeding_bowl");

    private FeedingBowlCapabilities() {
    }

    @SubscribeEvent
    public static void attachCapabilities(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!(event.getObject() instanceof FeedingBowlBlockEntity bowl)) {
            return;
        }
        event.addCapability(ID, new ICapabilityProvider() {
            private final LazyOptional<IItemHandler> handler = LazyOptional.of(bowl::getItemHandler);

            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
                return cap == ForgeCapabilities.ITEM_HANDLER ? handler.cast() : LazyOptional.empty();
            }
        });
    }
}
