package org.example.java.all_things_have_spirits.item;

import org.example.java.all_things_have_spirits.Config;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;
import org.example.java.all_things_have_spirits.event.AllSoulsRingEvents;

/**
 * 万灵归藏戒：左键把自己的驯服宠物、封印生物或友好Goety原生仆从／有主生物收容进戒指（最多 `allSoulsRingCapacity` 只（默认 10），存完整 NBT），
 * 右键放出轮盘里选中的那只，长按右键 0.2 秒间隔依次全部放出，按住 X 打开环形轮盘切换选中的宠物。
 * 末影龙与末地战斗状态绑定，不收容。
 *
 * <p>数据全部存在物品 NBT 上，随物品栏同步到客户端，轮盘直接读它渲染生物模型。</p>
 */
public class AllSoulsRingItem extends Item {

    /** 长按右键多久（tick）算「全部放出」。 */
    public static final int LONG_PRESS_TICKS = 10;
    /** 全部放出时两只之间的间隔（tick），4 tick = 0.2 秒。 */
    public static final int RELEASE_INTERVAL = 4;
    private static final int USE_DURATION = 72000;
    /** 本会话最多输出的原生收纳拒绝诊断条数，避免刷屏。 */
    private static final int MAX_CAPTURE_DIAGNOSTICS = 20;
    private static final Logger LOGGER = LogUtils.getLogger();
    /** 「原因 + 实体类型」去重，只在服务端线程访问。 */
    private static final Set<String> CAPTURE_DIAGNOSTICS = new HashSet<>();

    private static final String STORED = "Stored";
    private static final String ENTRY_ID = "EntryId";
    private static final String TYPE = "Type";
    private static final String NAME = "Name";
    private static final String DATA = "Data";
    private static final String SELECTED = "Selected";

    public static final String MSG_CAPTURED = "message.all_things_have_spirits.ring.captured";
    public static final String MSG_FULL = "message.all_things_have_spirits.ring.full";
    public static final String MSG_EMPTY = "message.all_things_have_spirits.ring.empty";
    public static final String MSG_RELEASED = "message.all_things_have_spirits.ring.released";
    public static final String MSG_NO_SPACE = "message.all_things_have_spirits.ring.no_space";
    public static final String MSG_NOT_OWNER = "message.all_things_have_spirits.ring.not_owner";
    public static final String MSG_DRAGON = "message.all_things_have_spirits.ring.dragon";
    public static final String MSG_RIDING = "message.all_things_have_spirits.ring.riding";
    public static final String MSG_RELEASE_ALL = "message.all_things_have_spirits.ring.release_all";
    public static final String MSG_BAD_TYPE = "message.all_things_have_spirits.ring.bad_type";

    public AllSoulsRingItem() {
        super(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    }

    /** 一条收容记录：条目 UUID（队列用）、实体类型、显示名、完整实体 NBT。 */
    public record StoredPet(UUID entryId, ResourceLocation type, String name, CompoundTag data) {
    }

    // ------------------------------------------------------------ 存储读写

    public static List<StoredPet> getStored(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(STORED, Tag.TAG_LIST)) {
            return List.of();
        }
        ListTag list = tag.getList(STORED, Tag.TAG_COMPOUND);
        List<StoredPet> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ResourceLocation type = ResourceLocation.tryParse(entry.getString(TYPE));
            if (type == null) {
                continue;
            }
            UUID id = entry.hasUUID(ENTRY_ID) ? entry.getUUID(ENTRY_ID) : UUID.randomUUID();
            out.add(new StoredPet(id, type, entry.getString(NAME), entry.getCompound(DATA)));
        }
        return out;
    }

    public static void setStored(ItemStack stack, List<StoredPet> pets) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag list = new ListTag();
        for (StoredPet pet : pets) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(ENTRY_ID, pet.entryId());
            entry.putString(TYPE, pet.type().toString());
            entry.putString(NAME, pet.name());
            entry.put(DATA, pet.data().copy());
            list.add(entry);
        }
        tag.put(STORED, list);
        clampSelected(stack);
    }

    public static int count(ItemStack stack) {
        return getStored(stack).size();
    }

    public static int selectedIndex(ItemStack stack) {
        int size = count(stack);
        if (size <= 0) {
            return 0;
        }
        int selected = stack.getOrCreateTag().getInt(SELECTED);
        return Math.max(0, Math.min(size - 1, selected));
    }

    public static void setSelected(ItemStack stack, int index) {
        int size = count(stack);
        int clamped = size <= 0 ? 0 : Math.max(0, Math.min(size - 1, index));
        stack.getOrCreateTag().putInt(SELECTED, clamped);
    }

    private static void clampSelected(ItemStack stack) {
        int size = count(stack);
        CompoundTag tag = stack.getOrCreateTag();
        int selected = tag.getInt(SELECTED);
        int clamped = size <= 0 ? 0 : Math.max(0, Math.min(size - 1, selected));
        if (clamped != selected) {
            tag.putInt(SELECTED, clamped);
        }
    }

    @Nullable
    public static StoredPet findById(ItemStack stack, UUID entryId) {
        for (StoredPet pet : getStored(stack)) {
            if (pet.entryId().equals(entryId)) {
                return pet;
            }
        }
        return null;
    }

    public static boolean removeById(ItemStack stack, UUID entryId) {
        List<StoredPet> pets = new ArrayList<>(getStored(stack));
        if (!pets.removeIf(pet -> pet.entryId().equals(entryId))) {
            return false;
        }
        setStored(stack, pets);
        return true;
    }

    // ------------------------------------------------------------ 收容

    /**
     * 尝试收容目标。返回 true 表示「这次左键已经归戒指处理」，{@link #onLeftClickEntity}
     * 会据此取消这次攻击；返回 false 表示目标不是可收容的宠物，交给原版攻击流程。
     *
     * <p>可收容来源：原版已驯服宠物（狼/猫/马等）、驯契印/镇王印产生的封印生物，
     * 以及通过 Goety 原生 IOwned 接口确认属于本人的仆从或驯服生物。
     * 与奥术方匣一致，<b>不属于本人的生物一律拒绝</b>，但不因战斗用的 isHostile 标志拒绝；
     * 原生生物无需再次封印，且不改写主人或原生指令。末影龙因与末地战斗状态绑定而拒绝收容。</p>
     */
    public boolean capture(ServerPlayer player, ItemStack stack, LivingEntity target) {
        if (target == null || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        UUID owner = null;
        try {
            if (target instanceof Mob mob && GoetyOwnershipCompat.isNativeOwnedMob(mob)) {
                // 与奥术方匣一致：原生归属决定能否收纳，不再要求战斗用的「友好/非敌对」标志。
                // 仍然拒绝他人的生物、封印主人冲突与无法确认的主人链。
                if (GoetyOwnershipCompat.isRingOwner(mob, player)) {
                    owner = player.getUUID(); // permission result only; never rewrite native ownership
                } else if (GoetyOwnershipCompat.hasConfirmableOwner(mob)) {
                    logCaptureRejection(player, mob, "owned-by-other-or-conflict");
                    message(player, MSG_NOT_OWNER);
                    return true;
                } else {
                    logCaptureRejection(player, mob, "unowned-native");
                    return false;
                }
            } else if (target instanceof TamableAnimal pet && pet.isTame()) {
                owner = pet.getOwnerUUID();
            } else if (target instanceof AbstractHorse horse && horse.isTamed()) {
                owner = horse.getOwnerUUID();
            } else if (target instanceof net.minecraft.world.entity.OwnableEntity ownable) {
                owner = ownable.getOwnerUUID();
                if (owner == null && target instanceof Mob mob && SealedMobData.isSealed(mob)) {
                    owner = SealedMobData.getOwnerUUID(mob);
                }
            } else if (target instanceof Mob mob && SealedMobData.isSealed(mob)) {
                owner = SealedMobData.getOwnerUUID(mob);
            }
            if (owner != null && target instanceof Mob mob && SealedMobData.isSealed(mob)
                    && !owner.equals(SealedMobData.getOwnerUUID(mob))) {
                message(player, MSG_NOT_OWNER);
                return true;
            }
        } catch (RuntimeException | LinkageError ex) {
            // An unreadable native owner is not permission to capture (or accidentally hit) a pet.
            message(player, MSG_NOT_OWNER);
            return true;
        }
        if (owner == null) {
            return false;
        }
        if (!owner.equals(player.getUUID())) {
            message(player, MSG_NOT_OWNER);
            return true;
        }
        if (target instanceof EnderDragon) {
            message(player, MSG_DRAGON);
            return true;
        }
        if (player.getVehicle() == target || !target.getPassengers().isEmpty()) {
            message(player, MSG_RIDING);
            return true;
        }
        if (count(stack) >= Config.allSoulsRingCapacity) {
            message(player, MSG_FULL);
            return true;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType());
        CompoundTag data = new CompoundTag();
        target.saveWithoutId(data);
        if (target instanceof Mob mob && !GoetyOwnershipCompat.saveRingState(mob, data)) {
            message(player, MSG_BAD_TYPE, target.getName());
            return true;
        }
        data.putString("id", type.toString());
        String name = target.getName().getString();
        if (target instanceof Mob mob && mob.isLeashed()) {
            data.remove("Leash");
            mob.dropLeash(true, true);
        }
        StoredPet stored = new StoredPet(UUID.randomUUID(), type, name, data);
        List<StoredPet> pets = new ArrayList<>(getStored(stack));
        if (pets.size() >= Config.allSoulsRingCapacity) {
            message(player, MSG_FULL);
            return true;
        }
        pets.add(stored);
        setStored(stack, pets);
        setSelected(stack, pets.size() - 1);
        if (GoetyOwnershipCompat.isNativeOwnedMob(target)) {
            // Temporary storage is an unload, not a death/dismissal. Goety's DISCARDED
            // removal path reassigns (or clears) the owners of live child servants.
            // Normal unload callbacks still stop ticking/tracking and release this UUID.
            target.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        } else {
            target.discard();
        }
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.6F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.PORTAL,
                target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                24, 0.3D, 0.4D, 0.3D, 0.05D);
        message(player, MSG_CAPTURED, Component.literal(name), count(stack));
        return true;
    }

    /**
     * 左键收纳入口，与奥术方匣使用同一个物品钩子（{@code Item#onLeftClickEntity}）：
     * 服务端权威判定，收纳成功或明确拒绝他人宠物时返回 {@code true} 取消这次攻击；
     * 无主野怪返回 {@code false}，交还原版伤害流程。客户端不写 NBT，保留正常挥击。
     */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        if (!(entity instanceof LivingEntity target)) {
            return false;
        }
        if (player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        return capture(serverPlayer, stack, target);
    }

    /**
     * 一次性收纳拒绝诊断：把真实运行时的归属分支写进日志，
     * 避免再次出现「测试通过但整合包里左键没反应」时无从定位。
     * 按「原因 + 实体类型」去重，本会话最多 {@value #MAX_CAPTURE_DIAGNOSTICS} 条。
     */
    private static void logCaptureRejection(ServerPlayer player, Mob mob, String reason) {
        if (CAPTURE_DIAGNOSTICS.size() >= MAX_CAPTURE_DIAGNOSTICS) {
            return;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (!CAPTURE_DIAGNOSTICS.add(reason + ":" + type)) {
            return;
        }
        LOGGER.info("Ring capture rejected [{}] player={} type={} sealed={} sealOwner={} {}",
                reason, player.getGameProfile().getName(), type,
                SealedMobData.isSealed(mob), SealedMobData.getOwnerUUID(mob),
                GoetyOwnershipCompat.describe(mob));
        if (CAPTURE_DIAGNOSTICS.size() >= MAX_CAPTURE_DIAGNOSTICS) {
            LOGGER.info("Further ring capture rejection diagnostics are suppressed for this session");
        }
    }

    // ------------------------------------------------------------ 收容生物的持续恢复

    /** 每秒（20 tick）每只收容生物恢复的血量：固定 3 点 + 最大生命的 5%。 */
    public static float healPerSecond(float maxHealth) {
        return 3.0F + maxHealth * 0.05F;
    }

    /**
     * 结算一次戒指内所有收容生物的恢复（由 {@code AllSoulsRingEvents} 每秒调用）。
     * 生物是完整 NBT 存在物品里的，所以直接改 {@code Health} 字段即可；
     * 血量上限从 {@code Attributes} 里的 {@code minecraft:generic.max_health} 读，读不到按 20 算。
     *
     * @return 是否有生物真的回了血（用于避免每 tick 重写 NBT）
     */
    public static boolean healStored(ItemStack stack) {
        List<StoredPet> pets = getStored(stack);
        if (pets.isEmpty()) {
            return false;
        }
        boolean changed = false;
        List<StoredPet> updated = new ArrayList<>(pets.size());
        for (StoredPet pet : pets) {
            float maxHealth = maxHealthOf(pet.data());
            float health = pet.data().contains("Health", Tag.TAG_ANY_NUMERIC)
                    ? pet.data().getFloat("Health")
                    : maxHealth;
            if (health <= 0.0F || health >= maxHealth) {
                updated.add(pet);
                continue;
            }
            float healed = Math.min(maxHealth, health + healPerSecond(maxHealth));
            if (healed <= health) {
                updated.add(pet);
                continue;
            }
            CompoundTag data = pet.data().copy();
            data.putFloat("Health", healed);
            updated.add(new StoredPet(pet.entryId(), pet.type(), pet.name(), data));
            changed = true;
        }
        if (changed) {
            setStored(stack, updated);
        }
        return changed;
    }

    /** 从实体 NBT 的属性表里读最大生命。 */
    private static float maxHealthOf(CompoundTag data) {
        if (data.contains("Attributes", Tag.TAG_LIST)) {
            ListTag attributes = data.getList("Attributes", Tag.TAG_COMPOUND);
            for (int i = 0; i < attributes.size(); i++) {
                CompoundTag attribute = attributes.getCompound(i);
                if ("minecraft:generic.max_health".equals(attribute.getString("Name"))
                        && attribute.getDouble("Base") > 0.0D) {
                    return (float) attribute.getDouble("Base");
                }
            }
        }
        return 20.0F;
    }

    // ------------------------------------------------------------ 放出

    /** 放出轮盘当前选中的那只。 */
    public void releaseSelected(ServerPlayer player, ItemStack stack) {
        List<StoredPet> pets = getStored(stack);
        if (pets.isEmpty()) {
            message(player, MSG_EMPTY);
            return;
        }
        StoredPet pet = pets.get(selectedIndex(stack));
        if (!spawnFromPet(player, pet, 0)) {
            message(player, MSG_NO_SPACE, Component.literal(pet.name()));
            return;
        }
        removeById(stack, pet.entryId());
        message(player, MSG_RELEASED, Component.literal(pet.name()));
    }

    /**
     * 在玩家准星指向的方块上方生成一只（失败时换安全格）。
     *
     * @param variant 安全格尝试的起始偏移，全部放出时用它让宠物散开
     */
    public boolean spawnFromPet(ServerPlayer player, StoredPet pet, int variant) {
        ServerLevel level = player.serverLevel();
        if ((pet.data().contains("Passengers", Tag.TAG_LIST)
                && !pet.data().getList("Passengers", Tag.TAG_COMPOUND).isEmpty())
                || (pet.data().contains("Health", Tag.TAG_ANY_NUMERIC) && pet.data().getFloat("Health") <= 0.0F)) {
            return false;
        }
        Entity entity = EntityType.loadEntityRecursive(pet.data().copy(), level, loaded -> loaded);
        if (entity == null) {
            message(player, MSG_BAD_TYPE, Component.literal(pet.name()));
            return false;
        }
        if (entity instanceof Mob mob && GoetyOwnershipCompat.isNativeOwnedMob(mob)
                && pet.data().contains("Health", Tag.TAG_ANY_NUMERIC)) {
            // Some Goety upgrade setters (e.g. BlackWolf.setUpgraded) refill health
            // during NBT loading. Restore the snapshot after all native load hooks.
            mob.setHealth(pet.data().getFloat("Health"));
        }
        Vec3 base = spawnBase(player);
        Vec3 spot = findSafeSpot(level, entity, base, variant);
        if (spot == null) {
            return false;
        }
        float yaw = player.getYRot() + 180.0F;
        entity.moveTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.fallDistance = 0.0F;
        if (entity instanceof Mob mob) {
            GoetyOwnershipCompat.refreshOwnerClientId(mob);
            SealedMobData.clearFriendlyAggression(mob);
        }
        if (!level.addFreshEntity(entity)) {
            return false;
        }
        level.playSound(null, spot.x, spot.y, spot.z,
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.0F);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT,
                spot.x, spot.y + 0.8D, spot.z, 16, 0.4D, 0.5D, 0.4D, 0.3D);
        return true;
    }

    /** 准星命中的方块上方；没瞄到方块就放玩家身前 2 格。 */
    private static Vec3 spawnBase(ServerPlayer player) {
        HitResult hit = player.pick(5.0D, 0.0F, false);
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult) hit;
            return Vec3.atBottomCenterOf(blockHit.getBlockPos().relative(blockHit.getDirection()));
        }
        Vec3 look = player.getLookAngle();
        return new Vec3(player.getX() + look.x * 2.0D, player.getY(), player.getZ() + look.z * 2.0D);
    }

    /** 依次尝试目标格、上方、下方与周围 8 格，找一个没有碰撞的体积。 */
    @Nullable
    private static Vec3 findSafeSpot(ServerLevel level, Entity entity, Vec3 base, int variant) {
        List<Vec3> candidates = new ArrayList<>();
        candidates.add(base);
        candidates.add(base.add(0.0D, 1.0D, 0.0D));
        candidates.add(base.add(0.0D, -1.0D, 0.0D));
        for (int i = 0; i < 8; i++) {
            double angle = (variant + i) * Math.PI / 4.0D;
            candidates.add(base.add(Math.cos(angle) * 1.1D, 0.0D, Math.sin(angle) * 1.1D));
        }
        for (Vec3 candidate : candidates) {
            AABB box = entity.getDimensions(entity.getPose())
                    .makeBoundingBox(candidate.x, candidate.y, candidate.z);
            if (level.noCollision(entity, box)) {
                return candidate;
            }
        }
        return null;
    }

    // ------------------------------------------------------------ 交互

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getStored(stack).isEmpty()) {
            if (player instanceof ServerPlayer serverPlayer) {
                message(serverPlayer, MSG_EMPTY);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(living instanceof ServerPlayer player)) {
            return;
        }
        int used = getUseDuration(stack) - remainingUseDuration;
        if (used < LONG_PRESS_TICKS) {
            return;
        }
        player.stopUsingItem();
        AllSoulsRingEvents.startReleaseAll(player, stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide || !(living instanceof ServerPlayer player)) {
            return;
        }
        int used = getUseDuration(stack) - timeLeft;
        if (used <= 0 || used >= LONG_PRESS_TICKS) {
            return;
        }
        releaseSelected(player, stack);
    }

    // ------------------------------------------------------------ 提示

    private static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        List<StoredPet> pets = getStored(stack);
        if (pets.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.ring.empty")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.ring.header",
                pets.size(), Config.allSoulsRingCapacity).withStyle(ChatFormatting.GOLD));
        int selected = selectedIndex(stack);
        for (int i = 0; i < pets.size(); i++) {
            StoredPet pet = pets.get(i);
            tooltip.add(Component.literal((i == selected ? "▶ " : "  ") + pet.name())
                    .withStyle(i == selected ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.ring.hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
