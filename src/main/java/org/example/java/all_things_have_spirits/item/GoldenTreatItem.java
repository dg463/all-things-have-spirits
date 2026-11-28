package org.example.java.all_things_have_spirits.item;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.example.java.all_things_have_spirits.attribute.FavorAttributes;

/**
 * 金骨头 / 金鳕鱼：右键喂给指定的狼 / 猫，100% 直接驯服，并使其获得与金苹果完全相同的药水效果。
 * 效果表在运行时从金苹果读取，避免和原版数值脱节。
 */
public class GoldenTreatItem extends Item {
    private final Predicate<LivingEntity> canFeed;
    private final String entityLangKey;

    public GoldenTreatItem(Predicate<LivingEntity> canFeed, String entityLangKey) {
        super(new Item.Properties().rarity(Rarity.RARE));
        this.canFeed = canFeed;
        this.entityLangKey = entityLangKey;
    }

    /** 该物品是否对该生物生效（金骨头只认狼、金鳕鱼只认猫）。 */
    public boolean canFeed(Entity target) {
        return target instanceof LivingEntity living && this.canFeed.test(living);
    }

    /**
     * 喂食核心逻辑：野生则 100% 驯服，然后叠金苹果药水效果、音效、爱心，生存模式扣 1 个。
     * 既被 {@link #interactLivingEntity} 使用，也被 EntityInteract 事件使用（后者能抢在原版坐姿切换之前）。
     */
    public InteractionResult feed(ItemStack stack, Player player, LivingEntity target) {
        if (!this.canFeed.test(target)) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Level level = target.level();
        tameIfWild(target, player);
        applyGoldenAppleEffects(target, player.getRandom());
        // 金骨头 / 金鳕鱼喂宠物：+10 好感度
        FavorAttributes.addFavor(target, 10);
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.7F, 1.1F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART,
                    target.getX(), target.getY() + (double) target.getBbHeight() * 0.8D, target.getZ(),
                    4, 0.3D, 0.3D, 0.3D, 0.0D);
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        return feed(stack, player, target);
    }

    /**
     * 未驯服的宠物被喂食时无条件驯服：与原版骨头 / 鳕鱼的成功分支一致（认主、坐下、爱心），
     * 但去掉 1/3 概率，保证一次成功。
     */
    private static void tameIfWild(LivingEntity target, Player player) {
        if (!(target instanceof TamableAnimal tamable) || tamable.isTame()) {
            return;
        }
        tamable.tame(player);
        tamable.setPersistenceRequired();
        tamable.setOrderedToSit(true);
        if (tamable.level() instanceof ServerLevel serverLevel) {
            serverLevel.broadcastEntityEvent(tamable, EntityEvent.TAMING_SUCCEEDED);
        }
    }

    private static void applyGoldenAppleEffects(LivingEntity target, RandomSource random) {
        FoodProperties food = new ItemStack(Items.GOLDEN_APPLE).getFoodProperties(null);
        if (food == null) {
            return;
        }
        for (Pair<MobEffectInstance, Float> entry : food.getEffects()) {
            float chance = entry.getSecond() == null ? 0.0F : entry.getSecond();
            if (entry.getFirst() == null || chance <= 0.0F) {
                continue;
            }
            if (random.nextFloat() < chance) {
                target.addEffect(new MobEffectInstance(entry.getFirst()));
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.all_things_have_spirits.golden_treat.tooltip",
                Component.translatable(this.entityLangKey)).withStyle(ChatFormatting.GRAY));
    }
}
