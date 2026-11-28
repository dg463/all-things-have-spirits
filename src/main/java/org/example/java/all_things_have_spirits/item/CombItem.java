package org.example.java.all_things_have_spirits.item;

import org.example.java.all_things_have_spirits.Config;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.attribute.FavorAttributes;
import org.example.java.all_things_have_spirits.network.CombNetwork;

/**
 * 梳子：对自己的宠物长按右键 2 秒（40 tick），播放原版刷子动画。
 *
 * <p>注意：已驯服宠物的原版 mobInteract 会先处理「右键坐下」并返回 SUCCESS，
 * 物品的 interactLivingEntity 根本收不到这次交互（金骨头也遇到过同样的问题），
 * 所以服务端无法可靠地自己 startUsingItem。这里的做法是：
 * 客户端负责动画（CombClientTick），动画自然播完时客户端发 C2S 包，
 * 服务端在 {@link #completeBrush(ServerPlayer, int)} 里重新校验归属 / 距离 / 手持 / 冷却后再结算。
 * 冷却中右键完全静默（不播动画、也不让宠物坐下）。
 */
public class CombItem extends Item {


    /** 梳毛期间允许的最大距离（格）。 */
    private static final double MAX_DISTANCE_SQR = 16.0D;

    /** 刷子音效间隔（tick）。 */
    private static final int SOUND_INTERVAL = 8;

    /** 冷却截止时间存在生物自己的持久化数据里，随存档保存。 */
    public static final String COOLDOWN_KEY = "comb_cooldown_until";

    public CombItem(Properties properties) {
        super(properties);
    }

    /** 该生物是否还在梳毛冷却中。 */
    public static boolean isOnCooldown(LivingEntity target) {
        return remainingCooldown(target) > 0L;
    }

    /** 剩余冷却 tick（不在冷却中返回 0）。 */
    public static long remainingCooldown(LivingEntity target) {
        long remaining = target.getPersistentData().getLong(COOLDOWN_KEY) - target.level().getGameTime();
        return Math.max(0L, remaining);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return Config.combUseTicks;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BRUSH;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        // 不是自己的宠物：保留原版交互（坐下 / 繁殖 / 驯服等）
        if (!isOwnedBy(target, player)) {
            return InteractionResult.PASS;
        }
        // 自己的宠物：消耗掉这次交互，动画由客户端播放，结算由客户端发包触发
        return InteractionResult.SUCCESS;
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (!level.isClientSide() || !(living instanceof Player player)) {
            return;
        }
        int used = Config.combUseTicks - remainingUseDuration;
        if (used <= 0 || used % SOUND_INTERVAL != 0) {
            return;
        }
        Entity entity = player.level().getEntity(CombNetwork.getClientTarget());
        if (entity != null) {
            level.playSound(player, entity.getX(), entity.getY(), entity.getZ(),
                    SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.6F, 1.0F);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity living) {
        if (level.isClientSide()) {
            int entityId = CombNetwork.takeClientTarget();
            if (entityId != 0) {
                CombNetwork.sendFinish(entityId);
            }
        }
        return stack;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide()) {
            // 提前松手：这次不算完成，也不会发包
            CombNetwork.clearClientTarget();
        }
    }

    /**
     * 服务端唯一结算入口：由客户端「动画播完」发来的包触发。
     * 逐条校验，任一失败都静默返回 false（防伪包、防连点重复结算）。
     */
    public static boolean completeBrush(ServerPlayer player, int entityId) {
        Entity entity = player.level().getEntity(entityId);
        if (!(entity instanceof LivingEntity target) || !target.isAlive()) {
            return false;
        }
        if (!isOwnedBy(target, player)) {
            return false;
        }
        if (!holdsComb(player)) {
            return false;
        }
        if (player.distanceToSqr(target) > MAX_DISTANCE_SQR) {
            return false;
        }
        if (isOnCooldown(target)) {
            // 冷却先判后写：重复包会在这里被挡掉
            return false;
        }
        RandomSource random = player.getRandom();
        long cooldown = (Config.combCooldownMinSeconds * 20L)
                + random.nextInt((int) ((Config.combCooldownMaxSeconds * 20L) - (Config.combCooldownMinSeconds * 20L)) + 1);
        target.getPersistentData().putLong(COOLDOWN_KEY, player.level().getGameTime() + cooldown);
        FavorAttributes.addFavor(target, 1 + random.nextInt(3));
        CombNetwork.send(player, target.getId(), (int) cooldown);
        if (target instanceof Cat cat && random.nextFloat() < 0.25F) {
            giveCatGift(player, cat);
        }
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART,
                    target.getX(), target.getY() + (double) target.getBbHeight() * 0.8D, target.getZ(),
                    3, 0.3D, 0.3D, 0.3D, 0.0D);
        }
        return true;
    }

    private static boolean holdsComb(Player player) {
        return player.getMainHandItem().is(All_things_have_spirits.COMB.get())
                || player.getOffhandItem().is(All_things_have_spirits.COMB.get());
    }

    private static boolean isOwnedBy(Entity entity, Player player) {
        return entity instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID());
    }

    /** 原版「猫的礼物」：用 minecraft:gameplay/cat_morning_gift 战利品表，掉在猫脚下。 */
    private static void giveCatGift(Player player, Cat cat) {
        if (!(cat.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        LootTable table = serverLevel.getServer().getLootData().getLootTable(BuiltInLootTables.CAT_MORNING_GIFT);
        LootParams params = new LootParams.Builder(serverLevel)
                .withParameter(LootContextParams.ORIGIN, cat.position())
                .withParameter(LootContextParams.THIS_ENTITY, cat)
                .withLuck(player.getLuck())
                .create(LootContextParamSets.GIFT);
        for (ItemStack gift : table.getRandomItems(params)) {
            cat.spawnAtLocation(gift);
        }
    }
}
