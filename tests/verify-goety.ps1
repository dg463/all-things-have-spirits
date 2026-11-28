# Isolated control-flow regression: compiles the real compatibility class against API doubles.
# This is NOT a Minecraft/Goety integration test. No doubles are added to the mod jar.
param([string]$JavaHome = 'D:\JAVA')
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$out = Join-Path $root 'build\goety-regression'
New-Item -ItemType Directory -Force $out | Out-Null
$sources = @{
'javax/annotation/Nullable.java' = 'package javax.annotation; public @interface Nullable {}'
'net/minecraft/resources/ResourceLocation.java' = @'
package net.minecraft.resources;
public record ResourceLocation(String namespace, String path) {
 public String getNamespace() { return namespace; } public String getPath() { return path; }
}
'@
'net/minecraft/world/phys/Vec3.java' = 'package net.minecraft.world.phys; public record Vec3(double x, double y, double z) {}'
'net/minecraft/nbt/CompoundTag.java' = @'
package net.minecraft.nbt;
import java.util.HashMap;
public class CompoundTag extends HashMap<String,String> {
 public CompoundTag copy() { CompoundTag c = new CompoundTag(); c.putAll(this); return c; }
 public CompoundTag merge(CompoundTag c) { putAll(c); return this; }
}
'@
'net/minecraft/world/item/ItemStack.java' = @'
package net.minecraft.world.item;
public class ItemStack {
 public String item; public int count;
 public ItemStack(String i, int c) { item=i; count=c; }
 public ItemStack copy() { return new ItemStack(item,count); }
}
'@
'net/minecraft/world/entity/EquipmentSlot.java' = 'package net.minecraft.world.entity; public enum EquipmentSlot { MAINHAND, OFFHAND, FEET, LEGS, CHEST, HEAD }'
'net/minecraft/world/entity/EntityType.java' = @'
package net.minecraft.world.entity;
import java.util.function.Function;
import net.minecraft.world.level.Level;
public class EntityType<T> {
 public Function<Level,Object> factory; public int creates;
 public Object create(Level level) { creates++; return factory == null ? null : factory.apply(level); }
}
'@
'net/minecraft/world/entity/LivingEntity.java' = 'package net.minecraft.world.entity; public class LivingEntity {}'
'net/minecraft/world/entity/player/Player.java' = @'
package net.minecraft.world.entity.player;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
public class Player extends LivingEntity { public final UUID uuid=UUID.randomUUID(); }
'@
'net/minecraft/world/entity/Mob.java' = @'
package net.minecraft.world.entity;
import java.util.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
public class Mob extends LivingEntity {
 public final UUID uuid=UUID.randomUUID(); public final EntityType<?> type; public final Level world;
 public boolean discarded, goals; public double x,y,z; public float yaw,pitch,head,health=20,max=20;
 public String name; public boolean visible; public Vec3 movement=new Vec3(0,0,0);
 public final CompoundTag data=new CompoundTag();
 public final Map<EquipmentSlot,ItemStack> equipment=new EnumMap<>(EquipmentSlot.class);
 public Mob(EntityType<?> t, Level l) { type=t; world=l; for (EquipmentSlot s:EquipmentSlot.values()) equipment.put(s,new ItemStack("empty",0)); }
 public EntityType<?> getType(){return type;} public Level level(){return world;}
 public void moveTo(double a,double b,double c,float d,float e){x=a;y=b;z=c;yaw=d;pitch=e;}
 public double getX(){return x;} public double getY(){return y;} public double getZ(){return z;}
 public float getYRot(){return yaw;} public float getXRot(){return pitch;} public float getYHeadRot(){return head;}
 public void setYHeadRot(float f){head=f;} public Vec3 getDeltaMovement(){return movement;} public void setDeltaMovement(Vec3 v){movement=v;}
 public float getHealth(){return health;} public float getMaxHealth(){return max;} public void setHealth(float f){health=f;}
 public boolean hasCustomName(){return name!=null;} public String getCustomName(){return name;} public void setCustomName(String n){name=n;}
 public boolean isCustomNameVisible(){return visible;} public void setCustomNameVisible(boolean b){visible=b;}
 public ItemStack getItemBySlot(EquipmentSlot s){return equipment.get(s);} public void setItemSlot(EquipmentSlot s,ItemStack i){equipment.put(s,i);}
 public CompoundTag getPersistentData(){return data;}
 public void discard(){ if(!world.added) throw new AssertionError("original discarded before successful insertion"); discarded=true; }
}
'@
'net/minecraft/world/level/Level.java' = @'
package net.minecraft.world.level;
import net.minecraft.world.entity.Mob;
import com.Polarice3.Goety.api.entities.IOwned;
public class Level {
 public boolean client, accept=true, added; public int attempts; public Mob last;
 public boolean isClientSide(){return client;}
 public boolean addFreshEntity(Mob m){
  attempts++; last=m;
  if(!m.goals || !m.data.containsKey("owner")) throw new AssertionError("missing seal ownership/goals at spawn");
  if(m instanceof IOwned o && (o.owner()==null || o.hostile() || o.lifespan())) throw new AssertionError("missing Goety ownership at spawn");
  if(accept) added=true; return accept;
 }
}
'@
'net/minecraftforge/fml/ModList.java' = @'
package net.minecraftforge.fml;
public class ModList {
 public static boolean loaded=true; private static final ModList INSTANCE=new ModList();
 public static ModList get(){return INSTANCE;} public boolean isLoaded(String id){return loaded;}
}
'@
'net/minecraftforge/registries/ForgeRegistries.java' = @'
package net.minecraftforge.registries;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
public class ForgeRegistries {
 public static Registry ENTITY_TYPES=new Registry();
 public static class Registry {
  public final Map<ResourceLocation,EntityType<?>> names=new HashMap<>();
  public final Map<EntityType<?>,ResourceLocation> keys=new IdentityHashMap<>();
  public final Set<ResourceLocation> pretendPresent=new HashSet<>();
  public EntityType<?> fallback; public int lookups;
  public void register(ResourceLocation id,EntityType<?> t){names.put(id,t);if(t!=null)keys.put(t,id);}
  public boolean containsKey(ResourceLocation id){return names.containsKey(id)||pretendPresent.contains(id);}
  public EntityType<?> getValue(ResourceLocation id){lookups++;return names.containsKey(id)?names.get(id):fallback;}
  public ResourceLocation getKey(EntityType<?> t){return keys.get(t);}
 }
}
'@
'org/example/java/all_things_have_spirits/ai/seal/SealedMobData.java' = @'
package org.example.java.all_things_have_spirits.ai.seal;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
public class SealedMobData { public static void setOwner(Mob m,Player p){m.data.put("owner",p.uuid.toString());} }
'@
'org/example/java/all_things_have_spirits/ai/seal/SealedMobGoals.java' = @'
package org.example.java.all_things_have_spirits.ai.seal;
import net.minecraft.world.entity.Mob;
public class SealedMobGoals { public static void install(Mob m){m.goals=true;} }
'@
'com/Polarice3/Goety/api/entities/IOwned.java' = @'
package com.Polarice3.Goety.api.entities;
import net.minecraft.world.entity.LivingEntity;
public interface IOwned {
 void setTrueOwner(LivingEntity e); void setHostile(boolean b); void setHasLifespan(boolean b);
 LivingEntity owner(); boolean hostile(); boolean lifespan();
}
'@
'GoetyCompatRegression.java' = @'
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.compat.GoetyServantCompat;
import org.example.java.all_things_have_spirits.ai.seal.*;
import com.Polarice3.Goety.api.entities.IOwned;
public class GoetyCompatRegression {
 static int passed;
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static ResourceLocation id(String ns,String path){return new ResourceLocation(ns,path);}
 public static class Servant extends Mob implements IOwned {
  LivingEntity owner; boolean hostile=true,lifespan=true;
  public Servant(EntityType<?> t,Level l){super(t,l);max=40;}
  public void setTrueOwner(LivingEntity e){owner=e;} public void setHostile(boolean b){hostile=b;}
  public void setHasLifespan(boolean b){lifespan=b;} public LivingEntity owner(){return owner;}
  public boolean hostile(){return hostile;} public boolean lifespan(){return lifespan;}
 }
 static class Fixture {
  Level level=new Level(); Player owner=new Player(); EntityType<?> type=new EntityType<>(), pig=new EntityType<>(), servantType=new EntityType<>(); Mob original;
  Fixture(){
   ModList.loaded=true; ForgeRegistries.ENTITY_TYPES=new ForgeRegistries.Registry();
   ForgeRegistries.ENTITY_TYPES.register(id("minecraft","pig"),pig); ForgeRegistries.ENTITY_TYPES.fallback=pig;
   ForgeRegistries.ENTITY_TYPES.register(id("minecraft","blaze"),type);
   pig.factory=l->new Mob(pig,l); servantType.factory=l->new Servant(servantType,l); original=new Mob(type,level);
   SealedMobData.setOwner(original,owner);
  }
  void register(){ForgeRegistries.ENTITY_TYPES.register(id("goety","blaze_servant"),servantType);}
  void apostle(){ForgeRegistries.ENTITY_TYPES.register(id("goety","apostle"),type);}
  void registerAwaken(){ForgeRegistries.ENTITY_TYPES.register(id("goetyawaken","apostle_servant"),servantType);}
  void retained(){check(!original.discarded,"original removed");check(level.attempts==0,"unexpected spawn");check(owner.uuid.toString().equals(original.data.get("owner")),"lost original owner");check(pig.creates==0,"created fallback pig");}
 }
 static void test(String name,Runnable body){body.run();passed++;System.out.println("PASS "+name);}
 public static void main(String[] args){
  test("apostle maps to Awaken even if Goety namesake exists",()->{Fixture f=new Fixture();f.apostle();f.registerAwaken();EntityType<?> wrong=new EntityType<>();wrong.factory=l->new Mob(wrong,l);ForgeRegistries.ENTITY_TYPES.register(id("goety","apostle_servant"),wrong);Mob result=GoetyServantCompat.convert(f.original,f.owner);check(result!=null&&result.type==f.servantType,"apostle did not use Awaken mapping");check(wrong.creates==0,"ambiguous same-name target used");check(result.data.get("owner").equals(f.owner.uuid.toString()),"apostle owner lost");});
  test("apostle without Awaken target keeps original",()->{Fixture f=new Fixture();f.apostle();check(GoetyServantCompat.convert(f.original,f.owner)==null,"missing Awaken target converted");f.retained();});
  test("apostle wrong default target is rejected",()->{Fixture f=new Fixture();f.apostle();ForgeRegistries.ENTITY_TYPES.pretendPresent.add(id("goetyawaken","apostle_servant"));check(GoetyServantCompat.convert(f.original,f.owner)==null,"apostle fallback pig accepted");f.retained();});
  test("Awaken apostle servant never converts again",()->{Fixture f=new Fixture();f.registerAwaken();Mob servant=new Servant(f.servantType,f.level);EntityType<?> extra=new EntityType<>();ForgeRegistries.ENTITY_TYPES.register(id("goety","apostle_servant_servant"),extra);check(GoetyServantCompat.convert(servant,f.owner)==null,"Awaken servant converted twice");check(!servant.discarded&&extra.creates==0,"repeat conversion changed entity");});
  test("apostle mapping does not capture other namespaces",()->{Fixture f=new Fixture();ForgeRegistries.ENTITY_TYPES.register(id("othermod","apostle"),f.type);f.registerAwaken();check(GoetyServantCompat.convert(f.original,f.owner)==null,"other mod apostle captured");f.retained();});
  test("apostle failed insertion retains original",()->{Fixture f=new Fixture();f.apostle();f.registerAwaken();f.level.accept=false;check(GoetyServantCompat.convert(f.original,f.owner)==null,"failed apostle insertion returned servant");check(!f.original.discarded&&f.level.attempts==1,"original apostle lost");});
  test("missing variant retains type, UUID and owner",()->{Fixture f=new Fixture();UUID before=f.original.uuid;check(GoetyServantCompat.convert(f.original,f.owner)==null,"converted missing id");f.retained();check(f.original.type==f.type&&before.equals(f.original.uuid),"identity changed");check(ForgeRegistries.ENTITY_TYPES.lookups==0,"missing id queried");});
  test("wrong default despite containsKey is rejected",()->{Fixture f=new Fixture();ForgeRegistries.ENTITY_TYPES.pretendPresent.add(id("goety","blaze_servant"));check(GoetyServantCompat.convert(f.original,f.owner)==null,"accepted pig fallback");f.retained();});
  test("null registered type is rejected",()->{Fixture f=new Fixture();ForgeRegistries.ENTITY_TYPES.register(id("goety","blaze_servant"),null);check(GoetyServantCompat.convert(f.original,f.owner)==null,"accepted null type");f.retained();});
  test("non Mob factory is rejected",()->{Fixture f=new Fixture();f.register();f.servantType.factory=l->new Object();check(GoetyServantCompat.convert(f.original,f.owner)==null,"accepted non mob");f.retained();});
  test("null entity factory is rejected",()->{Fixture f=new Fixture();f.register();f.servantType.factory=l->null;check(GoetyServantCompat.convert(f.original,f.owner)==null,"accepted null entity");f.retained();});
  test("Goety absent keeps original",()->{Fixture f=new Fixture();f.register();ModList.loaded=false;check(GoetyServantCompat.convert(f.original,f.owner)==null,"converted without goety");f.retained();});
  test("client never converts",()->{Fixture f=new Fixture();f.register();f.level.client=true;check(GoetyServantCompat.convert(f.original,f.owner)==null,"converted on client");f.retained();});
  test("already servant does not convert repeatedly",()->{Fixture f=new Fixture();f.register();Mob s=new Servant(f.servantType,f.level);check(GoetyServantCompat.convert(s,f.owner)==null,"converted servant");check(!s.discarded&&f.level.attempts==0,"changed servant");});
  test("missing original registry ID keeps original",()->{Fixture f=new Fixture();ForgeRegistries.ENTITY_TYPES.keys.remove(f.type);check(GoetyServantCompat.convert(f.original,f.owner)==null,"converted unregistered original");f.retained();});
  test("same type mapping keeps original",()->{Fixture f=new Fixture();ForgeRegistries.ENTITY_TYPES.register(id("goety","blaze_servant"),f.type);ForgeRegistries.ENTITY_TYPES.keys.put(f.type,id("example","blaze"));check(GoetyServantCompat.convert(f.original,f.owner)==null,"converted same type");f.retained();});
  test("null arguments are safe",()->{Fixture f=new Fixture();check(GoetyServantCompat.convert(null,f.owner)==null,"null target");check(GoetyServantCompat.convert(f.original,null)==null,"null owner");f.retained();});
  test("valid conversion inherits data and owns before spawn",()->{
   Fixture f=new Fixture();f.register();f.original.moveTo(1,2,3,45,30);f.original.head=60;f.original.movement=new Vec3(1,0,2);f.original.health=5;f.original.name="Blaze pet";f.original.visible=true;f.original.data.put("seal_durability","37");
   f.original.equipment.put(EquipmentSlot.MAINHAND,new ItemStack("sword",1));
   Mob result=GoetyServantCompat.convert(f.original,f.owner);check(result instanceof Servant,"wrong result");Servant s=(Servant)result;
   check(f.original.discarded&&f.level.attempts==1&&f.level.last==s,"replacement order/result");check(s.type==f.servantType,"wrong type");check(s.x==1&&s.y==2&&s.z==3&&s.yaw==45&&s.pitch==30&&s.head==60,"position/rotation");check(s.movement.equals(f.original.movement),"movement");check(s.health==10,"health ratio");check(s.name.equals("Blaze pet")&&s.visible,"name");check(s.data.get("seal_durability").equals("37"),"persistent data");check(s.data.get("owner").equals(f.owner.uuid.toString())&&s.goals,"seal owner/goals");check(s.owner==f.owner&&!s.hostile&&!s.lifespan,"goety ownership");
   ItemStack item=s.getItemBySlot(EquipmentSlot.MAINHAND);check(item.item.equals("sword")&&item.count==1,"equipment content");check(item!=f.original.getItemBySlot(EquipmentSlot.MAINHAND),"shared mutable equipment");
   check(GoetyServantCompat.convert(s,f.owner)==null&&f.level.attempts==1,"repeat conversion");
  });
  test("failed insertion retains original and independent equipment",()->{Fixture f=new Fixture();f.register();f.level.accept=false;ItemStack originalItem=new ItemStack("sword",1);f.original.equipment.put(EquipmentSlot.MAINHAND,originalItem);check(GoetyServantCompat.convert(f.original,f.owner)==null,"returned failed insertion");check(!f.original.discarded&&!f.level.added&&f.level.attempts==1,"lost original");f.level.last.getItemBySlot(EquipmentSlot.MAINHAND).count=0;check(originalItem.count==1,"failed servant mutated original equipment");check(f.original.data.get("owner").equals(f.owner.uuid.toString()),"lost owner");});
  test("health clamped to at least one",()->{Fixture f=new Fixture();f.register();f.original.health=0;check(GoetyServantCompat.convert(f.original,f.owner).health==1,"health underflow");});
  test("health clamped to max",()->{Fixture f=new Fixture();f.register();f.original.health=100;check(GoetyServantCompat.convert(f.original,f.owner).health==40,"health overflow");});
  test("zero source max health is safe",()->{Fixture f=new Fixture();f.register();f.original.max=0;check(GoetyServantCompat.convert(f.original,f.owner).health==40,"zero max health");});
  System.out.println("PASS: "+passed+" isolated production-source regression cases (API doubles, not game integration)");
 }
}
'@
}
$files = @()
foreach ($entry in $sources.GetEnumerator()) {
    $file = Join-Path $out $entry.Key
    New-Item -ItemType Directory -Force (Split-Path $file -Parent) | Out-Null
    [System.IO.File]::WriteAllText($file, $entry.Value, [System.Text.UTF8Encoding]::new($false))
    $files += $file
}
$production = Join-Path $root 'src\main\java\org\example\java\all_things_have_spirits\compat\GoetyServantCompat.java'
$classes = Join-Path $out 'classes'
New-Item -ItemType Directory -Force $classes | Out-Null
& (Join-Path $JavaHome 'bin\javac.exe') -encoding UTF-8 --release 17 -d $classes @files $production
if ($LASTEXITCODE -ne 0) { throw "Regression compile failed: $LASTEXITCODE" }
& (Join-Path $JavaHome 'bin\java.exe') -ea -cp $classes GoetyCompatRegression
if ($LASTEXITCODE -ne 0) { throw "Regression failed: $LASTEXITCODE" }
