package org.example.java.all_things_have_spirits.horseshoe;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 可装备在马铠下方槽位的马掌。四种材质共用这个类，加成由构造参数决定：
 * 铁马掌 +2 护甲 +12% 速度；金 +1/+18%；钻石 +3/+18%；下界合金 +4/+22%。
 */
public class HorseshoeItem extends Item {
    private final double armorBonus;
    private final double speedBonus;
    private final ResourceLocation overlayTexture;

    public HorseshoeItem(double armorBonus, double speedBonus, String overlayTextureName) {
        super(new Item.Properties().stacksTo(1));
        this.armorBonus = armorBonus;
        this.speedBonus = speedBonus;
        this.overlayTexture = new ResourceLocation(All_things_have_spirits.MODID,
                "textures/entity/horse/" + overlayTextureName + ".png");
    }

    public double getArmorBonus() {
        return this.armorBonus;
    }

    /** 速度加成（MULTIPLY_TOTAL 小数，0.12 = +12%）。 */
    public double getSpeedBonus() {
        return this.speedBonus;
    }

    /** 装备后叠在马模型上的 64×64 贴图（透明像素不绘制，只画马掌）。 */
    public ResourceLocation getOverlayTexture() {
        return this.overlayTexture;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.all_things_have_spirits.horseshoe.armor", (int) this.armorBonus)
                .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("item.all_things_have_spirits.horseshoe.speed",
                Math.round(this.speedBonus * 100) + "%").withStyle(ChatFormatting.BLUE));
    }
}
