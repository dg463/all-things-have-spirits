package org.example.java.all_things_have_spirits.mixin;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 读取凋灵私有的 boss 血条，用来在驯服后隐藏它。 */
@Mixin(WitherBoss.class)
public interface WitherBossAccessor {

    @Accessor("bossEvent")
    ServerBossEvent ats$bossEvent();
}
