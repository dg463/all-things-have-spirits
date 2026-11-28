package org.example.java.all_things_have_spirits.frisbee;

import org.example.java.all_things_have_spirits.Config;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 飞盘实体：直线飞出、无重力，撞到方块按命中面反弹（来回弹），
 * 飞行 `frisbeeFlyTicks` tick 或弹够 `frisbeeMaxBounces` 次后转为回旋，自动飞回投掷者手里。
 */
public class FrisbeeEntity extends ThrowableItemProjectile {

    private static final EntityDataAccessor<Boolean> DATA_RETURNING = SynchedEntityData
            .defineId(FrisbeeEntity.class, EntityDataSerializers.BOOLEAN);

    private final Map<UUID, Long> lastHurt = new HashMap<>();

    private int lifeTicks;
    private int bounces;

    public FrisbeeEntity(EntityType<? extends FrisbeeEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public FrisbeeEntity(Level level, LivingEntity owner, ItemStack stack) {
        this(All_things_have_spirits.FRISBEE_ENTITY.get(), level);
        this.setOwner(owner);
        this.setItem(stack);
    }

    @Override
    protected Item getDefaultItem() {
        return All_things_have_spirits.FRISBEE.get();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.getEntityData().define(DATA_RETURNING, false);
    }

    public boolean isReturning() {
        return this.getEntityData().get(DATA_RETURNING);
    }

    private void setReturning(boolean returning) {
        this.getEntityData().set(DATA_RETURNING, returning);
    }

    public int getLifeTicks() {
        return this.lifeTicks;
    }

    public int getBounces() {
        return this.bounces;
    }

    @Override
    public void tick() {
        if (this.getVehicle() != null) {
            // 被狗叼住：位置跟着狗走，不再飞
            return;
        }
        this.lifeTicks++;
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        if (!this.isReturning() && (this.lifeTicks > Config.frisbeeFlyTicks || this.bounces >= Config.frisbeeMaxBounces)) {
            this.setReturning(true);
        }
        if (this.isReturning()) {
            this.flyBack();
        } else if (this.lifeTicks > (Config.frisbeeLifeSeconds * 20)) {
            this.dropItem();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.isReturning()) {
            return;
        }
        Direction direction = result.getDirection();
        Vec3 motion = this.getDeltaMovement();
        double dx = motion.x;
        double dy = motion.y;
        double dz = motion.z;
        switch (direction.getAxis()) {
            case X -> dx = -dx * 0.85D;
            case Y -> dy = -dy * 0.85D;
            case Z -> dz = -dz * 0.85D;
            default -> {
            }
        }
        this.setDeltaMovement(new Vec3(dx, dy, dz));
        this.setPos(this.position().add(new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ())
                .scale(0.1D)));
        this.bounces++;
        if (!this.level().isClientSide) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_HIT_GROUND,
                    SoundSource.PLAYERS, 0.8F, 1.2F);
            if (this.bounces >= Config.frisbeeMaxBounces) {
                this.setReturning(true);
            }
        }
    }

    /** 穿过生物时造成 1 点伤害（同一条命 10 tick 内只打一次，不打投掷者和他自己的宠物）。 */
    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide || this.isReturning() || this.getVehicle() != null) {
            return;
        }
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        if (owner != null) {
            if (target == owner) {
                return;
            }
            if (target instanceof TamableAnimal tamable && owner.getUUID().equals(tamable.getOwnerUUID())) {
                return;
            }
        }
        long now = this.level().getGameTime();
        Long last = this.lastHurt.get(target.getUUID());
        if (last != null && now - last < 10L) {
            return;
        }
        this.lastHurt.put(target.getUUID(), now);
        if (this.lastHurt.size() > 32) {
            this.lastHurt.clear();
        }
        if (target.hurt(this.damageSources().thrown(this, owner), 1.0F)) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_HIT,
                    SoundSource.PLAYERS, 0.8F, 1.2F);
        }
    }

    /** 交给指定实体：玩家进背包，其他实体掉在它脚下。 */
    public void deliverTo(Entity owner) {
        if (this.level().isClientSide || this.isRemoved()) {
            return;
        }
        this.giveBackToOwner(owner);
    }

    private void flyBack() {
        Entity owner = this.getOwner();
        if (owner == null || !owner.isAlive()) {
            this.dropItem();
            return;
        }
        Vec3 target = owner.getBoundingBox().getCenter().subtract(this.position());
        if (target.lengthSqr() < 2.25D) {
            this.giveBackToOwner(owner);
            return;
        }
        if (this.lifeTicks > (Config.frisbeeLifeSeconds * 20)) {
            this.dropItem();
            return;
        }
        this.setDeltaMovement(this.getDeltaMovement().scale(0.6D).add(target.normalize().scale(0.55D)));
    }

    private void giveBackToOwner(Entity owner) {
        ItemStack stack = this.getItem();
        if (!stack.isEmpty()) {
            ItemStack copy = stack.copy();
            if (owner instanceof Player player) {
                if (!player.getInventory().add(copy)) {
                    player.drop(copy, false);
                }
            } else {
                owner.spawnAtLocation(copy);
            }
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.TRIDENT_RETURN,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        this.discard();
    }

    private void dropItem() {
        if (!this.level().isClientSide) {
            ItemStack stack = this.getItem();
            if (!stack.isEmpty()) {
                this.spawnAtLocation(stack);
            }
        }
        this.discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Returning", this.isReturning());
        tag.putInt("Bounces", this.bounces);
        tag.putInt("LifeTicks", this.lifeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setReturning(tag.getBoolean("Returning"));
        this.bounces = tag.getInt("Bounces");
        this.lifeTicks = tag.getInt("LifeTicks");
    }
}
