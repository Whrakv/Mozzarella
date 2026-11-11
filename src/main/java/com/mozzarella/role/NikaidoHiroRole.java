package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;

/**
 * 二阶堂希罗（nikaido_hiro）——<b>平民阵营</b>，B4。她的整套玩法都围绕"上周目的记忆"：
 * 手机里存着上一局所有人的名字、修饰符与住宿房间号（{@link HiroIntel}），
 * 开局前四分钟还会因为"上周目就是这么落单死的"而收到既视感警告（{@link NikaidoHiroLogic}）。
 *
 * <p>投稿表里的【死亡回溯·局限性】是一句<b>否定式裁定</b>：她死后不影响对局
 * （回溯的只有她自己，对这条时间线上的其他人来说她只是普通地死了）。
 * 所以这里不做任何死亡侧的特殊处理——她那套"回溯"只体现在情报与预警上。</p>
 *
 * <p>她没有直觉，也没有商店（手机开局直接给）。</p>
 */
public class NikaidoHiroRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "nikaido_hiro");

    /** 职业色（第 112 项按用户给定值）：酒红。 */
    public static final int COLOR = 0xA01C44;

    public NikaidoHiroRole() {
        super(
                ID,
                COLOR,
                true,           // isInnocent = 平民阵营
                false,          // canUseKiller = 无杀手能力
                MoodType.REAL,  // 真心情（平民默认）
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,
                false           // 不可见局内时间（平民默认）
        );
        setRoleData(HiroDejaVuData::new);
    }

    /** 这个职业是不是二阶堂希罗。 */
    public static boolean isNikaidoHiro(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    /**
     * 第 244 项（用户 2026/10/2）：职业介绍界面的「初始物品」一栏读的是宿主
     * {@code RoleInitialItems.getInitialItemsForRole(role)}——不在宿主那张静态表里的职业，
     * 就退回本方法（{@code getDefaultItems()}）。希罗原先是在 {@code ModdedRoleAssigned} 里自己
     * {@code addItem} 发手机，所以**介绍界面里这一栏是空的**（用户报的那条）。
     *
     * <p>现在按本项目其它职业（三四、汉妮、外卖员…）的惯例改在这里声明：宿主的
     * {@code ModdedRoleAssigned} 事件内部会调用 {@code RoleInitialItems#addInitialItemsForRole}
     * 把这里的物品发给玩家，所以 {@link NikaidoHiroLogic} 里那条手动发放同时删掉，免得发两部。</p>
     */
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDefaultItems() {
        return java.util.List.of(NikaidoHiroLogic.phone(), NikaidoHiroLogic.pen());
    }

    /**
     * 2.4.1【正确的行动】：每完成一个任务额外获得若干金币（默认 10）。
     *
     * <p>宿主 {@code RoleMethodDispatcher#callOnFinishQuest} 是<b>先发平民任务奖励金币、再调这个钩子</b>
     * （见 {@code FannyRole} 的同一处合同），所以到这儿钱包已经到账，这里只是再加一笔。</p>
     */
    @Override
    public void onFinishQuest(net.minecraft.world.entity.player.Player player, String quest) {
        super.onFinishQuest(player, quest);
        if (!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer)) {
            return;
        }
        int bonus = com.mozzarella.config.MozzarellaConfig.get().hiroQuestCoinBonus;
        if (bonus <= 0) {
            return;
        }
        io.wifi.starrailexpress.cca.SREPlayerShopComponent shop =
                io.wifi.starrailexpress.cca.SREPlayerShopComponent.KEY.get(serverPlayer);
        if (shop == null) {
            return;
        }
        shop.addToBalance(bonus);
        shop.sync();
        serverPlayer.displayClientMessage(
                net.minecraft.network.chat.Component
                        .translatable("message.mozzarella.nikaido_hiro.quest_coin", bonus)
                        .withStyle(net.minecraft.ChatFormatting.GOLD),
                true);
    }
}
