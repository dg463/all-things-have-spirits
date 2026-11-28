package org.example.java.all_things_have_spirits.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/** 客户端 → 服务端：粉色信标满级 3 个选择的提交通道（原版包只有 2 个效果，不够用）。 */
public final class ModNetwork {

    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(All_things_have_spirits.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private ModNetwork() {
    }

    public static void register() {
        INSTANCE.registerMessage(0, PinkBeaconSelectPacket.class,
                PinkBeaconSelectPacket::encode,
                PinkBeaconSelectPacket::decode,
                PinkBeaconSelectPacket::handle);
        // 万灵归藏戒轮盘：松手时提交选中的收容条目
        INSTANCE.registerMessage(1, RingSelectPacket.class,
                RingSelectPacket::encode,
                RingSelectPacket::decode,
                RingSelectPacket::handle);
    }
}
