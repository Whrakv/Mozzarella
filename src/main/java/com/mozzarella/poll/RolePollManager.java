package com.mozzarella.poll;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.RolePollSyncPayload;
import com.mozzarella.network.SubmitRolePollPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 局外职业投票（"这些投稿你最想看到哪个"）的服务端逻辑。
 *
 * <p><b>和对局内的投票是两套东西</b>：{@code com.mozzarella.vote.RoleVoteManager} 那套会改
 * 职业刷新权重、有会话与倒计时；这一套<b>纯统计</b>，不碰任何对局逻辑。</p>
 *
 * <h3>投票状态机（1.14.0.0-alpha.1 起）</h3>
 * <ul>
 *   <li><b>未确认</b>：随时改票（每次提交都整份覆盖），<b>票不计入统计</b>，本人也看不到票数；</li>
 *   <li><b>已确认</b>：票正式计入统计，本人可以看到票数（看不到谁投的），<b>不能再改</b>；</li>
 *   <li><b>已结束</b>：由投票管理员（或 OP）用 {@code /mzrl:poll end} 结束；所有人可看票数、
 *       谁都不能再提交，未确认的草稿不计数。</li>
 * </ul>
 * <p>票数可见性只由服务端决定并且<b>不下发</b>（{@link RolePollSyncPayload#showCounts()} 为假时
 * 一个字节都不发）：配置强制公开、投票已结束、本人已确认、或者本人是投票管理员。</p>
 *
 * <h3>存盘</h3>
 * <p>票 + 服务器级管理员名单 + 是否已结束 → {@code config/mozzarella_role_poll.json}（跨存档）；
 * 存档级管理员名单 → {@link PollAdminData}（随存档）。旧格式（直接是一张 UUID→记录的映射）仍能读，
 * 读到就当作"只有票、没结束、没有管理员"。</p>
 */
public final class RolePollManager {

    /**
     * 每人票数上限：<b>本轮候选数的四分之一、向下取整，再加一</b>（12 项 → 3 + 1 = 4 票）。
     *
     * <p>跟着 {@link PollBallot} 的名单走，不是写死的常数：名单一改票数自动跟着变。</p>
     */
    public static int maxVotes() {
        return PollBallot.count() / 4 + 1;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** UUID → 投票记录。LinkedHashMap 保证存盘顺序稳定，方便人肉看文件。 */
    private static final Map<UUID, Record> VOTES = new LinkedHashMap<>();

    /** 服务器级（跨存档）的投票管理员名单。 */
    private static final Set<UUID> SERVER_ADMINS = new LinkedHashSet<>();

    /** 本轮投票是否已被管理员结束。 */
    private static boolean ended;

    private static boolean loaded;

    /** 读盘失败过：本次会话不再覆盖原文件（写旁路 .new），防止把旧数据抹掉。第 42 项。 */
    private static boolean loadFailed;

    /**
     * 服务器级投票数据的文件名（在 {@code config/} 下）。
     *
     * <p>⚠️ <b>不要改这个名字</b>，也不要改 {@code Store} 的字段名（{@code votes} / {@code ended} /
     * {@code serverAdmins}）——它们就是存档键，改了等于让老用户的投票与管理员名单凭空消失。
     * 要加字段只能往上加。</p>
     */
    private static final String FILE_NAME = "mozzarella_role_poll.json";

    /** 存盘用的一条记录；带名字纯粹是为了让 json 文件能直接看懂。 */
    private static final class Record {
        String name = "";
        List<String> picks = new ArrayList<>();
        /** 已确认的票才计入统计。 */
        boolean confirmed;
    }

    /** 存盘用的整份数据。 */
    private static final class Store {
        Map<String, Record> votes = new LinkedHashMap<>();
        boolean ended;
        List<String> serverAdmins = new ArrayList<>();
    }

    /** 管理员名单存在哪一层。 */
    public enum AdminScope {
        /** 服务器级：存在 config 里，跨存档通用。 */
        SERVER,
        /** 存档级：跟着当前存档走。 */
        SAVE
    }

    private RolePollManager() {
    }

    // ==================== 注册 ====================

    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(RolePollSyncPayload.TYPE, RolePollSyncPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SubmitRolePollPayload.TYPE, SubmitRolePollPayload.CODEC);
        // 玩家 ID 外观（头顶名牌要在客户端渲染，所以样式得同步过去）
        PayloadTypeRegistry.playS2C().register(com.mozzarella.network.PlayerIdSyncPayload.TYPE,
                com.mozzarella.network.PlayerIdSyncPayload.CODEC);

        // 网络线程不碰文件 IO（submit 会读写存盘）：照电梯那套丢回服务端线程。
        ServerPlayNetworking.registerGlobalReceiver(SubmitRolePollPayload.TYPE, (payload, context) ->
                context.server().execute(() ->
                        submit(context.player(), payload.keys(), payload.confirm())));
    }

    // ==================== 开界面 / 提交 / 确认 / 结束 ====================

    /** 给该玩家弹出投票界面，附带当前战况与他自己的选择。 */
    public static void open(ServerPlayer player) {
        load();
        ServerPlayNetworking.send(player, snapshot(player, true));
    }

    /**
     * 收下一名玩家的投票（覆盖式）。
     *
     * <p>净化：丢掉文档里不存在的键、去重、截到 {@link #maxVotes()} 个——伪造客户端顶多把自己那几票投歪，
     * 刷不了票数。</p>
     *
     * @param confirm true = 确认并正式计票（此后不能再改）；false = 只存草稿（不计票）
     */
    public static void submit(ServerPlayer player, List<String> keys, boolean confirm) {
        load();
        if (ended) {
            player.displayClientMessage(Component.translatable("message.mozzarella.poll.ended")
                    .withStyle(ChatFormatting.RED), false);
            return;
        }
        if (isVoteAdmin(player.getServer(), player.getUUID())) {
            // 投票管理员不参与投票，只负责看和结束
            player.displayClientMessage(Component.translatable("message.mozzarella.poll.admin_no_vote")
                    .withStyle(ChatFormatting.YELLOW), false);
            return;
        }
        Record existing = VOTES.get(player.getUUID());
        if (existing != null && existing.confirmed) {
            player.displayClientMessage(Component.translatable("message.mozzarella.poll.already_confirmed")
                    .withStyle(ChatFormatting.YELLOW), false);
            return;
        }

        int limit = maxVotes();
        LinkedHashSet<String> clean = new LinkedHashSet<>();
        for (String key : keys) {
            if (PollBallot.isCandidate(key) && clean.size() < limit) {
                clean.add(key);
            }
        }

        Record record = VOTES.computeIfAbsent(player.getUUID(), id -> new Record());
        record.name = player.getGameProfile().getName();
        record.picks = new ArrayList<>(clean);
        if (confirm) {
            record.confirmed = true;
        }
        if (record.picks.isEmpty() && !record.confirmed) {
            VOTES.remove(player.getUUID()); // 撤回全部票就别在文件里留空壳
        }
        save();

        if (confirm) {
            player.displayClientMessage(Component.translatable("message.mozzarella.poll.confirmed",
                    clean.size()).withStyle(ChatFormatting.GREEN), false);
        } else {
            player.displayClientMessage(Component.translatable("message.mozzarella.poll.saved",
                    clean.size()).withStyle(ChatFormatting.GREEN), false);
        }
        broadcast(player.getServer());
    }

    /** 结束本轮投票（投票管理员或 OP）：结束后所有人可见票数、谁都不能再投票。返回是否成功。 */
    public static boolean endPoll(MinecraftServer server) {
        load();
        if (ended) {
            return false;
        }
        ended = true;
        save();
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.displayClientMessage(Component.translatable("message.mozzarella.poll.ended")
                        .withStyle(ChatFormatting.GOLD), false);
            }
        }
        broadcast(server);
        return true;
    }

    /** 重开本轮投票（OP，`/mzrl:poll reset` 用）：**清空全部票并解除结束状态**。返回被清掉的票数。 */
    public static int reset(MinecraftServer server) {
        load();
        int n = VOTES.size();
        VOTES.clear();
        ended = false;
        save();
        broadcast(server);
        return n;
    }

    private static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, snapshot(p, false));
        }
    }

    // ==================== 投票管理员 ====================

    /** 服务器级管理员（跨存档）。 */
    public static Set<UUID> serverAdmins() {
        load();
        return SERVER_ADMINS;
    }

    /** 存档级管理员（随存档；服务器可能为 null，例如后台）。 */
    public static Set<UUID> saveAdmins(MinecraftServer server) {
        if (server == null) {
            return Set.of();
        }
        return PollAdminData.get(server).admins();
    }

    /**
     * 某玩家是不是投票管理员。
     *
     * <p>两份名单都生效（并集），同一玩家身上以服务器级为准——但<b>服务器级只在专用服务器上生效</b>：
     * 单机/局域网是"本机开服"，那份名单是跟着这台机器走的 config，不该在局域网里被当成服务器级，
     * 所以这种情形只看存档级（添加时也直接写进存档级，见 {@link #effectiveScope}）。</p>
     */
    public static boolean isVoteAdmin(MinecraftServer server, UUID player) {
        if (player == null) {
            return false;
        }
        if (server != null && server.isDedicatedServer() && serverAdmins().contains(player)) {
            return true;
        }
        return saveAdmins(server).contains(player);
    }

    /** 请求的层级在当前运行形态下实际会写到哪一层（单机/局域网没有"服务器级"）。 */
    public static AdminScope effectiveScope(MinecraftServer server, AdminScope requested) {
        if (requested == AdminScope.SERVER && (server == null || !server.isDedicatedServer())) {
            return AdminScope.SAVE;
        }
        return requested;
    }

    /** 已存盘记录里的玩家名（离线玩家显示名字用；没有就返回 null）。 */
    public static String nameOf(UUID player) {
        load();
        Record record = VOTES.get(player);
        return record == null || record.name == null || record.name.isBlank() ? null : record.name;
    }

    /**
     * 当前<b>生效</b>的管理员名单（专用服务器 = 服务器级 ∪ 存档级，否则只有存档级）。
     *
     * <p>展示时不再分开列两层：单机/局域网本来就会把服务器级落到存档级，分开显示只会让人误会。</p>
     */
    public static java.util.Set<UUID> effectiveAdmins(MinecraftServer server) {
        java.util.LinkedHashSet<UUID> out = new java.util.LinkedHashSet<>(saveAdmins(server));
        if (server != null && server.isDedicatedServer()) {
            out.addAll(serverAdmins());
        }
        return out;
    }

    /** 改名单。返回是否真的改动了。 */
    public static boolean setAdmin(MinecraftServer server, UUID player, boolean add, AdminScope scope) {
        load();
        if (scope == AdminScope.SERVER) {
            boolean changed = add ? SERVER_ADMINS.add(player) : SERVER_ADMINS.remove(player);
            if (changed) {
                save();
            }
            return changed;
        }
        if (server == null) {
            return false;
        }
        PollAdminData data = PollAdminData.get(server);
        boolean changed = add ? data.admins().add(player) : data.admins().remove(player);
        if (changed) {
            data.setDirty();
        }
        return changed;
    }

    /** 清空一层名单。 */
    public static int clearAdmins(MinecraftServer server, AdminScope scope) {
        load();
        if (scope == AdminScope.SERVER) {
            int n = SERVER_ADMINS.size();
            SERVER_ADMINS.clear();
            save();
            return n;
        }
        if (server == null) {
            return 0;
        }
        PollAdminData data = PollAdminData.get(server);
        int n = data.admins().size();
        data.admins().clear();
        data.setDirty();
        return n;
    }

    // ==================== 战况快照 ====================

    /**
     * 给某个玩家看的战况快照。
     *
     * <p>票数可见性：配置强制公开、投票已结束、本人已确认、本人是投票管理员。
     * 注意<b>不再</b>因为"是 OP"就可见——确认之前谁都不能提前看结果。</p>
     */
    private static RolePollSyncPayload snapshot(ServerPlayer viewer, boolean open) {
        load();
        boolean admin = isVoteAdmin(viewer.getServer(), viewer.getUUID());
        Record mine = VOTES.get(viewer.getUUID());
        boolean myConfirmed = mine != null && mine.confirmed;
        boolean showCounts = com.mozzarella.config.MozzarellaConfig.get().pollShowCountsToAll
                || ended || admin || myConfirmed;

        List<RolePollSyncPayload.Entry> entries = new ArrayList<>();
        List<RolePollSyncPayload.Voters> voters = new ArrayList<>();
        if (showCounts) {
            for (Map.Entry<String, Integer> e : tally().entrySet()) {
                entries.add(new RolePollSyncPayload.Entry(e.getKey(), e.getValue()));
            }
        }
        if (admin) {
            // 只有投票管理员能知道"每个选项是谁投的"
            for (Map.Entry<String, List<String>> e : votersByKey().entrySet()) {
                voters.add(new RolePollSyncPayload.Voters(e.getKey(), e.getValue()));
            }
        }
        List<String> picks = mine == null ? List.of() : activePicks(mine);
        return new RolePollSyncPayload(open, showCounts, showCounts ? voterCount() : 0, picks, entries,
                ended, myConfirmed, admin, voters);
    }

    /**
     * 一条记录里还在本轮名单上的票。
     *
     * <p>名单缩小时老票<b>不删</b>，只是不算数：文件里原样留着，等名单放开就自动回来。
     * 但回显必须过滤掉——否则玩家一进来就顶着几张投给看不见的职业的票，界面上什么都没选中，
     * 却提示"没票了"。</p>
     */
    private static List<String> activePicks(Record record) {
        List<String> picks = new ArrayList<>();
        for (String key : record.picks) {
            if (PollBallot.isCandidate(key)) {
                picks.add(key);
            }
        }
        return picks;
    }

    /** 候选键 → 票数（只含本轮名单上、且<b>已确认</b>的票）。 */
    public static Map<String, Integer> tally() {
        load();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Record record : VOTES.values()) {
            if (!record.confirmed) {
                continue;
            }
            for (String key : activePicks(record)) {
                counts.merge(key, 1, Integer::sum);
            }
        }
        return counts;
    }

    /** 候选键 → 投了它的玩家名（已确认的票；只在投票管理员看的时候才算）。 */
    public static Map<String, List<String>> votersByKey() {
        load();
        Map<String, List<String>> names = new LinkedHashMap<>();
        for (Record record : VOTES.values()) {
            if (!record.confirmed) {
                continue;
            }
            String who = record.name == null || record.name.isBlank() ? "?" : record.name;
            for (String key : activePicks(record)) {
                names.computeIfAbsent(key, k -> new ArrayList<>()).add(who);
            }
        }
        for (List<String> list : names.values()) {
            list.sort(String.CASE_INSENSITIVE_ORDER);
        }
        return names;
    }

    /** 本轮已确认投票的人数（未确认的草稿不算）。 */
    public static int voterCount() {
        load();
        int n = 0;
        for (Record record : VOTES.values()) {
            if (record.confirmed && !activePicks(record).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** 是否有未确认的草稿（投票结束时提醒用）。 */
    public static int draftCount() {
        load();
        int n = 0;
        for (Record record : VOTES.values()) {
            if (!record.confirmed && !activePicks(record).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** 本轮投票是否已结束。 */
    public static boolean isEnded() {
        load();
        return ended;
    }

    // ==================== 聊天栏排行 ====================

    /**
     * {@code /mzrl:poll result}：把排行打给指令执行者（服务器后台也能看）。
     *
     * <p>可见性与界面同一条规则：配置强制公开、投票已结束、或者执行者是投票管理员。
     * <b>不再</b>因为"是 OP"就可见——否则界面辛苦藏着的票数一条指令就全漏了。</p>
     */
    public static int printResult(CommandSourceStack source) {
        load();
        ServerPlayer viewer = source.getPlayer();
        boolean admin = viewer != null && isVoteAdmin(source.getServer(), viewer.getUUID());
        boolean myConfirmed = viewer != null && VOTES.containsKey(viewer.getUUID())
                && VOTES.get(viewer.getUUID()).confirmed;
        if (!com.mozzarella.config.MozzarellaConfig.get().pollShowCountsToAll
                && !ended && !admin && !myConfirmed) {
            source.sendFailure(Component.translatable("commands.mozzarella.poll.hidden"));
            return 0;
        }
        Map<String, Integer> counts = tally();
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.poll.header",
                voterCount(), PollBallot.count()).withStyle(ChatFormatting.GOLD), false);
        if (counts.isEmpty()) {
            source.sendSystemMessage(Component.translatable("commands.mozzarella.poll.empty")
                    .withStyle(ChatFormatting.GRAY));
            return 1;
        }
        Map<String, List<String>> voters = admin ? votersByKey() : Map.of();
        List<Map.Entry<String, Integer>> ranked = new ArrayList<>(counts.entrySet());
        ranked.sort(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed());
        int rank = 1;
        for (Map.Entry<String, Integer> e : ranked) {
            PollRole role = PollRoles.byKey(e.getKey());
            String name = role == null ? e.getKey() : role.name();
            String author = role == null || role.author().isEmpty()
                    || !com.mozzarella.config.MozzarellaConfig.get().pollShowAuthor
                    ? "" : " §8- " + role.author();
            source.sendSystemMessage(Component.literal(
                    "§e#" + rank + " §f" + name + " §7" + e.getValue() + "§8 票" + author));
            List<String> who = voters.get(e.getKey());
            if (who != null && !who.isEmpty()) {
                source.sendSystemMessage(Component.literal("    §8" + String.join("§7, §8", who)));
            }
            rank++;
        }
        return 1;
    }

    // ==================== 存盘 ====================

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /**
     * 首次访问时读盘一次。读失败不抛——投票统计不该拖垮服务器启动。
     *
     * <p><b>第 42 项（1.14.0.0-alpha.14）加固</b>：三项数据（票、是否结束、服务器级管理员）
     * <b>各自独立解析</b>，任何一项坏掉都不影响另外两项；整份文件读失败时置
     * {@link #loadFailed}，此后 {@link #save()} 改为写旁路文件——绝不拿"空内存"覆盖旧文件
     * （旧实现里读失败后内存是空的，下一次任何投票动作触发 save 就会把管理员名单与票一起抹掉，
     * 这正是"更新后投票管理员被重置"的成因）。</p>
     */
    private static void load() {
        if (loaded) {
            return;
        }
        Path path = file();
        if (!Files.exists(path)) {
            loaded = true; // 全新环境：没有旧数据可丢
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();

            // 1) 服务器级管理员：只要文件里有这个键就读，不依赖其它键的形态
            parseServerAdmins(root);

            // 2) 本轮是否已结束
            if (root.has("ended") && root.get("ended").isJsonPrimitive()) {
                ended = root.get("ended").getAsBoolean();
            }

            // 3) 票。新格式是 {"votes": {...}}；旧格式整份文件就是一张 UUID→记录 的映射
            Map<String, Record> raw = null;
            if (root.has("votes") && root.get("votes").isJsonObject()) {
                raw = GSON.fromJson(root.get("votes"),
                        new TypeToken<LinkedHashMap<String, Record>>() { }.getType());
            } else {
                try {
                    raw = GSON.fromJson(root, new TypeToken<LinkedHashMap<String, Record>>() { }.getType());
                } catch (com.google.gson.JsonParseException | IllegalStateException ex) {
                    // 既不是新格式也不是旧格式：保住已读到的管理员名单，别整份放弃
                    MozzarellaMod.LOGGER.warn("Role poll file has an unknown shape, votes ignored", ex);
                }
            }
            if (raw != null) {
                for (Map.Entry<String, Record> e : raw.entrySet()) {
                    try {
                        Record record = e.getValue();
                        if (record == null) {
                            continue;
                        }
                        if (record.picks == null) {
                            record.picks = new ArrayList<>();
                        }
                        // 文档改过之后，已经不存在的键要丢掉，否则票数会挂在空气上。
                        record.picks.removeIf(key -> !PollRoles.exists(key));
                        // 名单缩小（票数上限随之变小）时，多出来的票按末尾截掉
                        int limit = maxVotes();
                        while (record.picks.size() > limit) {
                            record.picks.remove(record.picks.size() - 1);
                        }
                        if (!record.picks.isEmpty() || record.confirmed) {
                            VOTES.put(UUID.fromString(e.getKey()), record);
                        }
                    } catch (IllegalArgumentException ignored) {
                        // 坏 UUID：跳过这一条，别让整份记录读不进来
                    }
                }
            }
            loaded = true;
        } catch (IOException | IllegalStateException | com.google.gson.JsonParseException ex) {
            loadFailed = true;
            loaded = true;
            MozzarellaMod.LOGGER.error(
                    "Failed to read role poll file {} - saving is disabled for this session so the old file "
                            + "is not overwritten (new data will go to a .new file)",
                    path, ex);
        }
    }

    /** 只解析 {@code serverAdmins}（坏项跳过），与其它键互不影响。 */
    private static void parseServerAdmins(JsonObject root) {
        if (!root.has("serverAdmins") || !root.get("serverAdmins").isJsonArray()) {
            return;
        }
        for (var element : root.getAsJsonArray("serverAdmins")) {
            try {
                if (element != null && element.isJsonPrimitive()) {
                    SERVER_ADMINS.add(UUID.fromString(element.getAsString()));
                }
            } catch (IllegalArgumentException ignored) {
                // 坏 UUID 跳过
            }
        }
    }

    private static void save() {
        Path path = file();
        if (loadFailed) {
            // 读盘失败过：原文件可能只是编码/权限问题、旧数据还在里面，绝不能覆盖它
            path = path.resolveSibling("mozzarella_role_poll.json.new");
            MozzarellaMod.LOGGER.warn("Writing role poll data to {} because the original file failed to load",
                    path.getFileName());
        }
        Store store = new Store();
        for (Map.Entry<UUID, Record> e : VOTES.entrySet()) {
            store.votes.put(e.getKey().toString(), e.getValue());
        }
        store.ended = ended;
        for (UUID id : SERVER_ADMINS) {
            store.serverAdmins.add(id.toString());
        }
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                GSON.toJson(store, writer);
            }
        } catch (IOException ex) {
            MozzarellaMod.LOGGER.warn("Failed to write role poll file", ex);
        }
    }
}
