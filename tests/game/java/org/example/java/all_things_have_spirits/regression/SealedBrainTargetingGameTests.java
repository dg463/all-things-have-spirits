package org.example.java.all_things_have_spirits.regression;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;

/**
 * 驯服的猪灵 / 猪灵蛮兵必须通过 Brain 的 {@code ATTACK_TARGET} 索敌。
 * <p>这两类生物不读 {@code Mob#target} 字段：{@code AbstractPiglin#getTarget} 直接读 Brain，
 * 旧实现只调用 {@code setTarget} 时它们会站着不打；这里验证 Brain 记忆、怒气写入，
 * 以及目标死亡后的清理。</p>
 */
@GameTestHolder("all_things_have_spirits")
@PrefixGameTestTemplate(false)
public final class SealedBrainTargetingGameTests {
    private static ServerPlayer owner(GameTestHelper h) {
        ServerPlayer owner = GenericOwnedRingGameTests.actor(h);
        h.assertTrue(h.getLevel().addFreshEntity(owner), "Could not add owner ServerPlayer");
        // 让原版猪灵的玩家感知不干扰索敌；findOwner 仍能通过实体表解析主人。
        owner.setInvisible(true);
        return owner;
    }

    /** 在 y=1 铺石台，避免 AI 寻路掉进虚空。 */
    private static void floor(GameTestHelper h) {
        for (int x = 4; x <= 12; x++) {
            for (int z = 4; z <= 12; z++) {
                h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(x, 1, z)),
                        Blocks.STONE.defaultBlockState());
            }
        }
    }

    private static <T extends Mob> T at(GameTestHelper h, T mob, int x, int z) {
        BlockPos pos = h.absolutePos(new BlockPos(x, 2, z));
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        h.assertTrue(h.getLevel().addFreshEntity(mob), "Could not add entity: " + mob.getType());
        return mob;
    }

    private static Spider enemy(GameTestHelper h, int x, int z) {
        Spider spider = at(h, EntityType.SPIDER.create(h.getLevel()), x, z);
        spider.setNoAi(true);
        spider.setHealth(2.0F);
        return spider;
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sealedPiglinAttacksEnemy(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        floor(h);
        Piglin piglin = at(h, EntityType.PIGLIN.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(piglin, owner);
        SealedMobGoals.install(piglin);
        Spider spider = enemy(h, 9, 8);

        h.runAfterDelay(5, () -> {
            h.assertTrue(spider.isDeadOrDying() || spider.getHealth() < 2.0F
                            || piglin.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == spider,
                    "Piglin Brain attack target is not the enemy");
            h.assertTrue(spider.isDeadOrDying() || piglin.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT),
                    "Piglin never got the anger memory required by its FIGHT activity");
            h.runAfterDelay(115, () -> {
                h.assertTrue(spider.isDeadOrDying() || spider.getHealth() < 2.0F,
                        "Piglin did not attack the enemy");
                piglin.discard();
                spider.discard();
                owner.discard();
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void sealedPiglinBruteAttacksEnemy(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        floor(h);
        PiglinBrute brute = at(h, EntityType.PIGLIN_BRUTE.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(brute, owner);
        SealedMobGoals.install(brute);
        Spider spider = enemy(h, 9, 8);

        h.runAfterDelay(5, () -> {
            h.assertTrue(spider.isDeadOrDying() || spider.getHealth() < 2.0F
                            || brute.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) == spider,
                    "Piglin brute Brain attack target is not the enemy");
            h.assertTrue(spider.isDeadOrDying() || brute.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT),
                    "Piglin brute never got the anger memory required by its FIGHT activity");
            h.runAfterDelay(115, () -> {
                h.assertTrue(spider.isDeadOrDying() || spider.getHealth() < 2.0F,
                        "Piglin brute did not attack the enemy");
                brute.discard();
                spider.discard();
                owner.discard();
                h.succeed();
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void sealedPiglinDoesNotTargetOwner(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        floor(h);
        Piglin piglin = at(h, EntityType.PIGLIN.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(piglin, owner);
        SealedMobGoals.install(piglin);

        h.runAfterDelay(40, () -> {
            h.assertTrue(owner.getHealth() == owner.getMaxHealth(),
                    "Sealed piglin damaged its owner");
            h.assertTrue(piglin.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).isEmpty(),
                    "Sealed piglin targeted something without any enemy present");
            h.assertTrue(piglin.getTarget() == null,
                    "Sealed piglin has a Brain target without any enemy present");
            piglin.discard();
            owner.discard();
            h.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void angerClearedWhenTargetDies(GameTestHelper h) {
        ServerPlayer owner = owner(h);
        floor(h);
        Piglin piglin = at(h, EntityType.PIGLIN.create(h.getLevel()), 8, 8);
        SealedMobData.setOwner(piglin, owner);
        SealedMobGoals.install(piglin);
        Spider spider = enemy(h, 9, 8);

        h.runAfterDelay(100, () -> {
            h.assertTrue(spider.isDeadOrDying(), "Piglin did not kill the enemy in time");
            h.runAfterDelay(20, () -> {
                h.assertFalse(piglin.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET),
                        "Brain attack target was not cleared after the target died");
                h.assertFalse(piglin.getBrain().hasMemoryValue(MemoryModuleType.ANGRY_AT),
                        "Brain anger memory was not cleared after the target died");
                piglin.discard();
                spider.discard();
                owner.discard();
                h.succeed();
            });
        });
    }
}
