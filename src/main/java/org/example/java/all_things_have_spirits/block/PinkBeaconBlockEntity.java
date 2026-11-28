package org.example.java.all_things_have_spirits.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.mixin.BeaconBlockEntityAccessor;

/**
 * 粉色信标的方块实体：复用原版 {@link BeaconBlockEntity} 的底座检测/范围/界面/NBT，另外：
 * <ul>
 *     <li>光柱默认变成粉色；</li>
 *     <li>满级（4 层）可以存 3 个选择的效果，通过自定义 {@link ContainerData} 与界面同步。</li>
 * </ul>
 */
public class PinkBeaconBlockEntity extends BeaconBlockEntity {

    public static final int MAX_SELECTED_EFFECTS = 3;
    private static final String TAG_EFFECT_PREFIX = "PinkBeaconEffect";

    private final MobEffect[] selection = new MobEffect[MAX_SELECTED_EFFECTS];
    /** 满 3 个后下一次要覆盖的槽位（1→2→3→1）。 */
    private int replaceIndex;

    private final ContainerData selectionData = new ContainerData() {
        @Override
        public int get(int index) {
            if (index == 0) {
                return ((BeaconBlockEntityAccessor) (Object) PinkBeaconBlockEntity.this).ats$getLevels();
            }
            if (index == 1) {
                return PinkBeaconEffects.encodeSelection(PinkBeaconBlockEntity.this.selection[0],
                        PinkBeaconBlockEntity.this.selection[1]);
            }
            if (index == 2) {
                MobEffect third = PinkBeaconBlockEntity.this.selection[2];
                return third == null ? -1 : BuiltInRegistries.MOB_EFFECT.getId(third);
            }
            return 0;
        }

        @Override
        public void set(int index, int value) {
            if (index != 1 || value < 0) {
                return;
            }
            MobEffect effect = MobEffect.byId(value);
            if (effect == null || effect == MobEffects.REGENERATION) {
                return;
            }
            int levels = ((BeaconBlockEntityAccessor) (Object) PinkBeaconBlockEntity.this).ats$getLevels();
            if (levels >= 4) {
                PinkBeaconBlockEntity.this.toggleSelection(effect);
            } else {
                PinkBeaconBlockEntity.this.setSingleSelection(effect);
            }
            PinkBeaconBlockEntity.this.setChanged();
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public PinkBeaconBlockEntity(BlockPos pos, BlockState state) {
        super(pos, state);
    }

    /** 让存档/读取用我们自己的方块实体类型，读档后仍然是粉色光柱。 */
    @Override
    public BlockEntityType<?> getType() {
        return All_things_have_spirits.PINK_BEACON_BE.get();
    }

    /**
     * 渲染裁剪盒覆盖整根光柱（原版信标只返回方块自己那一格）。
     * <p>1.20.1 的 {@code LevelRenderer} 在画“离屏方块实体”时仍会用 {@code getRenderBoundingBox()} 做一次视锥判断，
     * 所以把方块本体转出视野后，光柱会整根消失。把盒子往上拉到最大建筑高度，光柱就能像原版那样一直画到视锥外。
     */
    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.getBlockPos()).expandTowards(0.0D, 384.0D, 0.0D);
    }

    @Override
    public List<BeaconBlockEntity.BeaconBeamSection> getBeamSections() {
        List<BeaconBlockEntity.BeaconBeamSection> sections = super.getBeamSections();
        float[] pink = DyeColor.PINK.getTextureDiffuseColors();
        // 粉色 tint 的最大通道约 0.95，直接套用会让光柱比原版白色光柱暗一截；
        // 这里把峰值归一化到 1.0：色相不变，峰值亮度与原版信标一致。
        float peak = Math.max(pink[0], Math.max(pink[1], pink[2]));
        float scale = peak > 0.0F ? 1.0F / peak : 1.0F;
        for (BeaconBlockEntity.BeaconBeamSection section : sections) {
            float[] color = section.getColor();
            if (color[0] >= 0.99F && color[1] >= 0.99F && color[2] >= 0.99F) {
                color[0] = Math.min(1.0F, pink[0] * scale);
                color[1] = Math.min(1.0F, pink[1] * scale);
                color[2] = Math.min(1.0F, pink[2] * scale);
            }
        }
        return sections;
    }

    public List<MobEffect> getSelectedEffects() {
        List<MobEffect> result = new ArrayList<>(MAX_SELECTED_EFFECTS);
        for (MobEffect effect : this.selection) {
            if (effect != null) {
                result.add(effect);
            }
        }
        return result;
    }

    /** 满级点选：按 1→2→3 填满，之后按 1→2→3 轮换覆盖；重复点已选中的效果无操作。 */
    public void toggleSelection(MobEffect effect) {
        if (effect == null) {
            return;
        }
        this.replaceIndex = PinkBeaconSelection.addPick(this.selection, this.replaceIndex, effect);
        this.setChanged();
    }

    /** 网络包提交的最终 3 个选择：去重、按顺序截断到 3 个、忽略生命恢复（不触发轮换替换）。 */
    public void setSelection(List<MobEffect> picks) {
        for (int i = 0; i < this.selection.length; i++) {
            this.selection[i] = null;
        }
        this.replaceIndex = 0;
        this.setChanged();
        if (picks == null) {
            return;
        }
        int index = 0;
        for (MobEffect effect : picks) {
            if (index >= this.selection.length) {
                break;
            }
            if (effect == null || effect == MobEffects.REGENERATION) {
                continue;
            }
            boolean duplicate = false;
            for (int i = 0; i < index; i++) {
                if (this.selection[i] == effect) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                this.selection[index++] = effect;
            }
        }
    }

    public void setSingleSelection(MobEffect effect) {
        for (int i = 0; i < this.selection.length; i++) {
            this.selection[i] = null;
        }
        this.selection[0] = effect;
        this.setChanged();
        this.replaceIndex = 0;
    }

    @Override
    public void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        for (int i = 0; i < this.selection.length; i++) {
            if (this.selection[i] != null) {
                ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(this.selection[i]);
                if (id != null) {
                    tag.putString(TAG_EFFECT_PREFIX + i, id.toString());
                }
            }
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        for (int i = 0; i < this.selection.length; i++) {
            this.selection[i] = null;
            String key = TAG_EFFECT_PREFIX + i;
            if (tag.contains(key)) {
                ResourceLocation id = ResourceLocation.tryParse(tag.getString(key));
                if (id != null) {
                    this.selection[i] = BuiltInRegistries.MOB_EFFECT.get(id);
                }
            }
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        if (this.level == null) {
            return null;
        }
        return new BeaconMenu(containerId, inventory, this.selectionData,
                ContainerLevelAccess.create(this.level, this.worldPosition));
    }
}
