package com.mozzarella.role;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.SREModifier;

/**
 * 二阶堂希罗的【死亡回溯·情报收集】底账（1.14.0.0 B4；alpha.31 第 113 / 118 项大改）。
 *
 * <h3>记的是"当前对局"</h3>
 * <p>投稿表原话是"在<b>上周目</b>收集到…并在<b>本周目</b>记录于「希罗的手机」中"，
 * 但用户裁定（第 118 项）：<b>她记录的就是当前对局的信息</b>——所以正常情况手机里显示的是
 * 本局所有人的名字、修饰符与住宿房间号，而且<b>只在开局记录一次</b>
 * （之后别人被加上/去掉修饰符也不会跟着变，这正是"上周目就记好了"的手感）。</p>
 *
 * <h3>"上周目"作为彩蛋保留</h3>
 * <p>上一局的那套情报成了彩蛋（{@link #rollEasterEgg}，默认 5%、可配）：
 * <b>必须存在上一局的记录</b>才可能触发；触发后手机显示的是上一局的人，
 * 并且<b>额外显示职业</b>（排在房间号与修饰符之间）。</p>
 *
 * <p>采集时机：开局后每 20 刻试一次，直到"每名在场玩家都分到了房间号"再定稿——宿主的房间分配
 * 与开局事件谁先谁后不由我们说了算，用这种"等到齐了再冻结"的写法最稳；冻结之后本局不再更新。
 * 落盘照 {@code RolePollManager} 的范式走 {@link FabricLoader} 的 configDir（单一 JSON）。</p>
 *
 * <h3>轮选类模式：等真职业发下来再定稿（用户 2026/9/30 追加的检查）</h3>
 * <p>闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者这四种模式在 {@code initializeGame} 里
 * <b>先给全员塞占位角色 {@code SpecialGameModeRoles.CUSTOM_PENDING}</b>、轮选或选择结束才发真职业，
 * 而 {@code OnGameStarted} 是在<b>这之前</b>触发的（房间号那时也已经分好）——
 * 所以照原来的条件会当场定稿，拍下来的名单里<b>每个人的职业都是"待定"、修饰符也还没上</b>
 * （第 180 项的"哪些人显示修饰符"更是会挑错人，因为此刻谁都还没有阵营专属修饰符）。
 * 现在的判定是"两种信号任一还在，就先别拍"：</p>
 * <ul>
 *   <li>场上还有人顶着 {@code CUSTOM_PENDING} 占位角色（覆盖四个模式，含不冻结时钟的自定义职业模式）；</li>
 *   <li>宿主的对局时钟还冻着（{@code SREGameTimeComponent#isTimeFrozen}，轮抽与志愿者模式会冻）；</li>
 * </ul>
 * <p>这两个信号都是由宿主在"真职业发完"那一刻解开的（那几个模式会手动触发 {@code OnGameTrueStarted}），
 * 我们另外还挂了一次 {@link #onTrueStarted} 做兜底重拍。等待期间计时器清零，
 * 所以轮选拖多久都不会被"到期限"强行定稿；真要是某个模式一直不发完，
 * {@link #PENDING_GIVE_UP_TICKS} 之后就不再等（手机不至于整局空着）。</p>
 */

public final class HiroIntel {

    /**
     * 一条修饰符：**翻译键** + 文本兜底 + 它自己的颜色（第 126 项：界面上按修饰符自身的颜色渲染）。
     *
     * <p>第 179 项（用户 9/30）：只存服务端解析好的文本不行——服务端语言默认 en_us，
     * 中文玩家的手机就会偶尔冒出英文（宿主自己的职业/修饰符名都是 {@code Component.translatable(...)}，
     * 也有少数是从配置里读的纯文本，所以两种都要带上）。</p>
     */
    public record Mod(String key, String text, int color) {
    }

    /**
     * 一条情报：名字 + 住宿房间号 + 修饰符 + 职业（彩蛋模式才显示职业）
     * + 这一位的修饰符这次显不显示（第 180 项）。
     */
    public record Entry(UUID uuid, String name, int room, List<Mod> modifiers,
            String roleKey, String role, int roleColor, boolean modsShown) {
    }

    /** 开局采样的试错间隔（刻）。 */
    private static final int CAPTURE_RETRY_INTERVAL = 20;

    /** 开局采样的最长期限（刻）：超过就按当下拿到的东西定稿。 */
    private static final int CAPTURE_DEADLINE = 20 * 120;

    /**
     * "职业还没发下来"最多等多久（刻，默认 3 分钟）：超时就不再等、照拍不误。
     *
     * <p>为什么要有这个上限：万一某个模式迟迟没把真职业发完（例如自定义职业模式里没人选），
     * 一直等下去等于这一局的手机永远是空的——那比"早拍了一点"更糟。</p>
     */
    private static final int PENDING_GIVE_UP_TICKS = 20 * 180;

    /** 定稿至少要几个人：只有希罗自己时绝不定稿（那正是"第一局只显示她自己"的病根）。 */
    private static final int CAPTURE_MIN_ENTRIES = 2;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** 「上周目」——彩蛋模式读它。 */
    private static List<Entry> lastRound = new ArrayList<>();

    /** 本局开局定稿的那一份（正常模式读它）。 */
    private static List<Entry> currentRound = new ArrayList<>();

    /** 本局是否触发了"上周目"彩蛋（每局开局摇一次，避免靠反复右键刷）。 */
    private static boolean easterEgg;

    /** 本局采样是否已经定稿。 */
    private static boolean capturedThisRound;

    /** 已经试了多少刻。 */
    private static int captureElapsed;

    /** "职业还没发下来"已经等了多久（刻）：到 {@link #PENDING_GIVE_UP_TICKS} 就不再等。 */
    private static int pendingTicks;


    private HiroIntel() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("mozzarella_hiro_intel.json");
    }

    // ==================== 采集 ====================

    /** 拍一张快照（名字 / 修饰符 / 住宿房间号 / 职业，只收在场玩家）。 */
    public static List<Entry> snapshot(MinecraftServer server) {
        List<Entry> list = new ArrayList<>();
        if (server == null) {
            return list;
        }
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        Set<UUID> reveal = pickModifierReveal(players); // 第 180 项
        for (ServerPlayer player : players) {
            boolean showMods = reveal.contains(player.getUUID());
            // 第 199 项（用户 10/1）：修饰符**一律记全**，只把"这一局显不显示"记成 modsShown——
            // 否则这份底账里少了一半人的修饰符，下一局触发彩蛋时想全显示也拿不出数据。
            // 真正对"本局"的遮挡在 sendPhone 那一步按 modsShown 剥（发不发得出去由服务端说了算）。
            list.add(new Entry(player.getUUID(), player.getName().getString(), roomOf(player),
                    modifierNames(player),
                    roleKey(player), roleName(player), roleColor(player), showMods));
        }
        return list;
    }

    /**
     * 第 180 项（用户 9/30）：本局哪几位玩家的修饰符会被记下来。
     *
     * <p>比例取 {@code hiroPhoneModifierRevealPercent}（默认 50，可用范围 25~75），
     * 人数<b>向下取整</b>；<b>只有特殊阵营才拿得到的修饰符</b>（{@code killerOnly} /
     * {@code civilianOnly} / {@code inner.hidden}，例如【绝境信徒】）所在的玩家
     * 一定落在"不显示"那一半——他们连候选池都进不去，所以显示名额只会被普通人占满。</p>
     */
    private static Set<UUID> pickModifierReveal(List<ServerPlayer> players) {
        int percent = Math.max(25, Math.min(75,
                com.mozzarella.config.MozzarellaConfig.get().hiroPhoneModifierRevealPercent));
        int want = players.size() * percent / 100;
        List<UUID> pool = new ArrayList<>();
        for (ServerPlayer player : players) {
            if (!hasCampExclusiveModifier(player)) {
                pool.add(player.getUUID());
            }
        }
        java.util.Collections.shuffle(pool);
        return new HashSet<>(pool.subList(0, Math.min(want, pool.size())));
    }

    /** 这位玩家身上有没有"只有特殊阵营才拿得到"的修饰符（第 180 项）。 */
    private static boolean hasCampExclusiveModifier(ServerPlayer player) {
        for (SREModifier modifier : modifiersOf(player)) {
            if (modifier.killerOnly || modifier.civilianOnly || modifier.isFlag("inner.hidden")) {
                return true;
            }
        }
        return false;
    }

    /** 住宿房间号；宿主的 {@code roomToPlayer} 在开局写好，没记录的人返回 0。 */
    public static int roomOf(Player player) {
        if (player == null) {
            return 0;
        }
        return GameUtils.roomToPlayer.getOrDefault(player.getUUID(), 0);
    }

    /** 这位玩家身上的修饰符集合（记录与第 180 项的判定都用它）。 */
    private static Set<SREModifier> modifiersOf(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return Set.of();
        }
        WorldModifierComponent mods = WorldModifierComponent.KEY.get(level);
        return mods == null ? Set.of() : new HashSet<>(mods.getModifiers(player.getUUID()));
    }

    /**
     * 修饰符列表：翻译键 + 文本兜底 + 颜色。
     *
     * <p>第 113 项修的就是这里：原先用 {@code SREModifier#getName()}（那是"名字组件"，
     * 对修饰符常常是空的），所以手机里永远显示"无"；改成宿主自己的
     * {@code SREAbstractInfoClass#getDisplayName()}（= {@code RoleUtils.getRoleOrModifierName}），
     * 与职业介绍界面显示的是同一份文本。</p>
     */
    private static List<Mod> modifierNames(ServerPlayer player) {
        List<Mod> names = new ArrayList<>();
        for (SREModifier modifier : modifiersOf(player)) {
            Component display = modifier.getDisplayName() != null
                    ? modifier.getDisplayName()
                    : modifier.getName();
            String text = display == null ? null : display.getString();
            if (text != null && !text.isBlank()) {
                String key = translationKey(display);
                if (key.isEmpty()) {
                    key = "announcement.star.modifier." + modifier.identifier().getPath();
                }
                names.add(new Mod(key, text, modifier.color() & 0xFFFFFF));
            }
        }
        return names;
    }

    /** 职业的翻译键（第 179 项：让客户端按自己的语言解析）。 */
    private static String roleKey(ServerPlayer player) {
        SRERole role = roleOf(player);
        if (role == null) {
            return "";
        }
        Component display = role.getDisplayName() != null ? role.getDisplayName() : role.getName();
        String key = translationKey(display);
        return key.isEmpty() ? "announcement.star.role." + role.identifier().getPath() : key;
    }

    /** 职业显示名（彩蛋模式才用得上；客户端解析不出翻译键时的兜底）。 */
    private static String roleName(ServerPlayer player) {
        SRERole role = roleOf(player);
        if (role == null) {
            return "";
        }
        String name = displayName(role.getDisplayName(), role.getName());
        return name == null ? "" : name;
    }

    /** 职业色（第 126 项：界面上按职业自身的颜色渲染）。 */
    private static int roleColor(ServerPlayer player) {
        SRERole role = roleOf(player);
        return role == null ? 0xFFFFFF : role.color() & 0xFFFFFF;
    }

    private static SRERole roleOf(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return null;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        return game == null ? null : game.getRole(player);
    }

    private static String displayName(Component preferred, Component fallback) {
        Component component = preferred != null ? preferred : fallback;
        return component == null ? null : component.getString();
    }

    /**
     * 组件自己的翻译键（第 179 项）。实现搬到公共的 {@link com.mozzarella.util.DisplayText}
     * ——接单机那边也踩了同一个坑。
     */
    private static String translationKey(Component component) {
        return com.mozzarella.util.DisplayText.keyOf(component);
    }

    // ==================== 开局 / 结算 ====================

    /** 开局：先摇彩蛋、把上一局定稿的快照挪成"上周目"，本局重新开始采样。 */
    public static void onGameStart(MinecraftServer server) {
        load();
        // 用户 2026/10/2：**只把"记全了的"本局快照挪成上一局**——残记录（只有名字、没房间号职业那种）
        // 一旦被当成上一局，彩蛋一抽中就会拿它盖掉下一局的真名单（"上一局没信息却强制覆盖"）。
        if (usable(currentRound)) {
            lastRound = new ArrayList<>(currentRound);
        } else if (!currentRound.isEmpty()) {
            MozzarellaMod.LOGGER.info(
                    "Hiro intel: dropping incomplete current round ({} entries) instead of making it the last round",
                    currentRound.size());
        }
        if (!usable(lastRound)) {
            lastRound = new ArrayList<>();              // 残记录一律不当"上一局"用（旧的完好记录会留着）
        }
        currentRound = new ArrayList<>();
        capturedThisRound = false;
        captureElapsed = 0;
        pendingTicks = 0;
        easterEgg = rollEasterEgg();
        save();
        if (server != null) {
            MozzarellaMod.LOGGER.info("Hiro intel: last round {} entries, easter egg = {}",
                    lastRound.size(), easterEgg);
        }
    }

    /**
     * 每刻调用：开局那段时间把本局快照"等到齐了再冻结"。
     *
     * <p>轮选类模式会先卡在 {@link #rolesPending} / {@link #clockFrozen} 那道门上（见类注释），
     * 等到"真职业发完"那一刻才真正开始计时。</p>
     */
    public static void tick(MinecraftServer server) {
        if (capturedThisRound || server == null) {
            return;
        }
        // 真职业还没发下来的阶段（闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者）：
        // 这一刻拍下来的是"全员待定 + 还没上修饰符"的名单，必须等。
        // 等待期间 captureElapsed 清零 —— 轮选拖多久都不会被"到期限"强行定稿。
        if (rolesPending(server) || clockFrozen(server)) {
            pendingTicks++;
            if (pendingTicks == 1) {
                MozzarellaMod.LOGGER.info(
                        "Hiro intel: roles are not handed out yet (draft-like mode), waiting");
            }
            // 还在等：计时器清零并退出（轮选拖多久都不会被"到期限"强行定稿）。
            // 注意这里必须 return 之后才轮到下面的 captureElapsed++，否则清零与自增会在同一刻抵消，
            // 永远到不了那 20 刻的窗口（alpha.55 首版就是这个毛病）。
            if (pendingTicks <= PENDING_GIVE_UP_TICKS) {
                if (pendingTicks == PENDING_GIVE_UP_TICKS) {
                    MozzarellaMod.LOGGER.warn(
                            "Hiro intel: waited {} ticks for real roles, capturing anyway",
                            pendingTicks);
                }
                captureElapsed = 0;
                return;
            }
            // 超过上限就不等了，往下照常走采样
        } else {
            if (pendingTicks > 0) {
                MozzarellaMod.LOGGER.info("Hiro intel: real roles are in place after {} ticks",
                        pendingTicks);
            }
            pendingTicks = 0;
        }
        captureElapsed++;
        if (captureElapsed % CAPTURE_RETRY_INTERVAL != 0
                && captureElapsed < CAPTURE_DEADLINE) {
            return;
        }
        List<Entry> snapshot = snapshot(server);
        if (snapshot.isEmpty()) {
            return; // 一个玩家都还没进来：继续等
        }
        boolean allHaveRooms = snapshot.stream().allMatch(entry -> entry.room() > 0);
        boolean enoughPeople = snapshot.size() >= CAPTURE_MIN_ENTRIES;
        // 用户 2026/10/2：原来那套"先等 2 秒 + 连续两拍一致 + 20 秒兜底"的稳定探测整个撤掉了
        // （怕它自己稳出问题），回到"人都到齐（都有房间号）且不止希罗一个"就定稿。
        boolean settle = (allHaveRooms && enoughPeople) || captureElapsed >= CAPTURE_DEADLINE;
        if (settle && !enoughPeople && snapshot.size() <= 1) {
            return;
        }
        if (settle) {
            currentRound = snapshot;
            capturedThisRound = true;
            save();
            MozzarellaMod.LOGGER.info("Hiro intel: captured {} entries for this round",
                    currentRound.size());
        }
    }


    /**
     * 宿主"真正的开局"（轮选类模式在<b>发完真职业之后</b>手动触发；普通模式是安全时间结束）。
     *
     * <p>兜底用：万一上面那道门没赶上（例如某个模式换了别的占位角色或没冻时钟），
     * 这里把计时器归零、让它下一刻重新定稿——<b>已经定过稿的局完全不受影响</b>
     * （普通模式的安全时间结束时也正是这种情况）。</p>
     */
    public static void onTrueStarted(MinecraftServer server) {
        if (server == null || capturedThisRound) {
            return;
        }
        captureElapsed = 0;
        pendingTicks = 0;
        MozzarellaMod.LOGGER.info("Hiro intel: re-arming the capture now that the round truly started");
    }

    /** 场上还有人顶着宿主的占位角色 {@code CUSTOM_PENDING}？ */
    private static boolean rolesPending(MinecraftServer server) {
        return com.mozzarella.util.GamePhase.rolesPending(server);
    }

    /** 宿主的对局时钟还冻着（轮抽 / 志愿者模式在轮选期间会冻）。 */
    private static boolean clockFrozen(MinecraftServer server) {
        return com.mozzarella.util.GamePhase.clockFrozen(server);
    }

    /**
     * 这份记录算不算"记全了"（用户 2026/10/2 报的"看起来是 100% 彩蛋，上一局没信息却强制覆盖"）。
     *
     * <p>病根：早先版本在轮选模式下会拍到一份<b>只有名字</b>的残记录（房间号 0、职业空），
     * 它落盘之后，下一局 {@code onGameStart} 会把这份残记录当成"上一局"——彩蛋一旦抽中，
     * 手机就显示这份没信息的上一局、把本局真正记好的名单盖掉。所以凡是"当上一局用"的地方
     * （彩蛋抽签、手机取值）都先过这一道：<b>至少两个人、名字都在、而且至少两个人有房间号与职业</b>。</p>
     */
    private static boolean usable(List<Entry> entries) {
        if (entries == null || entries.size() < CAPTURE_MIN_ENTRIES) {
            return false;
        }
        int rooms = 0;
        int roles = 0;
        for (Entry entry : entries) {
            if (entry.name() == null || entry.name().isBlank()) {
                return false;
            }
            if (entry.room() > 0) {
                rooms++;
            }
            if (entry.roleKey() != null && !entry.roleKey().isBlank()) {
                roles++;
            }
        }
        return rooms >= CAPTURE_MIN_ENTRIES && roles >= CAPTURE_MIN_ENTRIES;
    }

    /** 彩蛋：仅有"记全了的"上一局记录时才可能触发，概率按配置（默认 5%）。 */
    private static boolean rollEasterEgg() {
        if (!usable(lastRound)) {
            if (!lastRound.isEmpty()) {
                MozzarellaMod.LOGGER.info(
                        "Hiro intel: last round record is incomplete ({} entries), easter egg off",
                        lastRound.size());
            }
            return false;
        }
        int percent = Math.max(0, Math.min(100, com.mozzarella.config.MozzarellaConfig.get()
                .hiroPhoneEasterEggPercent));
        boolean roll = percent > 0
                && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) < percent;
        MozzarellaMod.LOGGER.info("Hiro intel: easter egg roll {}% -> {} (last round {} entries)",
                percent, roll, lastRound.size());
        return roll;
    }

    // ==================== 查询 ====================

    /** 手机要显示的那一份（按房间号升序），以及要不要额外显示职业。 */
    public static Result phoneEntries() {
        load();
        // 用户 2026/10/2：上一局那份"没信息"的残记录不许盖掉本局——不完整就不用它。
        boolean useLast = easterEgg && usable(lastRound);
        if (easterEgg && !useLast) {
            MozzarellaMod.LOGGER.warn("Hiro intel: easter egg was on but the last round record is "
                    + "incomplete, falling back to this round");
        }
        List<Entry> list = new ArrayList<>(useLast ? lastRound : currentRound);
        list.sort(Comparator.comparingInt(Entry::room).thenComparing(Entry::name));
        return new Result(list, useLast);
    }

    /** 手机内容：条目 + 是否彩蛋模式（彩蛋模式多显示一列职业）。 */
    public record Result(List<Entry> entries, boolean showRoles) {
    }

    /** 这名玩家是不是二阶堂希罗。 */
    public static boolean isHiro(Player player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        return game != null && NikaidoHiroRole.isNikaidoHiro(game.getRole(player));
    }

    // ==================== 落盘 ====================

    private static boolean loaded;

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (root == null || !root.isJsonObject()) {
                return;
            }
            JsonObject obj = root.getAsJsonObject();
            lastRound = readEntries(obj.get("last"));
            currentRound = readEntries(obj.get("current"));
            // 用户 2026/10/2：老版本留下的残记录（只有名字、房间号与职业全空）不要带进内存——
            // 它既会被当成"上一局"喂给彩蛋，也会在手机里显示成一堆没信息的条目。
            if (!usable(lastRound)) {
                if (!lastRound.isEmpty()) {
                    MozzarellaMod.LOGGER.info(
                            "Hiro intel: ignoring incomplete last-round record ({} entries)",
                            lastRound.size());
                }
                lastRound = new ArrayList<>();
            }
            if (!usable(currentRound)) {
                if (!currentRound.isEmpty()) {
                    MozzarellaMod.LOGGER.info(
                            "Hiro intel: ignoring incomplete current-round record ({} entries)",
                            currentRound.size());
                }
                currentRound = new ArrayList<>();
            }
        } catch (Exception e) {
            // 坏文件只记日志：内存里保持空表，绝不拿它覆盖磁盘上的旧文件
            MozzarellaMod.LOGGER.error("Hiro intel: failed to read {}", path, e);
        }
    }

    private static List<Entry> readEntries(JsonElement element) {
        List<Entry> list = new ArrayList<>();
        if (element == null || !element.isJsonArray()) {
            return list;
        }
        for (JsonElement item : element.getAsJsonArray()) {
            if (!item.isJsonObject()) {
                continue;
            }
            JsonObject obj = item.getAsJsonObject();
            try {
                UUID uuid = UUID.fromString(obj.get("uuid").getAsString());
                String name = obj.has("name") ? obj.get("name").getAsString() : "";
                int room = obj.has("room") ? obj.get("room").getAsInt() : 0;
                String roleKey = obj.has("roleKey") ? obj.get("roleKey").getAsString() : "";
                String role = obj.has("role") ? obj.get("role").getAsString() : "";
                int roleColor = obj.has("roleColor") ? obj.get("roleColor").getAsInt() : 0xFFFFFF;
                // 第 180 项：旧文件没有这个字段 → 当作"显示"（那时候还没有比例这回事）
                boolean modsShown = !obj.has("modsShown") || obj.get("modsShown").getAsBoolean();
                List<Mod> mods = new ArrayList<>();
                JsonElement modsElement = obj.get("mods");
                if (modsElement != null && modsElement.isJsonArray()) {
                    for (JsonElement mod : modsElement.getAsJsonArray()) {
                        if (mod.isJsonObject()) {
                            JsonObject mo = mod.getAsJsonObject();
                            mods.add(new Mod(mo.has("key") ? mo.get("key").getAsString() : "",
                                    mo.has("name") ? mo.get("name").getAsString() : "",
                                    mo.has("color") ? mo.get("color").getAsInt() : 0xFFFFFF));
                        } else {
                            mods.add(new Mod("", mod.getAsString(), 0xFFFFFF)); // 兼容旧文件
                        }
                    }
                }
                list.add(new Entry(uuid, name, room, mods, roleKey, role, roleColor, modsShown));
            } catch (Exception ignored) {
                // 单条坏数据跳过
            }
        }
        return list;
    }

    private static void save() {
        JsonObject root = new JsonObject();
        root.add("last", writeEntries(lastRound));
        root.add("current", writeEntries(currentRound));
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(root, writer);
            }
        } catch (IOException e) {
            MozzarellaMod.LOGGER.error("Hiro intel: failed to write {}", path, e);
        }
    }

    private static JsonArray writeEntries(List<Entry> entries) {
        JsonArray array = new JsonArray();
        for (Entry entry : entries) {
            JsonObject obj = new JsonObject();
            obj.addProperty("uuid", entry.uuid().toString());
            obj.addProperty("name", entry.name());
            obj.addProperty("room", entry.room());
            obj.addProperty("roleKey", entry.roleKey());
            obj.addProperty("role", entry.role());
            obj.addProperty("roleColor", entry.roleColor());
            obj.addProperty("modsShown", entry.modsShown());
            JsonArray mods = new JsonArray();
            for (Mod mod : entry.modifiers()) {
                JsonObject mo = new JsonObject();
                mo.addProperty("key", mod.key());
                mo.addProperty("name", mod.text());
                mo.addProperty("color", mod.color());
                mods.add(mo);
            }
            obj.add("mods", mods);
            array.add(obj);
        }
        return array;
    }
}
