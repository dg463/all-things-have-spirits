package org.example.java.all_things_have_spirits.block;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 宠物床方块实体：记录绑定的"有主生物"（任何实现了 {@link OwnableEntity} 的生物，不限于狼猫）、
 * 主人、类型/名字以及死亡天数。
 * <p>流程：夜晚有主生物走到床上 -> 绑定（一张床只能绑一只）-> 宠物死亡时记下当天 -> 第二天在床上重建。</p>
 */
public class PetBedBlockEntity extends BlockEntity {

    /** 每 2 秒检查一次（20 tps）。 */
    public static final int SCAN_INTERVAL = 40;
    /** 宠物休息时冒出睡眠粒子的间隔（tick）。 */
    public static final int REST_FX_INTERVAL = 10;
    /** 宠物身上记录的床坐标/维度，宠物死亡时据此找床。 */
    public static final String PET_TAG_BED_X = "AtsPetBedX";
    public static final String PET_TAG_BED_Y = "AtsPetBedY";
    public static final String PET_TAG_BED_Z = "AtsPetBedZ";
    public static final String PET_TAG_BED_DIM = "AtsPetBedDim";

    @Nullable
    private UUID petUUID;
    @Nullable
    private UUID ownerUUID;
    @Nullable
    private String petTypeId;
    @Nullable
    private String petNameJson;
    private long deathDay = -1L;
    private int scanCooldown;
    /** 睡眠粒子的发送间隔计数，只存活在内存里。 */
    private int restFxCooldown;

    public PetBedBlockEntity(BlockPos pos, BlockState state) {
        super(All_things_have_spirits.PET_BED_BE.get(), pos, state);
    }

    // ------------------------------------------------------------------ 绑定状态

    public boolean isBound() {
        return this.petUUID != null;
    }

    public boolean isBoundTo(UUID uuid) {
        return this.petUUID != null && this.petUUID.equals(uuid);
    }

    /** 宠物身上记录的、仍然存在并绑定着它的那张床；没有（没记录 / 床被拆 / 跨维度）返回 null。 */
    @Nullable
    public static PetBedBlockEntity findPetHome(ServerLevel level, Mob pet) {
        CompoundTag data = pet.getPersistentData();
        if (!data.contains(PET_TAG_BED_DIM)) {
            return null;
        }
        ResourceLocation dimId = ResourceLocation.tryParse(data.getString(PET_TAG_BED_DIM));
        if (dimId == null || !level.dimension().location().equals(dimId)) {
            return null;
        }
        BlockPos home = new BlockPos(data.getInt(PET_TAG_BED_X), data.getInt(PET_TAG_BED_Y),
                data.getInt(PET_TAG_BED_Z));
        level.getChunkAt(home);
        return level.getBlockEntity(home) instanceof PetBedBlockEntity bed && bed.isBoundTo(pet.getUUID())
                ? bed
                : null;
    }

    @Nullable
    private PetBedBlockEntity findPetHome(Mob pet) {
        return this.level instanceof ServerLevel level ? findPetHome(level, pet) : null;
    }

    /** 这张床能不能让这只生物用：本来就是它的床，或者空床且它还没有别的家床。 */
    public boolean canBindTo(Mob pet) {
        if (!(pet instanceof OwnableEntity ownable) || ownable.getOwnerUUID() == null) {
            return false;
        }
        if (this.isBoundTo(pet.getUUID())) {
            // 本来就是它的床：宠物复活后继续用同一张床
            return true;
        }
        if (this.isBound()) {
            // 已经被别的宠物占用
            return false;
        }
        // 已经绑了另一张仍然存在的床 -> 不许换床；只有旧床被拆掉才会放开
        return this.findPetHome(pet) == null;
    }

    public boolean awaitingRespawn() {
        return this.deathDay >= 0L;
    }

    @Nullable
    public String getPetTypeId() {
        return this.petTypeId;
    }

    public Component getPetName() {
        if (this.petNameJson != null) {
            Component parsed = Component.Serializer.fromJson(this.petNameJson);
            if (parsed != null) {
                return parsed;
            }
        }
        if (this.petTypeId != null) {
            EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(this.petTypeId));
            if (type != null) {
                return type.getDescription();
            }
        }
        return Component.literal("?");
    }

    /** 把生物绑定到这张床，并在生物身上写下床的位置（供死亡时定位）。 */
    public void bind(Mob pet) {
        if (!(pet instanceof OwnableEntity ownable)) {
            return;
        }
        this.releasePreviousBed(pet);
        this.petUUID = pet.getUUID();
        this.ownerUUID = ownable.getOwnerUUID();
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(pet.getType());
        this.petTypeId = id == null ? null : id.toString();
        Component name = pet.getCustomName();
        this.petNameJson = name == null ? null : Component.Serializer.toJson(name);
        this.deathDay = -1L;
        this.markPet(pet);
        this.setChanged();
    }

    private void markPet(Mob pet) {
        CompoundTag data = pet.getPersistentData();
        data.putInt(PET_TAG_BED_X, this.worldPosition.getX());
        data.putInt(PET_TAG_BED_Y, this.worldPosition.getY());
        data.putInt(PET_TAG_BED_Z, this.worldPosition.getZ());
        data.putString(PET_TAG_BED_DIM, this.level == null ? "" : this.level.dimension().location().toString());
    }

    public void markDeath(long day) {
        this.deathDay = day;
        this.setChanged();
    }

    /** 清空这张床的绑定信息（旧床被拆、宠物已换到别的床时调用）。 */
    public void release() {
        this.petUUID = null;
        this.ownerUUID = null;
        this.petTypeId = null;
        this.petNameJson = null;
        this.deathDay = -1L;
        this.setChanged();
    }

    /** 把宠物身上记录的旧床（可能跨维度）释放掉，避免旧床一直显示被占用。 */
    private void releasePreviousBed(Mob pet) {
        CompoundTag data = pet.getPersistentData();
        if (!data.contains(PET_TAG_BED_DIM) || !(this.level instanceof ServerLevel level)) {
            return;
        }
        ResourceLocation dimId = ResourceLocation.tryParse(data.getString(PET_TAG_BED_DIM));
        if (dimId == null) {
            return;
        }
        ServerLevel target = level.dimension().location().equals(dimId) ? level
                : level.getServer() == null ? null
                        : level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
        if (target == null) {
            return;
        }
        BlockPos oldPos = new BlockPos(data.getInt(PET_TAG_BED_X), data.getInt(PET_TAG_BED_Y),
                data.getInt(PET_TAG_BED_Z));
        target.getChunkAt(oldPos);
        if (target.getBlockEntity(oldPos) instanceof PetBedBlockEntity oldBed && oldBed != this
                && oldBed.isBoundTo(pet.getUUID())) {
            oldBed.release();
        }
    }

    // ------------------------------------------------------------------ 每 2 秒的服务端逻辑

    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if (--this.scanCooldown > 0) {
            return;
        }
        this.scanCooldown = SCAN_INTERVAL;

        if (--this.restFxCooldown <= 0) {
            this.restFxCooldown = REST_FX_INTERVAL;
            this.spawnRestParticles(level, pos);
        }

        // 旧存档自愈：宠物已经改睡别的床时，这张床不再显示被占用
        if (this.isBound() && this.petUUID != null && this.deathDay < 0L
                && level.getEntity(this.petUUID) instanceof Mob boundPet) {
            PetBedBlockEntity home = findPetHome(level, boundPet);
            if (home != null && home != this) {
                this.release();
                return;
            }
        }

        long day = level.getDayTime() / 24000L;
        if (this.deathDay >= 0L) {
            if (day > this.deathDay) {
                this.respawn(level, pos);
            }
            return;
        }

        if (!this.isBound() && level.isNight()) {
            this.tryBindNearby(level, pos);
        }
    }

    /** 绑定宠物在床面休息时冒出的睡眠粒子；返回本 tick 实际发出的粒子数（测试用）。 */
    public int spawnRestParticles(ServerLevel level, BlockPos pos) {
        if (!this.isBound() || this.petUUID == null) {
            return 0;
        }
        AABB area = bedTop(pos);
        int spawned = 0;
        for (Mob pet : level.getEntitiesOfClass(Mob.class, area,
                found -> found.isAlive() && found.getUUID().equals(this.petUUID))) {
            if (!isRestingOnBed(pet, pos)) {
                continue;
            }
            level.sendParticles(All_things_have_spirits.SLEEP_PARTICLE.get(),
                    pet.getX(), pet.getBoundingBox().maxY + 0.05D, pet.getZ(),
                    1, 0.15D, 0.05D, 0.15D, 0.0D);
            spawned++;
        }
        return spawned;
    }

    /** 宠物是否正躺在/坐在床上休息：在床面范围内，且驯服动物已经坐下。 */
    public static boolean isRestingOnBed(Mob pet, BlockPos pos) {
        double dx = Math.abs(pet.getX() - (pos.getX() + 0.5D));
        double dz = Math.abs(pet.getZ() - (pos.getZ() + 0.5D));
        double feet = pet.getY() - pos.getY();
        if (dx > 0.6D || dz > 0.6D || feet < 0.4D || feet > 1.0D) {
            return false;
        }
        return !(pet instanceof TamableAnimal tame) || tame.isOrderedToSit();
    }

    /** 床面上方的判定盒（0.45~1.45 高），用来找已经站上 0.5 高床面的宠物。 */
    public static AABB bedTop(BlockPos pos) {
        return new AABB(pos.getX() + 0.05D, pos.getY() + 0.45D, pos.getZ() + 0.05D,
                pos.getX() + 0.95D, pos.getY() + 1.45D, pos.getZ() + 0.95D);
    }

    private void tryBindNearby(ServerLevel level, BlockPos pos) {
        // 只认"站在床面（0.5 格高）上"的有主生物
        AABB area = bedTop(pos);
        List<Mob> pets = level.getEntitiesOfClass(Mob.class, area,
                pet -> pet.isAlive() && pet instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null);
        for (Mob pet : pets) {
            if (!this.canBindTo(pet)) {
                continue;
            }
            this.bind(pet);
            if (pet instanceof TamableAnimal tame) {
                tame.setOrderedToSit(true);
            }
            this.notifyOwner(level, pet);
            break;
        }
    }

    private void notifyOwner(ServerLevel level, Mob pet) {
        if (this.ownerUUID == null || level.getServer() == null) {
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.ownerUUID);
        if (owner != null && owner.distanceToSqr(pet) < 32.0D * 32.0D) {
            owner.displayClientMessage(
                    Component.translatable("block.all_things_have_spirits.pet_bed.bound", pet.getName()), true);
        }
    }

    private void respawn(ServerLevel level, BlockPos pos) {
        this.deathDay = -1L;
        EntityType<?> type = this.petTypeId == null ? null
                : ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(this.petTypeId));
        if (type == null) {
            return;
        }
        Entity entity = type.create(level);
        if (!(entity instanceof Mob pet)) {
            return;
        }
        applyOwner(pet, this.ownerUUID);
        if (this.petNameJson != null) {
            Component name = Component.Serializer.fromJson(this.petNameJson);
            if (name != null) {
                pet.setCustomName(name);
            }
        }
        pet.setHealth(pet.getMaxHealth());
        pet.setPersistenceRequired();
        pet.moveTo(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                level.random.nextFloat() * 360.0F, 0.0F);
        if (pet instanceof TamableAnimal tame) {
            tame.setOrderedToSit(true);
        }
        level.addFreshEntity(pet);
        this.petUUID = pet.getUUID();
        this.markPet(pet);
        this.setChanged();

        level.sendParticles(ParticleTypes.HEART, pos.getX() + 0.5D, pos.getY() + 0.8D, pos.getZ() + 0.5D,
                12, 0.35D, 0.35D, 0.35D, 0.02D);
        level.playSound(null, pos, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.8F, 1.4F);

        if (this.ownerUUID != null && level.getServer() != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.ownerUUID);
            if (owner != null) {
                owner.displayClientMessage(
                        Component.translatable("block.all_things_have_spirits.pet_bed.respawned", pet.getName()), false);
            }
        }
    }

    /** 尽量把主人写回新生成的生物：驯服动物、马/驴/羊驼都支持。 */
    public static void applyOwner(Mob pet, @Nullable UUID owner) {
        if (owner == null) {
            return;
        }
        if (pet instanceof TamableAnimal tame) {
            tame.setTame(true);
            tame.setOwnerUUID(owner);
        } else if (pet instanceof AbstractHorse horse) {
            horse.setTamed(true);
            horse.setOwnerUUID(owner);
        }
    }

    // ------------------------------------------------------------------ NBT

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.petUUID != null) {
            tag.putUUID("PetUUID", this.petUUID);
        }
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        if (this.petTypeId != null) {
            tag.putString("PetType", this.petTypeId);
        }
        if (this.petNameJson != null) {
            tag.putString("PetName", this.petNameJson);
        }
        tag.putLong("DeathDay", this.deathDay);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.petUUID = tag.hasUUID("PetUUID") ? tag.getUUID("PetUUID") : null;
        this.ownerUUID = tag.hasUUID("OwnerUUID") ? tag.getUUID("OwnerUUID") : null;
        this.petTypeId = tag.contains("PetType") ? tag.getString("PetType") : null;
        this.petNameJson = tag.contains("PetName") ? tag.getString("PetName") : null;
        this.deathDay = tag.contains("DeathDay") ? tag.getLong("DeathDay") : -1L;
    }
}