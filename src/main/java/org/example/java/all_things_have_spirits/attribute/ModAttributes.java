package org.example.java.all_things_have_spirits.attribute;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.example.java.all_things_have_spirits.All_things_have_spirits;

/**
 * 好感度与好感等级两个属性。
 * 好感度 0-1000，每 200 点算一级；好感等级 0-5，由好感度推导，不单独存储。
 */
public final class ModAttributes {

    /** 好感度上限（= 5 级 × 每级 200）。 */
    public static final double FAVOR_MAX = 1000.0D;
    /** 每提升一级所需的好感度。 */
    public static final double FAVOR_PER_LEVEL = 200.0D;
    /** 好感等级上限。 */
    public static final double LEVEL_MAX = 5.0D;

    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, All_things_have_spirits.MODID);

    public static final RegistryObject<Attribute> FAVOR = ATTRIBUTES.register("favor",
            () -> new RangedAttribute("attribute.all_things_have_spirits.favor", 0.0D, 0.0D, FAVOR_MAX).setSyncable(true));

    public static final RegistryObject<Attribute> FAVOR_LEVEL = ATTRIBUTES.register("favor_level",
            () -> new RangedAttribute("attribute.all_things_have_spirits.favor_level", 0.0D, 0.0D, LEVEL_MAX).setSyncable(true));

    private ModAttributes() {
    }
}
