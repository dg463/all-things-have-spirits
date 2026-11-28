package org.example.java.all_things_have_spirits.frisbee;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 飞盘：右键掷出，飞出去后撞方块弹跳，过一会儿自动飞回手里。 */
public class FrisbeeItem extends Item {
    public FrisbeeItem() {
        super(new Item.Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            FrisbeeEntity frisbee = new FrisbeeEntity(level, player, stack.copyWithCount(1));
            frisbee.setPos(player.getX(), player.getEyeY() - 0.15D, player.getZ());
            frisbee.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.6F, 0.3F);
            level.addFreshEntity(frisbee);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.TRIDENT_THROW,
                    SoundSource.PLAYERS, 1.0F, 1.2F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 10);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
