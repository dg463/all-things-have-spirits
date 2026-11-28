package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 原模组的可骑乘形态 travel 会丢弃入参并再次读取未缩放的乘客输入。
 * 仅合法主人骑乘时绕过这段覆写，直接使用 Animal 的原版物理；其它情况原逻辑不变。
 * 两个名字分别覆盖开发映射与正式 SRG 环境。未安装 Born in Chaos 时 @Pseudo 跳过。
 */
@Pseudo
@Mixin(targets = {
        "net.mcreator.borninchaosv.entity.RidingFelsteedEntity",
        "net.mcreator.borninchaosv.entity.RidingLordsFelsteedEntity"
}, remap = false)
public abstract class RidingFelsteedTravelMixin extends Animal {
    protected RidingFelsteedTravelMixin(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    @Inject(method = {"travel(Lnet/minecraft/world/phys/Vec3;)V", "m_7023_(Lnet/minecraft/world/phys/Vec3;)V"},
            at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void ats$useOwnerRiddenPhysics(Vec3 input, CallbackInfo ci) {
        Player player = SealedMountControl.rider(this);
        if (player != null) {
            super.travel(SealedMountControl.input(player));
            ci.cancel();
        }
    }
}
