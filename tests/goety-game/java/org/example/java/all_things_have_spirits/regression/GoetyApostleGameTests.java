package org.example.java.all_things_have_spirits.regression;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/** Real entities from the exact installed Goety/Awaken versions; opt-in test only. */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GoetyApostleGameTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void tamingApostleUsesAwakenServant(GameTestHelper h) throws Exception {
        ResourceLocation originalId = new ResourceLocation("goety", "apostle");
        ResourceLocation expectedId = new ResourceLocation("goetyawaken", "apostle_servant");
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(originalId), "Goety test dependency missing");
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(expectedId), "Goety Awaken test dependency missing");
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(originalId);
        Mob apostle = (Mob) type.create(h.getLevel());
        BlockPos pos = h.absolutePos(new BlockPos(12, 2, 12));
        apostle.moveTo(pos.getX()+0.5, pos.getY(), pos.getZ()+0.5, 45, 0);
        apostle.setCustomName(Component.literal("Converted Apostle"));
        apostle.setHealth(apostle.getMaxHealth() * 0.25F);
        float ratio = apostle.getHealth() / apostle.getMaxHealth();
        h.getLevel().addFreshEntity(apostle);
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = true;
        ItemStack stack = new ItemStack(All_things_have_spirits.KING_SEAL.get());
        TamingContractSealItem seal = (TamingContractSealItem) stack.getItem();
        h.assertTrue(seal.tryTame(stack, player, apostle) == InteractionResult.SUCCESS, "Taming entrance failed");
        h.assertTrue(apostle.isRemoved(), "Original Apostle was not replaced");
        List<Mob> matches = h.getLevel().getEntitiesOfClass(Mob.class, apostle.getBoundingBox().inflate(4),
                mob -> expectedId.equals(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType())));
        h.assertTrue(matches.size() == 1, "Expected one Awaken Apostle servant, got " + matches.size());
        Mob servant = matches.get(0);
        UUID owner = player.getUUID();
        h.assertTrue(SealedMobData.isSealed(servant) && owner.equals(SealedMobData.getOwnerUUID(servant)), "Seal ownership lost");
        Class<?> owned = Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        h.assertTrue(owned.isInstance(servant), "Target not native Goety-owned servant");
        h.assertTrue(owner.equals(owned.getMethod("getOwnerId").invoke(servant)), "Native Goety owner UUID differs");
        h.assertFalse((Boolean) owned.getMethod("isHostile").invoke(servant), "Native servant remained hostile");
        h.assertFalse((Boolean) owned.getMethod("hasLifespan").invoke(servant), "Servant still has limited lifespan");
        h.assertTrue(servant.getCustomName() != null && servant.getCustomName().getString().equals("Converted Apostle"), "Name not inherited");
        h.assertTrue(Math.abs(servant.getHealth()/servant.getMaxHealth()-ratio) < 0.01F, "Health ratio not inherited");
        UUID identity = servant.getUUID();
        h.assertTrue(seal.tryTame(stack, player, servant) == InteractionResult.SUCCESS, "Repeat creative tame failed");
        h.assertTrue(!servant.isRemoved() && identity.equals(servant.getUUID()), "Servant converted twice");
        servant.discard();
        h.succeed();
    }
}
