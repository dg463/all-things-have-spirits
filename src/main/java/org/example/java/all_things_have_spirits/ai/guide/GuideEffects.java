package org.example.java.all_things_have_spirits.ai.guide;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.AmbientCreature;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.example.java.all_things_have_spirits.Config;
import org.example.java.all_things_have_spirits.ai.seal.PetOwnership;
import org.example.java.all_things_have_spirits.ai.seal.SealedMobData;
import org.example.java.all_things_have_spirits.compat.EnigmaticAddonsCompat;
import org.example.java.all_things_have_spirits.item.GuideItem;

/**
 * 三件指南的共用判定。
 * <p>「背包里带着」只扫主背包与副手；放进「古旧书袋」的指南也算携带，但前提是书袋本身
 * 还在玩家背包或末影箱里（书袋内容存在玩家能力上，袋子丢掉后数据仍在，不能只看能力）；「动物」口径固定为 {@link Animal} / {@link WaterAnimal} /
 * {@link AmbientCreature}（疣猪兽 Hoglin 属于 Animal，僵尸疣猪兽 Zoglin 属于 Monster，不算）。
 * 环保指南按<b>主人</b>口径：先沿投射物/TNT 的归属链找到真正动手的生物，再解析它的主人，
 * 主人不在线或没带指南时不提供保护。</p>
 */
public final class GuideEffects {
    private static final String HINT_TICK_TAG = "AtsGuideHintTick";
    private static final int HINT_COOLDOWN_TICKS = 20;

    private GuideEffects() {
    }

    /** 玩家背包（含副手）里是否有覆盖该效果位的指南。 */
    public static boolean carried(Player player, GuideKind.Flag flag) {
        Inventory inventory = player.getInventory();
        for (ItemStack stack : inventory.items) {
            if (isGuide(stack, flag)) {
                return true;
            }
        }
        for (ItemStack stack : inventory.offhand) {
            if (isGuide(stack, flag)) {
                return true;
            }
        }
        // 放在「古旧书袋」(神秘遗物扩展) 里的指南也视为携带。
        return EnigmaticAddonsCompat.carriedGuideInBag(player, flag);
    }

    private static boolean isGuide(ItemStack stack, GuideKind.Flag flag) {
        return !stack.isEmpty() && stack.getItem() instanceof GuideItem guide && guide.kind().covers(flag);
    }

    /** 「动物」口径：动物 / 水生动物 / 环境生物（蝙蝠）；怪物与 Zoglin 不在内。 */
    public static boolean isAnimal(Entity entity) {
        return entity instanceof Animal || entity instanceof WaterAnimal || entity instanceof AmbientCreature;
    }

    /** 携带小动物友谊指南（或和平共处指南）时，玩家打不伤动物。 */
    public static boolean blocksPlayerDamageToAnimals(Player player) {
        return Config.guideEnabled && Config.guideBlockDamageToAnimals
                && carried(player, GuideKind.Flag.ANIMAL_PEACE);
    }

    /** 携带小动物友谊指南（或和平共处指南）时，动物不主动攻击该玩家。 */
    public static boolean blocksAnimalHostility(Player player) {
        return Config.guideEnabled && Config.guidePreventAnimalHostility
                && carried(player, GuideKind.Flag.ANIMAL_PEACE);
    }

    /** 宠物（有主生物）的主人携带小动物友谊指南（或和平共处指南）时，这只宠物不伤害动物（无提示）。 */
    public static boolean blocksPetDamageToAnimals(LivingEntity attacker) {
        if (!Config.guideEnabled || !Config.guidePreventPetDamageToAnimals) {
            return false;
        }
        if (!SealedMobData.isTamedMob(attacker)) {
            return false;
        }
        ServerPlayer owner = onlineOwner(attacker);
        return owner != null && carried(owner, GuideKind.Flag.ANIMAL_PEACE);
    }

    /** 这只生物的主人是否带着环境保护指南（或和平共处指南）。 */
    public static boolean protectsOwnerPets(Entity culprit) {
        if (!Config.guideEnabled || !Config.guideBlockTamedMobGriefing) {
            return false;
        }
        ServerPlayer owner = onlineOwner(culprit);
        return owner != null && carried(owner, GuideKind.Flag.ENVIRONMENT_PROTECTION);
    }

    /** 归属链解析到真正动手的生物后，找它在线的 ServerPlayer 主人。 */
    @Nullable
    public static ServerPlayer onlineOwner(Entity culprit) {
        LivingEntity pet = responsibleLiving(culprit);
        if (pet == null) {
            return null;
        }
        UUID ownerId = PetOwnership.ownerUUID(pet);
        if (ownerId == null) {
            return null;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return null;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(ownerId);
        if (player != null) {
            return player;
        }
        // GameTest / 未进玩家列表的 ServerPlayer 也能解析到。
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(ownerId) instanceof ServerPlayer found) {
                return found;
            }
        }
        return null;
    }

    /** 沿投射物 / TNT 的 owner 链找到负责的生物；直接就是生物时原样返回。 */
    @Nullable
    public static LivingEntity responsibleLiving(Entity culprit) {
        Entity entity = culprit;
        for (int depth = 0; entity != null && depth < 4; depth++) {
            if (entity instanceof LivingEntity living) {
                return living;
            }
            Entity owner = null;
            if (entity instanceof Projectile projectile) {
                owner = projectile.getOwner();
            } else if (entity instanceof PrimedTnt tnt) {
                owner = tnt.getOwner();
            }
            if (owner == null) {
                return null;
            }
            entity = owner;
        }
        return null;
    }

    /** 攻击被拦下时给携带者一个动作栏提示，1 秒内不重复。 */
    public static void sendBlockedHint(Player player) {
        if (!Config.guideShowBlockedHint || player.level().isClientSide()) {
            return;
        }
        long now = player.level().getGameTime();
        long last = player.getPersistentData().getLong(HINT_TICK_TAG);
        if (now - last < HINT_COOLDOWN_TICKS) {
            return;
        }
        player.getPersistentData().putLong(HINT_TICK_TAG, now);
        player.displayClientMessage(
                Component.translatable("message.all_things_have_spirits.guide.animal_peace"), true);
    }
}
