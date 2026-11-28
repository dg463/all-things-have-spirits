package org.example.java.all_things_have_spirits.item;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 乘骑选择器：右键自己的驯服生物选为「骑手」，再右键另一只自己的驯服生物让它骑上去；
 * 再右键这对组合的任意一只即可分开，单击当前骑手则取消选中。
 *
 * <p>交互入口由 {@code MountSelectorEvents} 的 {@code PlayerInteractEvent.EntityInteract} 承担：
 * 原版 mobInteract 会抢在 {@link Item#interactLivingEntity} 之前（狼/猫坐下、马直接骑上），
 * 所以不能只靠物品回调。选中状态存在服务端玩家持久数据里（不依赖物品栈，换手/重进都不丢），
 * 物品 NBT 只留一个名字镜像给 tooltip。</p>
 */
public class MountSelectorItem extends Item {

    /** 玩家持久数据：骑手 UUID / 名字 / 实体 id（同 tick 回退）/ 维度。 */
    public static final String RIDER = "AtsMountRider";
    public static final String RIDER_NAME = "AtsMountRiderName";
    public static final String RIDER_ID = "AtsMountRiderId";
    public static final String RIDER_DIM = "AtsMountRiderDim";

    /** 两只生物的确认距离：16 格。 */
    private static final double MAX_DISTANCE_SQR = 256.0D;

    public static final String TOOLTIP = "item.all_things_have_spirits.mount_selector.tooltip";
    public static final String TOOLTIP_SELECTED = "item.all_things_have_spirits.mount_selector.selected";
    public static final String MSG_SELECTED = "message.all_things_have_spirits.mount.selected";
    public static final String MSG_MOUNTED = "message.all_things_have_spirits.mount.mounted";
    public static final String MSG_DISMOUNTED = "message.all_things_have_spirits.mount.dismounted";
    public static final String MSG_NOT_OWNER = "message.all_things_have_spirits.mount.not_owner";
    public static final String MSG_FAR = "message.all_things_have_spirits.mount.far";
    public static final String MSG_DRAGON = "message.all_things_have_spirits.mount.dragon";
    public static final String MSG_CANNOT_RIDE = "message.all_things_have_spirits.mount.cannot_ride";
    public static final String MSG_STALE_CLEARED = "message.all_things_have_spirits.mount.stale_cleared";
    public static final String MSG_RIDER_DIMENSION = "message.all_things_have_spirits.mount.rider_dimension";
    public static final String MSG_CANCELLED = "message.all_things_have_spirits.mount.cancelled";
    public static final String MSG_ALREADY_RIDING = "message.all_things_have_spirits.mount.already_riding";
    public static final String MSG_PLAYER_MOUNTED = "message.all_things_have_spirits.mount.player_mounted";
    public static final String MSG_PLAYER_DISMOUNTED = "message.all_things_have_spirits.mount.player_dismounted";
    public static final String MSG_PLAYER_ALREADY_RIDING = "message.all_things_have_spirits.mount.player_already_riding";
    public static final String MSG_SEAT_TAKEN = "message.all_things_have_spirits.mount.seat_taken";
    /** 玩家持久数据：当前正骑着一只驯服生物（shift 下马兜底用）。 */
    public static final String PLAYER_RIDING = "AtsPlayerRiding";

    public MountSelectorItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(target instanceof Mob mob)) {
            return InteractionResult.PASS;
        }
        return handleInteraction(stack, player, mob);
    }

    /**
     * 服务端唯一入口：选择 / 骑乘 / 解除 / 取消选中。
     * 对 Mob 目标一律返回 SUCCESS（吞掉原版交互），避免狼坐下、马把人骑走之类的副作用。
     */
    public InteractionResult handleInteraction(ItemStack stack, Player player, Mob target) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || player.isSpectator() || !target.isAlive()) {
            return InteractionResult.PASS;
        }
        if (player.isSecondaryUseActive()) {
            return tryPlayerMount(serverPlayer, stack, target);
        }
        if (tryDismount(serverPlayer, stack, target)) {
            return InteractionResult.SUCCESS;
        }
        return trySelectOrMount(serverPlayer, stack, target);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(TOOLTIP).withStyle(ChatFormatting.GRAY));
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(RIDER_NAME)) {
            tooltip.add(Component.translatable(TOOLTIP_SELECTED, tag.getString(RIDER_NAME))
                    .withStyle(ChatFormatting.AQUA));
        }
    }

    // ------------------------------------------------------------ 玩家骑乘

    /** shift+右键：玩家直接坐到点到的这只已驯服生物身上；作为乘客跟随它的 AI 移动，shift 下马。 */
    private InteractionResult tryPlayerMount(ServerPlayer player, ItemStack stack, Mob target) {
        if (!isOwnedBy(target, player)) {
            message(player, MSG_NOT_OWNER, true);
            return InteractionResult.SUCCESS;
        }
        if (target instanceof EnderDragon) {
            message(player, MSG_DRAGON, true);
            return InteractionResult.SUCCESS;
        }
        if (player.isPassenger()) {
            message(player, MSG_PLAYER_ALREADY_RIDING, true);
            return InteractionResult.SUCCESS;
        }
        if (!target.getPassengers().isEmpty()) {
            message(player, MSG_SEAT_TAKEN, true, target.getDisplayName());
            return InteractionResult.SUCCESS;
        }
        if (!player.startRiding(target, true)) {
            message(player, MSG_CANNOT_RIDE, true, target.getDisplayName());
            return InteractionResult.SUCCESS;
        }
        player.getPersistentData().putBoolean(PLAYER_RIDING, true);
        clearSelection(player, stack);
        message(player, MSG_PLAYER_MOUNTED, true, target.getDisplayName());
        playEffects(player.serverLevel(), target, true);
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------ 解除

    /** 右键骑手或坐骑都行：只要这一对都归玩家，就把骑手放下来。 */
    private boolean tryDismount(ServerPlayer player, ItemStack stack, Mob target) {
        if (target.getVehicle() instanceof Mob vehicle && isOwnedBy(target, player) && isOwnedBy(vehicle, player)) {
            target.stopRiding();
            clearSelection(player, stack);
            message(player, MSG_DISMOUNTED, true, target.getDisplayName(), vehicle.getDisplayName());
            playEffects(player.serverLevel(), vehicle, false);
            return true;
        }
        for (Entity passenger : target.getPassengers()) {
            if (passenger instanceof Mob rider && isOwnedBy(rider, player)) {
                rider.stopRiding();
                clearSelection(player, stack);
                message(player, MSG_DISMOUNTED, true, rider.getDisplayName(), target.getDisplayName());
                playEffects(player.serverLevel(), target, false);
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------ 选择 / 骑乘

    private InteractionResult trySelectOrMount(ServerPlayer player, ItemStack stack, Mob target) {
        if (!isOwnedBy(target, player)) {
            message(player, MSG_NOT_OWNER, true);
            return InteractionResult.SUCCESS;
        }
        if (target instanceof EnderDragon) {
            message(player, MSG_DRAGON, true);
            return InteractionResult.SUCCESS;
        }
        CompoundTag data = player.getPersistentData();
        if (!data.hasUUID(RIDER)) {
            select(player, stack, target);
            message(player, MSG_SELECTED, true, target.getDisplayName());
            return InteractionResult.SUCCESS;
        }
        if (!dimensionOf(player).equals(data.getString(RIDER_DIM))) {
            clearSelection(player, stack);
            message(player, MSG_RIDER_DIMENSION, false);
            return InteractionResult.SUCCESS;
        }
        Mob rider = resolveRider(player, data);
        if (rider == target) {
            clearSelection(player, stack);
            message(player, MSG_CANCELLED, true, target.getDisplayName());
            return InteractionResult.SUCCESS;
        }
        if (rider == null || !rider.isAlive() || !isOwnedBy(rider, player)) {
            clearSelection(player, stack);
            message(player, MSG_STALE_CLEARED, false);
            return InteractionResult.SUCCESS;
        }
        if (rider instanceof EnderDragon) {
            clearSelection(player, stack);
            message(player, MSG_DRAGON, false);
            return InteractionResult.SUCCESS;
        }
        if (rider.isPassenger()) {
            message(player, MSG_ALREADY_RIDING, true);
            return InteractionResult.SUCCESS;
        }
        if (rider.level() != target.level() || rider.distanceToSqr(target) > MAX_DISTANCE_SQR) {
            message(player, MSG_FAR, true);
            return InteractionResult.SUCCESS;
        }
        if (!rider.startRiding(target)) {
            message(player, MSG_CANNOT_RIDE, true, target.getDisplayName());
            return InteractionResult.SUCCESS;
        }
        clearSelection(player, stack);
        message(player, MSG_MOUNTED, true, rider.getDisplayName(), target.getDisplayName());
        playEffects(player.serverLevel(), target, true);
        return InteractionResult.SUCCESS;
    }

    /** 先按 UUID 找（跨存档稳定），找不到再按实体 id 回退（同一次会话内）。 */
    @Nullable
    private static Mob resolveRider(ServerPlayer player, CompoundTag data) {
        ServerLevel level = player.serverLevel();
        if (data.hasUUID(RIDER)) {
            Entity byUuid = level.getEntity(data.getUUID(RIDER));
            if (byUuid instanceof Mob mob) {
                return mob;
            }
        }
        int id = data.getInt(RIDER_ID);
        if (id != 0) {
            Entity byId = level.getEntity(id);
            if (byId instanceof Mob mob && data.hasUUID(RIDER) && mob.getUUID().equals(data.getUUID(RIDER))) {
                return mob;
            }
        }
        return null;
    }

    public static void select(Player player, ItemStack stack, Mob mob) {
        CompoundTag data = player.getPersistentData();
        data.putUUID(RIDER, mob.getUUID());
        data.putString(RIDER_NAME, mob.getDisplayName().getString());
        data.putInt(RIDER_ID, mob.getId());
        data.putString(RIDER_DIM, dimensionOf(player));
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString(RIDER_NAME, mob.getDisplayName().getString());
    }

    /** 同时清掉玩家持久数据和物品 tooltip 镜像。 */
    public static void clearSelection(Player player, ItemStack stack) {
        CompoundTag data = player.getPersistentData();
        data.remove(RIDER);
        data.remove(RIDER_NAME);
        data.remove(RIDER_ID);
        data.remove(RIDER_DIM);
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(RIDER_NAME);
        if (tag.isEmpty()) {
            stack.setTag(null);
        }
    }

    private static String dimensionOf(Player player) {
        return player.level().dimension().location().toString();
    }

    // ------------------------------------------------------------ 归属与提示

    /** 封印生物、原版驯服宠物、原版驯服马都能识别；野生/别人驯服的返回 null。 */
    @Nullable
    private static UUID ownerOf(Mob mob) {
        if (SealedMobData.isSealed(mob)) {
            return SealedMobData.getOwnerUUID(mob);
        }
        if (mob instanceof TamableAnimal tamable && tamable.isTame()) {
            return tamable.getOwnerUUID();
        }
        if (mob instanceof AbstractHorse horse && horse.isTamed()) {
            return horse.getOwnerUUID();
        }
        return null;
    }

    private static boolean isOwnedBy(Mob mob, Player player) {
        UUID owner = ownerOf(mob);
        return owner != null && owner.equals(player.getUUID());
    }

    private static void message(ServerPlayer player, String key, boolean actionBar, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), actionBar);
    }

    /** 骑乘/下马的马鞍音效与粒子；{@code RavagerRideEvents} 直接骑乘时也复用。 */
    public static void playEffects(ServerLevel level, Mob mob, boolean mounted) {
        double x = mob.getX();
        double y = mob.getY() + mob.getBbHeight() * 0.5D;
        double z = mob.getZ();
        level.playSound(null, x, mob.getY(), z, SoundEvents.HORSE_SADDLE, SoundSource.PLAYERS,
                0.8F, mounted ? 1.2F : 0.8F);
        level.sendParticles(mounted ? ParticleTypes.HEART : ParticleTypes.SMOKE,
                x, y, z, 6, 0.25D, 0.25D, 0.25D, 0.01D);
    }
}
