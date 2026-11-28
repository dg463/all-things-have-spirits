package org.example.java.all_things_have_spirits.ai.seal;

import org.example.java.all_things_have_spirits.Config;
import javax.annotation.Nullable;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

/**
 * 被驯服的女巫的支援 AI：向残血的主人/主人宠物抛治疗或恢复药水，自己着火时抛抗火药水。
 * <p>冷却是 60 tick（3 秒）；只对已被封印的女巫生效，由 {@link SealedMobGoals#install(Mob)} 挂载。
 * 治疗目标永远排除亡灵（{@link LivingEntity#isInvertedHealAndHarm()} 为 true），否则治疗药水会变成伤害。</p>
 */
public class SealedWitchSupportGoal extends Goal {

    /** 血量比例低于它才值得治疗。 */
    private static final float HEAL_RATIO = 0.75F;
    /** 低于它用瞬间治疗药水，高于它用恢复药水。 */
    private static final float INSTANT_RATIO = 0.5F;

    private final Witch witch;
    private int cooldown;

    public SealedWitchSupportGoal(Mob mob) {
        this.witch = (Witch) mob;
    }

    @Override
    public boolean canUse() {
        if (this.witch.level().isClientSide || !SealedMobData.isSealed(this.witch)) {
            return false;
        }
        if (this.cooldown > 0) {
            --this.cooldown;
            return false;
        }
        return this.findPatient() != null;
    }

    @Override
    public void start() {
        LivingEntity patient = this.findPatient();
        if (patient == null) {
            return;
        }
        if (this.throwPotion(patient)) {
            this.cooldown = Math.max(1, Config.witchSupportCooldownTicks);
        }
    }

    @Override
    public boolean canContinueToUse() {
        return false;
    }

    /** 选定治疗对象：着火优先抗火（目标为自己），否则取 16 格内血量比例最低的主人方单位。 */
    @Nullable
    private LivingEntity findPatient() {
        if (this.witch.isOnFire()) {
            return this.witch;
        }
        ServerPlayer owner = SealedMobData.findOwner(this.witch);
        LivingEntity best = null;
        float bestRatio = HEAL_RATIO;
        if (owner != null && this.isPatient(owner)) {
            best = owner;
            bestRatio = owner.getHealth() / owner.getMaxHealth();
        }
        for (LivingEntity candidate : this.witch.level().getEntitiesOfClass(LivingEntity.class,
                this.witch.getBoundingBox().inflate(Config.witchSupportRange))) {
            if (!this.isPatient(candidate)) {
                continue;
            }
            float ratio = candidate.getHealth() / candidate.getMaxHealth();
            if (ratio < bestRatio) {
                bestRatio = ratio;
                best = candidate;
            }
        }
        return best;
    }

    private boolean isPatient(LivingEntity entity) {
        if (entity == this.witch || !entity.isAlive() || entity.isDeadOrDying()) {
            return false;
        }
        if (entity.isInvertedHealAndHarm()) {
            return false;
        }
        if (entity instanceof ServerPlayer player) {
            return SealedMobData.isOwner(this.witch, player);
        }
        return entity instanceof Mob mob && SealedMobData.isSealed(mob);
    }

    /** 抛出药水；返回是否成功生成投射物。 */
    private boolean throwPotion(LivingEntity patient) {
        boolean selfOnFire = patient == this.witch;
        Potion potion;
        if (selfOnFire) {
            potion = Potions.FIRE_RESISTANCE;
        } else {
            potion = patient.getHealth() < patient.getMaxHealth() * INSTANT_RATIO
                    ? Potions.HEALING
                    : Potions.REGENERATION;
        }
        ItemStack stack = PotionUtils.setPotion(new ItemStack(Items.SPLASH_POTION), potion);
        ThrownPotion thrown = new ThrownPotion(this.witch.level(), this.witch);
        thrown.setItem(stack);
        Vec3 from = this.witch.getEyePosition();
        Vec3 to = patient.position().add(0.0D, patient.getBbHeight() * 0.5D, 0.0D);
        thrown.setPos(from.x, from.y - 0.1D, from.z);
        double dx = to.x - from.x;
        double dy = to.y - from.y;
        double dz = to.z - from.z;
        thrown.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.15D, dz, 0.75F, 4.0F);
        this.witch.level().addFreshEntity(thrown);
        this.witch.getLookControl().setLookAt(patient);
        this.witch.level().playSound(null, this.witch.getX(), this.witch.getY(), this.witch.getZ(),
                SoundEvents.WITCH_THROW, SoundSource.HOSTILE, 1.0F, 0.8F);
        return true;
    }
}
