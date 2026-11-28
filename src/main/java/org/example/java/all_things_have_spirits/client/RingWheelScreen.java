package org.example.java.all_things_have_spirits.client;

import org.example.java.all_things_have_spirits.Config;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import org.example.java.all_things_have_spirits.item.AllSoulsRingItem;
import org.example.java.all_things_have_spirits.network.ModNetwork;
import org.example.java.all_things_have_spirits.network.RingSelectPacket;
import org.joml.Matrix4f;

/**
 * 圆弧形轮盘：格数 = 已收容数量（3 只就是 3 格），每格画该生物的模型；
 * 鼠标指到哪格就高亮哪格，松开 X 提交。
 *
 * <p>绘制顺序很关键：所有扇区/圆盘先用立即模式一次性画完，再交给 {@link GuiGraphics}
 * 画物品、文字与实体模型。两套缓冲交错会导致轮盘逐帧闪烁。</p>
 */
@OnlyIn(Dist.CLIENT)
public class RingWheelScreen extends Screen {

    private static final double TAU = Math.PI * 2.0D;

    private final ItemStack stack;
    private final List<AllSoulsRingItem.StoredPet> pets;
    private final List<Entity> previews = new ArrayList<>();

    private int hovered;
    private int tickCount;
    private boolean closing;

    public RingWheelScreen(ItemStack stack) {
        super(Component.translatable("screen.all_things_have_spirits.ring"));
        this.stack = stack;
        this.pets = AllSoulsRingItem.getStored(stack);
        this.hovered = AllSoulsRingItem.selectedIndex(stack);
        if (this.hovered >= this.pets.size()) {
            this.hovered = 0;
        }
    }

    @Override
    protected void init() {
        buildPreviews();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void buildPreviews() {
        this.previews.clear();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        for (AllSoulsRingItem.StoredPet pet : this.pets) {
            Entity entity = null;
            try {
                entity = EntityType.loadEntityRecursive(pet.data().copy(), minecraft.level, loaded -> loaded);
            } catch (Exception ignored) {
                // 模组实体被移除等异常：这一格退化成文字
            }
            this.previews.add(entity);
        }
    }

    /** 兜底：界面收到按键松开事件时也按“松开 X 确认”处理。 */
    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (RingKeybinds.RING_WHEEL.matches(keyCode, scanCode)) {
            commitAndClose();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    /** 客户端 tick 检测到 X 松开时调用：把高亮格提交给服务端。 */
    public void commitAndClose() {
        if (this.closing) {
            return;
        }
        this.closing = true;
        if (this.hovered >= 0 && this.hovered < this.pets.size()) {
            ModNetwork.INSTANCE.sendToServer(new RingSelectPacket(this.hovered));
        }
        this.onClose();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.tickCount++;
        int cx = this.width / 2;
        int cy = this.height / 2;
        float outer = Math.min(this.width, this.height) * 0.36F;
        float inner = Math.max(38.0F, outer * 0.54F);
        int count = this.pets.size();
        double sector = TAU / Math.max(1, count);
        double startAngle = -Math.PI / 2.0D - sector / 2.0D;
        float cellRadius = (inner + outer) / 2.0F;
        float cellSize = Math.max(14.0F, Math.min(22.0F, (outer - inner) * 0.42F));

        // ---------- 第一段：全部多边形走同一条立即模式缓冲，不和 GUI 批处理交错 ----------
        fillQuad(guiGraphics, 0.0F, 0.0F, this.width, this.height, 0x7A000000);
        if (count > 0) {
            updateHover(mouseX, mouseY, cx, cy, inner, outer, sector, startAngle);
            int selected = AllSoulsRingItem.selectedIndex(this.stack);
            double gap = Math.min(0.05D, sector * 0.08D);
            for (int i = 0; i < count; i++) {
                double from = startAngle + sector * i + gap;
                double to = startAngle + sector * (i + 1) - gap;
                boolean hover = i == this.hovered;
                boolean chosen = i == selected;
                int color = hover && chosen ? 0xC08A6A20 : hover ? 0xB02F3348 : chosen ? 0xB06B4A16 : 0x8A1A1A24;
                fillSector(guiGraphics, cx, cy, inner, outer, from, to, color);
            }
            fillSector(guiGraphics, cx, cy, 0.0F, inner * 0.92F, 0.0D, TAU, 0xD0101018);
            fillSector(guiGraphics, cx, cy, inner * 0.92F, inner * 0.98F, 0.0D, TAU, 0x60FFFFFF);
            for (int i = 0; i < count; i++) {
                double angle = startAngle + sector * (i + 0.5D);
                float x = (float) (cx + Math.cos(angle) * cellRadius);
                float y = (float) (cy + Math.sin(angle) * cellRadius);
                fillSector(guiGraphics, x, y, 0.0F, cellSize, 0.0D, TAU, 0x66000000);
            }
        }

        // ---------- 第二段：GUI 层（物品/文字/实体） ----------
        if (count <= 0) {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable("screen.all_things_have_spirits.ring.empty"),
                    cx, cy, 0xFFFFFF);
            return;
        }
        guiGraphics.renderItem(this.stack, cx - 8, cy - 26);
        guiGraphics.drawCenteredString(this.font, count + "/" + Config.allSoulsRingCapacity,
                cx, cy - 4, 0xFFFFD27F);

        for (int i = 0; i < count; i++) {
            double angle = startAngle + sector * (i + 0.5D);
            float x = (float) (cx + Math.cos(angle) * cellRadius);
            float y = (float) (cy + Math.sin(angle) * cellRadius);
            Entity preview = i < this.previews.size() ? this.previews.get(i) : null;
            if (preview != null) {
                renderPet(guiGraphics, preview, x, y, cellSize);
            }
        }
        // 实体在这一行之前全部入批，名字抬到 z=250 后画，保证不被模型挡住
        guiGraphics.flush();
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(0.0F, 0.0F, 250.0F);
        for (int i = 0; i < count; i++) {
            double angle = startAngle + sector * (i + 0.5D);
            float x = (float) (cx + Math.cos(angle) * cellRadius);
            float y = (float) (cy + Math.sin(angle) * cellRadius);
            int nameColor = i == this.hovered ? 0xFFFFFF : 0xBFBFBF;
            guiGraphics.drawCenteredString(this.font, shortName(this.pets.get(i).name()),
                    (int) x, (int) (y + cellSize + 1.0F), nameColor);
        }
        pose.popPose();

        guiGraphics.drawCenteredString(this.font,
                Component.translatable("screen.all_things_have_spirits.ring.hint"),
                cx, this.height - 20, 0xA0A0A0);
    }

    private void updateHover(int mouseX, int mouseY, int cx, int cy, float inner, float outer,
                             double sector, double startAngle) {
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist < inner * 0.92D || dist > outer * 1.10D) {
            return;
        }
        double angle = Math.atan2(dy, dx);
        double relative = ((angle - startAngle) % TAU + TAU) % TAU;
        int index = (int) (relative / sector);
        if (index >= this.pets.size()) {
            index = this.pets.size() - 1;
        }
        this.hovered = Math.max(0, index);
    }

    private static String shortName(String name) {
        if (name == null || name.isEmpty()) {
            return "?";
        }
        return name.length() <= 8 ? name : name.substring(0, 8) + "…";
    }

    /**
     * 画一只 GUI 里的生物。变换与 {@code InventoryScreen#renderEntityInInventory} 一致：
     * 正向缩放 + 绕 Z 180° 把模型立正 + 绕 Y 180° 让正面朝向镜头（少了 Y 180° 就是屁股朝人）。
     */
    private void renderPet(GuiGraphics guiGraphics, Entity entity, float x, float y, float cellSize) {
        float height = Math.max(0.5F, entity.getBbHeight());
        float width = Math.max(0.5F, entity.getBbWidth());
        float scale = Math.min(cellSize * 1.7F / height, cellSize * 1.5F / width);
        scale = Math.max(4.0F, Math.min(26.0F, scale));
        PoseStack pose = guiGraphics.pose();
        pose.pushPose();
        pose.translate(x, y, 50.0F);
        // 与 InventoryScreen 一致：正缩放 + 绕 Z 180° 立正即可正面朝镜头；
        // 再绕 Y 转 180° 会变成背面，z 轴取负则会前后镜像。
        pose.scale(scale, scale, scale);
        pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.translate(0.0F, -height / 2.0F, 0.0F);
        try {
            entity.setYRot(0.0F);
            entity.setXRot(0.0F);
            entity.tickCount = this.tickCount;
            Minecraft.getInstance().getEntityRenderDispatcher().render(entity, 0.0D, 0.0D, 0.0D,
                    0.0F, 0.0F, pose, guiGraphics.bufferSource(), LightTexture.FULL_BRIGHT);
        } catch (Exception ignored) {
            // 单个实体渲染失败不影响整个轮盘
        }
        pose.popPose();
    }

    /** 立即模式填充矩形（与扇区共用一条缓冲，保证不穿插 GUI 批处理）。 */
    private static void fillQuad(GuiGraphics guiGraphics, float x0, float y0, float x1, float y1, int argb) {
        Matrix4f matrix = guiGraphics.pose().last().pose();
        beginPolys();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        vertex(buffer, matrix, x0, y0, argb);
        vertex(buffer, matrix, x1, y0, argb);
        vertex(buffer, matrix, x1, y1, argb);
        vertex(buffer, matrix, x0, y1, argb);
        BufferUploader.drawWithShader(buffer.end());
        endPolys();
    }

    /** 在 GUI 平面里画一块环形扇区（inner=0 时就是圆）。 */
    private static void fillSector(GuiGraphics guiGraphics, float cx, float cy, float inner, float outer,
                                   double start, double end, int argb) {
        if (outer <= inner || end <= start) {
            return;
        }
        Matrix4f matrix = guiGraphics.pose().last().pose();
        int steps = Math.max(3, (int) Math.ceil((end - start) / 0.10D));
        beginPolys();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i <= steps; i++) {
            double t = start + (end - start) * i / steps;
            float cos = (float) Math.cos(t);
            float sin = (float) Math.sin(t);
            vertex(buffer, matrix, cx + cos * inner, cy + sin * inner, argb);
            vertex(buffer, matrix, cx + cos * outer, cy + sin * outer, argb);
        }
        BufferUploader.drawWithShader(buffer.end());
        endPolys();
    }

    private static void beginPolys() {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
    }

    private static void endPolys() {
        RenderSystem.enableCull();
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int argb) {
        float alpha = ((argb >> 24) & 0xFF) / 255.0F;
        float red = ((argb >> 16) & 0xFF) / 255.0F;
        float green = ((argb >> 8) & 0xFF) / 255.0F;
        float blue = (argb & 0xFF) / 255.0F;
        buffer.vertex(matrix, x, y, 0.0F).color(red, green, blue, alpha).endVertex();
    }
}
