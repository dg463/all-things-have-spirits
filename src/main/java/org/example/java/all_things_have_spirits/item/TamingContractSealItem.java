package org.example.java.all_things_have_spirits.item;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.SealPolicy;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobGoals;
import org.example.java.all_things_have_spirits.ai.seal.SummonOwnerLinker;
import org.example.java.all_things_have_spirits.ai.seal.TamingOwnership;
import org.example.java.all_things_have_spirits.ai.seal.TamingRules;
import org.example.java.all_things_have_spirits.ai.seal.VillagerTrading;
import org.example.java.all_things_have_spirits.compat.GoetyOwnershipCompat;
import org.example.java.all_things_have_spirits.compat.GoetyServantCompat;

/** Both seals share ordinary taming rules and a free, guaranteed owner-only synchronization path. */
public class TamingContractSealItem extends Item {
    /** 工具提示的公共前缀，具体条目见语言文件。 */
    private static final String TOOLTIP = "tooltip.all_things_have_spirits.taming";

    private final SealPolicy policy;

    public TamingContractSealItem(SealPolicy policy) {
        super(new Item.Properties().stacksTo(16).rarity(policy.rarity()));
        this.policy = policy;
    }

    /** 供客户端 HUD 判断手持的是哪一枚印。 */
    public SealPolicy policy() {
        return this.policy;
    }

    /** Called by EntityInteract before vanilla pet/mount interactions. Server ownership is authoritative. */
    public InteractionResult tryTame(ItemStack stack, Player player, Mob target) {
        if (!target.isAlive() || target.isRemoved() || target.level() != player.level()) {
            return InteractionResult.PASS;
        }
        boolean creative = player.getAbilities().instabuild;
        TamingOwnership.Relation relation = TamingOwnership.relation(target, player);
        if (relation == TamingOwnership.Relation.UNKNOWN) {
            if (!player.level().isClientSide()) {
                message(player, "message.all_things_have_spirits.taming_contract_seal.sync_failed", target.getDisplayName());
            }
            return InteractionResult.PASS;
        }
        // Must precede already-tamed, health, boss and probability checks. No item consumption or RNG.
        if (relation == TamingOwnership.Relation.SELF) {
            if (player.level().isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            Mob synced = finishTaming(player, target, true);
            if (synced == null) {
                message(player, "message.all_things_have_spirits.taming_contract_seal.sync_failed", target.getDisplayName());
                return InteractionResult.FAIL;
            }
            successEffects(player, synced, "message.all_things_have_spirits.taming_contract_seal.synced");
            return InteractionResult.SUCCESS;
        }
        if (relation == TamingOwnership.Relation.OTHER && !creative) {
            if (!player.level().isClientSide()) {
                if (SealedMobData.isSealed(target) && !GoetyOwnershipCompat.isNativeServant(target)) {
                    message(player, "message.all_things_have_spirits.taming_contract_seal.sealed",
                            target.getDisplayName(), SealedMobData.describeOwner(target));
                } else {
                    message(player, "message.all_things_have_spirits.taming_contract_seal.already", target.getDisplayName());
                }
            }
            return InteractionResult.PASS;
        }
        // 黑白名单只拦「新驯服」：本人宠物的同步（上面的 SELF 分支）永远放行，
        // 否则把一个生物拉黑后，自己的宠物会变成无法修复的状态。
        if (!(creative && TamingRules.ignoresCreative()) && !TamingRules.isTameable(target)) {
            if (!player.level().isClientSide()) {
                message(player, "message.all_things_have_spirits.taming_contract_seal.not_tameable", target.getDisplayName());
            }
            return InteractionResult.PASS;
        }
        boolean boss = SealedMobData.isBoss(target);
        // 生命门槛已取消：生命值只作为「血量因子」影响动态成功率，不再拦截是否可以尝试。
        if (!creative && boss && !this.policy.canTameBoss()) {
            message(player, "message.all_things_have_spirits.taming_contract_seal.boss", target.getDisplayName());
            return InteractionResult.PASS;
        }
        if (player.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        boolean success = creative || target.getRandom().nextFloat() < this.policy.dynamicChance(target, player, boss);
        if (!creative && (success ? Config.tamingConsumeOnSuccess : Config.tamingConsumeOnFailure)) {
            stack.shrink(1);
        }
        if (success) {
            Mob tamed = finishTaming(player, target, false);
            if (tamed != null) {
                successEffects(player, tamed, "message.all_things_have_spirits.taming_contract_seal.success");
                return InteractionResult.SUCCESS;
            }
        }
        Level level = player.level();
        boolean angryVillager = target instanceof AbstractVillager;
        if (level instanceof ServerLevel serverLevel) {
            if (target instanceof AbstractVillager villager) {
                // 村民 / 流浪商人：驯服失败会涨价并冒「生气」粒子。
                VillagerTrading.angerOnFail(villager, player);
                serverLevel.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                        target.getX(), target.getY() + target.getBbHeight() * 0.9D, target.getZ(),
                        6, 0.3D, 0.3D, 0.3D, 0.0D);
            } else {
                serverLevel.sendParticles(ParticleTypes.SMOKE,
                        target.getX(), target.getY() + target.getBbHeight() * 0.5D, target.getZ(),
                        6, 0.3D, 0.3D, 0.3D, 0.0D);
            }
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(),
                angryVillager ? SoundEvents.VILLAGER_NO : SoundEvents.FIRE_EXTINGUISH,
                SoundSource.NEUTRAL, 0.8F, 1.0F);
        message(player, "message.all_things_have_spirits.taming_contract_seal.failed", target.getDisplayName());
        return InteractionResult.FAIL;
    }

    @Nullable
    private static Mob finishTaming(Player player, Mob target, boolean synchronization) {
        boolean nativeServant = GoetyOwnershipCompat.isNativeOwnedMob(target);
        if (nativeServant && !GoetyOwnershipCompat.synchronizeForTaming(target, player, synchronization)) {
            return null;
        }
        SealedMobData.setOwner(target, player);
        // A native servant must never be converted into a second servant type.
        Mob converted = nativeServant ? null : GoetyServantCompat.convert(target, player);
        Mob tamed = converted == null ? target : converted;
        if (tamed instanceof TamableAnimal pet) {
            if (!pet.isTame()) {
                pet.setTame(true);
            }
            if (!player.getUUID().equals(pet.getOwnerUUID())) {
                pet.setOwnerUUID(player.getUUID());
            }
        }
        SealedMobGoals.install(tamed);
        if (synchronization) {
            // Sync is local to this target, not a repeated claim of nearby entities.
            SealedMobData.clearFriendlyAggression(tamed);
        } else {
            SealedMobData.clearFriendlyTargets(tamed);
            SummonOwnerLinker.adoptNearbyChildren(tamed);
        }
        return tamed;
    }

    private static void successEffects(Player player, Mob tamed, String key) {
        Level level = player.level();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.HEART,
                    tamed.getX(), tamed.getY() + tamed.getBbHeight() * 0.6D, tamed.getZ(),
                    8, 0.4D, 0.4D, 0.4D, 0.0D);
        }
        level.playSound(null, tamed.getX(), tamed.getY(), tamed.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        message(player, key, tamed.getDisplayName());
    }

    private static void message(Player player, String key, @Nullable Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    /** 工具提示：显示本印的动态概率上限与规则，实际数值随目标血量变化。 */
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(TOOLTIP + ".chance", percent(this.policy.chanceFor(false)))
                .withStyle(ChatFormatting.GRAY));
        if (this.policy.canTameBoss()) {
            tooltip.add(Component.translatable(TOOLTIP + ".boss_allowed", percent(this.policy.chanceFor(true)))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable(TOOLTIP + ".boss_denied").withStyle(ChatFormatting.GRAY));
        }
        if (this.policy == SealPolicy.ROYAL) {
            tooltip.add(Component.translatable(TOOLTIP + ".royal_bonus", percent(Config.royalNormalBonus))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(TOOLTIP + ".dynamic").withStyle(ChatFormatting.GRAY));
        if (TamingRules.size() > 0) {
            tooltip.add(Component.translatable(
                    TamingRules.isWhitelist() ? TOOLTIP + ".list_whitelist" : TOOLTIP + ".list_blacklist",
                    TamingRules.size()).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable(TOOLTIP + ".sync").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component percent(double value) {
        return Component.literal(trimNumber(value * 100.0D) + "%");
    }

    private static String trimNumber(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
