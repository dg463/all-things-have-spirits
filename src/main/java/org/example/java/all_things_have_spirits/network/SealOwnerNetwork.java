package org.example.java.all_things_have_spirits.network;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

import javax.annotation.Nullable;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 驯契生物「主人 UUID」的服务端 -> 客户端同步通道。
 * <p>
 * 为什么不用 SynchedEntityData 新字段：1.20.1 的 {@code SynchedEntityData.defineId} 按类继承链连续分配 id，
 * 子类的 id 在子类类初始化时就固定了；如果在 Mob 构造期才补一个字段，就会和所有子类已占用的 id 冲突，
 * 抛 {@code IllegalArgumentException: Duplicate id value for N}，导致所有生物无法生成（历史事故，勿再犯）。
 * <p>
 * 所以这里改用数据包：驯服成功时广播给追踪者，玩家开始追踪（登录 / 重登 / 重新进入视野）时单发；
 * 客户端按实体 id 缓存，{@code MobOwnableEntityMixin#getOwnerUUID()} 在客户端回退读缓存。
 */
public final class SealOwnerNetwork {

    private static final String VERSION = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(All_things_have_spirits.MODID, "seal"))
            .networkProtocolVersion(() -> VERSION)
            .clientAcceptedVersions(VERSION::equals)
            .serverAcceptedVersions(VERSION::equals)
            .simpleChannel();

    /** 客户端记录：实体 id -> 主人 UUID（服务端不写入，恒为空）。 */
    private static final Map<Integer, UUID> CLIENT_OWNERS = new ConcurrentHashMap<>();

    private SealOwnerNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, OwnerSync.class, OwnerSync::encode, OwnerSync::decode,
                OwnerSync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /**
     * 服务端：把主人 UUID 发给当前追踪该实体的所有玩家（驯服成功的瞬间）。
     * <p>参数是 {@link Entity} 而不是 {@link Mob}：多体生物的肢节（如虚空蠕虫的
     * {@code EntityVoidWormPart}）只继承 LivingEntity。</p>
     */
    public static void broadcast(Entity entity, @Nullable UUID owner) {
        if (owner == null || entity.level().isClientSide()) {
            return;
        }
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), new OwnerSync(entity.getId(), owner));
    }

    /** 服务端：只发给一个玩家（PlayerEvent.StartTracking）。 */
    public static void sendTo(ServerPlayer player, Mob mob, @Nullable UUID owner) {
        if (owner == null) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OwnerSync(mob.getId(), owner));
    }

    /** 客户端：读缓存；服务端调用恒返回 null。 */
    @Nullable
    public static UUID getClientOwner(int entityId) {
        return CLIENT_OWNERS.get(entityId);
    }

    /** 客户端：退出世界 / 换维度时清空（entity id 可能在别的维度被复用）。 */
    public static void clearClient() {
        CLIENT_OWNERS.clear();
    }

    public record OwnerSync(int entityId, UUID owner) {

        public static void encode(OwnerSync message, FriendlyByteBuf buffer) {
            buffer.writeVarInt(message.entityId());
            buffer.writeUUID(message.owner());
        }

        public static OwnerSync decode(FriendlyByteBuf buffer) {
            return new OwnerSync(buffer.readVarInt(), buffer.readUUID());
        }

        public static void handle(OwnerSync message, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> CLIENT_OWNERS.put(message.entityId(), message.owner()));
            context.setPacketHandled(true);
        }
    }
}
