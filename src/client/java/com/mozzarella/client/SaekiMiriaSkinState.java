package com.mozzarella.client;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.wifi.starrailexpress.client.util.ClientSkinCache;
import io.wifi.starrailexpress.client.util.SREClientUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;

/**
 * 【魔法·互换】期间谁顶着谁的皮肤，由服务端的 {@code SaekiMiriaSkinPayload} 整份维护。
 *
 * <p>换皮判定跑在<b>观察者自己的客户端</b>上（宿主的 {@code OnGettingPlayerSkin} 事件），
 * 所以这张表必须广播给所有人，而不是只发给互换的两位。</p>
 *
 * <p><b>取的是对方的原皮</b>（{@code SREClientUtils#getPlayerOriginalSkin}，读 Tab 列表的
 * {@code PlayerInfo}）——宿主文档明确：在 {@code OnGettingPlayerSkin} 事件里不能调
 * {@code player.getSkin()}（会递归/崩溃），且宿主的 {@code AbstractClientPlayerSkinMixin}
 * 对 {@code getSkin} 的结果有 100ms 缓存。旧实现里 A 问 B、B 又问 A（对调必成环），
 * 两边结果随"谁的缓存先过期"交替错位——皮肤在两个玩家之间来回闪的根因。读原皮
 * 不经事件、不经缓存，结果恒定：A 永远是 B 的原皮，B 永远是 A 的原皮。</p>
 *
 * <p>第 261 项（用户 10/2）：<b>换皮对所有观察者一致</b>。第 224 项那套"旁观者（死者 / 创造）
 * 看到的是原皮"按用户口径<b>撤销</b>——他要的是"皮肤的互换在旁观者等局外玩家的视角中也一并
 * 互换，不会被看为原皮肤"。所以这里不再看观察者是谁，表里怎么记就怎么画。</p>
 *
 * <p>放在 {@code com.mozzarella.client} 而不是 mixin 包——mixins.json 声明的包禁止被普通类引用。</p>
 */
public final class SaekiMiriaSkinState {

    /** 这个人 → 他脸上该画的那位。 */
    private static final Map<UUID, UUID> skins = new HashMap<>();

    private SaekiMiriaSkinState() {
    }

    // ==================== 收包入口 ====================

    public static void set(List<UUID> players, List<UUID> owners) {
        skins.clear();
        int n = Math.min(players.size(), owners.size());
        for (int i = 0; i < n; i++) {
            skins.put(players.get(i), owners.get(i));
        }
    }

    public static void reset() {
        skins.clear();
    }

    /**
     * 第 189 项的口径保留、用途收窄：这个人<b>脸上现在是谁</b>；没换过皮返回 null。
     *
     * <p>第 261 项（用户 10/2）之后它<b>不再</b>用于"准星显示谁的 ID"——ID 一律按真实身份走
     * （见 {@code MozzarellaClient} 里 RENDER_PLAYER_NAME 那段）。现在只剩皮肤相关的两处消费者：
     * 玩家实体（{@link #skinFor}）与尸体（{@link #skinOfFaceOf}，见 {@code MiriaCorpseSkinMixin}）。</p>
     */
    public static UUID faceOwnerOf(UUID player) {
        if (player == null || skins.isEmpty()) {
            return null;
        }
        UUID owner = skins.get(player);
        return owner == null || owner.equals(player) ? null : owner;
    }

    // ==================== 查询 ====================

    /**
     * 这个人现在该画谁的皮肤；不该换则返回 null。
     *
     * <p><b>先问场上实体、问不到就退到玩家名单缓存</b>：换皮是"定格"的（一方死亡 / 用了
     * 【未完成的心愿】之后，两人的脸不再换回），而死者随即变成旁观者——客户端未必还留着
     * 对方的实体，一旦 {@code getPlayerByUUID} 落空，皮肤就会"变回原样"，正是身份锁定了
     * 皮肤却没锁住的成因。名单缓存（Tab 里的 {@code PlayerInfo}）不随死亡消失，
     * 所以按 UUID 取原皮是稳的。</p>
     *
     * <p>第 261 项（用户 10/2）：<b>不再区分观察者</b>（原先旁观 / 创造 / 已死的人会被退回原皮，
     * 那条 224 口径已撤销）。</p>
     *
     * <p>注意：本方法只管<b>玩家实体</b>的皮肤；<b>真的尸体</b>的皮只读
     * {@code PlayerBodyEntityComponent#skinUuid}（服务端 {@code SaekiMiriaSwap#alignCorpseSkin}
     * 写的），伪装尸体另有 {@link #skinOfFaceOf} 兜底。</p>
     */
    public static PlayerSkin skinFor(AbstractClientPlayer player) {
        return player == null ? null : skinOfFaceOf(player.getUUID());
    }

    /**
     * 第 261 项（用户 10/2）：按 UUID 解析"这个人此刻顶着的脸"该用哪张皮；没换过返回 null。
     *
     * <p>给装备了别人那张脸的<b>伪装尸体</b>用（亡语杀手那具是客户端自建的假尸体，
     * 葬仪造的那具在服务端也没写 {@code skinUuid}）——它们的贴图只按主人的 UUID 去查原皮，
     * 于是"本人换了脸、他的假尸体却还是原皮"。判定见 {@code MiriaCorpseSkinMixin}。</p>
     */
    public static PlayerSkin skinOfFaceOf(UUID player) {
        UUID owner = faceOwnerOf(player);
        return owner == null ? null : originalSkinOf(owner);
    }

    /**
     * 某位玩家的<b>原皮</b>：优先读场上实体的 {@code PlayerInfo}（不经宿主 {@code getSkin}
     * 事件链与 100ms 缓存，两个互换对象互相取皮时不成环），实体不在就退到名单缓存 / 网络名单。
     */
    private static PlayerSkin originalSkinOf(UUID owner) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null
                && mc.level.getPlayerByUUID(owner) instanceof AbstractClientPlayer source) {
            return SREClientUtils.getPlayerOriginalSkin(source);
        }
        PlayerInfo info = ClientSkinCache.getCachedPlayerInfo(owner);
        if (info == null && mc.getConnection() != null) {
            info = mc.getConnection().getPlayerInfo(owner);
        }
        if (info != null && info.getSkin() != null) {
            return info.getSkin();
        }
        return DefaultPlayerSkin.get(owner);
    }
}
