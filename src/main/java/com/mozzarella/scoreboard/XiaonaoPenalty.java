package com.mozzarella.scoreboard;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

/**
 * 第 237 项（用户 2026/10/1）：<b>小脑惩罚触发次数的记分类型</b>。
 *
 * <p>注册一个原版记分板认得的标准（criteria）：{@code mozzarella:xiaonao_penalty}，
 * 于是 {@code /scoreboard objectives add <名字> mozzarella:xiaonao_penalty} 就能建出"小脑惩罚次数"榜，
 * 用原版 {@code /scoreboard players get|set|add} 也能读能改（第 252 项起 {@code readOnly=false}，
 * 与 {@code dummy} 同款、可手动读写）。</p>
 *
 * <h3>怎么登记进原版</h3>
 * <p>1.21.1 里 criteria 不再走 registry：{@link ObjectiveCriteria} 有两个 {@code protected} 构造器，
 * 构造时会把实例塞进它自己的 {@code CUSTOM_CRITERIA} 静态表（已用字节码核对：
 * {@code getstatic CUSTOM_CRITERIA; <name>; put}），{@code ObjectiveCriteria#byName(String)} 与
 * 原版 {@code /scoreboard} 的 criteria 参数都查这张表。所以"子类 + 一个静态实例"即完成注册。</p>
 *
 * <h3>何时 +1</h3>
 * <p>由 {@link com.mozzarella.mixin.XiaonaoHandlerMixin}（主钩子，挂在宿主判定成立后那一次
 * {@code killPlayer(killer, true, null, shot_innocent)} 上）与
 * {@link com.mozzarella.mixin.XiaonaoGameUtilsMixin}（兜底钩子）调用 {@link #award(ServerPlayer)}；
 * 同一 tick 内重复调用只会记一次（两个钩子同时命中时不会 +2）。</p>
 */
public final class XiaonaoPenalty {

    /** criteria 的注册 id（原版命令里就写这个字符串）。 */
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "xiaonao_penalty");

    /** 唯一实例；构造即注册（见类注释）。 */
    public static final Criteria CRITERIA = new Criteria();

    /** 去重：玩家 → 最近一次计数的服务器 tick（两个钩子命中同一次惩罚时只 +1）。 */
    private static final Map<UUID, Integer> LAST_AWARD_TICK = new HashMap<>();

    private XiaonaoPenalty() {
    }

    /** 由 {@code MozzarellaMod#onInitialize} 调用：确保 criteria 已在 {@code CUSTOM_CRITERIA} 里。 */
    public static void install() {
        MozzarellaMod.LOGGER.info("Xiaonao penalty criterion registered as {}", ID);
    }

    /**
     * 自定义 criteria。
     *
     * <p>第 252 项（用户 2026/10/2）：{@code readOnly} 必须是 <b>false</b>——原来写的是 {@code true}，
     * 那是 {@code health}/{@code food}/{@code deathCount} 那种"只能由游戏逻辑写"的类型，
     * 于是 {@code /scoreboard players set|add} 会被原版挡下（"只能读"）；原版 {@code dummy} 用的正是 false，
     * 改成 false 之后命令能自由读写，而我们自己那套 {@link #award(ServerPlayer)} 照样能加。</p>
     */
    private static final class Criteria extends ObjectiveCriteria {
        private Criteria() {
            super(ID.toString(), false, RenderType.INTEGER);
        }
    }

    /**
     * 给"被判定为小脑惩罚"的那名玩家，在他所有的 {@code mozzarella:xiaonao_penalty} 记分项上 +1。
     *
     * <p>用原版 {@code Scoreboard#forAllObjectives}：同一 criteria 建出来的多个 objective 会一起 +1，
     * 与原版 {@code /scoreboard} 体系完全兼容。</p>
     */
    public static void award(ServerPlayer punished) {
        if (punished == null) {
            return;
        }
        MinecraftServer server = punished.getServer();
        if (server == null) {
            return;
        }
        int tick = server.getTickCount();
        Integer last = LAST_AWARD_TICK.get(punished.getUUID());
        if (last != null && last == tick) {
            return; // 同一 tick 已经记过（主钩子与兜底钩子都命中）
        }
        LAST_AWARD_TICK.put(punished.getUUID(), tick);
        if (LAST_AWARD_TICK.size() > 256) {
            LAST_AWARD_TICK.clear(); // 只是去重用的，涨不到哪去；真涨了清掉也无害
        }
        Scoreboard scoreboard = server.getScoreboard();
        scoreboard.forAllObjectives(CRITERIA, punished, score -> score.add(1));
        // 便于实测核对：一行一次，不刷屏
        MozzarellaMod.LOGGER.info("xiaonao penalty +1 for {}", punished.getGameProfile().getName());
    }
}
