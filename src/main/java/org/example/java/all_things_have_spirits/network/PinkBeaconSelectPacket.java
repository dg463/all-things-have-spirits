package org.example.java.all_things_have_spirits.network;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraftforge.network.NetworkEvent;
import org.example.java.all_things_have_spirits.block.PinkBeaconBlockEntity;
import org.example.java.all_things_have_spirits.block.PinkBeaconEffects;
import org.example.java.all_things_have_spirits.mixin.BeaconBlockEntityAccessor;
import org.example.java.all_things_have_spirits.mixin.BeaconMenuAccessor;

/**
 * 粉色信标满级界面的“确定”：把客户端面板里的 3 个待生效选择一次性提交到服务端。
 * 服务端会重新校验菜单/距离/付款物品/层数，再落盘并扣 1 个付款物品。
 */
public record PinkBeaconSelectPacket(int containerId, int[] effectIds) {

    private static final int MAX_SENT_EFFECTS = 8;

    public static void encode(PinkBeaconSelectPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.containerId);
        buffer.writeVarInt(packet.effectIds.length);
        for (int id : packet.effectIds) {
            buffer.writeVarInt(id);
        }
    }

    public static PinkBeaconSelectPacket decode(FriendlyByteBuf buffer) {
        int containerId = buffer.readVarInt();
        int count = Math.min(buffer.readVarInt(), MAX_SENT_EFFECTS);
        int[] ids = new int[count];
        for (int i = 0; i < count; i++) {
            ids[i] = buffer.readVarInt();
        }
        return new PinkBeaconSelectPacket(containerId, ids);
    }

    public static void handle(PinkBeaconSelectPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> apply(context.getSender(), packet));
        context.setPacketHandled(true);
    }

    private static void apply(ServerPlayer player, PinkBeaconSelectPacket packet) {
        if (player == null) {
            return;
        }
        if (!(player.containerMenu instanceof BeaconMenu menu) || menu.containerId != packet.containerId()) {
            return;
        }
        if (!menu.stillValid(player) || !menu.hasPayment()) {
            return;
        }
        BeaconMenuAccessor accessor = (BeaconMenuAccessor) (Object) menu;
        accessor.ats$getAccess().execute((level, pos) -> {
            if (!(level.getBlockEntity(pos) instanceof PinkBeaconBlockEntity pink)) {
                return;
            }
            int levels = ((BeaconBlockEntityAccessor) (Object) pink).ats$getLevels();
            if (levels < 4) {
                return;
            }
            pink.setSelection(PinkBeaconEffects.resolveSelection(packet.effectIds()));
            // BeaconMenu 构造时先 addSlot(paymentSlot)，所以槽位 0 就是付款槽。
            if (!menu.slots.isEmpty()) {
                Slot payment = menu.slots.get(0);
                payment.remove(1);
            }
            menu.broadcastChanges();
        });
    }
}
