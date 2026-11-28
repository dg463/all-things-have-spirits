package org.example.java.all_things_have_spirits.regression;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.DomesticationCompat;

/**
 * 真实 Domestication Innovation 1.7.1 的项圈标签回归。
 * <p>全部通过反射调用 DI 的 TameableUtils，避免给测试源码增加 DI 编译依赖；
 * 物品与附魔从 Forge 注册表按 id 取。测试玩家是模拟 ServerPlayer，不是真实登录。</p>
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class DomesticationInnovationGameTests {
    private static final String TAMEABLE_UTILS =
            "com.github.alexthe668.domesticationinnovation.server.entity.TameableUtils";
    private static final String DI = "domesticationinnovation";

    private DomesticationInnovationGameTests() {
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedPetAcceptsCollarTag(GameTestHelper h) {
        Player owner = player(h);
        Pig pig = EntityType.PIG.create(h.getLevel());
        SealedMobData.setOwner(pig, owner);
        h.assertTrue(isTamed(pig), "DI does not see the sealed pig as tamed");
        h.assertTrue(couldBeTamed(pig), "DI does not see the sealed pig as tameable");
        h.assertTrue(isPetOf(owner, pig), "DI does not see the sealed pig as the owner's pet");

        ItemStack first = collarTag(owner, "health_boost", 1);
        post(owner, pig);
        h.assertTrue(first.getCount() == 0, "First collar tag was not consumed");
        h.assertTrue(hasCollar(pig), "Collar flag was not set");
        h.assertTrue(enchantLevel(pig, "health_boost") == 1, "health_boost was not stored on the pet");

        ItemStack second = collarTag(owner, "speedster", 2);
        post(owner, pig);
        h.assertTrue(second.getCount() == 0, "Second collar tag was not consumed");
        h.assertTrue(hasCollar(pig), "Collar flag was lost on replacement");
        h.assertTrue(enchantLevel(pig, "health_boost") == 0, "Old enchantment survived replacement");
        h.assertTrue(enchantLevel(pig, "speedster") == 2, "Replacement enchantment was not stored");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void otherPlayerCannotApplyCollarTag(GameTestHelper h) {
        Player owner = player(h);
        Player other = player(h);
        Pig pig = EntityType.PIG.create(h.getLevel());
        SealedMobData.setOwner(pig, owner);

        ItemStack tag = collarTag(other, "health_boost", 1);
        post(other, pig);
        h.assertTrue(!isPetOf(other, pig), "Foreign player treated as pet owner");
        h.assertTrue(!hasCollar(pig), "Foreign player set the collar flag");
        h.assertTrue(enchantLevel(pig, "health_boost") == 0, "Foreign player stored an enchantment");
        h.assertTrue(tag.getCount() == 1, "Foreign player's collar tag was consumed");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void unsealedMobIsNotADiPet(GameTestHelper h) {
        Player owner = player(h);
        Pig pig = EntityType.PIG.create(h.getLevel());
        h.assertTrue(!isTamed(pig), "Wild pig treated as tamed by DI");
        h.assertTrue(!couldBeTamed(pig), "Wild pig treated as tameable by DI");
        h.assertTrue(!isPetOf(owner, pig), "Wild pig treated as owner's pet by DI");

        ItemStack tag = collarTag(owner, "health_boost", 1);
        post(owner, pig);
        h.assertTrue(!hasCollar(pig), "Wild pig received a collar");
        h.assertTrue(enchantLevel(pig, "health_boost") == 0, "Wild pig received an enchantment");
        h.assertTrue(tag.getCount() == 1, "Collar tag was consumed on a wild pig");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void collarEnchantmentActuallyTicks(GameTestHelper h) {
        Player owner = player(h);
        Pig pig = EntityType.PIG.create(h.getLevel());
        SealedMobData.setOwner(pig, owner);
        collarTag(owner, "poison_resistance", 1);
        post(owner, pig);
        h.assertTrue(enchantLevel(pig, "poison_resistance") == 1, "poison_resistance was not stored");

        pig.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 0));
        pig.tick();
        h.assertTrue(!pig.hasEffect(MobEffects.POISON), "poison_resistance did not run on the sealed pet");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void deedTransfersSealOwner(GameTestHelper h) {
        // Deed 分支会向玩家发消息：裸 ServerPlayer 没有 connection 会在发包时 NPE，这里用无连接的 mock Player。
        Player oldOwner = mockPlayer(h);
        Player newOwner = mockPlayer(h);
        Pig pig = EntityType.PIG.create(h.getLevel());
        SealedMobData.setOwner(pig, oldOwner);

        ItemStack deed = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(DI, "deed_of_ownership")));
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("HasBoundEntity", true);
        tag.putUUID("BoundEntity", pig.getUUID());
        tag.putString("BoundEntityName", "pig");
        deed.setTag(tag);
        newOwner.setItemInHand(InteractionHand.MAIN_HAND, deed);
        post(newOwner, pig);

        h.assertTrue(newOwner.getUUID().equals(SealedMobData.getOwnerUUID(pig)), "Deed did not transfer the seal owner");
        h.assertTrue(isPetOf(newOwner, pig), "DI does not see the new owner");
        h.assertTrue(!isPetOf(oldOwner, pig), "DI still sees the old owner");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void vanillaTamableRecognitionUnchanged(GameTestHelper h) {
        Player owner = player(h);
        Wolf wolf = EntityType.WOLF.create(h.getLevel());
        wolf.setTame(true);
        wolf.setOwnerUUID(owner.getUUID());

        // DI native paths must keep reporting tamed/tameable; our bridge only upgrades sealed mobs.
        h.assertTrue(isTamed(wolf), "Tamed wolf lost DI tamed recognition");
        h.assertTrue(couldBeTamed(wolf), "Tamed wolf lost DI tameable recognition");
        h.assertTrue(!DomesticationCompat.isSealTamed(wolf), "Unsealed wolf reported as a seal pet");

        SealedMobData.setOwner(wolf, owner);
        h.assertTrue(DomesticationCompat.isSealTamed(wolf), "Sealed wolf not recognized by the bridge");
        h.assertTrue(isPetOf(owner, wolf), "Sealed wolf is not the owner's pet");
        h.succeed();
    }

    /** 无连接的 mock Player：不发包、不会 tick；DI 的 Deed 分支会给玩家发消息，只能用这类玩家。 */
    private static Player mockPlayer(GameTestHelper h) {
        Player player = h.makeMockPlayer();
        player.getAbilities().instabuild = false;
        return player;
    }

    /**
     * 真实 ServerPlayer（非创造），但**不加入关卡**：GameTest 里裸 ServerPlayer 没有连接，
     * 加入世界后 tick 会因 connection 为 null 发包 NPE；本组测试也不需要解析主人实体。
     */
    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                new GameProfile(UUID.randomUUID(), "DI" + UUID.randomUUID().toString().substring(0, 8)));
        player.getAbilities().instabuild = false;
        return player;
    }

    private static void post(Player player, Entity target) {
        MinecraftForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, target));
    }

    private static ItemStack collarTag(Player player, String enchantmentPath, int level) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(DI, "collar_tag")));
        Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(DI, enchantmentPath));
        EnchantmentHelper.setEnchantments(Map.of(enchantment, level), stack);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private static Method tameableUtils(String name, Class<?>... params) {
        try {
            Method method = Class.forName(TAMEABLE_UTILS).getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Domestication Innovation API changed: " + name, ex);
        }
    }

    private static boolean isTamed(Entity entity) {
        return invokeBoolean("isTamed", entity);
    }

    private static boolean couldBeTamed(Entity entity) {
        return invokeBoolean("couldBeTamed", entity);
    }

    private static boolean isPetOf(Player player, Entity entity) {
        try {
            return (Boolean) tameableUtils("isPetOf", Player.class, Entity.class).invoke(null, player, entity);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("isPetOf failed", ex);
        }
    }

    private static boolean hasCollar(LivingEntity entity) {
        try {
            return (Boolean) tameableUtils("hasCollar", LivingEntity.class).invoke(null, entity);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("hasCollar failed", ex);
        }
    }

    private static int enchantLevel(LivingEntity entity, String path) {
        Enchantment enchantment = ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(DI, path));
        try {
            return (Integer) tameableUtils("getEnchantLevel", LivingEntity.class, Enchantment.class)
                    .invoke(null, entity, enchantment);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("getEnchantLevel failed", ex);
        }
    }

    private static boolean invokeBoolean(String name, Entity entity) {
        try {
            return (Boolean) tameableUtils(name, Entity.class).invoke(null, entity);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(name + " failed", ex);
        }
    }
}
