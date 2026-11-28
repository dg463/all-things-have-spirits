package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.Level;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;

/**
 * 复现并锁死整合包里的「Ticking entity」崩溃：
 * <p>
 * {@link org.example.java.all_things_have_spirits.mixin.MobOwnableEntityMixin} 把 OwnableEntity
 * 接口后加进 {@link Mob}。第三方模组（这里以 Enigmatic Addons / Alex's Mobs 的野牛为代表）
 * 会对任意 Mob 执行 {@code entity instanceof OwnableEntity} 然后直接调用
 * {@code ((OwnableEntity) entity).level()}，拿到 {@link EntityGetter} 再查实体。
 * <p>
 * 原版 {@code Entity#level()} 返回 {@link Level}，而 OwnableEntity 要求的是
 * {@code EntityGetter level()}；接口是 Mixin 后加进来的，JVM 在类层级里找不到这个描述符的实现，
 * 就会抛 {@code AbstractMethodError: ... does not define or inherit ... 'EntityGetter level()'}。
 * 本测试用真实 Mob 直接调用接口方法，任何一次缺失都会让它失败（而不是等整合包上线才崩服）。
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class OwnableEntityBridgeGameTests {

    private static <T extends Mob> T place(GameTestHelper h, T mob) {
        BlockPos pos = h.absolutePos(new BlockPos(12, 2, 15));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        h.getLevel().addFreshEntity(mob);
        return mob;
    }

    /** 普通（非驯服类）生物经 Mixin 后必须实现 OwnableEntity 的全部抽象方法。 */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void vanillaMobSatisfiesOwnableContract(GameTestHelper h) {
        Pig pig = place(h, EntityType.PIG.create(h.getLevel()));
        h.assertTrue(pig instanceof OwnableEntity, "Mob mixin did not add OwnableEntity");

        OwnableEntity ownable = (OwnableEntity) pig;

        // level() 是抽象方法：缺失时这里会抛 AbstractMethodError —— 正是整合包崩溃点。
        EntityGetter getter = ownable.level();
        h.assertTrue(getter != null, "OwnableEntity.level() returned null");
        h.assertTrue(getter == h.getLevel(), "level() did not resolve to the entity's level");

        // getOwner() 上游会走会调用 level() 的路径；野生生物应为 null，且不得抛异常。
        h.assertTrue(ownable.getOwnerUUID() == null, "Wild mob reported an owner UUID");
        h.assertTrue(ownable.getOwner() == null, "Wild mob reported an owner entity");

        pig.discard();
        h.succeed();
    }

    /** 已驯契生物：第三方调用 level() / getOwner() 必须拿到主人实体且不抛异常。 */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedMobLevelAndOwnerWork(GameTestHelper h) {
        ServerPlayer owner = GenericOwnedRingGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not insert owner ServerPlayer");

        Zombie zombie = place(h, EntityType.ZOMBIE.create(h.getLevel()));
        SealedMobData.setOwner(zombie, owner);
        h.assertTrue(zombie instanceof OwnableEntity, "Mob mixin did not add OwnableEntity");

        OwnableEntity ownable = (OwnableEntity) zombie;
        h.assertTrue(zombie.level() == h.getLevel(), "Vanilla level() mismatch");

        EntityGetter getter = ownable.level();
        h.assertTrue(getter == h.getLevel(), "Sealed mob level() did not resolve to its level");
        h.assertTrue(owner.getUUID().equals(ownable.getOwnerUUID()), "Sealed mob lost its owner UUID");
        h.assertTrue(ownable.getOwner() == owner, "Sealed mob did not resolve its owner entity");

        zombie.discard();
        owner.discard();
        h.succeed();
    }
}
