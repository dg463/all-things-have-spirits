package org.example.java.all_things_have_spirits.regression;

import org.example.java.all_things_have_spirits.Config;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;
import org.example.java.all_things_have_spirits.event.TamingContractSealEvents;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

/** Real Goety entities; mock players do not perform actual networking or client GUI actions. */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GoetyRingAndFriendGameTests {
    private static Class<?> owned() throws Exception { return Class.forName("com.Polarice3.Goety.api.entities.IOwned"); }
    private static Class<?> servant() throws Exception { return Class.forName("com.Polarice3.Goety.api.entities.ally.IServant"); }

    private static net.minecraft.server.players.GameProfileCache profiles(GameTestHelper h) {
        net.minecraft.server.MinecraftServer server = h.getLevel().getServer();
        if (server.getProfileCache() != null) {
            return server.getProfileCache();
        }
        try {
            // GameTestServer supplies Services with a null cache. Use a local test cache;
            // UUID reads never call the profile repository or perform network authentication.
            Field field = net.minecraft.server.MinecraftServer.class.getDeclaredField("services");
            field.setAccessible(true);
            net.minecraft.server.Services old = (net.minecraft.server.Services) field.get(server);
            net.minecraft.server.players.GameProfileCache cache = new net.minecraft.server.players.GameProfileCache(
                    old.profileRepository(), new java.io.File("servant-test-usercache.json"));
            field.set(server, new net.minecraft.server.Services(old.sessionService(), old.servicesKeySet(),
                    old.profileRepository(), cache));
            return cache;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot prepare GameTest player cache", ex);
        }
    }

    static ServerPlayer actor(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        GameProfile profile = new GameProfile(id, "Test" + id.toString().substring(0, 8));
        profiles(h).add(profile);
        ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), profile);
        player.connection = new ServerGamePacketListenerImpl(h.getLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), player);
        BlockPos p = h.absolutePos(new BlockPos(12, 2, 12));
        player.moveTo(p.getX()+0.5, p.getY(), p.getZ()+0.5, 0, 0);
        return player;
    }

    static Mob create(GameTestHelper h, String name, int x, int z) {
        ResourceLocation id = new ResourceLocation(name);
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(id), "Missing actual entity " + name);
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
        h.assertTrue(id.equals(ForgeRegistries.ENTITY_TYPES.getKey(type)), "Defaulted registry lookup " + name);
        Mob mob = (Mob) type.create(h.getLevel());
        BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(p.getX()+0.5, p.getY(), p.getZ()+0.5, 0, 0);
        return mob;
    }

    static Mob nativePet(GameTestHelper h, String name, ServerPlayer owner) throws Exception {
        Mob mob = create(h, name, 12, 15);
        owned().getMethod("setTrueOwner", net.minecraft.world.entity.LivingEntity.class).invoke(mob, owner);
        owned().getMethod("setHostile", boolean.class).invoke(mob, false);
        owned().getMethod("setNatural", boolean.class).invoke(mob, false);
        h.getLevel().addFreshEntity(mob);
        h.assertTrue(GoetyOwnershipCompat.isFriendlyServant(mob), "Native player servant not recognized");
        h.assertFalse(SealedMobData.isSealed(mob), "Native servant was automatically given a second seal owner");
        return mob;
    }

    private static AllSoulsRingItem ring() { return (AllSoulsRingItem) All_things_have_spirits.ALL_SOULS_RING.get(); }
    private static ItemStack stack() { return new ItemStack(All_things_have_spirits.ALL_SOULS_RING.get()); }
    private static CompoundTag snapshot(Mob mob) {
        CompoundTag tag = new CompoundTag(); mob.saveWithoutId(tag);
        tag.putString("id", ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()).toString());
        return tag;
    }
    private static AllSoulsRingItem.StoredPet entry(Mob mob, CompoundTag data) {
        return new AllSoulsRingItem.StoredPet(UUID.randomUUID(), ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()), "Fixture", data);
    }

    private static void roundTrip(GameTestHelper h, String type) throws Exception {
        ServerPlayer owner = actor(h), holder = actor(h);
        Mob mob = nativePet(h, type, owner);
        servant().getMethod("setStaying", boolean.class).invoke(mob, true);
        servant().getMethod("setWandering", boolean.class).invoke(mob, false);
        owned().getMethod("setLimitedLife", int.class).invoke(mob, 1200);
        mob.setCustomName(Component.literal("Native Ring Test"));
        mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
        mob.setHealth(mob.getMaxHealth() * 0.5F);
        UUID original = mob.getUUID();
        ItemStack ringStack = stack();
        h.assertTrue(ring().capture(owner, ringStack, mob), "Native servant capture not handled");
        h.assertTrue(mob.isRemoved() && AllSoulsRingItem.count(ringStack)==1, "Capture not atomic");
        h.assertTrue(owner.getUUID().equals(AllSoulsRingItem.getStored(ringStack).get(0).data().getUUID("Owner")), "Native owner not saved");
        h.runAfterDelay(2, () -> {
            try {
                ring().releaseSelected(holder, ringStack); // transferring the ring must not transfer the servant
                h.assertTrue(AllSoulsRingItem.count(ringStack)==0, "Release failed");
                Mob restored = (Mob) h.getLevel().getEntity(original);
                h.assertTrue(restored!=null && restored.isAlive(), "Restored UUID/entity missing");
                h.assertTrue(type.equals(ForgeRegistries.ENTITY_TYPES.getKey(restored.getType()).toString()), "Type changed");
                h.assertTrue(owner.getUUID().equals(GoetyOwnershipCompat.directOwner(restored)), "Ring holder hijacked native owner");
                h.assertTrue(GoetyOwnershipCompat.isOwnedBy(restored, owner) && !GoetyOwnershipCompat.isOwnedBy(restored, holder), "Capture permissions changed after release");
                h.assertFalse(SealedMobData.isSealed(restored), "Release forced a seal onto the native servant");
                h.assertTrue((Boolean) servant().getMethod("isStaying").invoke(restored), "Native staying mode lost");
                h.assertFalse((Boolean) servant().getMethod("isWandering").invoke(restored), "Native wandering mode changed");
                h.assertTrue((Boolean) owned().getMethod("hasLifespan").invoke(restored), "Native lifespan flag changed");
                h.assertTrue((Integer) owned().getMethod("getLifespan").invoke(restored)==1200, "Native lifespan was rewritten");
                h.assertTrue(restored.getCustomName().getString().equals("Native Ring Test"), "Name lost");
                h.assertTrue(restored.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND).is(Items.IRON_SWORD), "Equipment lost");
                ItemStack otherRing = stack();
                ring().capture(holder, otherRing, restored);
                h.assertTrue(AllSoulsRingItem.count(otherRing)==0 && !restored.isRemoved(), "Other holder captured A's servant");
                restored.discard(); h.succeed();
            } catch (Exception ex) { throw new RuntimeException(ex); }
        });
    }

    @GameTest(template="empty", timeoutTicks=100)
    public static void nativeZombieRingRoundTrip(GameTestHelper h) throws Exception { roundTrip(h, "goety:zombie_servant"); }

    @GameTest(template="empty", timeoutTicks=100)
    public static void nativeApostleRingRoundTrip(GameTestHelper h) throws Exception { roundTrip(h, "goetyawaken:apostle_servant"); }

    @GameTest(template="empty", timeoutTicks=100)
    public static void ringPermissionsAndFailureRetention(GameTestHelper h) throws Exception {
        ServerPlayer owner=actor(h), stranger=actor(h);
        Mob mob=nativePet(h,"goety:zombie_servant",owner);
        ItemStack empty=stack();
        ring().capture(stranger,empty,mob);
        h.assertTrue(AllSoulsRingItem.count(empty)==0 && !mob.isRemoved(),"Wrong owner captured native servant");
        CompoundTag data=snapshot(mob);
        List<AllSoulsRingItem.StoredPet> full=new ArrayList<>();
        for(int i=0;i<Config.allSoulsRingCapacity;i++) full.add(entry(mob,data));
        ItemStack filled=stack(); AllSoulsRingItem.setStored(filled,full);
        ring().capture(owner,filled,mob);
        h.assertTrue(AllSoulsRingItem.count(filled)==10 && !mob.isRemoved(),"Full ring removed entity");
        Mob passenger=create(h,"minecraft:pig",12,15); h.getLevel().addFreshEntity(passenger);
        passenger.startRiding(mob,true);
        ring().capture(owner,empty,mob);
        h.assertTrue(AllSoulsRingItem.count(empty)==0 && !mob.isRemoved() && passenger.getVehicle()==mob,"Passenger tree was copied/removed");
        passenger.stopRiding(); passenger.discard();
        Mob dead=create(h,"goety:zombie_servant",12,15);
        owned().getMethod("setTrueOwner",net.minecraft.world.entity.LivingEntity.class).invoke(dead,owner);
        dead.setHealth(0);
        h.assertFalse(ring().capture(owner,empty,dead),"Dead servant captured");
        h.assertTrue(AllSoulsRingItem.count(empty)==0,"Dead entry added");
        // A known UUID already in the world makes insertion fail: the ring entry must stay.
        ItemStack duplicate=stack(); AllSoulsRingItem.setStored(duplicate,List.of(entry(mob,data)));
        ring().releaseSelected(owner,duplicate);
        h.assertTrue(AllSoulsRingItem.count(duplicate)==1 && !mob.isRemoved(),"Failed insertion lost record/original");
        CompoundTag bad=data.copy(); bad.putString("id","missing_mod:removed_entity");
        ItemStack invalid=stack(); AllSoulsRingItem.setStored(invalid,List.of(entry(mob,bad)));
        ring().releaseSelected(owner,invalid);
        h.assertTrue(AllSoulsRingItem.count(invalid)==1,"Missing type consumed record");
        CompoundTag withPassengers=data.copy(); ListTag passengers=new ListTag(); passengers.add(snapshot(create(h,"minecraft:pig",12,15)));
        withPassengers.put("Passengers",passengers);
        ItemStack oldTree=stack(); AllSoulsRingItem.setStored(oldTree,List.of(entry(mob,withPassengers)));
        ring().releaseSelected(owner,oldTree);
        h.assertTrue(AllSoulsRingItem.count(oldTree)==1,"Old passenger tree was unsafely released");
        mob.discard();
        // Every candidate used by findSafeSpot lies inside this solid volume.
        for(int x=7;x<=18;x++) for(int z=7;z<=18;z++) for(int y=0;y<=9;y++)
            h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,y,z)),Blocks.STONE.defaultBlockState());
        ItemStack blocked=stack(); AllSoulsRingItem.setStored(blocked,List.of(entry(mob,data)));
        ring().releaseSelected(owner,blocked);
        h.assertTrue(AllSoulsRingItem.count(blocked)==1,"No-space release lost record");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=100)
    public static void friendlyTargetsDamageAndPlayerAttribution(GameTestHelper h) throws Exception {
        ServerPlayer a=actor(h), b=actor(h);
        Mob pet=create(h,"minecraft:zombie",14,15); SealedMobData.setOwner(pet,b); h.getLevel().addFreshEntity(pet);
        Mob nativeMob=nativePet(h,"goety:zombie_servant",a);
        h.assertFalse(SealedMobData.isSealed(nativeMob),"Nearby sealed pet overwrote native authority");
        h.assertTrue(SealedMobData.isFriendly(pet,nativeMob) && SealedMobData.isFriendly(nativeMob,pet),"Friendship not symmetric");
        pet.setTarget(nativeMob); nativeMob.setTarget(pet);
        h.assertTrue(pet.getTarget()==null && nativeMob.getTarget()==null,"Friends targeted each other");
        float petHealth=pet.getHealth(), nativeHealth=nativeMob.getHealth();
        pet.hurt(pet.damageSources().mobAttack(nativeMob),6); nativeMob.hurt(nativeMob.damageSources().mobAttack(pet),6);
        h.assertTrue(pet.getHealth()==petHealth && nativeMob.getHealth()==nativeHealth,"Friendly melee damage occurred");
        Arrow nativeArrow=new Arrow(h.getLevel(),nativeMob);
        LivingAttackEvent shot=new LivingAttackEvent(pet,pet.damageSources().arrow(nativeArrow,nativeMob),6);
        TamingContractSealEvents.onAttack(shot); h.assertTrue(shot.isCanceled(),"Native arrow hurt friend");
        LivingHurtEvent magic=new LivingHurtEvent(pet,pet.damageSources().mobAttack(nativeMob),6);
        TamingContractSealEvents.onFriendlyHurt(magic); h.assertTrue(magic.isCanceled(),"Magic hurt fallback not canceled");
        Arrow playerArrow=new Arrow(h.getLevel(),a);
        LivingAttackEvent rewritten=new LivingAttackEvent(pet,pet.damageSources().arrow(playerArrow,nativeMob),6);
        TamingContractSealEvents.onAttack(rewritten); h.assertFalse(rewritten.isCanceled(),"Player arrow misattributed to servant");
        LivingAttackEvent playerHit=new LivingAttackEvent(pet,pet.damageSources().playerAttack(a),6);
        TamingContractSealEvents.onAttack(playerHit); h.assertFalse(playerHit.isCanceled(),"Player attack blocked");
        LivingAttackEvent fall=new LivingAttackEvent(pet,pet.damageSources().fall(),6);
        TamingContractSealEvents.onAttack(fall); h.assertFalse(fall.isCanceled(),"Environment damage blocked");
        Mob wild=create(h,"minecraft:zombie",18,15); h.getLevel().addFreshEntity(wild);
        pet.setTarget(wild); h.assertTrue(pet.getTarget()==wild,"Enemy targeting disabled");
        float wildHealth=wild.getHealth(); wild.hurt(wild.damageSources().mobAttack(nativeMob),6);
        h.assertTrue(wild.getHealth()<wildHealth,"Native servant unable to damage enemy");
        pet.discard(); nativeMob.discard(); wild.discard(); h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=100)
    public static void nativeIdentityAndOwnerBoundaries(GameTestHelper h) throws Exception {
        ServerPlayer a=actor(h),b=actor(h); ItemStack s=stack();
        Mob mob=nativePet(h,"goety:zombie_servant",a);
        SealedMobData.setOwner(mob,a);
        h.assertTrue(GoetyOwnershipCompat.isFriendlyServant(mob),"Consistent native+seal not friendly");
        SealedMobData.setOwner(mob,b);
        h.assertFalse(SealedMobData.isTamedMob(mob),"Conflicting seal gave immunity");
        h.assertFalse(SealedMobData.isTamedOwner(mob,a)||SealedMobData.isTamedOwner(mob,b),"Conflicting dual owners accepted");
        ring().capture(a,s,mob); ring().capture(b,s,mob);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !mob.isRemoved(),"Conflict captured");
        SealedMobData.setOwner(mob,a); owned().getMethod("setHostile",boolean.class).invoke(mob,true);
        h.assertFalse(SealedMobData.isTamedMob(mob),"Hostile servant got immunity from old seal");
        owned().getMethod("setHostile",boolean.class).invoke(mob,false);
        owned().getMethod("setOwnerId",UUID.class).invoke(mob,new Object[]{null});
        h.assertFalse(SealedMobData.isTamedMob(mob),"Unowned servant got immunity from seal");
        mob.discard();
        Mob npc=create(h,"minecraft:zombie",12,15); h.getLevel().addFreshEntity(npc);
        Mob npcPet=create(h,"goety:zombie_servant",12,16);
        owned().getMethod("setTrueOwner",net.minecraft.world.entity.LivingEntity.class).invoke(npcPet,npc);
        owned().getMethod("setHostile",boolean.class).invoke(npcPet,false); h.getLevel().addFreshEntity(npcPet);
        h.assertFalse(SealedMobData.isTamedMob(npcPet),"Wild NPC servant classified as player pet");
        ring().capture(a,s,npcPet); h.assertTrue(AllSoulsRingItem.count(s)==0,"NPC servant captured");
        Mob cycle=create(h,"goety:zombie_servant",12,17); h.getLevel().addFreshEntity(cycle);
        owned().getMethod("setTrueOwner",net.minecraft.world.entity.LivingEntity.class).invoke(npcPet,cycle);
        owned().getMethod("setTrueOwner",net.minecraft.world.entity.LivingEntity.class).invoke(cycle,npcPet);
        owned().getMethod("setHostile",boolean.class).invoke(cycle,false);
        h.assertFalse(SealedMobData.isTamedMob(npcPet)||SealedMobData.isTamedMob(cycle),"Cyclic owner chain accepted");
        ring().capture(a,s,cycle); h.assertTrue(AllSoulsRingItem.count(s)==0,"Cyclic servant captured");
        npc.discard(); npcPet.discard(); cycle.discard();
        Mob offline=create(h,"goety:zombie_servant",12,15);
        UUID offlineId=UUID.randomUUID(); profiles(h).add(new GameProfile(offlineId,"Offline"+offlineId.toString().substring(0,6)));
        owned().getMethod("setOwnerId",UUID.class).invoke(offline,offlineId);
        owned().getMethod("setHostile",boolean.class).invoke(offline,false);
        h.assertTrue(GoetyOwnershipCompat.isFriendlyServant(offline),"Known offline player lost friendship");
        owned().getMethod("setOwnerId",UUID.class).invoke(offline,UUID.randomUUID());
        h.assertFalse(GoetyOwnershipCompat.isFriendlyServant(offline),"Unknown arbitrary UUID recognized as player");
        h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=100)
    public static void oldRevengeAndWardenBrainCleanup(GameTestHelper h) throws Exception {
        ServerPlayer owner=actor(h);
        Mob nativeMob=nativePet(h,"goety:zombie_servant",owner);
        Mob pet=create(h,"minecraft:zombie",14,15); SealedMobData.setOwner(pet,owner); h.getLevel().addFreshEntity(pet);
        Field target=Mob.class.getDeclaredField("target"); target.setAccessible(true);
        target.set(nativeMob,pet); nativeMob.setLastHurtByMob(pet); nativeMob.setNoAi(true);
        nativeMob.tick();
        h.assertTrue(nativeMob.getTarget()==null && nativeMob.getLastHurtByMob()==null,"Old native aggression survived tick");
        target.set(pet,nativeMob); pet.setLastHurtByMob(nativeMob); pet.setNoAi(true); pet.tick();
        h.assertTrue(pet.getTarget()==null && pet.getLastHurtByMob()==null,"Old sealed aggression survived tick");
        Warden warden=(Warden) create(h,"minecraft:warden",16,15); SealedMobData.setOwner(warden,owner); warden.setNoAi(true);
        warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET,nativeMob); h.getLevel().addFreshEntity(warden);
        warden.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET,nativeMob); warden.tick();
        h.assertTrue(warden.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty(),"Warden Brain friend target survived");
        nativeMob.discard(); pet.discard(); warden.discard(); h.succeed();
    }

    @GameTest(template="empty", timeoutTicks=100)
    public static void vanillaHorseAndLeashRingRegression(GameTestHelper h) {
        ServerPlayer owner=actor(h); Horse horse=(Horse) create(h,"minecraft:horse",12,15);
        horse.setTamed(true); horse.setOwnerUUID(owner.getUUID()); h.getLevel().addFreshEntity(horse);
        horse.setLeashedTo(owner,false);
        UUID original=horse.getUUID(); ItemStack s=stack();
        h.assertTrue(ring().capture(owner,s,horse),"Vanilla tamed horse not capturable");
        h.assertTrue(AllSoulsRingItem.count(s)==1 && horse.isRemoved(),"Horse capture failed");
        h.assertFalse(AllSoulsRingItem.getStored(s).get(0).data().contains("Leash"),"Dropped leash retained in NBT");
        h.runAfterDelay(2,()->{
            ring().releaseSelected(owner,s);
            Horse restored=(Horse) h.getLevel().getEntity(original);
            h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null,"Horse release failed");
            h.assertTrue(restored.isTamed() && owner.getUUID().equals(restored.getOwnerUUID()),"Vanilla horse owner lost");
            h.assertFalse(restored.isLeashed(),"Old leash reattached");
            restored.discard(); h.succeed();
        });
    }
}
