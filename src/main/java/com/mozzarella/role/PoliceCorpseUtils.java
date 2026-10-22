package com.mozzarella.role;

import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.entity.player.Player;

/**
 * 警方角色共用：死亡时掉一把左轮，但活着的时候物品栏里不会有这把枪（跟宿主红美铃等警角色一致）。
 * 挂在各自角色的 {@code onDeathWithBody()} 里调用。
 *
 * <p>直接在尸体位置扔一把真正的地面左轮（走 {@code Player.drop(...)} 生成普通地面 ItemEntity，
 * 捡取规则由宿主 ItemEntityMixin 按 {@code SRERole.canPickUpRevolver()} 把关，好人阵营默认为 true）。
 * 整合自 Whrakv's Extra Roles，效果不变。</p>
 */
public final class PoliceCorpseUtils {

    private PoliceCorpseUtils() {
    }

    public static void dropRevolverAtDeath(Player victim) {
        if (victim == null) {
            return;
        }
        victim.drop(TMMItems.REVOLVER.getDefaultInstance(), true, false);
    }
}
