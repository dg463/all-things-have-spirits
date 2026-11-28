package org.example.java.all_things_have_spirits.compat;

import java.lang.reflect.Method;

import javax.annotation.Nullable;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;

/**
 * 诡厄巫法（Goety）原生仆从兼容：驯服成功时，如果被驯服的生物存在对应的仆从实体
 * （{@code goety:<path>_servant}），就把它替换成仆从，并把本模组的封印主人写回仆从。
 * <p>例外：{@code goety:apostle} 对应觉醒的 {@code goetyawaken:apostle_servant}。</p>
 * <p>替换时会把原生物的位置 / 朝向 / 动量、<b>属性（基础值 + 修饰符）</b>、<b>状态效果</b>、
 * 按比例的当前血量、名称、装备与持久化数据一并搬过去，所以用指令改过血量的生物不会变回原版数值。</p>
 * <p>全部走反射 + 注册表查询，不依赖 Goety 的编译期 API；未安装 Goety 时整类不会被触发。</p>
 */
public final class GoetyServantCompat {
    private static final ResourceLocation APOSTLE = new ResourceLocation("goety", "apostle");
    private static final ResourceLocation APOSTLE_SERVANT = new ResourceLocation("goetyawaken", "apostle_servant");

    private GoetyServantCompat() {
    }

    public static boolean isGoetyLoaded() {
        return ModList.get().isLoaded("goety");
    }

    /**
     * 尝试把 {@code original} 替换成对应的 Goety 仆从。
     *
     * @return 替换后的仆从；没有对应仆从（或未安装 Goety）时返回 null，调用方继续用原实体
     */
    @Nullable
    public static Mob convert(Mob original, Player owner) {
        if (original == null || owner == null || original.level().isClientSide() || !isGoetyLoaded()) {
            return null;
        }
        ResourceLocation originalId = ForgeRegistries.ENTITY_TYPES.getKey(original.getType());
        if (originalId == null) {
            return null;
        }
        // 已经是仆从的实体不重复替换
        if (APOSTLE_SERVANT.equals(originalId)
                || ("goety".equals(originalId.getNamespace()) && originalId.getPath().endsWith("_servant"))) {
            return null;
        }
        // 使徒仆从由 Goety Awaken 注册，并不在 Goety 本体命名空间。
        ResourceLocation servantId = APOSTLE.equals(originalId) ? APOSTLE_SERVANT
                : new ResourceLocation("goety", originalId.getPath() + "_servant");
        // Forge 实体注册表查询未知 id 时可能返回默认实体（猪），并不保证返回 null。
        // 必须先检查存在性，再精确核对注册名，不能将默认值或别名误当成仆从。
        if (!ForgeRegistries.ENTITY_TYPES.containsKey(servantId)) {
            return null;
        }
        EntityType<?> servantType = ForgeRegistries.ENTITY_TYPES.getValue(servantId);
        if (servantType == null || !servantId.equals(ForgeRegistries.ENTITY_TYPES.getKey(servantType))) {
            return null;
        }
        if (servantType == original.getType()) {
            return null;
        }
        Level level = original.level();
        if (!(servantType.create(level) instanceof Mob servant)) {
            return null;
        }
        // 位置 / 朝向 / 动量
        servant.moveTo(original.getX(), original.getY(), original.getZ(), original.getYRot(), original.getXRot());
        servant.setYHeadRot(original.getYHeadRot());
        servant.setDeltaMovement(original.getDeltaMovement());
        // 属性：连基础值与修饰符一起搬（/attribute 指令加的额外血量、速度、攻击力都属于这一层）。
        // 新建的仆从实体只会拿到自身类型的默认属性，副本不做这一步就会「300 血变回 24 血」。
        // assignValues 是原版复活时复制玩家属性的同一套逻辑：只覆盖两边都有的属性。
        servant.getAttributes().assignValues(original.getAttributes());
        // 状态效果（buff）：新实体不会继承，逐个复制一份。
        for (MobEffectInstance effect : original.getActiveEffects()) {
            servant.addEffect(new MobEffectInstance(effect));
        }
        // 血量按比例继承；此时 maxHealth 已经同步，比例计算得到的就是原来的绝对值。
        float ratio = original.getMaxHealth() <= 0.0F ? 1.0F : original.getHealth() / original.getMaxHealth();
        servant.setHealth(Math.max(1.0F, Math.min(servant.getMaxHealth(), servant.getMaxHealth() * ratio)));
        // 自定义名与装备
        if (original.hasCustomName()) {
            servant.setCustomName(original.getCustomName());
            servant.setCustomNameVisible(original.isCustomNameVisible());
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            servant.setItemSlot(slot, original.getItemBySlot(slot).copy());
        }
        // 保留原实体上的持久化数据（封印标签、耐久等）
        servant.getPersistentData().merge(original.getPersistentData().copy());
        // 出生事件也需要看到主人信息；插入失败时不能先删除原实体。
        applyGoetyOwnership(servant, owner);
        SealedMobData.setOwner(servant, owner);
        SealedMobGoals.install(servant);
        if (!level.addFreshEntity(servant)) {
            return null;
        }
        original.discard();
        return servant;
    }

    /**
     * 反射写入 Goety 的主人信息：{@code IOwned#setTrueOwner(LivingEntity)}，并关掉仆从的自然寿命，
     * 避免刚被驯服的仆从过一段时间自己消失。Goety 内部结构变化时静默失败，只保留本模组的封印。
     */
    private static void applyGoetyOwnership(Mob servant, Player owner) {
        try {
            Class<?> owned = Class.forName("com.Polarice3.Goety.api.entities.IOwned");
            if (!owned.isInstance(servant)) {
                return;
            }
            Method setTrueOwner = owned.getMethod("setTrueOwner", LivingEntity.class);
            setTrueOwner.invoke(servant, owner);
            Method setHostile = owned.getMethod("setHostile", boolean.class);
            setHostile.invoke(servant, false);
            Method setHasLifespan = owned.getMethod("setHasLifespan", boolean.class);
            setHasLifespan.invoke(servant, false);
        } catch (Throwable ignored) {
            // Goety 版本不同 / 方法改名：本模组的封印标记已经足够，不做任何降级处理
        }
    }
}
