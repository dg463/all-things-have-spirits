package org.example.java.all_things_have_spirits.regression.mixin;

import com.google.common.base.Preconditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Test-only parity shim: Forge production returns defaults before config load;
 * userdev throws instead. Goety IServant's static initializer reads such a value.
 * Only that initializer gets production behavior. Never included in release builds.
 */
@Mixin(targets = "net.minecraftforge.common.ForgeConfigSpec$ConfigValue", remap = false)
public abstract class GoetyConfigParityMixin {
    @Redirect(method = "get", at = @At(value = "INVOKE",
            target = "Lcom/google/common/base/Preconditions;checkState(ZLjava/lang/Object;)V"), remap = false)
    private void ats$productionDefaultForGoetyInitializer(boolean ready, Object message) {
        if (!ready && StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
                frame.getClassName().equals("com.Polarice3.Goety.api.entities.ally.IServant")
                        && frame.getMethodName().equals("<clinit>")))) {
            return;
        }
        Preconditions.checkState(ready, message);
    }
}
