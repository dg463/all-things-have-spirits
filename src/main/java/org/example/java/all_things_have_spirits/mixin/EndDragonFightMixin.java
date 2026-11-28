package org.example.java.all_things_have_spirits.mixin;

import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.dimension.end.EndDragonFight;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 末影龙的 boss 血条挂在 {@link EndDragonFight} 上，且 {@code tick()} 每 tick 都会
 * {@code dragonEvent.setVisible(!dragonKilled)}；直接 setVisible(false) 会被下一 tick 覆盖。
 * 这里只把 tick 里那次 setVisible 的参数改成 false（龙已被驯契时），不会产生每 tick 的 add/remove 抖动。
 */
@Mixin(EndDragonFight.class)
public abstract class EndDragonFightMixin {

    @Accessor("level")
    protected abstract ServerLevel ats$level();

    @ModifyArg(method = "tick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerBossEvent;setVisible(Z)V"),
            index = 0)
    private boolean ats$hideSealedDragonBar(boolean visible) {
        if (!visible) {
            return false;
        }
        UUID dragonId = ((EndDragonFight) (Object) this).getDragonUUID();
        if (dragonId == null) {
            return true;
        }
        Entity dragon = ats$level().getEntity(dragonId);
        return !(dragon instanceof Mob dragonMob) || !SealedMobData.isSealed(dragonMob);
    }
}
