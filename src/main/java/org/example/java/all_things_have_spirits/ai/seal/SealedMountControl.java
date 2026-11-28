package org.example.java.all_things_have_spirits.ai.seal;

import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.network.SealOwnerNetwork;

/** 特殊坐骑白名单与两端一致的主人判定。不改变普通马或野生生物的控制权。 */
public final class SealedMountControl {
    private static final Set<ResourceLocation> DEMONIC_HORSES = Set.of(
            new ResourceLocation("born_in_chaos_v1", "felsteed"),
            new ResourceLocation("born_in_chaos_v1", "lords_felsteed"),
            new ResourceLocation("born_in_chaos_v1", "riding_felsteed"),
            new ResourceLocation("born_in_chaos_v1", "riding_lords_felsteed"));

    private SealedMountControl() {
    }

    public static boolean isDemonicHorse(Mob mob) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
        return id != null && DEMONIC_HORSES.contains(id);
    }

    public static boolean supports(Mob mob) {
        return mob instanceof Ravager || isDemonicHorse(mob);
    }

    /** 服务端只信持久化标签；客户端只使用服务端下发的主人缓存。 */
    public static boolean isOwner(Mob mob, Player player) {
        if (!mob.level().isClientSide()) {
            return SealedMobData.isSealed(mob) && SealedMobData.isOwner(mob, player);
        }
        UUID owner = SealOwnerNetwork.getClientOwner(mob.getId());
        return owner != null && owner.equals(player.getUUID());
    }

    @Nullable
    public static Player rider(Mob mob) {
        if (!mob.isAlive() || !supports(mob)) {
            return null;
        }
        Entity first = mob.getFirstPassenger();
        return first instanceof Player player && !player.isSpectator() && isOwner(mob, player) ? player : null;
    }

    /** 与原版马一样：侧移减速，倒退至前进速度的四分之一，travel 自身限制斜向长度。 */
    public static Vec3 input(Player player) {
        float forward = Math.max(-1.0F, Math.min(1.0F, player.zza));
        float strafe = Math.max(-1.0F, Math.min(1.0F, player.xxa)) * 0.5F;
        if (forward <= 0.0F) {
            forward *= 0.25F;
        }
        return new Vec3(strafe, 0.0D, forward);
    }
}
