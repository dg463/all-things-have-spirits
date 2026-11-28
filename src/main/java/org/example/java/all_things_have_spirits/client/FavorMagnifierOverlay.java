package org.example.java.all_things_have_spirits.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.attribute.FavorAttributes;

import java.util.Optional;

/**
 * 好感度放大镜的准心提示：手持放大镜时，看向一个「主人是自己」的非玩家生物，
 * 就在准心右侧画出它当前的好感等级图标（0 级 .. 5 级）。
 * 不是自己的生物一律不显示；好感 0 级显示空心心形 favor_0。
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID, value = Dist.CLIENT)
public final class FavorMagnifierOverlay {

    /** 放大镜比原版准心看得远：最多 8 格。 */
    private static final double REACH = 8.0D;

    private static final ResourceLocation HEART_0 = texture("favor_0");
    private static final ResourceLocation HEART_1 = texture("favor_1");
    private static final ResourceLocation HEART_2 = texture("favor_2");
    private static final ResourceLocation HEART_3 = texture("favor_3");
    private static final ResourceLocation HEART_4 = texture("favor_4");
    private static final ResourceLocation HEART_5 = texture("favor_5");
    private static final ResourceLocation[] HEARTS = {HEART_0, HEART_1, HEART_2, HEART_3, HEART_4, HEART_5};

    private FavorMagnifierOverlay() {
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(All_things_have_spirits.MODID, "textures/gui/" + name + ".png");
    }

    /** 挂在准心覆盖层的后置绘制上，保证图标画在准心之后、不被遮住。 */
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
        if (!isHoldingMagnifier(player)) {
            return;
        }
        LivingEntity target = findTarget(minecraft, player, event.getPartialTick());
        if (target == null) {
            return;
        }
        if (!isOwnedBy(target, player)) {
            return;
        }
        int level = Mth.ceil(FavorAttributes.getLevel(target));
        if (level < 0 || level >= HEARTS.length) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int x = minecraft.getWindow().getGuiScaledWidth() / 2 + 9;
        int y = minecraft.getWindow().getGuiScaledHeight() / 2 - 8;
        graphics.blit(HEARTS[level], x, y, 0, 0, 16, 16, 16, 16);
    }

    /** 只有主人是当前玩家自己的生物才显示好感等级（狼/猫/鹦鹉/马等 OwnableEntity）。 */
    private static boolean isOwnedBy(Entity entity, Player player) {
        return entity instanceof OwnableEntity ownable && player.getUUID().equals(ownable.getOwnerUUID());
    }

    private static boolean isHoldingMagnifier(Player player) {
        return player.getMainHandItem().is(All_things_have_spirits.FAVOR_MAGNIFIER.get())
                || player.getOffhandItem().is(All_things_have_spirits.FAVOR_MAGNIFIER.get());
    }

    /** 先看原版准心已经选中的实体，没有再做一次 8 格射线（会被方块遮挡截断）。 */
    private static LivingEntity findTarget(Minecraft minecraft, LocalPlayer player, float partialTick) {
        Entity crosshair = minecraft.crosshairPickEntity;
        if (isTarget(crosshair)) {
            return (LivingEntity) crosshair;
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
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : minecraft.level.getEntities(player, search, FavorMagnifierOverlay::isTarget)) {
            Optional<Vec3> hit = entity.getBoundingBox().inflate(entity.getPickRadius()).clip(start, end);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = start.distanceToSqr(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = (LivingEntity) entity;
            }
        }
        return best;
    }

    private static boolean isTarget(Entity entity) {
        return entity instanceof LivingEntity && !(entity instanceof Player) && entity.isPickable();
    }
}
