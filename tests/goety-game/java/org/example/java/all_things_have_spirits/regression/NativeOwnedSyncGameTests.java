package org.example.java.all_things_have_spirits.regression;

import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;

@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class NativeOwnedSyncGameTests {
    private static Class<?> owned() throws Exception {return Class.forName("com.Polarice3.Goety.api.entities.IOwned");}
    private static Class<?> servant() throws Exception {return Class.forName("com.Polarice3.Goety.api.entities.ally.IServant");}
    private static ServerPlayer actor(GameTestHelper h){ServerPlayer p=GoetyRingAndFriendGameTests.actor(h);p.getAbilities().instabuild=false;p.setHealth(1);return p;}
    private static Mob create(GameTestHelper h,String type){return GoetyRingAndFriendGameTests.create(h,type,12,15);}
    private static void owner(Mob mob,LivingEntity player) throws Exception {owned().getMethod("setTrueOwner",LivingEntity.class).invoke(mob,player);}
    private static void hostile(Mob mob,boolean value) throws Exception {owned().getMethod("setHostile",boolean.class).invoke(mob,value);}
    private static void sync(GameTestHelper h,ServerPlayer p,Mob mob) {
        UUID identity=mob.getUUID();
        for(ItemStack tool:OwnedTamingGameTests.tools()) {
            h.assertTrue(OwnedTamingGameTests.use(tool,p,mob)==InteractionResult.SUCCESS,"Native owner sync failed");
            h.assertTrue(tool.getCount()==4 && !mob.isRemoved() && identity.equals(mob.getUUID()),"Native sync consumed or reconverted servant");
        }
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeOwnedFreeSyncKeepsCommandsAndLifetime(GameTestHelper h) throws Exception {
        ServerPlayer p=actor(h);
        for(String type:new String[]{"goety:zombie_servant","goetyawaken:apostle_servant"}) {
            Mob mob=GoetyRingAndFriendGameTests.nativePet(h,type,p);
            servant().getMethod("setStaying",boolean.class).invoke(mob,true);
            servant().getMethod("setWandering",boolean.class).invoke(mob,false);
            owned().getMethod("setLimitedLife",int.class).invoke(mob,1200);
            hostile(mob,true); // sync identity must not be rejected by stale hostile state
            int goals=mob.goalSelector.getAvailableGoals().size(), targets=mob.targetSelector.getAvailableGoals().size();
            sync(h,p,mob);
            h.assertTrue(SealedMobData.isSealed(mob) && p.getUUID().equals(SealedMobData.getOwnerUUID(mob)),"Cross-system tag not synchronized");
            h.assertTrue(p.getUUID().equals(GoetyOwnershipCompat.directOwner(mob)),"Native owner changed");
            h.assertFalse((Boolean)owned().getMethod("isHostile").invoke(mob),"Owned hostile state not synchronized");
            h.assertTrue((Boolean)servant().getMethod("isStaying").invoke(mob) && !(Boolean)servant().getMethod("isWandering").invoke(mob),"Native commands changed");
            h.assertTrue((Boolean)owned().getMethod("hasLifespan").invoke(mob) && (Integer)owned().getMethod("getLifespan").invoke(mob)==1200,"Sync changed native lifespan");
            h.assertTrue(goals==mob.goalSelector.getAvailableGoals().size() && targets==mob.targetSelector.getAvailableGoals().size(),"Sync added competing native goals");
            CompoundTag data=new CompoundTag();mob.saveWithoutId(data);data.putString("id",type);
            Mob reloaded=(Mob)EntityType.loadEntityRecursive(data,h.getLevel(),e->e);
            int before=reloaded.goalSelector.getAvailableGoals().size();
            SealedMobGoals.install(reloaded);
            h.assertTrue(before==reloaded.goalSelector.getAvailableGoals().size(),"Reload attached mod follow goals to native servant");
            mob.discard();
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void unassignedNativeAndConflictingSealBridge(GameTestHelper h) throws Exception {
        ServerPlayer a=actor(h),b=actor(h);
        for(ItemStack tool:OwnedTamingGameTests.tools()) {
            Mob empty=create(h,"goety:zombie_servant");
            h.assertTrue(GoetyOwnershipCompat.directOwner(empty)==null,"Fixture unexpectedly has native owner");
            SealedMobData.setOwner(empty,a);
            h.getLevel().addFreshEntity(empty);
            h.assertTrue(OwnedTamingGameTests.use(tool,a,empty)==InteractionResult.SUCCESS && tool.getCount()==4,"Seal-only owner could not fill native ownership");
            h.assertTrue(a.getUUID().equals(GoetyOwnershipCompat.directOwner(empty)),"Native missing owner not filled");
            empty.discard();
            Mob conflict=GoetyRingAndFriendGameTests.nativePet(h,"goety:zombie_servant",a);
            SealedMobData.setOwner(conflict,b);
            ItemStack wrong=tool.copy();
            h.assertTrue(OwnedTamingGameTests.use(wrong,b,conflict)==InteractionResult.PASS && wrong.getCount()==4,"Old seal owner hijacked native owner");
            h.assertTrue(a.getUUID().equals(GoetyOwnershipCompat.directOwner(conflict)),"Wrong owner mutated native UUID");
            h.assertTrue(OwnedTamingGameTests.use(tool,a,conflict)==InteractionResult.SUCCESS && tool.getCount()==4,"Actual owner could not repair conflict");
            h.assertTrue(a.getUUID().equals(SealedMobData.getOwnerUUID(conflict)) && !GoetyOwnershipCompat.hasOwnerConflict(conflict),"Conflict not repaired");
            conflict.discard();
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void parentChainAndUnknownIdentity(GameTestHelper h) throws Exception {
        ServerPlayer a=actor(h);
        Mob parent=GoetyRingAndFriendGameTests.nativePet(h,"goety:zombie_servant",a);
        Mob child=create(h,"goety:skeleton_servant"); owner(child,parent); hostile(child,false); h.getLevel().addFreshEntity(child);
        sync(h,a,child);
        h.assertTrue(parent.getUUID().equals(GoetyOwnershipCompat.directOwner(child)),"Sync flattened original parent chain");
        h.assertTrue(a.getUUID().equals(SealedMobData.getOwnerUUID(child)),"Master player seal missing");
        parent.discard();child.discard();
        Mob left=create(h,"goety:zombie_servant"),right=create(h,"goety:zombie_servant");
        h.getLevel().addFreshEntity(left);h.getLevel().addFreshEntity(right);owner(left,right);owner(right,left);hostile(left,false);hostile(right,false);
        SealedMobData.setOwner(left,a);
        for(ItemStack tool:OwnedTamingGameTests.tools()) h.assertTrue(OwnedTamingGameTests.use(tool,a,left)==InteractionResult.PASS && tool.getCount()==4,"Cycle fell back to old seal owner");
        left.discard();right.discard();
        Mob unknown=create(h,"goety:zombie_servant");UUID unidentified=UUID.randomUUID();
        owned().getMethod("setOwnerId",UUID.class).invoke(unknown,unidentified);SealedMobData.setOwner(unknown,a);
        for(ItemStack tool:OwnedTamingGameTests.tools()) h.assertTrue(OwnedTamingGameTests.use(tool,a,unknown)==InteractionResult.PASS && tool.getCount()==4
                && unidentified.equals(GoetyOwnershipCompat.directOwner(unknown)),"Unknown owner was claimed for free");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeForeignAndOrdinaryTamingPermissions(GameTestHelper h) throws Exception {
        ServerPlayer a=actor(h),b=actor(h);
        for(ItemStack tool:OwnedTamingGameTests.tools()) {
            Mob foreign=GoetyRingAndFriendGameTests.nativePet(h,"goety:zombie_servant",a);
            h.assertTrue(OwnedTamingGameTests.use(tool,b,foreign)==InteractionResult.PASS && tool.getCount()==4,"Foreign native servant tamed in survival");
            b.getAbilities().instabuild=true;
            h.assertTrue(OwnedTamingGameTests.use(tool,b,foreign)==InteractionResult.SUCCESS && b.getUUID().equals(GoetyOwnershipCompat.directOwner(foreign)),"Creative explicit reassignment lost native owner");
            b.getAbilities().instabuild=false;foreign.discard();
        }
        b.setHealth(20);
        Mob wild=create(h,"goety:zombie_servant");wild.setHealth(1);h.getLevel().addFreshEntity(wild);
        ItemStack royal=OwnedTamingGameTests.tools()[1];
        h.assertTrue(OwnedTamingGameTests.use(royal,b,wild)==InteractionResult.SUCCESS && royal.getCount()==3,"Ordinary native taming was treated as free sync");
        h.assertTrue(b.getUUID().equals(GoetyOwnershipCompat.directOwner(wild)),"Ordinary successful native taming did not bind owner");
        wild.discard();h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void ownedApostleConvertsWithEitherSeal(GameTestHelper h) throws Exception {
        ServerPlayer p=actor(h);
        int index=0;
        for(ItemStack tool:OwnedTamingGameTests.tools()) {
            Mob original=create(h,"goety:apostle"); original.setCustomName(Component.literal("OwnedSync"+(index++)));
            SealedMobData.setOwner(original,p); original.setHealth(original.getMaxHealth());h.getLevel().addFreshEntity(original);
            h.assertTrue(OwnedTamingGameTests.use(tool,p,original)==InteractionResult.SUCCESS && tool.getCount()==4,"Owned apostle hit boss restriction/probability/consumption");
            h.assertTrue(original.isRemoved(),"Owned apostle did not convert");
            ResourceLocation expected=new ResourceLocation("goetyawaken","apostle_servant");
            List<Mob> matches=h.getLevel().getEntitiesOfClass(Mob.class,original.getBoundingBox().inflate(4),
                    mob->expected.equals(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType())) && original.getCustomName().equals(mob.getCustomName()));
            h.assertTrue(matches.size()==1,"Duplicate or missing owned apostle servant");
            Mob converted=matches.get(0);sync(h,p,converted);
            h.assertTrue(p.getUUID().equals(GoetyOwnershipCompat.directOwner(converted)),"Converted owner differs");
            converted.discard();
        }
        h.succeed();
    }
}
