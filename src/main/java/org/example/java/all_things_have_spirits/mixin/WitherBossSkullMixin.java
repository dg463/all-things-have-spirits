package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 被驯服的凋零：
 * 1. 关掉空闲状态下的随机凋零头（原版在 NORMAL/HARD 会朝自身周围随机发射，看起来像在打玩家）；
 * 2. 只对合法目标（不是主人、不是友军、存活、同维度）发射定向凋零头。
 */
@Mixin(WitherBoss.class)
public abstract class WitherBossSkullMixin {

    @Shadow
    private void performRangedAttack(int head, double x, double y, double z, boolean dangerous) {
        throw new AssertionError("shadow");
    }

    /** customServerAiStep 的空闲喷头调用点：驯服后整段跳过（不产生音效和凋零头实体）。 */
    @Redirect(
            method = "customServerAiStep",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/boss/wither/WitherBoss;performRangedAttack(IDDDZ)V"))
    private void ats$skipIdleSkulls(WitherBoss self, int head, double x, double y, double z, boolean dangerous) {
        if (SealedMobData.isSealed(self)) {
            return;
        }
        this.performRangedAttack(head, x, y, z, dangerous);
    }

    /** 定向喷头：驯服后绝不朝主人/友军/已死目标发射。 */
    @Inject(
            method = "performRangedAttack(ILnet/minecraft/world/entity/LivingEntity;)V",
            at = @At("HEAD"),
            cancellable = true)
    private void ats$onlyAttackValidTarget(int head, LivingEntity target, CallbackInfo ci) {
        WitherBoss self = (WitherBoss) (Object) this;
        if (SealedMobData.isSealed(self) && !SealedMobData.isAttackable(self, target)) {
            ci.cancel();
        }
    }
}
