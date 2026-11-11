package com.mozzarella.skill;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.HaiqingState;
import com.mozzarella.role.HaiqingSwap;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.RoleSkill.AnnounceInfo.AnnounceContext;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * 命运少女的两个<b>独立</b>主动技能定义（2.4.0 由"一个技能槽两种形态"改为"两个定义"）。
 *
 * <p>两个定义都是"非 shifted、非 modeSwitch"的普通定义 ⇒ 技能键（G）释放当前选中项、
 * 切换键（Y，{@code key.noellesroles.next_ability}）在两者之间循环选择
 * （宿主 {@code ClientAbilityHandler#selectNextSkill}；本仓库 {@code HoushouMargoLogic}
 * 三条伪声定义用的就是同一套写法）。</p>
 *
 * <ul>
 *   <li><b>【宿命回响】</b>（{@link #ID}）：标记正前方玩家；被标记者在
 *       {@link MozzarellaConfig#haiqingMarkRevealSeconds} 秒后得知自己被标记
 *       （2.4.0 默认由 66 秒改为 30 秒）。所有命运少女<b>共享</b>使用次数
 *       （{@link HaiqingState#remainingUses()} = 基础 1 + 互换次数 + 商店购买次数 − 已用），
 *       互换身份后<b>刷新</b>，商店也能花 {@link MozzarellaConfig#haiqingEchoBuyPrice} 金币买 1 次。
 *       被标记玩家在命运少女的直觉视野中泛起 #A0CBF5 特殊光辉
 *       （{@link com.mozzarella.network.HaiqingMarkPayload} 同步）。</li>
 *   <li><b>【宿命终结】</b>（{@link #FRENZY_ID}）：<b>独立技能</b>，不再是"同一技能变形态"。
 *       仍需满足以往的条件：<b>杀手阵营只剩命运少女自己</b>（{@link HaiqingState#isFrenzyUnlocked()}，
 *       判定见 {@link com.mozzarella.role.HaiqingLuckyPoints}）且不在它的冷却里
 *       （{@link HaiqingState#isFrenzyReady}）；条件不满足时按现有文案提示
 *       （{@code frenzy_cooldown} / {@code frenzy_fail}），<b>不静默失败</b>。
 *       释放后开启一次无护盾疯魔，所有命运少女共享
 *       {@link MozzarellaConfig#haiqingFrenzyCooldownSeconds} 秒冷却。</li>
 * </ul>
 *
 * <p>实现：两个定义都注册为 <b>toggleable</b> 技能——宿主框架对 toggleable 技能即便在冷却中也会
 * 调用 handler（见 {@code RoleSkill.useUnified}），因此可由 handler 全权做次数/解锁/冷却门槛判断。
 * 框架自身冷却设为 0，真正的关闭条件由 {@link HaiqingState} 承载；HUD 在
 * {@link #refreshHud} 里按各自的 {@code SkillState} 实时覆盖（两个定义的 id 不同，
 * 宿主 {@code SREAbilityPlayerComponent#getSkillState(id)} 各存一份，互不影响）。</p>
 */
public final class DestinyEchoSkill {

    /** 【宿命回响】的定义 id（lang 键 {@code skill.mozzarella.haiqing.destiny_echo}）。 */
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "destiny_echo");

    /** 【宿命终结】的定义 id（lang 键 {@code skill.mozzarella.haiqing.destiny_echo_frenzy}）。 */
    public static final ResourceLocation FRENZY_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "destiny_echo_frenzy");

    /** 标记正前方玩家的射程（格）。 */
    private static final double MARK_RANGE = 5.0;

    private DestinyEchoSkill() {
    }

    public static void register(SRERole haiqing) {
        RoleSkill.register(haiqing,
                // 1)【宿命回响】：常态标记技能
                RoleSkill.skill(
                        ID,
                        "skill.mozzarella.haiqing.destiny_echo",
                        ctx -> useMark(ctx.player()))
                        .toggleable(true)      // 关键：冷却中也会调用 handler，才能自管"次数用尽"的提示
                        .cooldownSeconds(0)    // 框架冷却置 0，门槛全由 HaiqingState 承载
                        .customAnnounce(DestinyEchoSkill::announce)
                        .showOnHud(true)
                        .build(),
                // 2)【宿命终结】：独立定义，同时出现在技能栏里，用切换键循环选择
                RoleSkill.skill(
                        FRENZY_ID,
                        "skill.mozzarella.haiqing.destiny_echo_frenzy",
                        ctx -> useFrenzy(ctx.player()))
                        .toggleable(true)      // 冷却/未解锁时也要被调用，才能给出提示
                        .cooldownSeconds(0)
                        .customAnnounce(DestinyEchoSkill::announce)
                        .showOnHud(true)
                        .build());
    }

    /** 常态：标记正前方玩家（可用次数 = 基础 1 + 互换次数 + 商店购买次数 − 已用）。 */
    private static boolean useMark(ServerPlayer player) {
        HaiqingState state = HaiqingState.get();
        MozzarellaConfig config = MozzarellaConfig.get();

        if (state.remainingUses() <= 0) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.echo_used").withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        Player target = HaiqingSwap.frontPlayer(player, MARK_RANGE);
        if (target == null) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.echo_no_target").withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        // 不能标记杀手阵营（含杀手方中立）——连锁死亡是对乘客的手段，标队友没有意义
        if (SREGameWorldComponent.KEY.get(player.level()).isKillerTeam(target)) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.echo_killer_target")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        // Bug 修复 110：不能标记【命运创伤】中的玩家——创伤高亮优先级高于标记
        if (com.mozzarella.role.HaiqingTrauma.isTraumatized(target.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.echo_trauma_target")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        int revealTicks = Math.max(0, config.haiqingMarkRevealSeconds) * 20;
        state.mark(target.getUUID(), player.getUUID(), revealTicks);
        state.consumeUse();
        broadcastMark(player.getServer(), target.getUUID(), true);
        player.displayClientMessage(
                Component.translatable("message.mozzarella.haiqing.echo_marked",
                        target.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE),
                true);
        return true;
    }

    /**
     * 【宿命终结】：开启一次无护盾疯魔，所有命运少女共享冷却。
     *
     * <p>两个前置条件与旧版完全一致，且都必须给出提示：</p>
     * <ol>
     *   <li>已解锁（{@link HaiqingState#isFrenzyUnlocked()}）——未解锁时用旧文案 {@code frenzy_fail}；</li>
     *   <li>不在冷却里（{@link HaiqingState#isFrenzyReady}）——冷却中用 {@code frenzy_cooldown} 报剩余秒数。</li>
     * </ol>
     */
    private static boolean useFrenzy(ServerPlayer player) {
        HaiqingState state = HaiqingState.get();
        MozzarellaConfig config = MozzarellaConfig.get();

        if (!state.isFrenzyUnlocked()) {
            // 未满足解锁条件（杀手阵营还没只剩她一个人）：不静默失败
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.frenzy_fail").withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        long now = player.level().getGameTime();
        if (!state.isFrenzyReady(now)) {
            int leftSec = (int) Math.ceil(state.frenzyRemainingTicks(now) / 20.0);
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.frenzy_cooldown", leftSec)
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        int durationTicks = Math.max(20, config.haiqingFrenzyDurationSeconds * 20);
        // armour = 0 → 无护盾疯魔
        // 4.3.6 起第三个参数是 forceStart：发不出疯狂道具时要不要硬发疯。
        // 传 false = 与旧的两参版本行为完全一致（发不出道具就当没发动）。
        boolean ok = SREPlayerPsychoComponent.KEY.get(player).startPsycho_time(durationTicks, 0, false);
        if (!ok) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.frenzy_fail").withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        state.startFrenzyCooldown(now + (long) Math.max(0, config.haiqingFrenzyCooldownSeconds) * 20L);
        player.displayClientMessage(
                Component.translatable("message.mozzarella.haiqing.frenzy_on")
                        .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                true);
        return true;
    }

    /**
     * HUD 状态实时覆盖（在框架 {@code markSkillUsed} 之后、仅在 handler 成功时执行）：
     * 两个技能槽一起刷新，见 {@link #refreshHud(ServerPlayer)}。
     */
    private static void announce(AnnounceContext ctx) {
        refreshHud(ctx.player());
    }

    /** 把某玩家的标记状态变化广播给所有客户端（命运少女客户端据此渲染 #A0CBF5 直觉光辉）。 */
    public static void broadcastMark(net.minecraft.server.MinecraftServer server,
            java.util.UUID target, boolean marked) {
        if (server == null) {
            return;
        }
        var payload = new com.mozzarella.network.HaiqingMarkPayload(target, marked);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, payload);
        }
    }

    /**
     * 把某名玩家的<b>两个</b>技能槽 HUD 都刷到当前状态。
     *
     * <p>两个定义各有一份 {@link SREAbilityPlayerComponent.SkillState}（按定义 id 取），互不覆盖：</p>
     * <ul>
     *   <li><b>【宿命回响】</b>：用 charges 表达"剩余次数"（未用 = ×N 就绪，用完 = ×0）；
     *       本定义未声明 charges（{@code maxCharges = -1}），{@code ensureSkills}/{@code markSkillUsed}
     *       都不会改写它，故可手动驱动。</li>
     *   <li><b>【宿命终结】</b>：用 cooldown 显示所有命运少女共享的剩余冷却（就绪=绿 / 冷却=蓝）；
     *       尚未解锁时显示为"就绪"（0），按下去会收到 {@code frenzy_fail} 提示。</li>
     * </ul>
     *
     * <p>需要在会改变次数/形态/冷却的时机调用：技能施放后（{@link #announce}）、互换身份后
     * （{@link com.mozzarella.role.HaiqingSwap}）、商店购买次数后
     * （{@link com.mozzarella.role.HaiqingRole}）、以及"杀手阵营只剩命运少女自己"解锁时
     * （{@link com.mozzarella.role.HaiqingLuckyPoints}，每 20 tick 也会轮询一次兜底）。</p>
     */
    public static void refreshHud(ServerPlayer maiden) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(maiden);
        refreshEchoHud(ability);
        refreshFrenzyHud(ability, maiden);
    }

    private static void refreshEchoHud(SREAbilityPlayerComponent ability) {
        HaiqingState state = HaiqingState.get();
        SREAbilityPlayerComponent.SkillState st = ability.getSkillState(ID);
        // Bug 命运少女：次数 = 基础 1 + 互换次数 + 商店购买次数 − 已用（开局显示 ×1；每次互换 +1 可叠加）。
        // 宿主技能 HUD 只在 maxCharges>0 时渲染"次数 ×N"，故把 max 抬高到至少 2，
        // 让初始 ×1 也能显示（无 /max 分母，只显示当前次数，无观感影响）。
        int max = Math.max(2, 1 + state.echoSwaps());
        int charges = state.remainingUses();
        if (st.maxCharges == max && st.charges == charges && st.cooldown == 0) {
            return;
        }
        st.maxCharges = max;
        st.charges = charges;
        st.cooldown = 0;
        ability.sync();
    }

    private static void refreshFrenzyHud(SREAbilityPlayerComponent ability, ServerPlayer maiden) {
        HaiqingState state = HaiqingState.get();
        SREAbilityPlayerComponent.SkillState st = ability.getSkillState(FRENZY_ID);
        int cd = 0;
        if (state.isFrenzyUnlocked()) {
            long now = maiden.level().getGameTime();
            cd = (int) Math.min(Integer.MAX_VALUE, state.frenzyRemainingTicks(now));
        }
        // 幂等：数值未变不重复 sync（HaiqingLuckyPoints 每 20 tick 轮询，避免无谓发包）。
        if (st.maxCharges == -1 && st.charges == -1 && st.cooldown == cd) {
            return;
        }
        st.maxCharges = -1;
        st.charges = -1;
        st.cooldown = cd;
        ability.sync();
    }
}
