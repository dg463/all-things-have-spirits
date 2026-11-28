package org.example.java.all_things_have_spirits.regression;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.DomesticationCompat;

/** 封印主人桥的无 DI 回归：DI 判定层只是读取这些数据，安装与否都应一致。 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class DomesticationCompatGameTests {

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealOwnerBridge(GameTestHelper h) {
        Player owner = h.makeMockPlayer();
        Player other = h.makeMockPlayer();
        Pig wild = EntityType.PIG.create(h.getLevel());
        h.assertTrue(!DomesticationCompat.isSealTamed(wild), "Wild pig treated as sealed pet");
        h.assertTrue(!DomesticationCompat.isSealPetOf(owner, wild), "Wild pig treated as owner pet");
        h.assertTrue(DomesticationCompat.getSealOwner(wild) == null, "Wild pig has a seal owner");

        SealedMobData.setOwner(wild, owner);
        h.assertTrue(DomesticationCompat.isSealTamed(wild), "Sealed pig not recognized");
        h.assertTrue(DomesticationCompat.isSealPetOf(owner, wild), "Sealed pig not owned by sealer");
        h.assertTrue(!DomesticationCompat.isSealPetOf(other, wild), "Other player treated as seal owner");
        h.assertTrue(owner.getUUID().equals(DomesticationCompat.getSealOwner(wild)), "Seal owner mismatch");
        h.assertTrue(DomesticationCompat.isEnabled(), "Compatibility disabled by default");

        DomesticationCompat.transferSealOwner(wild, other.getUUID());
        h.assertTrue(other.getUUID().equals(SealedMobData.getOwnerUUID(wild)), "Deed transfer did not update seal");
        h.assertTrue(DomesticationCompat.isSealPetOf(other, wild), "Transferred seal owner not recognized");
        h.assertTrue(!DomesticationCompat.isSealPetOf(owner, wild), "Old owner still recognized after transfer");

        Pig untouched = EntityType.PIG.create(h.getLevel());
        DomesticationCompat.transferSealOwner(untouched, other.getUUID());
        DomesticationCompat.transferSealOwner(untouched, null);
        h.assertTrue(!SealedMobData.isSealed(untouched), "Unsealed mob got sealed by transfer bridge");
        h.succeed();
    }
}
