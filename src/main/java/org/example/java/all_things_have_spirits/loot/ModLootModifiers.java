package org.example.java.all_things_have_spirits.loot;

import com.mojang.serialization.Codec;

import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import org.example.java.all_things_have_spirits.All_things_have_spirits;

/** 掉落修饰器序列化器注册：JSON 里的 "type": "all_things_have_spirits:add_item"。 */
public final class ModLootModifiers {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> SERIALIZERS = DeferredRegister
            .create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, All_things_have_spirits.MODID);

    public static final RegistryObject<Codec<AddItemLootModifier>> ADD_ITEM = SERIALIZERS.register("add_item",
            () -> AddItemLootModifier.CODEC);

    private ModLootModifiers() {
    }
}
