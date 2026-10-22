package com.mozzarella.scoreboard;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.id.PlayerIdAppearance;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.Scoreboard;

/**
 * 第 238 项（用户 2026/10/1）：<b>每月小脑榜</b>（榜一 = 「最🐷之人」）。
 *
 * <h3>做什么</h3>
 * <ul>
 *   <li>命令 {@code /mzrl:xiaonao <记分板名>}：把某块 objective 指定为"每月小脑榜"（不带参数则打印当前是哪块）。
 *       记分板本身由用户用原版 {@code /scoreboard objectives add 名字 mozzarella:xiaonao_penalty} 建（第 237 项）。</li>
 *   <li>榜一：该 objective 分最高者（并列取名字字典序最小者，规则稳定）。榜一变化时立刻
 *       刷新 <p>强制前缀</p>并广播。</li>
 *   <li>显示层覆盖：榜一的前缀被强制换成 {@code [最🐷之人]}（小猪粉 {@code #FFB6C1}，固定单色）——
 *       他自己设的前缀<b>仍然存在、也仍能改</b>，只是不显示（见 {@link PlayerIdAppearance#of(UUID)} 里的覆盖）。</li>
 *   <li>榜一在游戏中死亡时播猪死亡音效。</li>
 *   <li>非游戏进行（等待状态）时，榜一头盔栏被强制戴上猪的头颅，且无法摘下／替换；局内自动归还。</li>
 *   <li>跨月自动清零：记下"上次结算的月份"，月份变了就把该 objective 的所有分数清零。</li>
 * </ul>
 *
 * <h3>持久化</h3>
 * <p>写在 {@code config/mozzarella_xiaonao.json}：{@code {"objective": "...", "month": "2026-10"}}。
 * 放在 config 下是为了跟本模组其它配置一致，也方便用户手改。</p>
 */
public final class PigLeaderboard {

    /**
     * 「最🐷之人」前缀——显示层强制替换用。
     *
     * <p>第 249 项起这是<b>原版文本组件 JSON</b>（可以直接手改每个字的颜色/样式）；
     * 第 253 项（用户 2026/10/2）：颜色从原来的 {@code §d}（亮紫，太深）换成<b>小猪粉
     * {@code #FFB6C1}</b>，并且<b>固定单色</b>——显示层强制替换时会把颜色/渐变覆盖层清空，
     * 所以玩家自己设的渐变不会盖到这个前缀上。</p>
     */
    public static final String TOP_PREFIX = "{\"text\":\"[最🐷之人]\",\"color\":\"#FFB6C1\"}";

    /**
     * {@link #TOP_PREFIX} 的<b>纯文字</b>（第 266 项）：客户端判断"这一行是不是榜一那套强制前缀"用。
     *
     * <p>有这个判断是因为记分板那一行的 base 是服务端发下来的**显示名快照**，里面可能已经带着
     * 旧的前缀；离线的榜一查不到实体时只能靠"前缀文字对不对得上"来认出他。</p>
     */
    public static final String TOP_PREFIX_TEXT = "[最🐷之人]";

    /**
     * 旧版那个<b>带尾随空格</b>的前缀（用户 2026/10/2："把 [最🐷之人] 后面的空格删了" 之前的样子）。
     *
     * <p>老存档里可能还留着这份文字，认榜一时一起认，免得离线榜一被认不出来、
     * 又出现"粉色被自己的样式盖掉"（第 266 项）那种毛病。</p>
     */
    public static final String TOP_PREFIX_TEXT_LEGACY = "[最🐷之人] ";

    /** 猪头颅的皮肤（用户给的 profile value，直接用，不自绘贴图）。 */
    private static final String PIG_TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzhl"
            + "OTg0NTBhNGMwMTdhMjA3NGM5OGJiYzk2MjMxNDkwNDNiNjBhZTVkYTRiNWEwYzA5ZjkyYjg2MjgzMWFiMCJ9fX0=";

    /** 头像 UUID（用户给的 id:[I;...]）。 */
    private static final UUID PIG_UUID = new UUID(
            (((long) -1349364485) << 32) | (1634222596L & 0xFFFFFFFFL),
            (((long) -1628893626) << 32) | (-590430135L & 0xFFFFFFFFL));

    /**
     * 头像 profile 名。
     *
     * <p>第 241 项（崩溃修复）：**必须是合法玩家名**（{@code [A-Za-z0-9_]{1,16}}）——原站 give 命令里那个
     * {@code "Pig (temperate)"} 带空格与括号，MC 保存 NBT 时校验不过、直接崩服务端
     * （{@code IllegalStateException: Player name contained disallowed characters}）。
     * 贴图只由 {@code textures} 属性决定，名字纯内部用，所以这里用下划线版。</p>
     */
    private static final String PIG_PROFILE_NAME = "Pig_Temperate";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final int CHECK_INTERVAL_TICKS = 20;

    /** 当前"每月小脑榜"的 objective 名；{@code null} = 没设置。 */
    private static String objective;
    /** 上次结算的月份（{@code yyyy-MM}）。 */
    private static String settledMonth;
    // ⚠️ 2026/10/3：这里原来还有一份私有字段 topPig，与 TopPigState 是**两份状态**，会脱钩——
    // 客户端 PlayerIdClientCache#clear()（断开连接时调用）只把 TopPigState 置空，这一份还留着，
    // 而 recomputeTopPig 的"值没变就 return"于是永远补不回来：榜一的强制前缀消失、他自己的
    // 前缀（那位玩家设的是 2 个字符 + 乱码）就露出来了，猪叫也跟着失效。
    // 现在**只剩 TopPigState 这一份**（读也读它、写也写它），结构上不可能再脱钩。

    /**
     * 第 250 项：日志节流——"记分板不存在"与"系统时间回拨"各只提示一次（恢复后复位）。
     */
    private static boolean warnedMissingObjective;
    private static boolean warnedClockRollback;

    private static int tickCounter;

    private PigLeaderboard() {
    }

    // ==================== 注册 ====================

    public static void register() {
        load();
        ServerTickEvents.END_SERVER_TICK.register(PigLeaderboard::tick);
        // 第 265 项（用户 2026/10/2 实测"榜一被击杀后没有猪叫"）：**宿主那条死亡路根本不杀实体**——
        // `GameMode#killPlayer` 只是把受害者切成旁观者 + 发 `OnPlayerDeath` / `OnPlayerDeathWithKiller`
        // 两个宿主事件（见 StarRailExpress-master 的 GameMode.java:686-810），所以 Fabric 的
        // `ServerLivingEntityEvents.AFTER_DEATH` 在正常对局里**从来不会触发**，猪叫一次都没响过。
        // 现在改挂宿主自己的 OnPlayerDeath；AFTER_DEATH 保留作兜底（绕过宿主流程的死亡，比如调试指令），
        // 两条路都跑到时用 tick 去重。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof ServerPlayer dead) {
                onTopPigDeath(dead);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register(PigLeaderboard::onLivingDeath);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) -> registerCommand(dispatcher));
        MozzarellaMod.LOGGER.info("Pig leaderboard ready (objective={}, month={})",
                objective == null ? "<none>" : objective, settledMonth);
    }

    private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mzrl:xiaonao")
                .requires(source -> source.hasPermission(2))
                .executes(ctx -> show(ctx.getSource()))
                .then(Commands.argument("objective", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            MinecraftServer server = ctx.getSource().getServer();
                            if (server != null) {
                                for (Objective o : server.getScoreboard().getObjectives()) {
                                    builder.suggest(o.getName());
                                }
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> setObjective(ctx.getSource(),
                                StringArgumentType.getString(ctx, "objective")))));
    }

    private static int show(CommandSourceStack source) {
        if (objective == null) {
            source.sendSuccess(() -> Component.translatable("commands.mozzarella.xiaonao.none"), false);
            return 1;
        }
        // 2026/10/14：榜首可能并列多人——这里列出全部（判定与显示都按"集合"走）。
        Set<String> tops = TopPigState.topPigNames();
        Component topText = tops.isEmpty()
                ? Component.translatable("commands.mozzarella.xiaonao.no_top")
                : Component.literal(String.join("、", tops));
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.xiaonao.current", objective,
                topText), false);
        return 1;
    }

    private static int setObjective(CommandSourceStack source, String name) {
        MinecraftServer server = source.getServer();
        if (server == null) {
            return 0;
        }
        Objective obj = server.getScoreboard().getObjective(name);
        if (obj == null) {
            source.sendFailure(Component.translatable("commands.mozzarella.xiaonao.unknown", name));
            return 0;
        }
        objective = name;
        settledMonth = currentMonth();
        save();
        recomputeTopPig(server, true);
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.xiaonao.set", name), true);
        return 1;
    }

    // ==================== 每 tick ====================

    private static void tick(MinecraftServer server) {
        if (objective == null) {
            return;
        }
        tickCounter++;
        boolean refresh = tickCounter % CHECK_INTERVAL_TICKS == 0;
        if (refresh) {
            resetIfMonthChanged(server);
            recomputeTopPig(server, false);
            // 用户 2026/10/3：猪头改成一局里也生效，检查间隔跟着刷新节拍（20 刻）走就够。
            tickHeadLock(server);
        }
    }

    /**
     * 跨月就把该 objective 的所有分数清零（一月一次）。
     *
     * <p>第 250 项（用户 10/2 复查"会不会因更新等原因意外丢数据"）加固了三处：</p>
     * <ol>
     *   <li><b>只允许"向前"跨月</b>：用 {@link YearMonth} 比较（能正确处理跨年），
     *       只有"当前月 &gt; 已结算月"才清零；系统时间被回拨（当前月更早）时**不清零、也不改结算标记**，
     *       避免一次时间异常就把一个月的分数洗掉（原先只用字符串 {@code equals}，回拨会被当成"新月"）。</li>
     *   <li><b>记分板不存在时不推进结算标记</b>：换存档 / 换图 / 地图数据未加载时
     *       {@code objective} 很可能暂时找不到，原先会直接把 {@code settledMonth} 写成当前月
     *       ——那会**静默吃掉这次跨月清零**（等记分板回来时已经"结算过"了）。
     *       现在只是记一条日志并留到下次（{@code objective} 本身也绝不清空）。</li>
     *   <li><b>存盘里的月份不可解析时</b>（手改坏了）只把标记校正成当前月并 WARN，**不清零**：
     *       宁可少清一次，也不能因为一个坏字符串把整月数据误清。</li>
     * </ol>
     */
    private static void resetIfMonthChanged(MinecraftServer server) {
        String now = currentMonth();
        if (now.equals(settledMonth)) {
            return;
        }
        YearMonth current = yearMonth(now);
        YearMonth settled = yearMonth(settledMonth);
        if (current == null || settled == null) {
            MozzarellaMod.LOGGER.warn(
                    "xiaonao board month '{}' is unreadable; adopting {} without clearing any score",
                    settledMonth, now);
            settledMonth = now;
            save();
            return;
        }
        if (!current.isAfter(settled)) {
            if (!warnedClockRollback) {
                warnedClockRollback = true;
                MozzarellaMod.LOGGER.warn(
                        "System clock went backwards ({} -> {}); keeping the xiaonao scores untouched",
                        settledMonth, now);
            }
            return;
        }
        warnedClockRollback = false;
        Objective obj = server.getScoreboard().getObjective(objective);
        if (obj == null) {
            if (!warnedMissingObjective) {
                warnedMissingObjective = true;
                MozzarellaMod.LOGGER.warn(
                        "xiaonao board '{}' is not on this scoreboard right now; keeping it and postponing"
                                + " the monthly reset (moved worlds / maps?)",
                        objective);
            }
            return;
        }
        warnedMissingObjective = false;
        int cleared = 0;
        // 先拷一份名单：清零会改动记分板内部结构，边遍历边改会炸
        for (ScoreHolder holder : new ArrayList<>(server.getScoreboard().getTrackedPlayers())) {
            if (server.getScoreboard().getPlayerScoreInfo(holder, obj) != null) {
                server.getScoreboard().resetSinglePlayerScore(holder, obj);
                cleared++;
            }
        }
        settledMonth = now;
        save();
        // 2026/10/3：只有 TopPigState 这一份状态（原来的私有字段已删），写一处就够。
        TopPigState.clear();
        PlayerIdAppearance.broadcast(server);
        // 第 246 项（用户 2026/10/2）：跨月清零**也不发任何提示**（聊天栏/快捷栏都不要），只留日志
        MozzarellaMod.LOGGER.info("Monthly xiaonao leaderboard reset: objective={} cleared={} month={}",
                objective, cleared, now);
    }

    /**
     * 重算榜首：分数最高者，<b>并列第一的全部都算</b>——用户 2026/10/14 的口径：
     * "调整为分数排行第一的所有玩家，避免第一有多位、但仅有 1 位为最🐷之人的问题"。
     * 名字按字典序收集（{@link TreeSet}），于是日志与 {@code /mzrl:xiaonao} 的输出稳定、每次重算不变。
     *
     * <p>分数为 0 的玩家不算榜首（否则"全 0"时人人都是榜首）。</p>
     *
     * <p>第 245 项（用户 2026/10/2 实测）：原先只遍历<b>在线</b>玩家，于是"榜上的人一下线就不算榜首"了；
     * 现在改成直接读<b>该 objective 的全部玩家分数</b>（{@code Scoreboard#listPlayerScores} 本身就是按记分板上
     * 记录的名字来的，离线玩家也在），再按名字反查 UUID——离线玩家的名字仍能当榜首（前缀/猪头/音效
     * 只对在线有意义，等他上线自然接管），也仍然可以像原版那样用 {@code /scoreboard player set} 改分。</p>
     *
     * <p><b>2026/10/3（用户报"榜首的 [最🐷之人] 前缀变成了 2 个乱码字符"）</b>：比对的基准从
     * 原来的私有字段 {@code topPig} 改成 {@link TopPigState}——即"榜首"现在只有这一份状态。
     * 旧写法里 {@code TopPigState} 被别人置空、而私有字段还留着原值时，这里会因为"值没变"直接 return，
     * 于是强制前缀永远补不回来（那位玩家自己设的前缀就露出来了）。现在读写的都是同一份，
     * 只要它和榜单算出来的不一致（含"被谁清空了"），这一拍就会重新写回并广播。</p>
     */
    private static void recomputeTopPig(MinecraftServer server, boolean force) {
        Scoreboard scoreboard = server.getScoreboard();
        Objective obj = scoreboard.getObjective(objective);
        Set<String> nextNames = new TreeSet<>();
        Set<UUID> nextIds = new LinkedHashSet<>();
        if (obj != null) {
            int best = 0;
            for (PlayerScoreEntry entry : scoreboard.listPlayerScores(obj)) {
                int value = entry.value();
                if (value <= 0) {
                    continue;
                }
                if (value > best) {
                    best = value;
                    nextNames.clear();               // 冒出更高的分：之前那批并列者全部作废
                }
                if (value == best) {
                    nextNames.add(entry.owner());    // 并列第一：全都进榜
                }
            }
            for (String name : nextNames) {
                UUID id = uuidOf(server, name);
                if (id != null) {
                    nextIds.add(id);
                }
            }
        }
        // 2026/10/3：一致判定要把**名字**也比一遍——UUID 可能因为"同名的 usercache 记录有好几条"
        // 而变来变去，名字才是稳定身份（见 TopPigState 的说明）。
        if (!force
                && nextIds.equals(TopPigState.topPigs())
                && nextNames.equals(TopPigState.topPigNames())) {
            return;                                  // 一致：什么都不用做
        }
        TopPigState.setTopPigs(nextIds, nextNames);
        PlayerIdAppearance.broadcast(server);
        if (nextNames.isEmpty()) {
            MozzarellaMod.LOGGER.info("Xiaonao top pig cleared (objective={})", objective);
            return;
        }
        MozzarellaMod.LOGGER.info("Xiaonao top pig(s) are now {} ({})",
                String.join("、", nextNames), nextIds);
        // 第 246 项（用户 2026/10/2）：榜首更新时**不发任何提示**（聊天栏/快捷栏都不要）
    }

    /** 记分板里存的是名字：先看在线玩家，再看服务器的档案缓存（离线玩家也能查到 UUID）。 */
    private static UUID uuidOf(MinecraftServer server, String scoreboardName) {
        var online = server.getPlayerList().getPlayerByName(scoreboardName);
        if (online != null) {
            return online.getUUID();
        }
        var cached = server.getProfileCache() == null
                ? java.util.Optional.<com.mojang.authlib.GameProfile>empty()
                : server.getProfileCache().get(scoreboardName);
        return cached.map(com.mojang.authlib.GameProfile::getId).orElse(null);
    }

    /** UUID → 名字（在线优先，其次档案缓存，最后退化成 UUID 字符串）。 */
    private static String nameOf(MinecraftServer server, UUID id) {
        ServerPlayer online = server.getPlayerList().getPlayer(id);
        if (online != null) {
            return online.getGameProfile().getName();
        }
        var cached = server.getProfileCache() == null
                ? java.util.Optional.<com.mojang.authlib.GameProfile>empty()
                : server.getProfileCache().get(id);
        return cached.map(com.mojang.authlib.GameProfile::getName).orElse(id.toString());
    }

    // ==================== 猪头强制锁定（局内也生效）====================

    /**
     * 给榜一戴上猪头（用户 2026/10/3 改版：<b>游戏中也生效</b>）。
     *
     * <p>口径就是用户给的那句"<b>检测是空气才替换，如果头盔有占位就不替换，直至变回空气才替换</b>"：
     * 头盔槽是空气时补上我们的猪头；玩家自己戴了别的东西就完全不碰，等他脱下来变回空气再补。
     * 因此这里既不抢头盔、也不需要把原来那顶暂存下来再归还——老版本那套
     * "局外戴上、局内归还"（{@code STASHED_HEADS} / {@code restoreHead}）整个删掉了；
     * 于是局内榜一也一直顶着猪头（想藏只能自己戴一顶真头盔，而那也是用户要的口径）。</p>
     *
     * <p>调用频率跟着 {@link #CHECK_INTERVAL_TICKS}（20 刻）走：一次检查只读一个槽位，
     * 真需要写入时才发包，"间隔长一点以优化占用"就是这个意思。</p>
     */
    private static void tickHeadLock(MinecraftServer server) {
        // 按**名字**找在线玩家——TopPigState 里那些 UUID 可能不是他们这次上线的 UUID
        //（同名的 usercache 记录有好几条，见 TopPigState 的说明），按 UUID 找会找不到人。
        // 2026/10/14：并列第一的每一位都要戴猪头（原来只认榜一一个人）。
        for (String topName : TopPigState.topPigNames()) {
            ServerPlayer pig = server.getPlayerList().getPlayerByName(topName);
            if (pig == null) {
                continue;
            }
            if (pig.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
                pig.setItemSlot(EquipmentSlot.HEAD, pigHead());
            }
        }
    }

    /**
     * 猪头颅物品（原版 player_head + 用户给的 profile；不进创造模式物品栏）。
     *
     * <p>第 241 项（崩溃修复，用户 2026/10/1 实测崩服）：profile **不能带名字**——
     * 原站那条 give 命令里的名字是 {@code "Pig (temperate)"}，而 MC 在**保存 NBT**（背包写入存档）时
     * 会校验 profile 名字的合法字符，含空格/括号的名字直接抛
     * {@code IllegalStateException: Player name contained disallowed characters}，**崩的是服务端**。
     * 贴图只由 {@code textures} 属性决定，名字不参与渲染，所以这里干脆不设名字
     * （显示名另走 {@code DataComponents.ITEM_NAME} 的翻译键）。</p>
     */
    public static ItemStack pigHead() {
        ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
        // 名字必须是合法玩家名（见 PIG_PROFILE_NAME 的说明），否则玩家背包一存盘就崩服
        GameProfile profile = new GameProfile(PIG_UUID, PIG_PROFILE_NAME);
        profile.getProperties().put("textures", new Property("textures", PIG_TEXTURE));
        stack.set(DataComponents.PROFILE, new ResolvableProfile(profile));
        stack.set(DataComponents.ITEM_NAME,
                Component.translatable("item.mozzarella.pig_head"));
        return stack;
    }

    /** 判断是不是我们那顶猪头（靠 ITEM_NAME 认，不依赖 profile 相等）。 */
    public static boolean isPigHead(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(Items.PLAYER_HEAD)
                && Component.translatable("item.mozzarella.pig_head").equals(
                        stack.get(DataComponents.ITEM_NAME));
    }

    /**
     * 第 241 项的善后（用户 2026/10/2 崩服）：把背包里**旧版本写进去的"坏名字"猪头**换掉。
     *
     * <p>崩溃是"保存实体 NBT"时校验 profile 名字失败（{@code Pig (temperate)} 含空格括号）。
     * 代码这边已经改用合法名字，但如果之前那次保存**已经成功写进过存档**，那份坏数据会在下次存盘时
     * 再次把服务器崩掉——所以玩家进服时扫一遍背包与头盔栏，发现是我们那顶头却带着不合法名字，就换成新版的。</p>
     */
    public static void sanitizeLoadedHeads(ServerPlayer player) {
        if (player == null) {
            return;
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (fixBadProfile(inventory.getItem(i))) {
                inventory.setItem(i, pigHead());
            }
        }
        if (fixBadProfile(player.getItemBySlot(EquipmentSlot.HEAD))) {
            player.setItemSlot(EquipmentSlot.HEAD, pigHead());
        }
    }

    /** 是"我们的猪头"但 profile 名字不合法 → true（调用方负责替换）。 */
    private static boolean fixBadProfile(ItemStack stack) {
        if (!isPigHead(stack)) {
            return false;
        }
        ResolvableProfile profile = stack.get(DataComponents.PROFILE);
        String name = profile == null ? null : profile.name().orElse(null);
        if (name == null || name.matches("[A-Za-z0-9_]{1,16}")) {
            return false;
        }
        MozzarellaMod.LOGGER.warn("Replacing pig head with invalid profile name '{}' (would crash on save)",
                name);
        return true;
    }

    // ==================== 死亡音效 ====================

    /** 上一次为某人播猪叫的游戏刻——宿主事件与 AFTER_DEATH 都跑到时只播一次。 */
    private static final Map<UUID, Long> LAST_SOUND_TICK = new HashMap<>();

    /** 两条死亡路都触发时，这个刻数以内的第二次忽略（20 刻 = 1 秒）。 */
    private static final long SOUND_DEDUPE_TICKS = 20L;

    /** {@code ServerLivingEntityEvents.AFTER_DEATH} 的兜底入口（正常对局里不会走到，见 {@link #register()}）。 */
    private static void onLivingDeath(net.minecraft.world.entity.LivingEntity entity, DamageSource source) {
        if (entity instanceof ServerPlayer dead) {
            onTopPigDeath(dead);
        }
    }

    /** 榜一在<b>局内</b>死亡时，播猪的死亡音效。 */
    private static void onTopPigDeath(ServerPlayer dead) {
        if (dead == null || dead.getGameProfile() == null) {
            return;
        }
        // 2026/10/3：按名字判定（UUID 可能不是他这次上线的那个），UUID 留作兜底。
        String name = dead.getGameProfile().getName();
        if (!TopPigState.isTopPigName(name) && !TopPigState.isTopPig(dead.getUUID())) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dead.serverLevel());
        if (game == null || !game.isRunning()) {
            return;
        }
        long now = dead.serverLevel().getGameTime();
        Long last = LAST_SOUND_TICK.get(dead.getUUID());
        if (last != null && now - last < SOUND_DEDUPE_TICKS) {
            return;
        }
        LAST_SOUND_TICK.put(dead.getUUID(), now);
        dead.serverLevel().playSound(null, dead.getX(), dead.getY(), dead.getZ(),
                SoundEvents.PIG_DEATH, SoundSource.PLAYERS, 1.0F, 1.0F);
        MozzarellaMod.LOGGER.info("Xiaonao top pig {} died in round; playing pig death sound",
                dead.getGameProfile().getName());
    }

    // ==================== 存盘 ====================

    private static String currentMonth() {
        return LocalDate.now().format(MONTH);
    }

    private static File file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mozzarella_xiaonao.json").toFile();
    }

    /** 上一版存盘的副本（第 250 项：每次覆盖前留一份，解析失败时能回退）。 */
    private static File backupFile() {
        return new File(file().getParentFile(), "mozzarella_xiaonao.json.bak");
    }

    /** 月份字符串 → {@link YearMonth}；格式不对返回 null（调用方决定怎么兜）。 */
    private static YearMonth yearMonth(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return YearMonth.parse(text.trim());
        } catch (Exception e) {
            return null;
        }
    }

    /** 读一个 json 文件；文件不在 / 解析失败都返回 null（不抛）。 */
    private static JsonObject readJson(File f) {
        if (f == null || !f.isFile()) {
            return null;
        }
        try (Reader reader = Files.newBufferedReader(f.toPath(), StandardCharsets.UTF_8)) {
            var parsed = JsonParser.parseReader(reader);
            return parsed != null && parsed.isJsonObject() ? parsed.getAsJsonObject() : null;
        } catch (Exception e) {
            MozzarellaMod.LOGGER.warn("Could not read {}", f.getName(), e);
            return null;
        }
    }

    /**
     * 读存盘。
     *
     * <p>第 250 项（用户 10/2 复查）加固：<b>读不到就保留当前内存值</b>，绝不因为一次读取失败
     * 或一个缺失的键就把"哪块记分板是每月小脑榜"清掉——那是模组更新/手改配置最容易丢的东西。</p>
     * <ul>
     *   <li>文件缺失 / 解析失败 → 先试 {@code .bak}（我们在每次覆盖前留的上一版），都没有就保留内存值并 WARN；</li>
     *   <li>{@code objective} 键缺失（旧版本文件 / 手改）→ 保留内存值，只有显式 {@code null} 才清空；</li>
     *   <li>月份不可解析 → 校正成当前月并 WARN（保留"不清零"的保守行为，见 {@link #resetIfMonthChanged}）。</li>
     * </ul>
     */
    private static void load() {
        File f = file();
        JsonObject json = readJson(f);
        if (json == null) {
            File bak = backupFile();
            json = readJson(bak);
            if (json == null) {
                MozzarellaMod.LOGGER.warn(
                        "{} is missing or unreadable (and no usable .bak); keeping the current setting"
                                + " (objective={})",
                        f.getName(), objective == null ? "<none>" : objective);
                if (settledMonth == null) {
                    settledMonth = currentMonth();
                }
                return;
            }
            MozzarellaMod.LOGGER.warn("Recovered the xiaonao board setting from {}", bak.getName());
        }
        if (json.has("objective")) {
            objective = json.get("objective").isJsonNull() ? null : json.get("objective").getAsString();
        }
        if (json.has("month") && !json.get("month").isJsonNull()) {
            String month = json.get("month").getAsString();
            if (yearMonth(month) != null) {
                settledMonth = month;
            } else {
                MozzarellaMod.LOGGER.warn("xiaonao board month '{}' is unreadable; adopting {}",
                        month, currentMonth());
                settledMonth = currentMonth();
            }
        } else if (settledMonth == null) {
            settledMonth = currentMonth();
        }
        MozzarellaMod.LOGGER.info("xiaonao board setting loaded (objective={}, month={})",
                objective == null ? "<none>" : objective, settledMonth);
    }

    private static void save() {
        JsonObject json = new JsonObject();
        if (objective != null) {
            json.addProperty("objective", objective);
        }
        json.addProperty("month", settledMonth == null ? currentMonth() : settledMonth);
        File f = file();
        try {
            Files.createDirectories(f.toPath().getParent());
            // 第 250 项：覆盖前先把上一版复制成 .bak（解析失败时靠它回退，别让一次坏写吃掉设置）
            if (f.isFile()) {
                try {
                    Files.copy(f.toPath(), backupFile().toPath(),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    MozzarellaMod.LOGGER.warn("Could not refresh {}", backupFile().getName(), e);
                }
            }
            try (Writer writer = Files.newBufferedWriter(f.toPath(), StandardCharsets.UTF_8)) {
                GSON.toJson(json, writer);
            }
        } catch (IOException e) {
            MozzarellaMod.LOGGER.warn("Failed to write mozzarella_xiaonao.json", e);
        }
    }

    /** 供命令/其它类查询（未使用但保留读接口，避免以后到处翻私有字段）。 */
    public static String objectiveName() {
        return objective;
    }

    /** 排序工具（并列时的稳定规则参考用）。 */
    static Comparator<String> nameOrder() {
        return Comparator.naturalOrder();
    }
}
