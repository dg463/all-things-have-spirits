package org.example.java.all_things_have_spirits.client;

import net.minecraft.world.effect.MobEffect;

/** 粉色信标界面在客户端维护的“待确认的 3 个选择”（放在 mixin 包外，供界面/按钮/测试共用）。 */
public interface PinkBeaconScreenAccess {

    MobEffect[] ats$getPendingPicks();

    void ats$addPendingPick(MobEffect effect);

    boolean ats$hasPendingPicks();
}
