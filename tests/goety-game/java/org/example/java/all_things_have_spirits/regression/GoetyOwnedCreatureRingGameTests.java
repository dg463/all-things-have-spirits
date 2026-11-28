package org.example.java.all_things_have_spirits.regression;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GoetyOwnedCreatureRingGameTests {
    /** Native UUID lookup must see a real ServerPlayer; Goety's join event casts to that type. */
    private static Player worldPlayer(GameTestHelper h,ServerPlayer actor){
        h.assertTrue(h.getLevel().addFreshEntity(actor),"Could not insert lookup ServerPlayer");
        h.assertTrue(h.getLevel().getEntity(actor.getUUID())==actor,"Native UUID lookup cannot see owner");
        return actor;
    }
    private static Mob bat(GameTestHelper h,LivingEntity owner) throws Exception {
        Mob mob=GoetyRingAndFriendGameTests.create(h,"goety:vampire_bat",12,15);
        Class.forName("com.Polarice3.Goety.api.entities.IOwned").getMethod("setTrueOwner",LivingEntity.class).invoke(mob,owner);
        h.getLevel().addFreshEntity(mob);return mob;
    }
    private static AllSoulsRingItem ring(){return (AllSoulsRingItem)All_things_have_spirits.ALL_SOULS_RING.get();}
    private static ItemStack stack(){return new ItemStack(All_things_have_spirits.ALL_SOULS_RING.get());}

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeVampireBatRingRoundTrip(GameTestHelper h) throws Exception {
        ServerPlayer owner=GenericOwnedRingGameTests.actor(h),holder=GenericOwnedRingGameTests.actor(h);
        Player lookup=worldPlayer(h,owner);Mob bat=bat(h,lookup);
        h.assertTrue(GoetyOwnershipCompat.isNativeOwnedMob(bat) && !GoetyOwnershipCompat.isNativeServant(bat),"Not the non-IServant native case");
        h.assertTrue(GoetyOwnershipCompat.isOwnedMobBy(bat,owner),"Native Player ownership not recognized");
        h.assertFalse(SealedMobData.isSealed(bat),"Bat already had seal tag");
        UUID original=bat.getUUID();ItemStack s=stack();
        h.assertTrue(ring().capture(owner,s,bat) && bat.isRemoved() && AllSoulsRingItem.count(s)==1,"Native bat capture failed");
        h.runAfterDelay(2,()->{
            ring().releaseSelected(holder,s);Mob restored=(Mob)h.getLevel().getEntity(original);
            h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null,"Native bat release failed");
            h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(restored)),"Bat native owner changed");
            h.assertTrue(GoetyOwnershipCompat.isOwnedMobBy(restored,owner) && !GoetyOwnershipCompat.isOwnedMobBy(restored,holder),"Holder hijacked native bat");
            h.assertFalse(SealedMobData.isSealed(restored),"Ring forced a seal on native bat");
            restored.discard();lookup.discard();h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void vampireBatAuthorityAndEnemyGuards(GameTestHelper h) throws Exception {
        ServerPlayer owner=GenericOwnedRingGameTests.actor(h),other=GenericOwnedRingGameTests.actor(h);
        Player lookup=worldPlayer(h,owner);Mob mob=bat(h,lookup);ItemStack s=stack();
        ring().capture(other,s,mob);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !mob.isRemoved(),"Wrong player captured native bat");
        SealedMobData.setOwner(mob,other);
        ring().capture(owner,s,mob);ring().capture(other,s,mob);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !mob.isRemoved(),"Old seal conflict bypassed native owner");
        ItemStack tool=OwnedTamingGameTests.tools()[0];
        h.assertTrue(OwnedTamingGameTests.use(tool,other,mob)==net.minecraft.world.InteractionResult.PASS && tool.getCount()==4,"Old seal allowed wrong-player free sync");
        h.assertTrue(OwnedTamingGameTests.use(tool,owner,mob)==net.minecraft.world.InteractionResult.SUCCESS && tool.getCount()==4,"Actual owner could not repair bat seal conflict");
        h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(mob)),"Repair reassigned native owner");
        mob.discard();
        Mob npc=GoetyRingAndFriendGameTests.create(h,"minecraft:zombie",12,15);h.getLevel().addFreshEntity(npc);
        Mob enemy=bat(h,npc);ring().capture(owner,s,enemy);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !enemy.isRemoved(),"NPC/hostile bat was captured");
        enemy.discard();npc.discard();
        Mob unowned=GoetyRingAndFriendGameTests.create(h,"goety:vampire_bat",12,15);h.getLevel().addFreshEntity(unowned);
        ring().capture(owner,s,unowned);h.assertTrue(AllSoulsRingItem.count(s)==0 && !unowned.isRemoved(),"Unowned bat captured");
        unowned.discard();lookup.discard();h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeBlackWolfAnimalRingRoundTrip(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h),holder=GoetyRingAndFriendGameTests.actor(h);
        Mob wolf=GoetyRingAndFriendGameTests.nativePet(h,"goety:black_wolf",owner);
        Class<?> animal=Class.forName("com.Polarice3.Goety.common.entities.ally.AnimalSummon");
        Class<?> owned=Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        Class<?> servant=Class.forName("com.Polarice3.Goety.api.entities.ally.IServant");
        Class<?> blackWolf=Class.forName("com.Polarice3.Goety.common.entities.ally.BlackWolf");
        h.assertTrue(animal.isInstance(wolf) && blackWolf.isInstance(wolf),"Not actual native animal black wolf");
        animal.getMethod("setAge",int.class).invoke(wolf,-12345);
        owned.getMethod("setNatural",boolean.class).invoke(wolf,true);
        owned.getMethod("setLimitedLife",int.class).invoke(wolf,1200);
        servant.getMethod("setStaying",boolean.class).invoke(wolf,true);
        servant.getMethod("setWandering",boolean.class).invoke(wolf,false);
        servant.getMethod("setUpgraded",boolean.class).invoke(wolf,true);
        blackWolf.getField("isSitting").setBoolean(wolf,true);
        wolf.setCustomName(Component.literal("Native Black Wolf Ring Test"));
        wolf.setHealth(wolf.getMaxHealth()*0.5F);
        float health=wolf.getHealth();UUID original=wolf.getUUID();ItemStack s=stack();
        CompoundTag expected=new CompoundTag();wolf.saveWithoutId(expected);
        expected.putString("id","goety:black_wolf");expected.putBoolean("isHostile",false);
        h.assertTrue(ring().capture(owner,s,wolf) && wolf.isRemoved() && AllSoulsRingItem.count(s)==1,"Black wolf capture not atomic");
        CompoundTag stored=AllSoulsRingItem.getStored(s).get(0).data();
        h.assertTrue(expected.equals(stored),"Black wolf complete native NBT was not stored");
        h.assertTrue(stored.getInt("Age")==-12345 && stored.getUUID("Owner").equals(owner.getUUID()) && stored.getBoolean("Sitting"),"Native age/owner/sitting not saved");
        h.runAfterDelay(2,()->{
            try {
                ring().releaseSelected(holder,s);Mob restored=(Mob)h.getLevel().getEntity(original);
                h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null && restored.isAlive(),"Black wolf release lost entry or UUID");
                h.assertTrue("goety:black_wolf".equals(ForgeRegistries.ENTITY_TYPES.getKey(restored.getType()).toString()),"Native black wolf type changed");
                // BlackWolf overrides isBaby() to always return false, even with a negative age.
                h.assertTrue((Integer)animal.getMethod("getAge").invoke(restored)==-12345 && !restored.isBaby(),"Native age or black wolf baby policy changed");
                h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(restored)) && GoetyOwnershipCompat.isOwnedMobBy(restored,owner) && !GoetyOwnershipCompat.isOwnedMobBy(restored,holder),"Holder hijacked animal owner");
                h.assertTrue((Boolean)owned.getMethod("isNatural").invoke(restored) && !(Boolean)owned.getMethod("isHostile").invoke(restored),"Natural/hostile state rewritten");
                h.assertTrue((Boolean)owned.getMethod("hasLifespan").invoke(restored) && (Integer)owned.getMethod("getLifespan").invoke(restored)==1200,"Animal lifespan rewritten");
                h.assertTrue((Boolean)servant.getMethod("isStaying").invoke(restored) && !(Boolean)servant.getMethod("isWandering").invoke(restored) && (Boolean)servant.getMethod("isUpgraded").invoke(restored),"Animal stance/upgrade lost");
                h.assertTrue((Boolean)blackWolf.getMethod("isSitting").invoke(restored),"Native sitting lost");
                h.assertTrue(restored.getCustomName()!=null && "Native Black Wolf Ring Test".equals(restored.getCustomName().getString()) && restored.getHealth()==health,"Animal name/health lost");
                h.assertFalse(SealedMobData.isSealed(restored),"Ring forced a second seal onto native animal");
                ItemStack wrong=stack();ring().capture(holder,wrong,restored);
                h.assertTrue(AllSoulsRingItem.count(wrong)==0 && !restored.isRemoved(),"Other holder captured native animal");
                restored.discard();h.succeed();
            } catch(Exception ex){throw new RuntimeException(ex);}
        });
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeAnimalRingAttackEntryOwnerAndStranger(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h),other=GoetyRingAndFriendGameTests.actor(h);
        worldPlayer(h,owner);
        Mob wolf=GoetyRingAndFriendGameTests.nativePet(h,"goety:black_wolf",owner);
        ItemStack ownRing=stack(),otherRing=stack();float health=wolf.getHealth();
        other.setItemSlot(EquipmentSlot.MAINHAND,otherRing);
        other.attack(wolf);
        h.assertTrue(AllSoulsRingItem.count(otherRing)==0 && !wolf.isRemoved() && wolf.getHealth()==health,"Stranger attack captured or damaged native animal");
        h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(wolf)),"Rejected attack reassigned native owner");
        owner.setItemSlot(EquipmentSlot.MAINHAND,ownRing);
        owner.attack(wolf);
        h.assertTrue(AllSoulsRingItem.count(ownRing)==1 && wolf.isRemoved() && AllSoulsRingItem.count(otherRing)==0,"Owner attack entry did not atomically capture");
        CompoundTag saved=AllSoulsRingItem.getStored(ownRing).get(0).data();
        h.assertTrue(saved.getUUID("Owner").equals(owner.getUUID()) && saved.getFloat("Health")==health,"Attack entry changed native owner or applied damage");
        owner.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);other.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);h.succeed();
    }

    /** Same condition, same item hook: the tesseract accepts, so the ring must accept too. */
    @GameTest(template="empty",timeoutTicks=100)
    public static void tesseractParityForNativeServants(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h);
        worldPlayer(h,owner);
        Item tesseract=ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety","esoteric_tesseract"));
        h.assertTrue(tesseract!=null,"Actual tesseract item missing");
        for(String name:new String[]{"goety:zombie_servant","goety:black_wolf","goetyawaken:apostle_servant"}){
            Mob viaBox=GoetyRingAndFriendGameTests.nativePet(h,name,owner);
            h.assertTrue(tesseract.onLeftClickEntity(new ItemStack(tesseract),owner,viaBox) && viaBox.isRemoved(),"Tesseract rejected "+name);
            Mob viaRing=GoetyRingAndFriendGameTests.nativePet(h,name,owner);
            ItemStack ringStack=stack();
            h.assertTrue(ring().onLeftClickEntity(ringStack,owner,viaRing) && viaRing.isRemoved(),"Ring rejected the same condition as the tesseract: "+name);
            h.assertTrue(AllSoulsRingItem.count(ringStack)==1,"Ring did not store "+name);
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void hostileFlaggedOwnedServantStillCapturable(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h),holder=GoetyRingAndFriendGameTests.actor(h);
        worldPlayer(h,owner);
        Class<?> owned=Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        Mob mob=GoetyRingAndFriendGameTests.create(h,"goety:zombie_servant",12,15);
        owned.getMethod("setTrueOwner",LivingEntity.class).invoke(mob,owner);
        owned.getMethod("setHostile",boolean.class).invoke(mob,true);
        mob.setNoAi(true);
        h.assertTrue(h.getLevel().addFreshEntity(mob),"Could not insert hostile-flagged servant");
        h.assertFalse(GoetyOwnershipCompat.isFriendlyServant(mob),"Fixture is not actually hostile-flagged");
        h.assertTrue(GoetyOwnershipCompat.isRingOwner(mob,owner) && !GoetyOwnershipCompat.isRingOwner(mob,holder),"Ring authority still follows the combat hostile flag");
        UUID original=mob.getUUID();ItemStack s=stack();owner.setItemSlot(EquipmentSlot.MAINHAND,s);
        float health=mob.getHealth();
        owner.attack(mob);
        h.assertTrue(AllSoulsRingItem.count(s)==1 && mob.isRemoved(),"Hostile-flagged own servant was not captured");
        h.assertTrue(mob.getHealth()==health,"Capture damaged the servant");
        h.assertTrue(mob.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK,"Ring dismissed the servant instead of unloading");
        h.runAfterDelay(2,()->{
            try {
                ring().releaseSelected(holder,s);Mob restored=(Mob)h.getLevel().getEntity(original);
                h.assertTrue(restored!=null && AllSoulsRingItem.count(s)==0,"Hostile-flagged servant release failed");
                h.assertTrue((Boolean)owned.getMethod("isHostile").invoke(restored),"Ring rewrote the native hostile flag");
                h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(restored)),"Ring changed native owner on release");
                restored.discard();h.succeed();
            } catch(Exception ex){throw new RuntimeException(ex);}
        });
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void ringAttackPacketPath(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h);
        worldPlayer(h,owner);
        Mob mob=GoetyRingAndFriendGameTests.nativePet(h,"goety:zombie_servant",owner);
        mob.moveTo(owner.getX(),owner.getY(),owner.getZ()+2.0D,0.0F,0.0F);
        ItemStack s=stack();owner.setItemSlot(EquipmentSlot.MAINHAND,s);
        h.assertTrue(owner.connection!=null,"Mock connection missing");
        owner.connection.handleInteract(ServerboundInteractPacket.createAttackPacket(mob,false));
        h.assertTrue(AllSoulsRingItem.count(s)==1 && mob.isRemoved(),"Real attack packet did not capture the servant");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void nativeNecromancerRingKeepsChildOwnerChain(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h),holder=GoetyRingAndFriendGameTests.actor(h);
        Class<?> owned=Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        Mob parent=GoetyRingAndFriendGameTests.nativePet(h,"goety:necromancer_servant",owner);
        parent.setNoAi(true);
        Mob child=GoetyRingAndFriendGameTests.create(h,"goety:zombie_servant",13,15);child.setNoAi(true);
        owned.getMethod("setTrueOwner",LivingEntity.class).invoke(child,parent);
        owned.getMethod("setHostile",boolean.class).invoke(child,false);
        owned.getMethod("setNatural",boolean.class).invoke(child,false);
        h.assertTrue(h.getLevel().addFreshEntity(child),"Could not insert actual child servant");
        owned.getMethod("setHasSummonCheck",int.class).invoke(parent,100);
        UUID parentId=parent.getUUID(),childId=child.getUUID();ItemStack s=stack();
        h.assertTrue((Boolean)owned.getMethod("hasSummons").invoke(parent),"Fixture does not exercise removal summon branch");
        h.assertTrue(parentId.equals(GoetyOwnershipCompat.directOwnedOwner(child)) && GoetyOwnershipCompat.isOwnedMobBy(child,owner),"Native parent/child chain invalid");
        h.assertTrue(ring().capture(owner,s,parent) && parent.isRemoved() && AllSoulsRingItem.count(s)==1,"Parent capture failed");
        h.assertTrue(h.getLevel().getEntity(childId)==child && !child.isRemoved(),"Parent capture removed world child");
        h.assertTrue(parentId.equals(GoetyOwnershipCompat.directOwnedOwner(child)),"Capturing parent reassigned child owner");
        h.assertTrue(parent.getRemovalReason()==net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK,"Ring dismissed rather than unloaded parent");
        h.runAfterDelay(2,()->{
            ring().releaseSelected(holder,s);Mob restored=(Mob)h.getLevel().getEntity(parentId);
            h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null && restored.isAlive(),"Parent release lost UUID");
            h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwnedOwner(restored)),"Holder hijacked parent owner");
            h.assertTrue(h.getLevel().getEntity(childId)==child && !child.isRemoved() && parentId.equals(GoetyOwnershipCompat.directOwnedOwner(child)),"Child OwnerUUID changed across storage");
            h.assertTrue(GoetyOwnershipCompat.isOwnedMobBy(child,owner) && !GoetyOwnershipCompat.isOwnedMobBy(child,holder),"Restored chain no longer belongs to original player");
            h.assertFalse(SealedMobData.isSealed(restored)||SealedMobData.isSealed(child),"Ring forced seal onto parent/child");
            child.discard();restored.discard();h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void tamedEnemyRingRetainsExplicitNonHostileState(GameTestHelper h) throws Exception {
        ServerPlayer owner=GoetyRingAndFriendGameTests.actor(h),holder=GoetyRingAndFriendGameTests.actor(h);
        Player lookup=worldPlayer(h,owner);
        Class<?> owned=Class.forName("com.Polarice3.Goety.api.entities.IOwned");
        Mob mob=GoetyRingAndFriendGameTests.create(h,"goety:damned",12,15);
        h.assertTrue(mob instanceof net.minecraft.world.entity.monster.Enemy && GoetyOwnershipCompat.isNativeOwnedMob(mob),"Not actual native Enemy case");
        owned.getMethod("setTrueOwner",LivingEntity.class).invoke(mob,lookup);
        owned.getMethod("setHostile",boolean.class).invoke(mob,false);
        mob.setNoAi(true);h.assertTrue(h.getLevel().addFreshEntity(mob),"Could not insert tamed Damned");
        h.assertTrue(GoetyOwnershipCompat.isOwnedMobBy(mob,owner),"Tamed Enemy owner not recognized");
        CompoundTag normal=new CompoundTag();mob.saveWithoutId(normal);
        h.assertFalse(normal.contains("isHostile"),"Fixture does not reproduce omitted false flag");
        ItemStack s=stack();UUID original=mob.getUUID();
        h.assertTrue(ring().capture(owner,s,mob) && mob.isRemoved() && AllSoulsRingItem.count(s)==1,"Tamed Enemy capture failed");
        CompoundTag stored=AllSoulsRingItem.getStored(s).get(0).data();
        h.assertTrue(stored.contains("isHostile") && !stored.getBoolean("isHostile"),"Ring omitted non-hostile state");
        h.runAfterDelay(2,()->{
            try {
                ring().releaseSelected(holder,s);Mob restored=(Mob)h.getLevel().getEntity(original);
                h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null,"Tamed Enemy release failed");
                h.assertFalse((Boolean)owned.getMethod("isHostile").invoke(restored),"Restoring Enemy type undid taming");
                h.assertTrue(GoetyOwnershipCompat.isOwnedMobBy(restored,owner) && !GoetyOwnershipCompat.isOwnedMobBy(restored,holder),"Release changed Enemy authority");
                h.assertFalse(SealedMobData.isSealed(restored),"Release forced seal onto Enemy");
                restored.discard();lookup.discard();h.succeed();
            } catch(Exception ex){throw new RuntimeException(ex);}
        });
    }
}
