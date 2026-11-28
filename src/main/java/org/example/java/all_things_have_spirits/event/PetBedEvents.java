package org.example.java.all_things_have_spirits.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.example.java.all_things_have_spirits.All_things_have_spirits;
import org.example.java.all_things_have_spirits.ai.PetBedRestGoal;
import org.example.java.all_things_have_spirits.block.PetBedBlockEntity;

/**
 * 宠物床相关事件：
 * <ul>
 *   <li>任何"有主人"的生物（实现 {@link OwnableEntity}，狼、猫、鹦鹉、马、驴、羊驼以及模组生物）
 *       加入世界时挂上"夜晚回床休息"的 AI 目标（只挂一次）；</li>
 *   <li>绑定的宠物死亡时，把死亡天数记到它绑定的那张床上，供第二天复活。</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = All_things_have_spirits.MODID)
public class PetBedEvents {

    private static final String GOAL_TAG = "AtsPetBedGoal";

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof OwnableEntity)) {
            return;
        }
        CompoundTag data = mob.getPersistentData();
        if (data.getBoolean(GOAL_TAG)) {
            return;
        }
        data.putBoolean(GOAL_TAG, true);
        // 优先级 3：夜里优先于闲逛/跟随，速度 0.55 让宠物快些上床
        mob.goalSelector.addGoal(3, new PetBedRestGoal(mob, 0.55D));
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob pet) || !(pet instanceof OwnableEntity)) {
            return;
        }
        if (!(pet.level() instanceof ServerLevel level)) {
            return;
        }
        CompoundTag data = pet.getPersistentData();
        if (!data.contains(PetBedBlockEntity.PET_TAG_BED_DIM)) {
            return;
        }
        ResourceLocation dimId = new ResourceLocation(data.getString(PetBedBlockEntity.PET_TAG_BED_DIM));
        ServerLevel target = level.getServer() == null ? null
                : level.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
        if (target == null) {
            return;
        }
        BlockPos pos = new BlockPos(data.getInt(PetBedBlockEntity.PET_TAG_BED_X),
                data.getInt(PetBedBlockEntity.PET_TAG_BED_Y), data.getInt(PetBedBlockEntity.PET_TAG_BED_Z));
        // 床可能没加载：死亡事件里同步加载一次，保证能写进死亡天数
        target.getChunkAt(pos);
        BlockEntity blockEntity = target.getBlockEntity(pos);
        if (blockEntity instanceof PetBedBlockEntity bed && bed.isBoundTo(pet.getUUID())) {
            bed.markDeath(target.getDayTime() / 24000L);
        }
    }
}
