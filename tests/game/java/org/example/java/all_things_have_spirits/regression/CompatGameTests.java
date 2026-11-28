package org.example.java.all_things_have_spirits.regression;

import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import org.example.java.all_things_have_spirits.event.MountSelectorEvents;
import org.example.java.all_things_have_spirits.event.RavagerRideEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMountControl;
import org.example.java.all_things_have_spirits.ai.seal.SummonOwnerLinker;

/** Real Forge/Born in Chaos entity tests. Compiled only with -PatsCompatTests. */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class CompatGameTests {
    private static final String BIC = "born_in_chaos_v1:";

    private static Mob create(GameTestHelper h, String path, int x) {
        ResourceLocation id = new ResourceLocation(path.contains(":") ? path : BIC + path);
        h.assertTrue(ForgeRegistries.ENTITY_TYPES.containsKey(id), "Missing test dependency/entity: " + id);
        EntityType<?> type = ForgeRegistries.ENTITY_TYPES.getValue(id);
        h.assertTrue(id.equals(ForgeRegistries.ENTITY_TYPES.getKey(type)), "Defaulted entity lookup: " + id);
        Mob mob = (Mob) type.create(h.getLevel());
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, 12));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        return mob;
    }

    private static Mob findChild(GameTestHelper h, Mob parent, String path, UUID owner) {
        ResourceLocation id = new ResourceLocation(BIC + path);
        // 只认「已经继承了这个主人」的子体：测试结构是并排跑在同一个世界里的，
        // 相邻结构的同类子体可能落在 8 格扫描范围内（例如另一组测试召唤的梦魇马）。
        List<Mob> children = h.getLevel().getEntitiesOfClass(Mob.class, parent.getBoundingBox().inflate(8),
                mob -> id.equals(ForgeRegistries.ENTITY_TYPES.getKey(mob.getType()))
                        && owner.equals(SealedMobData.getOwnerUUID(mob)));
        h.assertTrue(children.size() == 1, "Expected exactly one " + path + ", got " + children.size());
        Mob child = children.get(0);
        h.assertTrue(SealedMobData.isSealed(child), path + " not sealed");
        h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(child)), path + " lost original owner");
        h.assertTrue(child.isPersistenceRequired(), path + " may despawn");
        return child;
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void pumpkinTwoStages(GameTestHelper h) {
        UUID owner = UUID.randomUUID(); // deliberately offline
        Mob parent = create(h, "sir_pumpkinhead", 12);
        SealedMobData.copyOwner(parent, owner);
        h.getLevel().addFreshEntity(parent);
        parent.setHealth(25); // actual 1.7.5 phase threshold, no LivingDeathEvent
        parent.tick();
        h.assertTrue(parent.isRemoved(), "Mounted pumpkin did not transform");
        findChild(h, parent, "felsteed", owner);
        Mob next = findChild(h, parent, "sir_pumpkinhead_without_horse", owner);
        next.setHealth(10);
        next.tick();
        h.assertTrue(next.isRemoved(), "Second phase did not transform");
        findChild(h, next, "sir_the_headless", owner);
        findChild(h, next, "pumpkinhead", owner);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void siameseBothHalves(GameTestHelper h) {
        UUID owner = UUID.randomUUID();
        Mob parent = create(h, "siamese_skeletons", 12);
        SealedMobData.copyOwner(parent, owner);
        h.getLevel().addFreshEntity(parent);
        parent.setHealth(5);
        parent.tick();
        h.assertTrue(parent.isRemoved(), "Siamese skeleton did not split");
        findChild(h, parent, "siamese_skeletonsleft", owner);
        findChild(h, parent, "siamese_skeletonsright", owner);
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void directSourceBeatsNearbyOwner(GameTestHelper h) {
        Mob parent = create(h, "sir_pumpkinhead", 12);
        UUID owner = UUID.randomUUID();
        SealedMobData.copyOwner(parent, owner);
        Mob other = create(h, "sir_pumpkinhead_without_horse", 13);
        SealedMobData.copyOwner(other, UUID.randomUUID());
        h.getLevel().addFreshEntity(other);
        Mob child = create(h, "felsteed", 12);
        SummonOwnerLinker.beginMobTick(parent);
        try {
            parent.discard();
            h.assertTrue(SummonOwnerLinker.tryAdopt(child), "Removed source parent was lost");
            h.assertTrue(owner.equals(SealedMobData.getOwnerUUID(child)), "Nearby other owner stole child");
        } finally { SummonOwnerLinker.endMobTick(parent); }
        other.discard();
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nestedAndClearedSource(GameTestHelper h) {
        Mob outer = create(h, "siamese_skeletons", 12);
        Mob inner = create(h, "siamese_skeletons", 12);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        SealedMobData.copyOwner(outer, a);
        SealedMobData.copyOwner(inner, b);
        SummonOwnerLinker.beginMobTick(outer);
        try {
            SummonOwnerLinker.beginMobTick(inner);
            try {
                Mob child = create(h, "siamese_skeletonsleft", 12);
                h.assertTrue(SummonOwnerLinker.tryAdopt(child), "Nested source not applied");
                h.assertTrue(b.equals(SealedMobData.getOwnerUUID(child)), "Nested owner wrong");
            } finally { SummonOwnerLinker.endMobTick(inner); }
            Mob child = create(h, "siamese_skeletonsright", 12);
            h.assertTrue(SummonOwnerLinker.tryAdopt(child), "Outer source not restored");
            h.assertTrue(a.equals(SealedMobData.getOwnerUUID(child)), "Outer owner wrong");
            Mob unrelated = create(h, "minecraft:pig", 12);
            SummonOwnerLinker.beginMobTick(unrelated);
            try {
                h.assertFalse(SummonOwnerLinker.tryAdopt(create(h, "siamese_skeletonsleft", 12)), "Unrelated nested tick used outer source");
            } finally { SummonOwnerLinker.endMobTick(unrelated); }
        } finally { SummonOwnerLinker.endMobTick(outer); }
        h.assertFalse(SummonOwnerLinker.tryAdopt(create(h, "siamese_skeletonsleft", 12)), "Source leaked past normal return");
        SummonOwnerLinker.beginMobTick(outer);
        SummonOwnerLinker.clearTickSources(); // abnormal end / server tick cleanup
        h.assertFalse(SummonOwnerLinker.tryAdopt(create(h, "siamese_skeletonsright", 12)), "Source leaked past cleanup");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sourceBoundaries(GameTestHelper h) {
        Mob parent = create(h, "siamese_skeletons", 3);
        UUID owner = UUID.randomUUID();
        SealedMobData.copyOwner(parent, owner);
        SummonOwnerLinker.beginMobTick(parent);
        try {
            h.assertFalse(SummonOwnerLinker.tryAdopt(create(h, "siamese_skeletonsleft", 25)), "Distant child adopted");
            // 同一批次里并行跑着别的用例，刚死的南瓜领主会留下合法的「死亡记忆」，
            // 让这个错误类型也能从记忆里继承主人；本用例要验证的是「tick 来源不会泄漏给错误类型」，
            // 所以只断言它没有拿到本用例的主人 UUID。
            Mob wrongType = create(h, "pumpkinhead", 3);
            SummonOwnerLinker.tryAdopt(wrongType);
            h.assertFalse(owner.equals(SealedMobData.getOwnerUUID(wrongType)),
                    "Tick source leaked to a wrong child type");
            Mob alreadyOwned = create(h, "siamese_skeletonsright", 3);
            UUID other = UUID.randomUUID();
            SealedMobData.copyOwner(alreadyOwned, other);
            h.assertFalse(SummonOwnerLinker.tryAdopt(alreadyOwned), "Existing owner overwritten");
            h.assertTrue(other.equals(SealedMobData.getOwnerUUID(alreadyOwned)), "Existing UUID changed");
            ServerLevel otherLevel = h.getLevel().getServer().getLevel(Level.NETHER);
            EntityType<?> half = ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(BIC + "siamese_skeletonsleft"));
            Mob foreign = (Mob) half.create(otherLevel);
            foreign.moveTo(parent.position());
            h.assertFalse(SummonOwnerLinker.tryAdopt(foreign), "Cross-world adoption");
        } finally { SummonOwnerLinker.endMobTick(parent); }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void rightClickWithoutSaddleAndShiftDismount(GameTestHelper h) {
        ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                new GameProfile(UUID.randomUUID(), "TestRider"));
        // 只测试服务端事件与实体关系，不模拟登录握手或实际网络接收。
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(
                h.getLevel().getServer(), new net.minecraft.network.Connection(
                net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        for (String type : new String[]{"minecraft:ravager", "felsteed", "lords_felsteed", "riding_felsteed", "riding_lords_felsteed"}) {
            Mob mount = create(h, type, 12);
            SealedMobData.setOwner(mount, player);
            h.getLevel().addFreshEntity(mount);
            player.setShiftKeyDown(false);
            PlayerInteractEvent.EntityInteract event = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, mount);
            RavagerRideEvents.onEntityInteract(event);
            h.assertTrue(event.isCanceled() && player.getVehicle() == mount, "Empty-hand no-saddle mount failed: " + type);
            h.assertTrue(mount.getControllingPassenger() == player, "Real ServerPlayer not controller: " + type);
            player.setShiftKeyDown(true);
            MountSelectorEvents.onPlayerTick(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
            h.assertFalse(player.isPassenger(), "Shift did not dismount: " + type);
            player.setShiftKeyDown(false);
            SealedMobData.copyOwner(mount, UUID.randomUUID());
            PlayerInteractEvent.EntityInteract denied = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, mount);
            RavagerRideEvents.onEntityInteract(denied);
            h.assertFalse(player.isPassenger(), "Non-owner mounted: " + type);
            mount.discard();
        }
        h.succeed();
    }

    /** Test-only local physics driver. This is not a networked LocalPlayer or a GUI test. */
    private static final class LocalPhysicsPlayer extends Player {
        LocalPhysicsPlayer(Level level, BlockPos pos) { super(level, pos, 0, new GameProfile(UUID.randomUUID(), "TestRider")); }
        @Override public boolean isSpectator() { return false; }
        @Override public boolean isCreative() { return true; }
        @Override public boolean isLocalPlayer() { return true; }
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void mountsLocalPhysicsAndPermission(GameTestHelper h) {
        for (String type : new String[]{"minecraft:ravager", "felsteed", "lords_felsteed", "riding_felsteed", "riding_lords_felsteed"}) {
            Mob mount = create(h, type, 12);
            Player player = new LocalPhysicsPlayer(h.getLevel(), mount.blockPosition());
            SealedMobData.setOwner(mount, player);
            h.getLevel().addFreshEntity(mount);
            h.assertTrue(player.startRiding(mount, true), "Could not mount " + type);
            h.assertTrue(mount.getControllingPassenger() == player, "Controller not owner: " + type);
            h.assertTrue(mount.isControlledByLocalInstance(), "Local physics disabled: " + type);
            for (int x=2; x<24; x++) for (int z=2; z<24; z++)
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x,1,z)), Blocks.STONE.defaultBlockState());
            mount.setOnGround(true);
            player.zza = 1;
            Vec3 before = mount.position();
            for (int i=0; i<10; i++) { mount.tick(); }
            h.assertTrue(mount.position().distanceToSqr(before)>0.04, "Only direction changed, no movement: " + type);
            player.zza = -1;
            h.assertTrue(SealedMountControl.input(player).z == -0.25, "Reverse not reduced");
            player.zza = 0; player.xxa = 1;
            h.assertTrue(SealedMountControl.input(player).x == 0.5, "Strafe not reduced");
            player.xxa = 0;
            h.assertTrue(SealedMountControl.input(player).equals(Vec3.ZERO), "Idle input not zero");
            if (SealedMountControl.isDemonicHorse(mount)) {
                mount.moveTo(before);
                mount.setDeltaMovement(Vec3.ZERO);
                mount.setOnGround(true);
                player.setJumping(true);
                double y = mount.getY();
                mount.tick();
                h.assertTrue(mount.getY() > y || mount.getDeltaMovement().y > 0.1,
                        "Demonic horse did not jump: " + type);
                player.setJumping(false);
            }
            System.out.println("ATS_RUNTIME_MOUNT_PASS " + type);
            player.stopRiding();
            h.assertTrue(SealedMountControl.rider(mount) == null, "Controller remained after dismount");
            Player stranger = new LocalPhysicsPlayer(h.getLevel(), mount.blockPosition());
            stranger.startRiding(mount, true);
            h.assertTrue(SealedMountControl.rider(mount) == null && mount.getControllingPassenger() != stranger, "Non-owner got controller: " + type);
            stranger.stopRiding();
            mount.discard();
        }
        Mob pig=create(h,"minecraft:pig",12);
        h.assertFalse(SealedMountControl.supports(pig), "Ordinary mob affected");
        h.succeed();
    }
}
