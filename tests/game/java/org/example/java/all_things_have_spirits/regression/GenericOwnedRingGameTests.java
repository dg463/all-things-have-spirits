package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;

/** Registered test creature for the standard Ownable contract; not an actual external mod. */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class GenericOwnedRingGameTests {
    @Mod.EventBusSubscriber(modid="all_things_have_spirits",bus=Mod.EventBusSubscriber.Bus.MOD)
    public static final class Types {
        static final ResourceLocation ID=new ResourceLocation("all_things_have_spirits","ring_owned_fixture");
        static EntityType<OwnedPig> TYPE;
        @SubscribeEvent public static void register(RegisterEvent event) {
            event.register(ForgeRegistries.Keys.ENTITY_TYPES,ID,()->{
                TYPE=EntityType.Builder.of(OwnedPig::new,MobCategory.CREATURE)
                        .sized(0.9F,0.9F).build(ID.toString());
                return TYPE;
            });
        }
        @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
            event.put(TYPE,Pig.createAttributes().build());
        }
    }
    public static final class OwnedPig extends Pig implements OwnableEntity {
        UUID nativeOwner;
        OwnedPig(EntityType<? extends Pig> type,Level level){super(type,level);}
        @Override public UUID getOwnerUUID(){return nativeOwner;}
        @Override public LivingEntity getOwner(){return null;}
        @Override public void addAdditionalSaveData(CompoundTag tag){
            super.addAdditionalSaveData(tag);if(nativeOwner!=null)tag.putUUID("FixtureNativeOwner",nativeOwner);
        }
        @Override public void readAdditionalSaveData(CompoundTag tag){
            super.readAdditionalSaveData(tag);nativeOwner=tag.hasUUID("FixtureNativeOwner")?tag.getUUID("FixtureNativeOwner"):null;
        }
    }
    static ServerPlayer actor(GameTestHelper h) {
        UUID id=UUID.randomUUID();
        ServerPlayer p=new ServerPlayer(h.getLevel().getServer(),h.getLevel(),new GameProfile(id,"Ring"+id.toString().substring(0,8)));
        p.connection=new ServerGamePacketListenerImpl(h.getLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),p);
        BlockPos pos=h.absolutePos(new BlockPos(12,2,12));p.moveTo(pos.getX()+0.5,pos.getY(),pos.getZ()+0.5,0,0);return p;
    }
    private static OwnedPig mob(GameTestHelper h,UUID owner){
        OwnedPig pig=Types.TYPE.create(h.getLevel());pig.nativeOwner=owner;
        BlockPos p=h.absolutePos(new BlockPos(12,2,15));pig.moveTo(p.getX()+0.5,p.getY(),p.getZ()+0.5,0,0);
        h.getLevel().addFreshEntity(pig);return pig;
    }
    private static AllSoulsRingItem ring(){return (AllSoulsRingItem)All_things_have_spirits.ALL_SOULS_RING.get();}
    private static ItemStack stack(){return new ItemStack(All_things_have_spirits.ALL_SOULS_RING.get());}

    @GameTest(template="empty",timeoutTicks=100)
    public static void unsealedOwnableRingRoundTrip(GameTestHelper h){
        ServerPlayer owner=actor(h),holder=actor(h);OwnedPig pig=mob(h,owner.getUUID());
        h.assertFalse(SealedMobData.isSealed(pig),"Fixture was already sealed");
        ItemStack s=stack();UUID original=pig.getUUID();
        h.assertTrue(ring().capture(owner,s,pig) && pig.isRemoved() && AllSoulsRingItem.count(s)==1,"Unsealed Ownable capture failed");
        h.runAfterDelay(2,()->{
            ring().releaseSelected(holder,s);
            OwnedPig restored=(OwnedPig)h.getLevel().getEntity(original);
            h.assertTrue(AllSoulsRingItem.count(s)==0 && restored!=null,"Ownable release failed");
            h.assertTrue(owner.getUUID().equals(restored.nativeOwner),"Native owner not retained in NBT");
            h.assertFalse(SealedMobData.isSealed(restored),"Ring forced a seal on Ownable creature");
            ItemStack wrong=stack();ring().capture(holder,wrong,restored);
            h.assertTrue(AllSoulsRingItem.count(wrong)==0 && !restored.isRemoved(),"Holder hijacked original owner");
            restored.discard();h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void genericRingOwnerAndConflictGuards(GameTestHelper h){
        ServerPlayer owner=actor(h),other=actor(h);OwnedPig pig=mob(h,owner.getUUID());ItemStack s=stack();
        ring().capture(other,s,pig);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !pig.isRemoved(),"Wrong owner captured unsealed Ownable");
        SealedMobData.setOwner(pig,other);
        ring().capture(owner,s,pig);ring().capture(other,s,pig);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !pig.isRemoved(),"Conflicting seal bypassed native authority");
        pig.discard();OwnedPig unowned=mob(h,null);ring().capture(owner,s,unowned);
        h.assertTrue(AllSoulsRingItem.count(s)==0 && !unowned.isRemoved(),"Unowned creature was captured");
        unowned.discard();h.succeed();
    }

    /** The item left-click hook must work without Goety too. */
    @GameTest(template="empty",timeoutTicks=100)
    public static void itemLeftClickEntryCapturesVanillaPet(GameTestHelper h){
        ServerPlayer owner=actor(h);
        net.minecraft.world.entity.animal.Wolf wolf=(net.minecraft.world.entity.animal.Wolf)EntityType.WOLF.create(h.getLevel());
        h.assertTrue(wolf!=null,"Could not create wolf");
        wolf.setTame(true);wolf.setOwnerUUID(owner.getUUID());
        BlockPos p=h.absolutePos(new BlockPos(12,2,15));wolf.moveTo(p.getX()+0.5,p.getY(),p.getZ()+0.5,0,0);
        h.assertTrue(h.getLevel().addFreshEntity(wolf),"Could not insert wolf");
        ItemStack s=stack();float health=wolf.getHealth();
        h.assertTrue(ring().onLeftClickEntity(s,owner,wolf),"Item left-click entry did not handle tamed wolf");
        h.assertTrue(AllSoulsRingItem.count(s)==1 && wolf.isRemoved() && wolf.getHealth()==health,"Tamed wolf capture through item hook failed");
        h.succeed();
    }
}
