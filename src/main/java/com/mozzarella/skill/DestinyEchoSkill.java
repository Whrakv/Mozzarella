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
 * 命运少女的主动技能（一个技能槽，两种形态，随对局进程切换）：
 *
 * <ul>
 *   <li>常态【宿命回响】：标记正前方玩家；被标记者在
 *       {@link MozzarellaConfig#haiqingMarkRevealSeconds} 秒后得知自己被标记。所有命运少女<b>共享</b>使用次数，
 *       互换身份后<b>刷新</b>为可用（1.6.8.0 起，见 {@link HaiqingSwap#perform}；连锁死亡结算见
 *       {@link com.mozzarella.role.HaiqingLuckyPoints}）。被标记玩家在命运少女的直觉视野中泛起
 *       #A0CBF5 特殊光辉（{@link com.mozzarella.network.HaiqingMarkPayload} 同步）。</li>
 *   <li><b>杀手阵营只剩命运少女自己</b>时（{@link HaiqingState#isFrenzyUnlocked()}，判定见
 *       {@link com.mozzarella.role.HaiqingLuckyPoints}），本技能<b>变为</b>【宿命终结】：开启一次
 *       无护盾疯魔模式；所有命运少女<b>共享</b> {@link MozzarellaConfig#haiqingFrenzyCooldownSeconds}
 *       秒冷却。该解锁条件 1.6.13.0 起取代原先的"存活剩 6 人"。</li>
 * </ul>
 *
 * <p>实现：注册为 <b>toggleable</b> 技能——宿主框架对 toggleable 技能即便在冷却中也会调用 handler
 * （见 {@code RoleSkill.useUnified}），因此可由本 handler 全权做形态判断与自定义冷却门槛。
 * 框架自身冷却设为 0，真正的冷却/一次性门槛由 {@link HaiqingState} 承载；HUD 冷却在
 * {@link #announce} 回调（在 {@code markSkillUsed} 之后执行）里按状态实时覆盖。</p>
 */
public final class DestinyEchoSkill {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "destiny_echo");

    /** 标记正前方玩家的射程（格）。 */
    private static final double MARK_RANGE = 5.0;

    private DestinyEchoSkill() {
    }

    public static void register(SRERole haiqing) {
        RoleSkill.register(haiqing, RoleSkill.skill(
                ID,
                "skill.mozzarella.haiqing.destiny_echo",
                DestinyEchoSkill::onUse)
                .toggleable(true)      // 关键：冷却中也会调用 handler，才能做形态切换与自管门槛
                .cooldownSeconds(0)    // 框架冷却置 0，冷却/一次性门槛全由 HaiqingState 承载
                .customAnnounce(DestinyEchoSkill::announce)
                .showOnHud(true)
                .build());
    }

    private static boolean onUse(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        HaiqingState state = HaiqingState.get();
        MozzarellaConfig config = MozzarellaConfig.get();

        // 形态分发：唯一判据是 HaiqingState.isFrenzyUnlocked()（由 HaiqingLuckyPoints 在"杀手阵营
        // 只剩命运少女自己"时置位，整局单向）。true → 【宿命终结】形态（无护盾疯魔，时长
        // haiqingFrenzyDurationSeconds 默认 30 秒）；false → 常态【宿命回响】标记形态。
        // 技能名不用在这里切换：客户端 mixin HaiqingSkillNameMixin 在本形态（HUD status==1）下把
        // lang 键换成 skill.mozzarella.haiqing.destiny_echo_frenzy。该键现有文案是「死亡回响」，
        // 建议改成【宿命终结】（lang 文件不在本次改动范围，留给负责文案的人改）。
        if (state.isFrenzyUnlocked()) {
            return useFrenzy(player, state, config);
        }
        return useMark(player, state, config);
    }

    /** 常态：标记正前方玩家（可用次数 = 基础 1 + 互换次数 − 已用）。 */
    private static boolean useMark(ServerPlayer player, HaiqingState state, MozzarellaConfig config) {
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

    /** 【宿命终结】形态（杀手阵营只剩命运少女自己后解锁）：开启一次无护盾疯魔，所有命运少女共享冷却。 */
    private static boolean useFrenzy(ServerPlayer player, HaiqingState state, MozzarellaConfig config) {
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
     * 见 {@link #refreshHud(ServerPlayer)}。
     */
    private static void announce(AnnounceContext ctx) {
        refreshHud(ctx.player());
    }

    /**
     * 按 {@link HaiqingState} 的当前形态，把右下角技能 HUD 覆盖到正确状态。
     *
     * <p>本技能定义未声明 charges（{@code maxCharges = -1}），故 {@code ensureSkills}/{@code markSkillUsed}
     * 都不会自动改写其 {@link SREAbilityPlayerComponent.SkillState} 的 charges/maxCharges——可由此手动驱动 HUD：</p>
     * <ul>
     *   <li><b>疯魔形态</b>：用 cooldown 显示所有命运少女共享的剩余冷却（就绪=绿 / 冷却=蓝）；</li>
     *   <li><b>常态【宿命回响】</b>：用 charges 表达"整局一次"——未用=x1 就绪，已用=x0 显示为「无次数」。</li>
     * </ul>
     *
     * <p>需要在会改变形态/次数的时机调用：技能施放后（{@link #announce}）、互换身份后
     * （{@link com.mozzarella.role.HaiqingSwap}，让新命运少女的 HUD 立刻反映整局共享的已用状态）、
     * 以及"杀手阵营只剩命运少女自己"解锁疯魔时（{@link com.mozzarella.role.HaiqingLuckyPoints}）。</p>
     */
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

    public static void refreshHud(ServerPlayer maiden) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(maiden);
        SREAbilityPlayerComponent.SkillState st = ability.getSkillState(ID);
        HaiqingState state = HaiqingState.get();
        if (state.isFrenzyUnlocked()) {
            long now = maiden.level().getGameTime();
            int cd = (int) Math.min(Integer.MAX_VALUE, state.frenzyRemainingTicks(now));
            // 幂等：数值未变不重复 sync（HaiqingLuckyPoints 每 20 tick 轮询，避免无谓发包）。
            if (st.maxCharges == -1 && st.charges == -1 && st.cooldown == cd && ability.status == 1) {
                return;
            }
            st.maxCharges = -1;
            st.charges = -1;
            st.cooldown = cd;
            ability.status = 1;
        } else {
            // Bug 命运少女：次数 = 基础 1 + 互换次数 − 已用（开局显示 ×1；每次互换 +1 可叠加）。
            // 宿主技能 HUD 只在 maxCharges>0 时渲染"次数 ×N"，故把 max 抬高到至少 2，
            // 让初始 ×1 也能显示（无 /max 分母，只显示当前次数，无观感影响）。
            int max = Math.max(2, 1 + state.echoSwaps());
            int charges = state.remainingUses();
            if (st.maxCharges == max && st.charges == charges && st.cooldown == 0 && ability.status == 0) {
                return;
            }
            st.maxCharges = max;
            st.charges = charges;
            st.cooldown = 0;
            ability.status = 0;
        }
        ability.sync();
    }
}
