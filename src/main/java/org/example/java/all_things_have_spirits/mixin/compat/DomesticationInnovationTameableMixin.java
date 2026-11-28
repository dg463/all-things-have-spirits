package org.example.java.all_things_have_spirits.mixin.compat;

import java.util.UUID;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import org.example.java.all_things_have_spirits.compat.DomesticationCompat;

/**
 * 驯养革新（Domestication Innovation）宠物判定桥。
 * <p>
 * DI 的 {@code TameableUtils} 只认原版 {@code TamableAnimal} 与 DI 自己的 {@code ModifedToBeTameable}，
 * 所以本模组用封印 NBT 驯服的生物不会被识别成宠物，项圈标签（Collar Tag）也无法贴上。
 * 这里在 DI 的结果上「只升不降」地补上封印主人判定：
 * <ul>
 *   <li>{@code isTamed}/{@code couldBeTamed}：让 DI 的附魔 tick、伤害保护、宠物渲染层把封印生物当宠物；</li>
 *   <li>{@code isPetOf}：项圈标签的应用门槛；</li>
 *   <li>{@code getOwnerOf}/{@code getOwnerUUIDOf}：DI 读取主人时回退到封印主人；</li>
 *   <li>{@code setOwnerUUIDOf}：DI 的 Deed of Ownership 转移主人时同步写回封印。</li>
 * </ul>
 * 未安装 DI 时 {@link Pseudo} 让整个 Mixin 跳过；DI 版本方法改名时 {@code require = 0} 静默降级。
 * 目标类与方法均为 DI 自有名字（未混淆），因此 {@code remap = false}。
 */
@Pseudo
@Mixin(targets = "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils", remap = false)
public abstract class DomesticationInnovationTameableMixin {

    @Inject(method = "isTamed", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void ats$isTamed(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) && DomesticationCompat.isSealTamed(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "couldBeTamed", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void ats$couldBeTamed(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) && DomesticationCompat.isSealTamed(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "isPetOf", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void ats$isPetOf(Player player, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (!Boolean.TRUE.equals(cir.getReturnValue()) && DomesticationCompat.isSealPetOf(player, entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getOwnerOf", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void ats$getOwnerOf(Entity entity, CallbackInfoReturnable<Entity> cir) {
        if (cir.getReturnValue() == null) {
            Entity owner = DomesticationCompat.getSealOwnerEntity(entity);
            if (owner != null) {
                cir.setReturnValue(owner);
            }
        }
    }

    @Inject(method = "getOwnerUUIDOf", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void ats$getOwnerUUIDOf(Entity entity, CallbackInfoReturnable<UUID> cir) {
        if (cir.getReturnValue() == null && entity instanceof Mob mob) {
            UUID owner = DomesticationCompat.getSealOwner(mob);
            if (owner != null) {
                cir.setReturnValue(owner);
            }
        }
    }

    @Inject(method = "setOwnerUUIDOf", at = @At("TAIL"), require = 0, remap = false)
    private static void ats$setOwnerUUIDOf(Entity entity, UUID uuid, CallbackInfo ci) {
        DomesticationCompat.transferSealOwner(entity, uuid);
    }
}
