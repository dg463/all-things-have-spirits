package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import com.mojang.logging.LogUtils;
import org.slf4j.Logger;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/** Read-only native Goety ownership. No mandatory dependency, no sealing or owner reassignment. */
public final class GoetyOwnershipCompat {
    private static final int MAX_OWNER_DEPTH = 16;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static boolean apiWarningLogged;

    private record Api(Class<?> servant, Class<?> owned, Method ownerId, Method trueOwner,
                       Method hostile, Method ownerClientId) {
    }

    private static final class Holder {
        static final Api API = load();
    }

    private GoetyOwnershipCompat() {
    }

    @Nullable
    private static Api load() {
        try {
            ClassLoader loader = GoetyOwnershipCompat.class.getClassLoader();
            Class<?> servant = Class.forName("com.Polarice3.Goety.api.entities.ally.IServant", false, loader);
            Class<?> owned = Class.forName("com.Polarice3.Goety.api.entities.IOwned", false, loader);
            return new Api(servant, owned, owned.getMethod("getOwnerId"), owned.getMethod("getTrueOwner"),
                    owned.getMethod("isHostile"), owned.getMethod("setOwnerClientId", int.class));
        } catch (ReflectiveOperationException | LinkageError ex) {
            warnApiUnavailable(ex);
            return null;
        }
    }

    /** Goety 未安装时静默；已安装却解析不到接口时只警告一次，便于定位整合包问题。 */
    private static void warnApiUnavailable(Throwable cause) {
        if (apiWarningLogged) {
            return;
        }
        apiWarningLogged = true;
        try {
            if (ModList.get() != null && ModList.get().isLoaded("goety")) {
                LOGGER.warn("Goety is installed but its ownership API could not be resolved; "
                        + "native creature ring capture is disabled", cause);
            }
        } catch (RuntimeException ignored) {
            // Loading order: stay silent rather than disturb entity handling.
        }
    }

    public static boolean isNativeServant(@Nullable LivingEntity entity) {
        Api api = Holder.API;
        return entity instanceof Mob && api != null && api.servant().isInstance(entity);
    }

    /** Ring ownership also supports native owned creatures that are not IServant, such as VampireBat. */
    public static boolean isNativeOwnedMob(@Nullable LivingEntity entity) {
        Api api = Holder.API;
        return entity instanceof Mob && api != null && api.owned().isInstance(entity);
    }

    private static boolean hasNonHostileOwnedOwner(Mob mob) {
        Api api = Holder.API;
        if (!isNativeOwnedMob(mob)) {
            return false;
        }
        try {
            return !((Boolean) api.hostile().invoke(mob)) && api.ownerId().invoke(mob) instanceof UUID;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }

    @Nullable
    public static UUID directOwnedOwner(Mob mob) {
        if (!isNativeOwnedMob(mob)) {
            return null;
        }
        try {
            return (UUID) Holder.API.ownerId().invoke(mob);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    @Nullable
    public static UUID ownedPlayerOwner(Mob mob) {
        return resolvePlayerOwner(mob, true, true);
    }

    public static boolean isFriendlyOwnedMob(Mob mob) {
        return ownedPlayerOwner(mob) != null && !hasOwnedOwnerConflict(mob);
    }

    public static boolean hasOwnedOwnerConflict(Mob mob) {
        if (!isNativeOwnedMob(mob) || !SealedMobData.isSealed(mob)) {
            return false;
        }
        UUID owner = ownedPlayerOwner(mob);
        if (owner == null) {
            owner = directOwnedOwner(mob);
        }
        return owner == null || !owner.equals(SealedMobData.getOwnerUUID(mob));
    }

    public static boolean isOwnedMobBy(Mob mob, Player player) {
        return hasNonHostileOwnedOwner(mob) && !hasOwnedOwnerConflict(mob)
                && (player.getUUID().equals(directOwnedOwner(mob)) || player.getUUID().equals(ownedPlayerOwner(mob)));
    }

    /**
     * Ring capture authority, aligned with Goety's Esoteric Tesseract:
     * native ownership decides, independent of the combat "friendly" (isHostile) flag.
     * A conflicting seal still blocks capture; a failed resolution is a conservative "no".
     */
    public static boolean isRingOwner(Mob mob, Player player) {
        if (!isNativeOwnedMob(mob) || hasOwnedOwnerConflict(mob)) {
            return false;
        }
        try {
            if (player.getUUID().equals(directOwnedOwner(mob))) {
                return true;
            }
            LivingEntity trueOwner = (LivingEntity) Holder.API.trueOwner().invoke(mob);
            if (trueOwner != null && player.getUUID().equals(trueOwner.getUUID())) {
                return true;
            }
            return player.getUUID().equals(resolvePlayerOwner(mob, false, true));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** True when a native owner can be confirmed, so an unrelated player must not capture the mob. */
    public static boolean hasConfirmableOwner(Mob mob) {
        if (!isNativeOwnedMob(mob)) {
            return false;
        }
        try {
            return directOwnedOwner(mob) != null || Holder.API.trueOwner().invoke(mob) != null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Read-only native state string for one-time capture diagnostics. */
    public static String describe(Mob mob) {
        if (!isNativeOwnedMob(mob)) {
            return "not-native";
        }
        try {
            Object owner = Holder.API.trueOwner().invoke(mob);
            String ownerText = owner instanceof LivingEntity living ? living.getUUID().toString() : "null";
            return "ownerId=" + directOwnedOwner(mob) + " trueOwner=" + ownerText
                    + " hostile=" + Holder.API.hostile().invoke(mob);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return "api-error=" + ex.getClass().getSimpleName();
        }
    }

    private static boolean hasNonHostileOwner(Mob servant) {
        Api api = Holder.API;
        if (!isNativeServant(servant)) {
            return false;
        }
        try {
            return !((Boolean) api.hostile().invoke(servant)) && api.ownerId().invoke(servant) instanceof UUID;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return false;
        }
    }

    @Nullable
    public static UUID directOwner(@Nullable LivingEntity entity) {
        Api api = Holder.API;
        if (!isNativeServant(entity)) {
            return null;
        }
        try {
            Object owner = api.ownerId().invoke(entity);
            return owner instanceof UUID uuid ? uuid : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            return null;
        }
    }

    /** Only a confirmed player is friendly: an arbitrary NPC UUID or cyclic chain is not enough. */
    public static boolean isFriendlyServant(@Nullable LivingEntity entity) {
        return entity instanceof Mob mob && playerOwner(mob) != null && !hasOwnerConflict(mob);
    }

    /** Resolve live owner chains, or a known offline player profile, without guessing UUID types. */
    @Nullable
    public static UUID playerOwner(Mob servant) {
        return resolvePlayerOwner(servant, true);
    }

    @Nullable
    private static UUID resolvePlayerOwner(Mob servant, boolean requireFriendly) {
        return resolvePlayerOwner(servant, requireFriendly, false);
    }

    @Nullable
    private static UUID resolvePlayerOwner(Mob servant, boolean requireFriendly, boolean includeOwned) {
        if (!(includeOwned ? isNativeOwnedMob(servant) : isNativeServant(servant))
                || (requireFriendly && !(includeOwned ? hasNonHostileOwnedOwner(servant) : hasNonHostileOwner(servant)))) {
            return null;
        }
        Api api = Holder.API;
        Set<UUID> seen = new HashSet<>();
        LivingEntity current = servant;
        try {
            for (int depth = 0; depth < MAX_OWNER_DEPTH && current != null; depth++) {
                if (!seen.add(current.getUUID())) {
                    return null;
                }
                if (current instanceof Player player) {
                    return player.getUUID();
                }
                UUID ownerId;
                LivingEntity owner = null;
                if (api.owned().isInstance(current)) {
                    if (requireFriendly && (Boolean) api.hostile().invoke(current)) {
                        return null;
                    }
                    ownerId = (UUID) api.ownerId().invoke(current);
                    owner = (LivingEntity) api.trueOwner().invoke(current);
                } else if (current instanceof Mob mob && SealedMobData.isSealed(mob)) {
                    // A seal is explicitly written from a Player UUID by this mod.
                    return SealedMobData.getOwnerUUID(mob);
                } else if (current instanceof TamableAnimal pet && pet.isTame()) {
                    return pet.getOwnerUUID();
                } else if (current instanceof AbstractHorse horse && horse.isTamed()) {
                    return horse.getOwnerUUID();
                } else if (current instanceof OwnableEntity ownable) {
                    ownerId = ownable.getOwnerUUID();
                    owner = ownable.getOwner();
                } else {
                    return null;
                }
                if (ownerId == null && !requireFriendly && owner != null) {
                    ownerId = owner.getUUID();
                }
                if (ownerId == null || seen.contains(ownerId)) {
                    return null;
                }
                if (owner != null) {
                    if (!ownerId.equals(owner.getUUID())) {
                        return null;
                    }
                    current = owner;
                    continue;
                }
                if (!(current.level() instanceof ServerLevel level)) {
                    return null;
                }
                Player online = level.getServer().getPlayerList().getPlayer(ownerId);
                if (online != null) {
                    return ownerId;
                }
                Entity loaded = level.getEntity(ownerId);
                if (loaded != null) {
                    if (!(loaded instanceof LivingEntity living)) {
                        return null;
                    }
                    current = living;
                    continue;
                }
                // UUID lookup is local/cached; never a network name lookup or a claim of an unknown NPC.
                return level.getServer().getProfileCache() != null
                        && level.getServer().getProfileCache().get(ownerId).isPresent() ? ownerId : null;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return null;
        }
        return null;
    }

    public static boolean hasOwnerConflict(Mob servant) {
        if (!isNativeServant(servant) || !SealedMobData.isSealed(servant)) {
            return false;
        }
        UUID owner = playerOwner(servant);
        if (owner == null) {
            owner = directOwner(servant);
        }
        return owner == null || !owner.equals(SealedMobData.getOwnerUUID(servant));
    }

    public static boolean isOwnedBy(Mob servant, Player player) {
        if (!hasNonHostileOwner(servant) || hasOwnerConflict(servant)) {
            return false;
        }
        // A direct match to the caller is a confirmed Player even before it enters the world/cache.
        return player.getUUID().equals(directOwner(servant)) || player.getUUID().equals(playerOwner(servant));
    }

    /** null means truly unassigned; false also covers invalid/unknown native chains and must not fall back to stale tags. */
    @Nullable
    public static Boolean ownsForSynchronization(Mob mob, Player player) {
        Api api = Holder.API;
        if (!isNativeOwnedMob(mob)) {
            return null;
        }
        try {
            UUID direct = (UUID) api.ownerId().invoke(mob);
            if (player.getUUID().equals(direct)) {
                return true;
            }
            LivingEntity owner = (LivingEntity) api.trueOwner().invoke(mob);
            if (direct == null && owner == null) {
                return null;
            }
            return player.getUUID().equals(resolvePlayerOwner(mob, false, true));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Only called after the taming tool authorizes an explicit action. Keeps existing chains for owner sync. */
    public static boolean synchronizeForTaming(Mob mob, Player player, boolean preserveChain) {
        Api api = Holder.API;
        if (!isNativeOwnedMob(mob)) {
            return true;
        }
        if (mob.level().isClientSide()) {
            return false;
        }
        try {
            UUID direct = (UUID) api.ownerId().invoke(mob);
            if (!preserveChain || direct == null || player.getUUID().equals(direct)) {
                api.owned().getMethod("setTrueOwner", LivingEntity.class).invoke(mob, player);
            } else {
                if (!Boolean.TRUE.equals(ownsForSynchronization(mob, player))) {
                    return false;
                }
                refreshOwnerClientId(mob);
            }
            api.owned().getMethod("setHostile", boolean.class).invoke(mob, false);
            // Intentionally do not touch lifespan, native command mode, equipment or valid parent chains.
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /**
     * Goety 2.5.x omits false isHostile from its normal NBT. On load, an absent flag
     * is inferred from the entity/owner's Enemy type, which can undo explicit taming.
     * Store the actual flag, not a new owner or an unconditional friendly override.
     * A failed read must leave the live entity and the ring unchanged.
     */
    public static boolean saveRingState(Mob mob, CompoundTag data) {
        if (!isNativeOwnedMob(mob)) {
            return true;
        }
        try {
            data.putBoolean("isHostile", (Boolean) Holder.API.hostile().invoke(mob));
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
            return false;
        }
    }

    /** Refresh unstable client entity ids, retaining the saved native UUID, lifespan and commands. */
    public static void refreshOwnerClientId(Mob servant) {
        Api api = Holder.API;
        if (!isNativeOwnedMob(servant) || !(servant.level() instanceof ServerLevel)) {
            return;
        }
        try {
            LivingEntity owner = (LivingEntity) api.trueOwner().invoke(servant);
            UUID direct = directOwnedOwner(servant);
            api.ownerClientId().invoke(servant, owner != null && owner.getUUID().equals(direct) ? owner.getId() : -1);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            // API mismatch must not change ownership or prevent original NBT from loading.
        }
    }
}
