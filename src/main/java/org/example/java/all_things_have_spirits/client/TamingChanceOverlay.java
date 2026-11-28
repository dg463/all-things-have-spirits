package org.example.java.all_things_have_spirits.client;

import java.util.Locale;
import java.util.Optional;
import javax.annotation.Nullable;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealPolicy;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.item.TamingContractSealItem;

/**
 * 手持驯契印 / 镇王印对准生物时，在准心右侧实时显示当前的动态捕获概率。
 * <p>
 * 全部在客户端用同步过来的血量计算，不需要服务端往返；显示范围夹在
 * {@code [minDisplayChance, 1.0]}（默认 0.01% ~ 100%）。已经是自己宠物的目标
 * 右键是「同步」而不是概率，故不显示数字。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, value = Dist.CLIENT)
public final class TamingChanceOverlay {
    /** 与放大镜一致：最多看到 8 格。 */
    private static final double REACH = 8.0D;

    private TamingChanceOverlay() {
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGuiOverlayEvent.Post event) {
        if (!event.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.options.hideGui) {
            return;
        }
        SealPolicy policy = heldPolicy(player);
        if (policy == null) {
            return;
        }
        Mob target = findTarget(minecraft, player, event.getPartialTick());
        if (target == null) {
            return;
        }
        // 已经属于自己的宠物：右键是同步而不是掷概率，不显示数字。
        if (target instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID())) {
            return;
        }
        boolean boss = SealedMobData.isBoss(target);
        String text;
        if (boss && !policy.canTameBoss()) {
            text = "--";
        } else {
            text = formatChance(policy.dynamicChance(target, player, boss));
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int x = minecraft.getWindow().getGuiScaledWidth() / 2 + 9;
        int y = minecraft.getWindow().getGuiScaledHeight() / 2 - 4;
        int width = minecraft.font.width(text);
        graphics.fill(x - 2, y - 2, x + width + 2, y + 9, 0x90000000);
        graphics.drawString(minecraft.font, text, x, y, 0xFFFFFF, true);
    }

    /** 概率转显示文本：封顶 100%，下限用配置（默认 0.01%）。 */
    private static String formatChance(float chance) {
        double percent = Math.max(Config.minDisplayChance, Math.min(1.0D, chance)) * 100.0D;
        if (percent >= 99.95D) {
            return "100%";
        }
        if (percent < 1.0D) {
            return String.format(Locale.ROOT, "%.2f%%", percent);
        }
        return String.format(Locale.ROOT, "%.1f%%", percent);
    }

    @Nullable
    private static SealPolicy heldPolicy(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof TamingContractSealItem seal) {
            return seal.policy();
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof TamingContractSealItem seal) {
            return seal.policy();
        }
        return null;
    }

    /** 先看原版准心已经选中的实体，没有再做一次 8 格射线（被方块遮挡会截断）。 */
    @Nullable
    private static Mob findTarget(Minecraft minecraft, LocalPlayer player, float partialTick) {
        Entity crosshair = minecraft.crosshairPickEntity;
        if (crosshair instanceof Mob mob) {
            return mob;
        }
        if (minecraft.level == null) {
            return null;
        }
        Vec3 start = player.getEyePosition(partialTick);
        Vec3 end = start.add(player.getViewVector(partialTick).scale(REACH));
        HitResult blockHit = player.pick(REACH, partialTick, false);
        if (blockHit.getType() == HitResult.Type.BLOCK) {
            end = blockHit.getLocation();
        }
        AABB search = new AABB(start, end).inflate(1.0D);
        Mob best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : minecraft.level.getEntities(player, search, TamingChanceOverlay::isPickableMob)) {
            Optional<Vec3> hit = entity.getBoundingBox().inflate(entity.getPickRadius()).clip(start, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = start.distanceToSqr(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = (Mob) entity;
            }
        }
        return best;
    }

    private static boolean isPickableMob(Entity entity) {
        return entity instanceof Mob && entity.isPickable();
    }
}