package org.example.java.all_things_have_spirits.item;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 饲料：右键任意可繁殖的成年动物，使其进入求偶状态（原版繁殖前置条件），生存模式消耗 1 个。
 * 已驯服的狼 / 猫右键会被原版 mobInteract 抢走（坐下切换），所以真正的入口在 FeedEvents 的 EntityInteract 事件里。
 */
public class FeedItem extends Item {

    public FeedItem() {
        super(new Item.Properties());
    }

    /** 只有「可繁殖的成年动物且当前没在求偶」才生效，避免对幼崽 / 已在求偶的动物白白消耗。 */
    public static boolean canFeed(LivingEntity target) {
        if (!(target instanceof Animal animal)) {
            return false;
        }
        return !animal.isBaby() && animal.canFallInLove() && !animal.isInLove();
    }

    /** 喂食核心逻辑：进入求偶 + 进食音效 + 爱心，服务端扣 1 个（创造模式不扣）。 */
    public InteractionResult feed(ItemStack stack, Player player, LivingEntity target) {
        if (!(target instanceof Animal animal) || !canFeed(animal)) {
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide) {
            // 客户端只做动作预测，真正的状态改变在服务端
            return InteractionResult.SUCCESS;
        }
        animal.setInLove(player);
        Level level = animal.level();
        level.playSound(null, animal.getX(), animal.getY(), animal.getZ(),
                SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.7F, 1.1F);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART,
                    animal.getX(), animal.getY() + (double) animal.getBbHeight() * 0.6D, animal.getZ(),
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

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.all_things_have_spirits.feed.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
