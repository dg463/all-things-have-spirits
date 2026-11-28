package org.example.java.all_things_have_spirits.ai.seal;

import java.util.UUID;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;

/** Authority for an explicit tool action, not an inference from friendly/tame state. */
public final class TamingOwnership {
    public enum Relation { SELF, OTHER, NONE, UNKNOWN }

    private TamingOwnership() {
    }

    public static Relation relation(Mob target, Player player) {
        try {
            if (GoetyOwnershipCompat.isNativeOwnedMob(target)) {
                Boolean nativeOwner = GoetyOwnershipCompat.ownsForSynchronization(target, player);
                if (nativeOwner != null) {
                    return nativeOwner ? Relation.SELF : Relation.OTHER;
                }
                // No native owner: the explicit action can bridge an existing mod seal to Goety.
                return compare(SealedMobData.getOwnerUUID(target), player);
            }
            UUID owner = null;
            if (target instanceof TamableAnimal pet) {
                owner = pet.getOwnerUUID();
            } else if (target instanceof AbstractHorse horse) {
                owner = horse.getOwnerUUID();
            } else if (target instanceof OwnableEntity ownable) {
                owner = ownable.getOwnerUUID();
            }
            // A real native owner takes precedence over a stale/conflicting seal.
            return compare(owner != null ? owner : SealedMobData.getOwnerUUID(target), player);
        } catch (RuntimeException | LinkageError ex) {
            return Relation.UNKNOWN;
        }
    }

    private static Relation compare(UUID owner, Player player) {
        return owner == null ? Relation.NONE : player.getUUID().equals(owner) ? Relation.SELF : Relation.OTHER;
    }
}
