package com.mozzarella.voice;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.ClusterRole;
import com.mozzarella.role.FogShadow2Role;
import com.mozzarella.role.FogShadowAfterimageRole;

import de.maxhenkel.voicechat.api.Group;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.compat.TrainVoicePlugin;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 阵营业语音频道（第 137 项后半与第 140 项）：<b>雾影阵营</b>与<b>集群</b>各有一条
 * "组内无视距离"的 Simple Voice Chat 分组。
 *
 * <p>为什么不自己写 SVC 插件：宿主的 {@code TrainVoicePlugin} 已经是 SVC 的入口插件，
 * 并且把 {@code VoicechatServerApi} / {@code groupBuilder()} / {@code getConnectionOf} 都摊开了
 * （会议语音 {@code net.exmo.sre.meeting.MeetingVoice} 就是这么用的）。
 * 我们直接借它——不必加新的 compile 依赖，也不必在 {@code fabric.mod.json} 里挂 entrypoint。</p>
 *
 * <h3>口径（用户 9/30 确认）</h3>
 * <p>两条频道里都只放"<b>当前持有该职业且存活</b>"的人：死亡 / 退场 / 换职业即离开频道。
 * 组内互相无视距离，<b>不影响组外的正常距离判定</b>（SVC 分组本来就是"组内自由、组外照旧"）。</p>
 *
 * <p>没有装 SVC 时全程静默跳过（{@link TrainVoicePlugin#isVoiceChatMissing()}），
 * 并且只在 {@code voicechat} 已加载时才碰这个类——否则缺 SVC 的服务器会在类加载时报
 * {@code NoClassDefFoundError}。所有调用再套一层 {@code Throwable} 兜底。</p>
 */
public final class VoiceChannels {

    /** 雾影阵营频道的固定组 id（固定才能跨会话续上同一个组）。 */
    private static final UUID FOG_GROUP_ID = UUID.fromString("6f0f0f10-1a2b-4c3d-9e5f-0a1b2c3d4e50");

    /** 集群频道的固定组 id。 */
    private static final UUID CLUSTER_GROUP_ID = UUID.fromString("6f0f0f11-1a2b-4c3d-9e5f-0a1b2c3d4e51");

    private static Group fogGroup;
    private static Group clusterGroup;

    /** 被我们放进过频道的玩家（收尾时才知道该给谁退组，不去动玩家自己组的队）。 */
    private static final Set<UUID> TOUCHED = new HashSet<>();

    private static boolean failed;

    private VoiceChannels() {
    }

    /** 每秒一次（由 {@code MozzarellaMod} 的 END_SERVER_TICK 每 20 刻调一次）。 */
    public static void tick(MinecraftServer server) {
        if (server == null || !FabricLoader.getInstance().isModLoaded("voicechat")) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!cfg.fog2VoiceChannelEnabled && !cfg.clusterVoiceChannelEnabled) {
            clearAll(server);
            return;
        }
        try {
            if (TrainVoicePlugin.isVoiceChatMissing()) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(server.overworld());
            if (game == null || !game.isRunning()) {
                clearAll(server);
                return;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                apply(player, wantedGroup(player, cfg));
            }
        } catch (Throwable t) {
            if (!failed) {
                failed = true;
                MozzarellaMod.LOGGER.warn("Mozzarella voice channels failed (voice chat integration off)", t);
            }
        }
    }

    /** 该玩家此刻该在哪条频道里；不该在的任何一条里就返回 null。 */
    private static UUID wantedGroup(ServerPlayer player, MozzarellaConfig cfg) {
        if (!GameUtils.isPlayerAliveAndSurvival(player) || player.isSpectator()) {
            return null; // 死了就离开频道（用户口径）
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        if (game == null) {
            return null;
        }
        SRERole role = game.getRole(player);
        if (role == null) {
            return null;
        }
        if (cfg.fog2VoiceChannelEnabled && FogShadow2Role.isFogShadow2(role)) {
            return FOG_GROUP_ID;
        }
        // 残像也算雾影阵营：他就是雾影那一伙的（用户口径："当前持有该职业且存活"）
        if (cfg.fog2VoiceChannelEnabled && FogShadowAfterimageRole.isAfterimage(role)) {
            return FOG_GROUP_ID;
        }
        if (cfg.clusterVoiceChannelEnabled && role.identifier().equals(ClusterRole.ID)) {
            return CLUSTER_GROUP_ID;
        }
        return null;
    }

    private static void apply(ServerPlayer player, UUID wanted) {
        VoicechatConnection connection = TrainVoicePlugin.SERVER_API.getConnectionOf(player.getUUID());
        if (connection == null) {
            return; // 没装 SVC 客户端 / 没连上语音
        }
        UUID current = connection.isInGroup() && connection.getGroup() != null
                ? connection.getGroup().getId() : null;
        if (wanted == null) {
            // 只退"我们自己拉进去的"那些，玩家自己组的队不碰
            if (current != null && TOUCHED.contains(player.getUUID())) {
                connection.setGroup(null);
                TOUCHED.remove(player.getUUID());
            }
            return;
        }
        if (wanted.equals(current)) {
            TOUCHED.add(player.getUUID());
            return;
        }
        Group group = wanted.equals(FOG_GROUP_ID) ? fogGroup() : clusterGroup();
        if (group != null) {
            connection.setGroup(group);
            TOUCHED.add(player.getUUID());
        }
    }

    private static Group fogGroup() {
        if (fogGroup == null) {
            fogGroup = TrainVoicePlugin.SERVER_API.groupBuilder()
                    .setId(FOG_GROUP_ID)
                    .setName("Fog Shadow")
                    .setHidden(true)
                    .setPersistent(true)
                    .setType(Group.Type.OPEN)
                    .build();
        }
        return fogGroup;
    }

    private static Group clusterGroup() {
        if (clusterGroup == null) {
            clusterGroup = TrainVoicePlugin.SERVER_API.groupBuilder()
                    .setId(CLUSTER_GROUP_ID)
                    .setName("Cluster")
                    .setHidden(true)
                    .setPersistent(true)
                    .setType(Group.Type.OPEN)
                    .build();
        }
        return clusterGroup;
    }

    /** 开局 / 结算 / 关闭开关：把被我们拉进频道的人全部放出来。 */
    public static void clearAll(MinecraftServer server) {
        if (server == null || !FabricLoader.getInstance().isModLoaded("voicechat") || TOUCHED.isEmpty()) {
            return;
        }
        try {
            if (TrainVoicePlugin.isVoiceChatMissing()) {
                return;
            }
            for (UUID id : Set.copyOf(TOUCHED)) {
                VoicechatConnection connection = TrainVoicePlugin.SERVER_API.getConnectionOf(id);
                if (connection != null) {
                    connection.setGroup(null);
                }
            }
            TOUCHED.clear();
        } catch (Throwable t) {
            TOUCHED.clear();
        }
    }
}
