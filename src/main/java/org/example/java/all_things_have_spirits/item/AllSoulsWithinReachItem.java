package org.example.java.all_things_have_spirits.item;

import org.example.java.all_things_have_spirits.Config;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 万灵归咫尺：右键「主人是自己」的宠物绑定（最多 `allSoulsReachBoundPets` 只（默认 10）），潜行右键解绑；
 * 手持时所有绑定宠物持续发光（1 秒刷新）；长按右键 1 秒把当前维度全部绑定宠物召唤到身边，
 * 每次成功召唤只扣 1 点耐久。
 * <p>绑定数据存在物品 NBT 的 `BoundPets` 列表里，默认随物品栏同步，tooltip 直接可读。</p>
 */
public class AllSoulsWithinReachItem extends Item {


    private static final String BOUND_PETS = "BoundPets";
    private static final String TAG_ID = "Id";
    private static final String TAG_NAME = "Name";
    private static final String TAG_TYPE = "Type";
    private static final String TAG_POS = "Pos";

    /** 旧版单宠物字段，读取时自动迁移成列表第一条。 */
    private static final String LEGACY_ID = "BoundPetId";
    private static final String LEGACY_NAME = "BoundPetName";
    private static final String LEGACY_TYPE = "BoundPetType";
    private static final String LEGACY_POS = "LastKnownPos";
    private static final String LAST_SUMMON_TICK = "LastSummonTick";

    private static final int CHARGE_TICKS = 20;
    private static final double NEARBY_DISTANCE = 4.0D;

    private static final String MSG_BOUND = "message.all_things_have_spirits.all_souls.bound";
    private static final String MSG_UNBOUND = "message.all_things_have_spirits.all_souls.unbound";
    private static final String MSG_FULL = "message.all_things_have_spirits.all_souls.full";
    private static final String MSG_ALREADY = "message.all_things_have_spirits.all_souls.already";
    private static final String MSG_NOT_OWNER = "message.all_things_have_spirits.all_souls.not_owner";
    private static final String MSG_NO_PET = "message.all_things_have_spirits.all_souls.no_pet";
    private static final String MSG_SUMMONED = "message.all_things_have_spirits.all_souls.summoned";
    private static final String MSG_NEARBY = "message.all_things_have_spirits.all_souls.nearby";
    private static final String MSG_LOST = "message.all_things_have_spirits.all_souls.lost";
    private static final String MSG_DEAD = "message.all_things_have_spirits.all_souls.dead";

    public AllSoulsWithinReachItem() {
        super(new Item.Properties().stacksTo(1).durability(16).rarity(Rarity.RARE));
    }

    /** 一条绑定记录：宠物 UUID、绑定时的名字、实体类型 id、最后已知位置。 */
    public record BoundPet(UUID id, String name, String type, BlockPos pos) {
    }

    // ---------------------------------------------------------------- 绑定数据

    /** 读取全部绑定宠物；旧版单宠物字段会就地迁移成列表第一条。 */
    public static List<BoundPet> getBoundPets(ItemStack stack) {
        List<BoundPet> pets = new ArrayList<>();
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return pets;
        }
        if (tag.contains(BOUND_PETS, Tag.TAG_LIST)) {
            ListTag list = tag.getList(BOUND_PETS, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag entry = list.getCompound(i);
                if (!entry.hasUUID(TAG_ID)) {
                    continue;
                }
                pets.add(new BoundPet(entry.getUUID(TAG_ID), entry.getString(TAG_NAME),
                        entry.getString(TAG_TYPE), BlockPos.of(entry.getLong(TAG_POS))));
            }
            return pets;
        }
        if (tag.hasUUID(LEGACY_ID)) {
            BoundPet migrated = new BoundPet(tag.getUUID(LEGACY_ID), tag.getString(LEGACY_NAME),
                    tag.getString(LEGACY_TYPE), BlockPos.of(tag.getLong(LEGACY_POS)));
            pets.add(migrated);
            writeBoundPets(stack, pets);
        }
        return pets;
    }

    private static void writeBoundPets(ItemStack stack, List<BoundPet> pets) {
        CompoundTag tag = stack.getOrCreateTag();
        ListTag list = new ListTag();
        for (BoundPet pet : pets) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID(TAG_ID, pet.id());
            entry.putString(TAG_NAME, pet.name());
            entry.putString(TAG_TYPE, pet.type());
            entry.putLong(TAG_POS, pet.pos().asLong());
            list.add(entry);
        }
        tag.put(BOUND_PETS, list);
        tag.remove(LEGACY_ID);
        tag.remove(LEGACY_NAME);
        tag.remove(LEGACY_TYPE);
        tag.remove(LEGACY_POS);
    }

    public static int boundCount(ItemStack stack) {
        return getBoundPets(stack).size();
    }

    public static boolean isBound(ItemStack stack, UUID petId) {
        return findBoundPet(stack, petId) != null;
    }

    @Nullable
    public static BoundPet findBoundPet(ItemStack stack, UUID petId) {
        for (BoundPet pet : getBoundPets(stack)) {
            if (pet.id().equals(petId)) {
                return pet;
            }
        }
        return null;
    }

    public static boolean addBoundPet(ItemStack stack, BoundPet pet) {
        List<BoundPet> pets = getBoundPets(stack);
        if (pets.size() >= Config.allSoulsReachBoundPets || isBound(stack, pet.id())) {
            return false;
        }
        pets.add(pet);
        writeBoundPets(stack, pets);
        return true;
    }

    public static boolean removeBoundPet(ItemStack stack, UUID petId) {
        List<BoundPet> pets = getBoundPets(stack);
        if (!pets.removeIf(pet -> pet.id().equals(petId))) {
            return false;
        }
        writeBoundPets(stack, pets);
        return true;
    }

    public static void clearBinding(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        tag.remove(BOUND_PETS);
        tag.remove(LEGACY_ID);
        tag.remove(LEGACY_NAME);
        tag.remove(LEGACY_TYPE);
        tag.remove(LEGACY_POS);
        tag.remove(LAST_SUMMON_TICK);
    }

    public static void updatePosition(ItemStack stack, UUID petId, BlockPos pos) {
        List<BoundPet> pets = getBoundPets(stack);
        boolean changed = false;
        for (int i = 0; i < pets.size(); i++) {
            BoundPet pet = pets.get(i);
            if (pet.id().equals(petId) && !pet.pos().equals(pos)) {
                pets.set(i, new BoundPet(pet.id(), pet.name(), pet.type(), pos));
                changed = true;
            }
        }
        if (changed) {
            writeBoundPets(stack, pets);
        }
    }

    // ---------------------------------------------------------------- 交互

    /**
     * 绑定 / 解绑入口：只接受「有主人且主人是自己」的生物。
     * 已驯服的狼 / 猫 / 马会被原版 mobInteract 抢先处理，所以还有 {@code PlayerInteractEvent.EntityInteract} 入口（见 AllSoulsEvents）。
     */
    public InteractionResult bind(ItemStack stack, Player player, LivingEntity target) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!(target instanceof OwnableEntity ownable) || ownable.getOwnerUUID() == null) {
            return InteractionResult.PASS;
        }
        if (!ownable.getOwnerUUID().equals(player.getUUID())) {
            message(serverPlayer, MSG_NOT_OWNER);
            return InteractionResult.PASS;
        }
        UUID targetId = target.getUUID();
        String name = target.getName().getString();
        List<BoundPet> pets = getBoundPets(stack);
        if (isBound(stack, targetId)) {
            if (player.isShiftKeyDown()) {
                removeBoundPet(stack, targetId);
                message(serverPlayer, MSG_UNBOUND, Component.literal(name), boundCount(stack));
                return InteractionResult.SUCCESS;
            }
            message(serverPlayer, MSG_ALREADY);
            return InteractionResult.SUCCESS;
        }
        if (pets.size() >= Config.allSoulsReachBoundPets) {
            message(serverPlayer, MSG_FULL);
            return InteractionResult.SUCCESS;
        }
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        addBoundPet(stack, new BoundPet(targetId, name, type, target.blockPosition()));
        message(serverPlayer, MSG_BOUND, Component.literal(name), boundCount(stack));
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return this.bind(stack, player, target);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (getBoundPets(stack).isEmpty()) {
            if (player instanceof ServerPlayer serverPlayer) {
                message(serverPlayer, MSG_NO_PET);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return CHARGE_TICKS;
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
        if (remainingUseDuration <= 1) {
            this.trySummon(player, stack);
            player.stopUsingItem();
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide || !(living instanceof ServerPlayer player)) {
            return;
        }
        if (this.getUseDuration(stack) - timeLeft >= CHARGE_TICKS) {
            this.trySummon(player, stack);
        }
    }

    // ---------------------------------------------------------------- 召唤

    public void trySummon(ServerPlayer player, ItemStack stack) {
        List<BoundPet> pets = getBoundPets(stack);
        if (pets.isEmpty()) {
            message(player, MSG_NO_PET);
            return;
        }
        CompoundTag tag = stack.getOrCreateTag();
        long now = player.level().getGameTime();
        if (tag.contains(LAST_SUMMON_TICK) && tag.getLong(LAST_SUMMON_TICK) == now) {
            return;
        }
        tag.putLong(LAST_SUMMON_TICK, now);

        ServerLevel level = player.serverLevel();
        List<BoundPet> kept = new ArrayList<>();
        List<BoundPet> dead = new ArrayList<>();
        List<LivingEntity> toTeleport = new ArrayList<>();
        int nearby = 0;

        for (BoundPet pet : pets) {
            Entity entity = findPet(level, pet);
            if (entity == null) {
                // 不在当前维度或区块无法加载：保留记录，跳过
                kept.add(pet);
                continue;
            }
            if (!(entity instanceof LivingEntity living) || living.isRemoved() || !living.isAlive()) {
                dead.add(pet);
                continue;
            }
            kept.add(pet);
            if (living.level() != level) {
                continue;
            }
            if (living.distanceTo(player) < NEARBY_DISTANCE) {
                nearby++;
                continue;
            }
            toTeleport.add(living);
        }

        if (!dead.isEmpty()) {
            writeBoundPets(stack, kept);
            for (BoundPet gone : dead) {
                message(player, MSG_DEAD, Component.literal(gone.name()));
            }
        }

        if (toTeleport.isEmpty()) {
            if (nearby > 0) {
                message(player, MSG_NEARBY);
            } else {
                message(player, MSG_LOST);
            }
            return;
        }

        List<BlockPos> used = new ArrayList<>();
        for (LivingEntity living : toTeleport) {
            BlockPos spot = findSafeSpot(level, living, player, used);
            used.add(spot);
            living.teleportToWithTicket(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D);
            living.setDeltaMovement(Vec3.ZERO);
            living.fallDistance = 0.0F;
            if (living instanceof TamableAnimal tamable && tamable.isOrderedToSit()) {
                // 保持玩家设定的坐姿，不擅自解开
                tamable.setOrderedToSit(true);
            }
            updatePosition(stack, living.getUUID(), living.blockPosition());
        }

        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(player.getUsedItemHand()));
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.6F, 1.2F);
        message(player, MSG_SUMMONED, toTeleport.size());
    }

    /** 当前维度找绑定宠物；区块未加载时按记录的位置尝试加载一次。 */
    @Nullable
    private static Entity findPet(ServerLevel level, BoundPet pet) {
        Entity entity = level.getEntity(pet.id());
        if (entity != null) {
            return entity;
        }
        level.getChunkSource().getChunk(pet.pos().getX() >> 4, pet.pos().getZ() >> 4, ChunkStatus.FULL, true);
        return level.getEntity(pet.id());
    }

    /** 依次尝试玩家脚下、上方与半径 1-3 的环形格，跳过本次召唤已占用的格子。 */
    private static BlockPos findSafeSpot(ServerLevel level, LivingEntity pet, Player player, List<BlockPos> used) {
        BlockPos base = player.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        candidates.add(base);
        candidates.add(base.above());
        for (int radius = 1; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    candidates.add(base.offset(dx, 0, dz));
                }
            }
        }
        for (BlockPos candidate : candidates) {
            if (used.contains(candidate)) {
                continue;
            }
            double dx = candidate.getX() + 0.5D - pet.getX();
            double dy = candidate.getY() - pet.getY();
            double dz = candidate.getZ() + 0.5D - pet.getZ();
            AABB moved = pet.getBoundingBox().move(dx, dy, dz);
            if (level.noCollision(pet, moved)) {
                return candidate;
            }
        }
        return base;
    }

    private static void message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    // ---------------------------------------------------------------- tooltip

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        List<BoundPet> pets = getBoundPets(stack);
        if (pets.isEmpty()) {
            tooltip.add(Component.translatable("tooltip.all_things_have_spirits.all_souls.empty")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.all_souls.header",
                pets.size(), Config.allSoulsReachBoundPets).withStyle(ChatFormatting.GOLD));
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < pets.size(); i++) {
            if (i > 0) {
                names.append("、");
            }
            names.append(pets.get(i).name());
        }
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.all_souls.names",
                Component.literal(names.toString())).withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("tooltip.all_things_have_spirits.all_souls.hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
