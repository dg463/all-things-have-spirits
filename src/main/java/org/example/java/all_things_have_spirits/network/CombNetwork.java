package org.example.java.all_things_have_spirits.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.item.CombItem;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * 梳子相关网络：
 * S2C CooldownSync：把「某只宠物的梳毛冷却剩余 tick」同步给客户端，冷却期间不播刷子动画（完全静默）；
 * C2S CombFinish：客户端刷子动画播完时上服，服务端重新校验后结算好感度与冷却。
 */
public final class CombNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(All_things_have_spirits.MODID, "comb"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(VERSION::equals)
            .serverAcceptedVersions(VERSION::equals)
            .simpleChannel();

    /** 客户端记录：实体 id -> 冷却结束时的客户端 gameTime。 */
    private static final Map<Integer, Long> CLIENT_COOLDOWNS = new ConcurrentHashMap<>();

    /** 客户端正在梳的目标实体 id（0 表示没有）。 */
    private static volatile int clientTarget = 0;

    private static int nextId = 0;

    private CombNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(nextId++, CooldownSync.class, CooldownSync::encode, CooldownSync::decode,
                CooldownSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(nextId++, CombFinish.class, CombFinish::encode, CombFinish::decode,
                CombFinish::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** S2C：同步剩余冷却。 */
    public static void send(ServerPlayer player, int entityId, int remainingTicks) {
        if (remainingTicks <= 0) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new CooldownSync(entityId, remainingTicks));
    }

    /** C2S：客户端刷子动画播完。 */
    public static void sendFinish(int entityId) {
        CHANNEL.sendToServer(new CombFinish(entityId));
    }

    /** 客户端判断该实体是否还在冷却中。 */
    public static boolean isOnClientCooldown(int entityId, long gameTime) {
        Long until = CLIENT_COOLDOWNS.get(entityId);
        return until != null && until > gameTime;
    }

    public static void setClientTarget(int entityId) {
        clientTarget = entityId;
    }

    public static int getClientTarget() {
        return clientTarget;
    }

    public static int takeClientTarget() {
        int entityId = clientTarget;
        clientTarget = 0;
        return entityId;
    }

    public static void clearClientTarget() {
        clientTarget = 0;
    }

    public record CooldownSync(int entityId, int remainingTicks) {

        public static void encode(CooldownSync message, FriendlyByteBuf buffer) {
            buffer.writeVarInt(message.entityId());
            buffer.writeVarInt(message.remainingTicks());
        }

        public static CooldownSync decode(FriendlyByteBuf buffer) {
            return new CooldownSync(buffer.readVarInt(), buffer.readVarInt());
        }

        public static void handle(CooldownSync message, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> {
                long now = 0L;
                net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
                if (minecraft.level != null) {
                    now = minecraft.level.getGameTime();
                }
                CLIENT_COOLDOWNS.put(message.entityId(), now + message.remainingTicks());
            });
            context.setPacketHandled(true);
        }
    }

    public record CombFinish(int entityId) {

        public static void encode(CombFinish message, FriendlyByteBuf buffer) {
            buffer.writeVarInt(message.entityId());
        }

        public static CombFinish decode(FriendlyByteBuf buffer) {
            return new CombFinish(buffer.readVarInt());
        }

        public static void handle(CombFinish message, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer sender = context.getSender();
            context.enqueueWork(() -> {
                if (sender != null) {
                    CombItem.completeBrush(sender, message.entityId());
                }
            });
            context.setPacketHandled(true);
        }
    }
}
