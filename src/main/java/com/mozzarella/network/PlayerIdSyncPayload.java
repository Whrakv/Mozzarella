package com.mozzarella.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 服务端 → 客户端：全量玩家 ID 外观。
 *
 * <p>头顶名牌是客户端本地渲染的显示名，所以要把"谁设了什么样式"同步过去
 * （客户端 {@code PlayerIdClientCache} 缓存，渲染时由客户端那几条注入取用：
 * 名牌 {@code PlayerIdClientNameMixin}、Tab {@code PlayerIdTabListNameMixin}、
 * 记分板 {@code PlayerIdScoreboardNameMixin}、准星走 {@code OnRenderRoleName#RENDER_PLAYER_NAME}；
 * 聊天栏发送者由服务端 {@code PlayerIdChatSenderMixin} 自绘）。</p>
 *
 * <p>第 249 项（用户 2026/10/2）：{@code prefix} / {@code suffix} 不再是"裸文本 + 自研内联码"，
 * 而是<b>原版文本组件 JSON</b>（{@code Component.Serializer.toJson} 的产物）；
 * 颜色 / 渐变 / 粗斜下划线乱码只作为<b>覆盖</b>叠在它上面。</p>
 *
 * <p>第 251 项：条目额外带上<b>玩家名</b>——记分板那类按名字取样式的地方，
 * 玩家不在线时也要能查到他的样式（和队伍一样）。</p>
 *
 * <p><b>2026/10/3</b>：榜首除了 UUID 还带一份<b>玩家名</b>（{@code topPigNames}）——
 * 同名在 {@code usercache.json} 里可能有多条不同 UUID，判定"谁是榜首"改成以名字为准。</p>
 *
 * <p><b>2026/10/14（用户口径）</b>：榜首 = <b>分数排行第一的所有玩家</b>（并列第一全算），
 * 所以这里从"一个 UUID + 一个名字"改成<b>两个列表</b>。线格式跟着变了（见下面 CODEC 的注释），
 * 服务端与客户端必须同一版。</p>
 */
public record PlayerIdSyncPayload(List<Entry> entries, List<UUID> topPigs, List<String> topPigNames)
        implements CustomPacketPayload {

    /**
     * 只有外观、没有榜首的旧用法（第 238 项加榜首之前就有的调用点走这个）。
     */
    public PlayerIdSyncPayload(List<Entry> entries) {
        this(entries, List.of(), List.of());
    }

    /**
     * 一个位置的样式（覆盖层）。
     *
     * @param single     单色；-1 = 未设
     * @param colors     渐变节点（空列表 = 未设）
     * @param gradient   渐变种类：{@code none} / {@code static} / {@code dynamic} / {@code flowing}
     * @param rainbow    彩虹流动光（只有 dynamic / flowing 为真）
     */
    // 第 274 项（用户 2026/10/2）：新增 strikethrough（删除线），与 bold / italic / underline 同款。
    // 注意：线格式是**定长顺序读写**，加字段等于改协议——读写两侧的顺序必须一字不差，
    // 而且**服务端与客户端必须同一版**（旧客户端按老顺序读会整包错位，整包解析直接失败）。
    public record Appearance(int single, List<Integer> colors, String gradient, boolean rainbow,
                             boolean bold, boolean italic, boolean underline, boolean strikethrough,
                             boolean obfuscated) {
    }

    /**
     * 一人的外观：前缀 / 名字 / 后缀各一份样式（都非 null）。
     *
     * @param name 玩家名（第 251 项：离线也能按名字查到样式；旧调用点可能为 null）
     */
    public record Entry(UUID player, String name, String prefix, String suffix,
                        Appearance prefixStyle, Appearance nameStyle, Appearance suffixStyle) {
    }

    public static final Type<PlayerIdSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "player_id_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerIdSyncPayload> CODEC =
            new StreamCodec<>() {
                @Override
                public PlayerIdSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    int n = buf.readVarInt();
                    List<Entry> entries = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) {
                        entries.add(new Entry(buf.readUUID(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                                readAppearance(buf), readAppearance(buf), readAppearance(buf)));
                    }
                    // 第 238 项：每月小脑榜的榜首（显示层强制前缀用）；没有榜首时两个列表都是空。
                    // 2026/10/14：并列第一会有多人 ⇒ 列表（人数先写，再逐条写）。
                    int topCount = buf.readVarInt();
                    List<UUID> topPigs = new ArrayList<>(topCount);
                    for (int i = 0; i < topCount; i++) {
                        topPigs.add(buf.readUUID());
                    }
                    // 2026/10/3：榜首的名字（判定榜首以它为准）
                    int topNameCount = buf.readVarInt();
                    List<String> topPigNames = new ArrayList<>(topNameCount);
                    for (int i = 0; i < topNameCount; i++) {
                        topPigNames.add(buf.readUtf());
                    }
                    return new PlayerIdSyncPayload(entries, topPigs, topPigNames);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, PlayerIdSyncPayload payload) {
                    buf.writeVarInt(payload.entries().size());
                    for (Entry e : payload.entries()) {
                        buf.writeUUID(e.player());
                        buf.writeUtf(e.name() == null ? "" : e.name());
                        buf.writeUtf(e.prefix());
                        buf.writeUtf(e.suffix());
                        writeAppearance(buf, e.prefixStyle());
                        writeAppearance(buf, e.nameStyle());
                        writeAppearance(buf, e.suffixStyle());
                    }
                    // 2026/10/14：榜首列表（顺序与 decode 一致；null 不写，免得整包发不出去）
                    List<UUID> topPigs = payload.topPigs() == null ? List.of() : payload.topPigs();
                    buf.writeVarInt(topPigs.size());
                    for (UUID id : topPigs) {
                        if (id != null) {
                            buf.writeUUID(id);
                        }
                    }
                    // 2026/10/3：榜首的名字（判定榜首以它为准）
                    List<String> topPigNames = payload.topPigNames() == null
                            ? List.of() : payload.topPigNames();
                    buf.writeVarInt(topPigNames.size());
                    for (String name : topPigNames) {
                        buf.writeUtf(name == null ? "" : name);
                    }
                }
            };

    private static Appearance readAppearance(RegistryFriendlyByteBuf buf) {
        int single = buf.readInt();
        int count = buf.readVarInt();
        List<Integer> colors = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            colors.add(buf.readInt());
        }
        String gradient = buf.readUtf();
        boolean rainbow = buf.readBoolean();
        boolean bold = buf.readBoolean();
        boolean italic = buf.readBoolean();
        boolean underline = buf.readBoolean();
        boolean strikethrough = buf.readBoolean();       // 第 274 项
        boolean obfuscated = buf.readBoolean();
        return new Appearance(single, colors, gradient, rainbow, bold, italic, underline,
                strikethrough, obfuscated);
    }

    private static void writeAppearance(RegistryFriendlyByteBuf buf, Appearance appearance) {
        if (appearance == null) {
            // 三个位置理论上都在；真收到 null 就写一份"什么都没设"，别让整包发不出去
            buf.writeInt(-1);
            buf.writeVarInt(0);
            buf.writeUtf("none");
            // 第 274 项：开关数从 5 变 6——这里必须跟着 readAppearance 一起改，否则整包错位
            for (int i = 0; i < 6; i++) {
                buf.writeBoolean(false);
            }
            return;
        }
        buf.writeInt(appearance.single());
        List<Integer> colors = appearance.colors() == null ? List.of() : appearance.colors();
        buf.writeVarInt(colors.size());
        for (int color : colors) {
            buf.writeInt(color);
        }
        buf.writeUtf(appearance.gradient() == null ? "none" : appearance.gradient());
        buf.writeBoolean(appearance.rainbow());
        buf.writeBoolean(appearance.bold());
        buf.writeBoolean(appearance.italic());
        buf.writeBoolean(appearance.underline());
        buf.writeBoolean(appearance.strikethrough());    // 第 274 项：顺序与 readAppearance 一致
        buf.writeBoolean(appearance.obfuscated());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
