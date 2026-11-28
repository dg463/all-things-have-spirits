package org.example.java.all_things_have_spirits.network;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

/** 客户端 → 服务端：轮盘松手时提交当前选中的格，服务端写进戒指 NBT 的 Selected。 */
public record RingSelectPacket(int index) {

    public static void encode(RingSelectPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.index());
    }

    public static RingSelectPacket decode(FriendlyByteBuf buf) {
        return new RingSelectPacket(buf.readVarInt());
    }

    public static void handle(RingSelectPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context context = ctxSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) {
                return;
            }
            ItemStack stack = ringStack(player);
            if (stack.getItem() instanceof AllSoulsRingItem) {
                AllSoulsRingItem.setSelected(stack, msg.index());
            }
        });
        context.setPacketHandled(true);
    }

    private static ItemStack ringStack(ServerPlayer player) {
        if (player.getMainHandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof AllSoulsRingItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }
}
