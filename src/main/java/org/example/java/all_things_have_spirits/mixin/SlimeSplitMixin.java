package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 史莱姆 / 岩浆怪分裂时，子代继承父代的驯服主人。
 * <p>1.20.1 里 {Slime#remove} 通过 {@code this.getType().create(level)} 造子代，岩浆怪没有重写该方法，
 * 所以一处重定向即可同时覆盖两者。</p>
 */
@Mixin(Slime.class)
public abstract class SlimeSplitMixin {

    @Redirect(method = "remove", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/EntityType;create(Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/entity/Entity;"))
    private Entity ats$sealSplitChild(EntityType<?> type, Level level) {
        Entity child = type.create(level);
        if (level.isClientSide || !(child instanceof Mob mob)) {
            return child;
        }
        Slime parent = (Slime) (Object) this;
        if (!SealedMobData.isSealed(parent)) {
            return child;
        }
        ServerPlayer owner = SealedMobData.findOwner(parent);
        if (owner != null) {
            SealedMobData.setOwner(mob, owner);
            SealedMobGoals.install(mob);
        }
        return child;
    }
}
