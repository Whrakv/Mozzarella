package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 佐伯米莉亚（saeki_miria）——投稿「交换身份，瞒天过海」，作者三四。平民阵营。
 *
 * <p>整个职业只有一件事：<b>【魔法·互换】</b>。对着 4 格以内一名<b>站着没动</b>的玩家
 * 按住技能键 5 秒（隔着墙也能用），与他互换<b>职业、修饰符、皮肤、位置</b>四样，
 * 持续 90 秒，到点强制换回。</p>
 *
 * <p>关键的一条在投稿的脚注里：<b>互换之后，握着"提前结束"这个开关的是被互换的那个人，
 * 不是米莉亚自己</b>。互换把米莉亚的职业也一并送了出去，所以按下技能键的那一位
 * 是"<b>新的米莉亚</b>"——原来的米莉亚此刻顶着对方的身份，技能键连着的是对方那份职业，
 * 她对这 90 秒无能为力。</p>
 *
 * <p>由此还带出一条：新米莉亚<b>不能</b>拿着借来的这份职业再去换别人，他按技能键只会
 * 把这次互换收场。</p>
 *
 * <p>不换的东西：<b>物品与金币</b>（用户裁定，严格照投稿的四样来）。所以新米莉亚手里
 * 还是自己那套家伙，米莉亚接过来的那份职业也不会附带凶器。</p>
 *
 * <p>状态机与全部判定见 {@link SaekiMiriaSwap}，技能注册见 {@link SaekiMiriaSkill}，
 * 设计与裁定见 {@code docs/roles/佐伯米莉亚.md}。</p>
 */
public class SaekiMiriaRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "saeki_miria");

    /** 投稿表 C 列 FFE1B7（浅杏）。 */
    public static final int COLOR = 0xFFE1B7;

    public SaekiMiriaRole() {
        super(
                ID,
                COLOR,
                true,            // isInnocent = 平民阵营
                false,           // canUseKiller = 无杀手能力
                MoodType.REAL,   // 平民默认真心情
                200,             // 最大奔跑时间 = 平民默认 10 秒
                false            // 不可见局内时间
        );
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    // ==================== 便捷判定 ====================

    public static boolean isMiria(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    /**
     * 该玩家<b>此刻</b>持有米莉亚这份职业。
     *
     * <p>注意这里问的是"现在是谁"，不是"开局是谁"——互换期间它对<b>新米莉亚</b>为真、
     * 对原来的米莉亚为假。技能派发本来就照当前职业走，要的正是这个含义。</p>
     */
    public static boolean isMiria(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isMiria(game.getRole(player));
    }
}
