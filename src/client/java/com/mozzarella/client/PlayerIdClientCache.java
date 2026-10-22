package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.id.PlayerIdAppearance;
import com.mozzarella.network.PlayerIdSyncPayload;

import net.minecraft.client.Minecraft;

/**
 * 客户端的 ID 外观缓存：每段样式都在这里还原成 {@link PlayerIdAppearance.IdStyle} 供渲染取用。
 *
 * <p>第 233 项（用户 10/1）：线格式改成"三个位置各一份样式"（{@code prefix} / {@code name} /
 * {@code suffix}），不再是"整体 + 分段覆盖"两层；这里照新格式还原即可，
 * 调用它的四条客户端注入（Tab / 记分板 / 名牌 / 准星）一行都不用动。</p>
 *
 * <p>第 273 项（用户 2026/10/2）：加了一条<b>单机兜底</b>——单机（集成服务端、没开局域网）时
 * 服务端那次进服同步会漏掉刚进来的玩家（根因见 {@code PlayerIdAppearance#scheduleResync}），
 * 于是缓存可能一直是空的。现在"要用的这名玩家 / 这个名字本地没有"时会直接从同一个 JVM 里的
 * 服务端那份取快照（见 {@link #adoptFromLocalServer()}），不走网络、不可能丢。</p>
 */
public final class PlayerIdClientCache {

    private static final Map<UUID, PlayerIdAppearance.IdStyle> STYLES = new HashMap<>();
    /** 第 251 项：按<b>玩家名</b>索引——离线玩家（记分板里还留着他的分数）也要能查到样式。 */
    private static final Map<String, UUID> NAME_TO_ID = new HashMap<>();

    /** 第 273 项：单机兜底两次之间至少隔多久（渲染路径每帧都会问到，不能每帧重建快照）。 */
    private static final long FALLBACK_INTERVAL_MS = 1000L;
    /** 第 273 项：上一次单机兜底的时刻（{@code System.currentTimeMillis()}）。 */
    private static long lastFallbackAt;

    private PlayerIdClientCache() {
    }

    public static void accept(PlayerIdSyncPayload payload) {
        accept(payload, false);
    }

    private static void accept(PlayerIdSyncPayload payload, boolean fromLocalServer) {
        STYLES.clear();
        NAME_TO_ID.clear();
        for (PlayerIdSyncPayload.Entry e : payload.entries()) {
            PlayerIdAppearance.IdStyle style = new PlayerIdAppearance.IdStyle();
            style.name = e.name() == null ? "" : e.name();
            style.prefix = e.prefix() == null ? "" : e.prefix();
            style.suffix = e.suffix() == null ? "" : e.suffix();
            style.prefixStyle = PlayerIdAppearance.fromAppearance(e.prefixStyle());
            style.nameStyle = PlayerIdAppearance.fromAppearance(e.nameStyle());
            // 2026/10/3（用户）：**ID 段只能染色，样式开关一律不生效**——服务端已清过一遍，
            // 客户端再兜一次（防手改包 / 旧服务端）。原来只兜乱码（第 233 项 ID-5）。
            PlayerIdAppearance.clearFlags(style.nameStyle);
            style.suffixStyle = PlayerIdAppearance.fromAppearance(e.suffixStyle());
            STYLES.put(e.player(), style);
            if (!style.name.isEmpty()) {
                NAME_TO_ID.put(style.name, e.player());
            }
        }
        // 第 238 项：每月小脑榜的榜一（显示层把前缀强制换成 [最🐷之人]）。
        // 2026/10/3：客户端对它是**只读镜像**——联机时照抄服务端推来的值，单机下这个静态类
        // 与集成服务端共用（写了就等于改服务端），所以这里只在收到包时镜像，别处一律不写。
        // 同时镜像他们那些名字（判定榜首以名字为准，见 TopPigState 的说明）。
        // 2026/10/14：榜首是**并列的所有人**，所以镜像的是两个集合。
        com.mozzarella.scoreboard.TopPigState.setTopPigs(payload.topPigs(), payload.topPigNames());
        // 第 273 项的排查日志：客户端这一侧"到底收到没有"一眼可见（低频：每次同步各一行）
        MozzarellaMod.LOGGER.info("[ID] client cache {}: {} entries (topPigs={} / {})",
                fromLocalServer ? "rebuilt from the local server" : "updated from packet",
                STYLES.size(), payload.topPigs(), payload.topPigNames());
    }

    /**
     * 取用于显示的外观。
     *
     * <p>第 238 项：榜一的前缀在这里被强制替换（返回副本），他自己的前缀值仍在存储里、
     * 也仍能改，只是不显示；榜一换人后立刻回到他自己的前缀。</p>
     *
     * <p><b>2026/10/3（用户报"榜一加入局域网后，记分板重叠、其余位置 ID 与后缀样式被覆盖为空"）</b>：
     * 按 UUID 查不到时改为<b>按名字兜底</b>。玩家的 UUID 会随"离线 v3 / 正版 v4"变化，
     * 而同名在 {@code usercache.json} 里可能存着好几条——ID 记录是用他<b>当时</b>那个 UUID 存的，
     * 于是"人上线了、记录却查不到"：榜一那种情况下还会套上"只有前缀"的兜底样式，
     * 看起来就是 ID 与后缀的样式被清空了。</p>
     */
    public static PlayerIdAppearance.IdStyle of(UUID player) {
        if (player == null) {
            return null;
        }
        PlayerIdAppearance.IdStyle stored = lookup(player);
        return forceTopPig(player, stored);
    }

    /**
     * UUID → 记录：先按 UUID，再按<b>名字</b>，最后才是单机兜底。
     *
     * <p>名字在这一步很关键：服务端那份记录的键是"他当时那个 UUID"，跟这次上线的 UUID 可能
     * 不是同一个（见 {@code TopPigState} 与 {@code usercache.json} 的说明）。</p>
     */
    private static PlayerIdAppearance.IdStyle lookup(UUID player) {
        PlayerIdAppearance.IdStyle stored = STYLES.get(player);
        if (stored != null) {
            return stored;
        }
        stored = byNameOnly(nameOf(player));
        if (stored != null) {
            return stored;
        }
        // 第 273 项：单机兜底（本地没有 → 问同一个 JVM 里的服务端要一份）
        adoptFromLocalServer();
        stored = STYLES.get(player);
        if (stored != null) {
            return stored;
        }
        return byNameOnly(nameOf(player));
    }

    /** 按名字查记录（不走榜一强制）。 */
    private static PlayerIdAppearance.IdStyle byNameOnly(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        UUID id = NAME_TO_ID.get(name);
        return id == null ? null : STYLES.get(id);
    }

    /** 客户端连接里这名玩家的名字（拿不到返回 {@code null}）。 */
    private static String nameOf(UUID player) {
        if (player == null) {
            return null;
        }
        try {
            net.minecraft.client.multiplayer.ClientPacketListener connection =
                    Minecraft.getInstance().getConnection();
            if (connection == null) {
                return null;
            }
            net.minecraft.client.multiplayer.PlayerInfo info = connection.getPlayerInfo(player);
            return info == null || info.getProfile() == null ? null : info.getProfile().getName();
        } catch (Throwable ex) {
            return null;                             // 拿不到就当没有名字，绝不因为查名字崩客户端
        }
    }

    /**
     * 第 251 项（用户 2026/10/2）：按<b>玩家名</b>取样式。
     *
     * <p>记分板那类地方只给得出登录名（{@code PlayerScoreEntry#owner()}，没有 UUID），
     * 而离线玩家不在在线列表里 —— 于是"玩家不在线时 ID 样式看不见"。现在服务端把名字
     * 跟着样式一起同步，这里就能像队伍一样，离线也照常显示。</p>
     */
    public static PlayerIdAppearance.IdStyle byName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        UUID id = NAME_TO_ID.get(name);
        if (id == null) {
            // 第 273 项：单机兜底（同上；顺带把"名字 → UUID"索引也建起来，离线玩家才查得到）
            adoptFromLocalServer();
            id = NAME_TO_ID.get(name);
        }
        // 2026/10/3：这一条按名字走，榜一判定的传入 UUID 就是**记录自己的键**
        //（可能不是他这次上线的 UUID），所以 forceTopPig 里同时认名字才不会漏。
        return forceTopPig(id, id == null ? null : STYLES.get(id));
    }

    /**
     * 这段文字里有没有<b>有 ID 记录</b>的玩家名（用户 2026/10/2）。
     *
     * <p>给 {@code PlayerIdTeamFormatMixin} 用：队伍格式化那一趟只有一段文字，拿不到玩家对象，
     * 而且这段文字可能已经被我们装饰过（前缀 + 名字 + 后缀），所以只能按"包含"判断。
     * 只认"有记录"（{@code /mzrl:id} 用过的玩家）——<b>前缀后缀没有样式也算</b>，
     * 因为覆盖队伍样式这件事不该取决于我们有没有给自己的前缀上色。</p>
     */
    public static boolean mentionsStyledPlayer(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        if (NAME_TO_ID.isEmpty()) {
            adoptFromLocalServer();
        }
        for (String name : NAME_TO_ID.keySet()) {
            if (text.contains(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 第 273 项（用户 2026/10/2）：<b>单机兜底</b>——要用的这名玩家 / 这个名字本地没有时，
     * 直接从<b>同一个 JVM 里的服务端那份</b>取一份快照灌进缓存（不走网络，所以不可能丢）。
     *
     * <p>为什么需要：单机（集成服务端、没开局域网）只有自己一个人在玩，而服务端唯一那次进服同步
     * 赶在"玩家进玩家列表"之前发出（根因见 {@code PlayerIdAppearance#scheduleResync}），
     * 收件人是空列表 → 客户端缓存一直是空的 → Tab / 记分板 / 名牌 / 准星四处一起没样式。
     * 这里直接读服务端那份数据，等于给单机加一条"不可能失败"的路。</p>
     *
     * <p>三条自我约束（都很重要）：</p>
     * <ol>
     *   <li><b>只认集成服务端</b>：{@code Minecraft#hasSingleplayerServer()}——多人服上服务端数据
     *       根本不在本 JVM 里，读也读不到，所以那条路一行都不走；</li>
     *   <li><b>节流 1 秒最多一次</b>：这个方法会被渲染路径（Tab / 名牌 / 准星）每帧问到，
     *       不限流就会每帧重建一次快照；</li>
     *   <li><b>整段 {@code catch Throwable}</b>：单机时服务端线程可能正好在改那份数据
     *       （同一个 JVM 两个线程），读失败就当没有——<b>绝不能因此崩客户端</b>。</li>
     * </ol>
     */
    private static void adoptFromLocalServer() {
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || !mc.hasSingleplayerServer()) {
                return;
            }
            long now = System.currentTimeMillis();
            if (now - lastFallbackAt < FALLBACK_INTERVAL_MS) {
                return;                            // 节流：1 秒内不再重建
            }
            lastFallbackAt = now;
            accept(PlayerIdAppearance.snapshot(), true);
        } catch (Throwable ex) {
            // 读失败（服务端正在改数据 / 数据还没加载完）：只记一行、当作没有，绝不往上抛。
            // 节流时间戳已经推进，所以这条日志最多 1 秒一条，不会刷屏。
            MozzarellaMod.LOGGER.warn("[ID] singleplayer fallback failed: {}", ex.toString());
        }
    }

    /** 榜一的前缀强制替换（第 238 项 + 第 253 项"固定单色"）。 */
    /**
     * 榜一的前缀强制替换（第 238 项 + 第 253 项"固定单色"）。
     *
     * <p><b>2026/10/3</b>：判定同时认 <b>UUID 或名字</b>——同一个名字在 {@code usercache.json}
     * 里可能有好几条 UUID，按 UUID 判会漏（漏了就是"榜一自己设的前缀与样式照旧显示，
     * 而记分板那一处因为走名字又能强制上"→ 前后不一致、看起来像样式叠在一起）。</p>
     */
    private static PlayerIdAppearance.IdStyle forceTopPig(UUID player,
            PlayerIdAppearance.IdStyle stored) {
        boolean top = player != null && com.mozzarella.scoreboard.TopPigState.isTopPig(player);
        if (!top && stored != null) {
            top = com.mozzarella.scoreboard.TopPigState.isTopPigName(stored.name);
        }
        if (!top) {
            return stored;
        }
        PlayerIdAppearance.IdStyle forced = stored == null ? new PlayerIdAppearance.IdStyle() : stored.copy();
        forced.prefix = com.mozzarella.scoreboard.PigLeaderboard.TOP_PREFIX;
        // 第 253 项：小猪粉写在 JSON 里、固定单色——清掉他自己的颜色/渐变/开关覆盖
        forced.prefixStyle.clearAll();
        return forced;
    }

    /**
     * 断开连接时清掉本地缓存。
     *
     * <p><b>2026/10/3（用户报"榜首的前缀变成 2 个乱码字符"）</b>：这里原来还会顺手
     * {@code TopPigState.clear()}。那个类是<b>两边共用的静态状态</b>，而单机（集成服务端）
     * 客户端和服务端在<b>同一个 JVM</b> 里——于是"退到主菜单再进世界"这一下会把<b>服务端那份榜首也清掉</b>，
     * 而 {@code PigLeaderboard} 当时自己还存着一份私有字段，重算时"值没变"就直接 return，
     * 结果强制前缀再也补不回来，榜首自己设的前缀（那位玩家设的正是 2 个字符 + 乱码）就露出来了，
     * 榜首局内死亡的猪叫声也一起失效。</p>
     *
     * <p>现在只清本地这两份缓存（样式 / 名字索引）：<b>客户端不写榜首状态</b>——
     * 联机时它的值由同步包镜像（见 {@link #accept}），单机时它就是服务端那一份，本来也不该被客户端动。</p>
     */
    public static void clear() {
        STYLES.clear();
        NAME_TO_ID.clear();
        // 第 273 项：清空之后允许下一次查询立刻走单机兜底（否则会被节流卡住最多 1 秒）
        lastFallbackAt = 0L;
    }
}
