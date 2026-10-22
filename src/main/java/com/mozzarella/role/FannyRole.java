package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 古怪神探（fanny）——平民阵营。
 *
 * <p>主动技能【麻烦制造者】：在技能池中抽取角色技能效果触发，冷却 60 秒。
 * 技能池与分发逻辑见 {@link com.mozzarella.skill.MischiefMakerSkills}。</p>
 *
 * <p><b>【慷慨解囊】</b>（1.11.1.0 追加）：每做完一个任务可以点一名玩家的头像，
 * 从自己兜里转给他 5 块钱；累计转满 50 块，【麻烦制造者】<b>觉醒</b>——
 * 发动时不再是随机一个，而是<b>两个事件里自己挑一个</b>。见 {@link FannyDonation}。</p>
 *
 * <p>设定完全来自职业提交表（作者：流铭）：颜色 RGB(255,255,153)，真心情，
 * 平民默认体力（10 秒奔跑），无初始物品 / 商店 / 金币 / 被动收入。</p>
 */
public class FannyRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fanny");

    public FannyRole() {
        super(
                ID,
                0xFFFF99,            // RGB(255,255,153) 浅黄
                true,                // isInnocent = 平民阵营
                false,               // canUseKiller = 无杀手能力
                MoodType.REAL,       // 平民默认真心情
                200,                 // 最大奔跑时间 = 平民默认 10 秒（200 tick）
                false                // 不可见局内时间
        );
    }

    /**
     * 做完任务：宿主 {@code RoleMethodDispatcher.callOnFinishQuest} 是<b>先发平民任务奖励金币、
     * 再调这个钩子</b>，所以到这儿他兜里的钱已经到账，正好够转出去。
     */
    @Override
    public void onFinishQuest(Player player, String quest) {
        super.onFinishQuest(player, quest);
        if (player instanceof ServerPlayer serverPlayer) {
            FannyDonation.payOut(serverPlayer);
        }
    }

    public static boolean isFanny(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isFanny(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isFanny(game.getRole(player));
    }
}
