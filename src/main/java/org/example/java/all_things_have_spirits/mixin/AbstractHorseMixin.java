package org.example.java.all_things_have_spirits.mixin;

import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;

import org.example.java.all_things_have_spirits.horseshoe.HorseshoeCarrier;
import org.example.java.all_things_have_spirits.horseshoe.HorseshoeItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 给每匹马一个独立的马掌容器：随 NBT 保存/读取、死亡掉落，
 * 并按所穿马掌给护甲（ADDITION）与移动速度（MULTIPLY_TOTAL）属性加成。
 */
@Mixin(AbstractHorse.class)
public abstract class AbstractHorseMixin implements HorseshoeCarrier {

    @Unique
    private static final UUID ATS_ARMOR_MODIFIER_ID = UUID.fromString("5a1e6d3e-9b2f-4c8a-b1d0-7f3c2e9a4b15");
    @Unique
    private static final UUID ATS_SPEED_MODIFIER_ID = UUID.fromString("9d4b7f2e-1c3a-4e5b-8f6d-2a9b4c7e1d30");

    @Unique
    private static final EntityDataAccessor<ItemStack> ATS_HORSESHOE_SYNC =
            SynchedEntityData.defineId(AbstractHorse.class, EntityDataSerializers.ITEM_STACK);

    @Unique
    private SimpleContainer ats$horseshoe = new SimpleContainer(1);

    @Override
    public SimpleContainer getHorseshoeContainer() {
        return this.ats$horseshoe;
    }

    @Override
    public ItemStack getSyncedHorseshoe() {
        return ((AbstractHorse) (Object) this).getEntityData().get(ATS_HORSESHOE_SYNC);
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void ats$defineHorseshoeSync(CallbackInfo ci) {
        ((AbstractHorse) (Object) this).getEntityData().define(ATS_HORSESHOE_SYNC, ItemStack.EMPTY);
    }

    /** 让马监听马掌容器：放入/取出时 containerChanged 会触发属性刷新。 */
    @Inject(method = "createInventory", at = @At("TAIL"))
    private void ats$listenHorseshoeContainer(CallbackInfo ci) {
        AbstractHorse self = (AbstractHorse) (Object) this;
        this.ats$horseshoe.removeListener(self);
        this.ats$horseshoe.addListener(self);
    }

    @Inject(method = "containerChanged", at = @At("TAIL"))
    private void ats$onContainerChanged(Container container, CallbackInfo ci) {
        if (container == this.ats$horseshoe) {
            this.ats$updateHorseshoeAttributes();
            this.ats$syncHorseshoe();
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void ats$saveHorseshoe(CompoundTag tag, CallbackInfo ci) {
        ItemStack stack = this.ats$horseshoe.getItem(0);
        if (stack.isEmpty()) {
            tag.remove("HorseshoeItem");
        } else {
            tag.put("HorseshoeItem", stack.save(new CompoundTag()));
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void ats$loadHorseshoe(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains("HorseshoeItem", 10)) {
            this.ats$horseshoe.setItem(0, ItemStack.of(tag.getCompound("HorseshoeItem")));
        } else {
            this.ats$horseshoe.setItem(0, ItemStack.EMPTY);
        }
        this.ats$updateHorseshoeAttributes();
        this.ats$syncHorseshoe();
    }

    @Inject(method = "dropEquipment", at = @At("TAIL"))
    private void ats$dropHorseshoe(CallbackInfo ci) {
        ItemStack stack = this.ats$horseshoe.getItem(0);
        if (!stack.isEmpty()) {
            this.ats$horseshoe.setItem(0, ItemStack.EMPTY);
            ((AbstractHorse) (Object) this).spawnAtLocation(stack);
        }
    }

    /** 把槽位内容同步给客户端，渲染层据此选择材质。 */
    @Unique
    private void ats$syncHorseshoe() {
        AbstractHorse self = (AbstractHorse) (Object) this;
        if (self.level().isClientSide) {
            return;
        }
        self.getEntityData().set(ATS_HORSESHOE_SYNC, this.ats$horseshoe.getItem(0).copy());
    }

    @Unique
    private void ats$updateHorseshoeAttributes() {
        AbstractHorse self = (AbstractHorse) (Object) this;
        if (self.level().isClientSide) {
            return;
        }
        ItemStack stack = this.ats$horseshoe.getItem(0);
        AttributeInstance armor = self.getAttribute(Attributes.ARMOR);
        AttributeInstance speed = self.getAttribute(Attributes.MOVEMENT_SPEED);
        if (armor == null || speed == null) {
            return;
        }
        armor.removeModifier(ATS_ARMOR_MODIFIER_ID);
        speed.removeModifier(ATS_SPEED_MODIFIER_ID);
        if (stack.getItem() instanceof HorseshoeItem horseshoe) {
            double armorBonus = horseshoe.getArmorBonus();
            double speedBonus = horseshoe.getSpeedBonus();
            if (armorBonus != 0.0D) {
                armor.addTransientModifier(new AttributeModifier(ATS_ARMOR_MODIFIER_ID, "ats_horseshoe_armor",
                        armorBonus, AttributeModifier.Operation.ADDITION));
            }
            if (speedBonus != 0.0D) {
                speed.addTransientModifier(new AttributeModifier(ATS_SPEED_MODIFIER_ID, "ats_horseshoe_speed",
                        speedBonus, AttributeModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }
}
