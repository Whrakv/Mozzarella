package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 冰上梅露露（hikami_meruru）——<b>平民阵营</b>，投稿：三四。
 *
 * <h3>两件套</h3>
 * <ul>
 *   <li><b>主动·治疗</b>（{@code MeruruHeal}）：对一名玩家长按技能键，同时为自己与他恢复理智；
 *       任意一方移动即中断，结束后进冷却。</li>
 *   <li><b>被动·魔女体质</b>（{@code MeruruFakeDeath}）：被击杀时不会真死亡，而是留下一具"假尸体"，
 *       一段时间后原地复活；假死期间再挨一次才真死。</li>
 * </ul>
 *
 * <p>按投稿表：真心情、体力同平民 10 秒、无初始物品 / 无商店 / 无被动收入、
 * 占用阵营池 1、最大刷新 1、可被其它职业变换、无互斥与绑定职业、无地图限制、无最小人数门槛。</p>
 */
public class HikamiMeruruRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "hikami_meruru");

    /** 职业色 {@code #9EB0D1}（用户给定）。 */
    public static final int COLOR = 0x9EB0D1;

    public HikamiMeruruRole() {
        super(
                ID,
                COLOR,
                true,           // isInnocent = 平民阵营
                false,          // canUseKiller = 无杀手能力
                MoodType.REAL,  // 真心情（用户给定）
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS, // 体力 10 秒
                false           // 不可见局内时间（平民默认）
        );
        setCanSeeCoin(true);
        setOccupiedRoleCount(1);
        // 最大刷新数量 1（投稿表）。可被其它职业变换 → 不动 setCanBeRandomedByOtherRoles。
        spawnInfo.maxSpawn = 1;
    }

    /** 这个职业是不是冰上梅露露。 */
    public static boolean isMeruru(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    /** 玩家当前是不是冰上梅露露。 */
    public static boolean isMeruru(Player player) {
        if (player == null || !(player.level() instanceof net.minecraft.server.level.ServerLevel)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isMeruru(game.getRole(player));
    }
}
