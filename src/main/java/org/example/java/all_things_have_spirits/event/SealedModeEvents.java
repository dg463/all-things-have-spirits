package org.example.java.all_things_have_spirits.event;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobMode;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;

/**
 * 已驯服生物的模式切换：空手右键自己的驯服生物，循环「跟随 → 待命 → 游荡 → 跟随」。
 * <p>村民/流浪商人右键是交易、马类右键是骑乘，保留它们自己的交互不抢。动物状态与服务端一致。</p>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public final class SealedModeEvents {
    private SealedModeEvents() {
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!Config.sealModeSwitch) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().isEmpty()) {
            return;
        }
        if (!(event.getTarget() instanceof Mob mob) || !SealedMobData.isSealed(mob)) {
            return;
        }
        // 诡厄巫法自有仆从/生物：交给它自己的指令系统，不使用本模组的三态右键切换。
        if (GoetyOwnershipCompat.isNativeOwnedMob(mob)) {
            return;
        }
        // 村民交易、马类骑乘等有自己的右键行为，不拦截。
        if (mob instanceof AbstractVillager || mob instanceof AbstractHorse) {
            return;
        }
        Player player = event.getEntity();
        if (!SealedMobData.isOwner(mob, player)) {
            return;
        }
        // 客户端也取消，避免原版宠物（狼/猫）再叠加一次「坐下」切换。
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (player.level().isClientSide()) {
            return;
        }
        SealedMobMode next = SealedMobData.getMode(mob).next();
        SealedMobData.setMode(mob, next);
        player.displayClientMessage(Component.translatable(
                "message.all_things_have_spirits.seal_mode",
                Component.translatable("message.all_things_have_spirits.seal_mode." + next.key())), true);
    }
}