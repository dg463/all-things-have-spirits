package org.example.java.all_things_have_spirits.mixin.client;

import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BeaconScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.block.PinkBeaconEffects;
import org.example.java.all_things_have_spirits.client.PinkBeaconScreenAccess;
import org.example.java.all_things_have_spirits.block.PinkBeaconSelection;
import org.example.java.all_things_have_spirits.mixin.BeaconMenuAccessor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 粉色信标界面：把原版「辅助效果」区改成 2×2 图标槽位，并维护“待确认”的 3 个选择。
 * <ul>
 *     <li>左上格固定显示生命恢复（满级自动附带、不占选择名额），其余 3 格是本次的待确认选择；</li>
 *     <li>点主效果按钮只会填充本地 pending，点击后立即刷新面板；点确定才一次性提交服务端；</li>
 *     <li>原版辅助区只有生命恢复按钮 (144,47) 和默认隐藏的升级按钮 (168,47)，对粉色信标已无意义，
 *         只隐藏这两个按钮；确定 (164,107)/取消 (190,107) 保持可见可用；</li>
 *     <li>原版效果表不再全局替换：只在这个粉色界面里把急迫→活力、跳跃提升→健壮，普通信标保持原版。</li>
 * </ul>
 */
@Mixin(BeaconScreen.class)
public abstract class BeaconScreenSelectionMixin implements PinkBeaconScreenAccess {

    private static final ResourceLocation ATS_BEACON_TEXTURE = new ResourceLocation("textures/gui/container/beacon.png");
    private static final int ICON_SIZE = 18;
    private static final int CELL_SIZE = 22;
    /** 空格子的 22×22 灰色按钮底图（用户提供的材质）。 */
    private static final ResourceLocation EMPTY_CELL_TEXTURE =
            new ResourceLocation("all_things_have_spirits", "textures/gui/pink_beacon_cell_empty.png");
    private static final int SECONDARY_PANEL_X = 140;
    /** 只隐藏辅助区上半部分（y < top+100）的效果按钮，确定/取消在 y = top+107，必须保留。 */
    private static final int SECONDARY_PANEL_MAX_Y = 100;
    /** 2×2 面板格子相对 GUI 左上角的位置与间距。 */
    private static final int CELL_PANEL_X = 144;
    private static final int CELL_PANEL_Y = 46;
    private static final int CELL_STEP_X = 24;
    private static final int CELL_STEP_Y = 25;
    /** 原版按钮贴图 v=219 那一行的 4 帧（帧宽 = 按钮宽 22）：常态 0 / 选中蓝框 22 / 禁用 44 / 悬停 66。 */
    private static final int FRAME_V = 219;
    private static final int FRAME_SELECTED_U = 22;
    private static final int FRAME_HOVERED_U = 66;

    @Shadow
    @Final
    private List<?> beaconButtons;

    @Unique
    private final MobEffect[] ats$pending = new MobEffect[PinkBeaconSelection.MAX_PICKS];
    @Unique
    private int ats$replaceIndex;
    @Unique
    private boolean ats$pendingInitialized;

    @Inject(method = "init", at = @At("TAIL"))
    private void ats$onInit(CallbackInfo ci) {
        BeaconMenu menu = ats$beaconMenu();
        if (menu == null) {
            return;
        }
        ContainerData data = ((BeaconMenuAccessor) (Object) menu).ats$getData();
        if (!PinkBeaconEffects.isPinkBeaconData(data.get(1))) {
            return;
        }
        ats$ensurePendingInitialized(data);
        ats$hideSecondaryButtons(menu, data);
        ats$swapEffectTable();
    }

    /**
     * 打开界面时菜单的 data slot 还没同步到客户端（{@code init} 里读到的是 0），所以不能只在 init 里初始化；
     * 等真正的粉色数据到达后（containerTick / updateButtons）再从服务端选择回填。
     * 否则面板永远显示为空，用户重新点选后「确定」还会用少量新选择覆盖掉原来的 3 个效果。
     */
    @Unique
    private void ats$ensurePendingInitialized(net.minecraft.world.inventory.ContainerData data) {
        if (this.ats$pendingInitialized || !PinkBeaconEffects.isPinkBeaconData(data.get(1))) {
            return;
        }
        this.ats$pendingInitialized = true;
        if (ats$hasPendingPicks()) {
            // 用户已经手动点过效果，不要用服务端旧数据覆盖
            return;
        }
        Arrays.fill(this.ats$pending, null);
        List<MobEffect> picks = PinkBeaconEffects.decodeSelection(data.get(1), data.get(2));
        for (int i = 0; i < picks.size() && i < this.ats$pending.length; i++) {
            this.ats$pending[i] = picks.get(i);
        }
        this.ats$replaceIndex = 0;
    }

    /** 每次重建按钮（进入界面/点选效果）后，重新隐藏辅助区按钮并重新换表。 */
    @Inject(method = "updateButtons", at = @At("TAIL"))
    private void ats$afterButtonRebuild(CallbackInfo ci) {
        BeaconMenu menu = ats$beaconMenu();
        if (menu == null) {
            return;
        }
        ats$ensurePendingInitialized(((BeaconMenuAccessor) (Object) menu).ats$getData());
        if (!PinkBeaconEffects.isPinkBeaconData(((BeaconMenuAccessor) (Object) menu).ats$getData().get(1))) {
            return;
        }
        ats$hideSecondaryButtons(menu, ((BeaconMenuAccessor) (Object) menu).ats$getData());
        ats$swapEffectTable();
    }

    @Inject(method = "containerTick", at = @At("TAIL"))
    private void ats$onContainerTick(CallbackInfo ci) {
        BeaconMenu menu = ats$beaconMenu();
        if (menu == null) {
            return;
        }
        ats$ensurePendingInitialized(((BeaconMenuAccessor) (Object) menu).ats$getData());
        ats$hideSecondaryButtons(menu, ((BeaconMenuAccessor) (Object) menu).ats$getData());
    }

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void ats$renderSelectionPanel(GuiGraphics guiGraphics, int mouseX, int mouseY, CallbackInfo ci) {
        BeaconMenu menu = ats$beaconMenu();
        if (menu == null) {
            return;
        }
        ContainerData data = ((BeaconMenuAccessor) (Object) menu).ats$getData();
        if (!PinkBeaconEffects.isPinkBeaconData(data.get(1)) || data.get(0) < 4) {
            return;
        }
        // renderLabels 的坐标系已经平移到 GUI 左上角，所以这里用局部坐标 (144/168, 46/71)。
        int hovered = ats$cellAt(mouseX, mouseY);
        for (int i = 0; i < 4; i++) {
            MobEffect effect = i == 0 ? MobEffects.REGENERATION : this.ats$pending[i - 1];
            int x = CELL_PANEL_X + CELL_STEP_X * (i % 2);
            int y = CELL_PANEL_Y + CELL_STEP_Y * (i / 2);
            if (effect == null) {
                guiGraphics.blit(EMPTY_CELL_TEXTURE, x, y, 0, 0, CELL_SIZE, CELL_SIZE, 22, 22);
            } else {
                // 已选格子常亮原版蓝色选中帧，鼠标悬停时换成原版悬停帧（与 BeaconScreenButton.renderWidget 的帧顺序一致）。
                int u = i == hovered ? FRAME_HOVERED_U : FRAME_SELECTED_U;
                guiGraphics.blit(ATS_BEACON_TEXTURE, x, y, u, FRAME_V, CELL_SIZE, CELL_SIZE);
                guiGraphics.blit(x + 2, y + 2, 0, ICON_SIZE, ICON_SIZE,
                        Minecraft.getInstance().getMobEffectTextures().get(effect));
            }
        }
    }

    /** 鼠标悬停时在光标旁显示效果名称（原版按钮同样有名称浮窗）；空格子不显示。 */
    @Inject(method = "render", at = @At("TAIL"))
    private void ats$renderPanelTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick,
            CallbackInfo ci) {
        BeaconMenu menu = ats$beaconMenu();
        if (menu == null) {
            return;
        }
        ContainerData data = ((BeaconMenuAccessor) (Object) menu).ats$getData();
        if (!PinkBeaconEffects.isPinkBeaconData(data.get(1)) || data.get(0) < 4) {
            return;
        }
        int cell = ats$cellAt(mouseX, mouseY);
        if (cell < 0) {
            return;
        }
        MobEffect effect = cell == 0 ? MobEffects.REGENERATION : this.ats$pending[cell - 1];
        if (effect == null) {
            return;
        }
        guiGraphics.renderTooltip(Minecraft.getInstance().font, effect.getDisplayName(), mouseX, mouseY);
    }

    /** 命中测试：返回鼠标所在格子的下标（0 = 生命恢复，1..3 = 待确认选择），不在任何格子内返回 -1。 */
    @Unique
    private int ats$cellAt(int mouseX, int mouseY) {
        int left = ((AbstractContainerScreenAccessor) (Object) this).ats$getLeftPos();
        int top = ((AbstractContainerScreenAccessor) (Object) this).ats$getTopPos();
        for (int i = 0; i < 4; i++) {
            int x = left + CELL_PANEL_X + CELL_STEP_X * (i % 2);
            int y = top + CELL_PANEL_Y + CELL_STEP_Y * (i / 2);
            if (mouseX >= x && mouseX < x + CELL_SIZE && mouseY >= y && mouseY < y + CELL_SIZE) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public MobEffect[] ats$getPendingPicks() {
        return this.ats$pending;
    }

    @Override
    public void ats$addPendingPick(MobEffect effect) {
        this.ats$replaceIndex = PinkBeaconSelection.addPick(this.ats$pending, this.ats$replaceIndex, effect);
    }

    @Override
    public boolean ats$hasPendingPicks() {
        for (MobEffect effect : this.ats$pending) {
            if (effect != null) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private BeaconMenu ats$beaconMenu() {
        AbstractContainerMenu menu = ((AbstractContainerScreen<?>) (Object) this).getMenu();
        return menu instanceof BeaconMenu beaconMenu ? beaconMenu : null;
    }

    /** 只对粉色信标生效：隐藏辅助区（x >= leftPos+140 且 y < topPos+100）的原版效果按钮。 */
    @Unique
    private void ats$hideSecondaryButtons(BeaconMenu menu, ContainerData data) {
        if (!PinkBeaconEffects.isPinkBeaconData(data.get(1))) {
            return;
        }
        int left = ((AbstractContainerScreenAccessor) (Object) this).ats$getLeftPos();
        int top = ((AbstractContainerScreenAccessor) (Object) this).ats$getTopPos();
        for (Object button : this.beaconButtons) {
            if (button instanceof AbstractWidget widget
                    && widget.getX() >= left + SECONDARY_PANEL_X
                    && widget.getY() < top + SECONDARY_PANEL_MAX_Y) {
                widget.visible = false;
            }
        }
    }

    /** 只在粉色界面把“急迫/跳跃提升”两个按钮换成“活力/健壮”，普通信标界面不动。 */
    @Unique
    private void ats$swapEffectTable() {
        for (Object button : this.beaconButtons) {
            if (button instanceof BeaconButtonAccess power && power.ats$isPrimary()) {
                MobEffect effect = power.ats$getEffect();
                if (effect == MobEffects.DIG_SPEED) {
                    power.ats$setEffect(All_things_have_spirits.VITALITY_EFFECT.get());
                } else if (effect == MobEffects.JUMP) {
                    power.ats$setEffect(All_things_have_spirits.ROBUST_EFFECT.get());
                }
            }
        }
    }
}
