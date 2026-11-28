package org.example.java.all_things_have_spirits.regression;

import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class OwnedTamingGameTests {
    static ItemStack[] tools() {
        return new ItemStack[]{new ItemStack(All_things_have_spirits.TAMING_CONTRACT_SEAL.get(),4),
                new ItemStack(All_things_have_spirits.KING_SEAL.get(),4)};
    }
    static InteractionResult use(ItemStack tool, Player player, Mob target) {
        return ((TamingContractSealItem)tool.getItem()).tryTame(tool,player,target);
    }
    private static Player player(GameTestHelper h) {
        Player player=h.makeMockPlayer(); player.getAbilities().instabuild=false; player.setHealth(1); return player;
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void ownedPetsSyncWithoutCostOrHealing(GameTestHelper h) {
        Player p=player(h);
        for(EntityType<?> type:new EntityType<?>[]{EntityType.WOLF,EntityType.CAT,EntityType.HORSE,EntityType.PIG}) {
            Mob mob=(Mob)type.create(h.getLevel());
            if(mob instanceof TamableAnimal pet) {pet.setTame(true);pet.setOwnerUUID(p.getUUID());}
            else if(mob instanceof AbstractHorse horse) {horse.setTamed(true);horse.setOwnerUUID(p.getUUID());}
            else SealedMobData.setOwner(mob,p);
            mob.setHealth(mob.getMaxHealth());
            UUID identity=mob.getUUID();
            for(ItemStack tool:tools()) {
                h.assertTrue(use(tool,p,mob)==InteractionResult.SUCCESS,"Owned full-health pet did not synchronize");
                h.assertTrue(tool.getCount()==4 && !mob.isRemoved(),"Sync consumed a seal or replaced vanilla pet");
                h.assertTrue(p.getUUID().equals(SealedMobData.getOwnerUUID(mob)),"Seal owner not synchronized");
                int goals=mob.goalSelector.getAvailableGoals().size(), targets=mob.targetSelector.getAvailableGoals().size();
                mob.setHealth(7);
                for(int i=0;i<5;i++) h.assertTrue(use(tool,p,mob)==InteractionResult.SUCCESS,"Repeated owned sync failed");
                h.assertTrue(tool.getCount()==4 && mob.getHealth()==7,"Repeated sync consumed tools or healed pet");
                h.assertTrue(identity.equals(mob.getUUID()) && goals==mob.goalSelector.getAvailableGoals().size()
                        && targets==mob.targetSelector.getAvailableGoals().size(),"Sync duplicated entity/goals");
            }
        }
        TamableAnimal partial=(TamableAnimal)EntityType.WOLF.create(h.getLevel());
        partial.setOwnerUUID(p.getUUID());
        h.assertTrue(use(tools()[0],p,partial)==InteractionResult.SUCCESS && partial.isTame(),"Native owner with missing tame flag not synchronized");
        h.succeed();
    }

    /** Synthetic third-party interface contract on a real Pig base, not an actual external mod. */
    private static class OwnedPig extends Pig implements OwnableEntity {
        final UUID nativeOwner;
        OwnedPig(Level level,UUID owner) {super(EntityType.PIG,level);nativeOwner=owner;}
        @Override public UUID getOwnerUUID(){return nativeOwner;}
        @Override public LivingEntity getOwner(){return null;}
    }
    private static final class BrokenOwnedPig extends OwnedPig {
        BrokenOwnedPig(Level level,UUID owner){super(level,owner);}
        @Override public UUID getOwnerUUID(){throw new IllegalStateException("Unreadable native owner");}
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void ownedBossAndOwnableAuthority(GameTestHelper h) {
        Player a=player(h),b=player(h);
        Mob boss=EntityType.WARDEN.create(h.getLevel());
        SealedMobData.setOwner(boss,a); boss.setHealth(boss.getMaxHealth());
        for(ItemStack tool:tools()) {
            h.assertTrue(use(tool,a,boss)==InteractionResult.SUCCESS && tool.getCount()==4,"Owned boss still hit boss/health restrictions");
        }
        OwnedPig generic=new OwnedPig(h.getLevel(),a.getUUID());
        generic.getPersistentData().putUUID(SealedMobData.OWNER_KEY,b.getUUID());
        generic.getPersistentData().putBoolean(SealedMobData.TAMED_KEY,true);
        for(ItemStack tool:tools()) {
            h.assertTrue(use(tool,b,generic)==InteractionResult.PASS && tool.getCount()==4,"Stale seal allowed another user to hijack native owner");
            h.assertTrue(use(tool,a,generic)==InteractionResult.SUCCESS && tool.getCount()==4,"Canonical native owner could not synchronize");
        }
        h.assertTrue(a.getUUID().equals(generic.getOwnerUUID()) && a.getUUID().equals(SealedMobData.getOwnerUUID(generic)),"Native and seal owners differ");
        AbstractHorse horse=EntityType.HORSE.create(h.getLevel()); horse.setTamed(true);horse.setOwnerUUID(a.getUUID());
        horse.getPersistentData().putUUID(SealedMobData.OWNER_KEY,b.getUUID());horse.getPersistentData().putBoolean(SealedMobData.TAMED_KEY,true);
        h.assertTrue(use(tools()[0],b,horse)==InteractionResult.PASS,"Conflicting horse seal authorized wrong player");
        h.assertTrue(use(tools()[0],a,horse)==InteractionResult.SUCCESS && a.getUUID().equals(SealedMobData.getOwnerUUID(horse)),"Horse authority not repaired");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=100)
    public static void foreignWildDeadAndUnknownRules(GameTestHelper h) {
        Player a=player(h),b=player(h);
        AbstractHorse foreign=EntityType.HORSE.create(h.getLevel()); foreign.setTamed(true);foreign.setOwnerUUID(a.getUUID());
        for(ItemStack tool:tools()) h.assertTrue(use(tool,b,foreign)==InteractionResult.PASS && tool.getCount()==4
                && a.getUUID().equals(foreign.getOwnerUUID()),"Foreign pet claimed");
        for(ItemStack tool:tools()) {
            Mob strong=EntityType.PIG.create(h.getLevel()); strong.setHealth(strong.getMaxHealth());
            // 生命门槛已取消：野生满血生物现在可以尝试，是普通驯服（消耗 1 枚印），不再是免费同步。
            InteractionResult r=use(tool,b,strong);
            h.assertTrue(r!=InteractionResult.PASS && tool.getCount()==3,"Wild mob should now be a normal paid attempt");
        }
        b.setHealth(20);
        for(ItemStack tool:tools()) {
            Mob weak=EntityType.PIG.create(h.getLevel());weak.setHealth(1);
            use(tool,b,weak);
            h.assertTrue(tool.getCount()==3,"Ordinary taming no longer consumes one seal");
        }
        Mob wildBoss=EntityType.WARDEN.create(h.getLevel());
        ItemStack contract=tools()[0];
        h.assertTrue(use(contract,b,wildBoss)==InteractionResult.PASS && contract.getCount()==4,"Wild boss got contract sync bypass");
        Mob dead=EntityType.PIG.create(h.getLevel());SealedMobData.setOwner(dead,b);dead.setHealth(0);
        ItemStack tool=tools()[1];h.assertTrue(use(tool,b,dead)==InteractionResult.PASS && tool.getCount()==4,"Dead target synchronized");
        BrokenOwnedPig broken=new BrokenOwnedPig(h.getLevel(),b.getUUID());
        broken.getPersistentData().putUUID(SealedMobData.OWNER_KEY,b.getUUID());
        h.assertTrue(use(tool,b,broken)==InteractionResult.PASS && tool.getCount()==4,"Unreadable native owner fell back to a stale seal");
        h.succeed();
    }
}
