package com.mozzarella.role;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.LivestreamEntity;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.network.LivestreamActionPayload;
import com.mozzarella.network.LivestreamViewPayload;
import com.mozzarella.network.OpenGazeSelectPayload;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 泽渡可可的主动技能【直播】与【千里眼·凝视】。
 *
 * <ul>
 *   <li><b>直播</b>（技能键）：花金币在面前放下 {@link LivestreamEntity}，全场收到开播提醒，
 *       任何人都能进直播间——观众的视角会被切到设备上。每有一名玩家<b>首次</b>进入，主播 +金币。
 *       主播可切换出镜；出镜时观众会被计入千里眼（判定在客户端 {@code CocoGazeHud}）。</li>
 *   <li><b>千里眼·凝视</b>（Shift+技能键）：从当前计入千里眼的人里挑一个，切到他的第三人称视角。
 *       观众名单是客户端本地算出来的（千里眼判定本就在客户端），所以服务端只负责发"打开选择界面"
 *       的信号，不需要知道名单。</li>
 * </ul>
 *
 * <p>同时只允许存在一台设备，新开播会顶掉旧的。</p>
 */
public final class CocoLivestream {

    public static final ResourceLocation STREAM_ID = id("coco_stream");
    public static final ResourceLocation GAZE_ID = id("coco_gaze");

    /** 当前直播设备（同时只有一台）。 */
    private static LivestreamEntity current;

    /** 本场已经进过直播间的人——加金币只算第一次，防止反复进出刷钱。 */
    private static final Set<UUID> everJoined = new HashSet<>();

    private CocoLivestream() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, path);
    }

    public static void register(SRERole role) {
        int cd = MozzarellaConfig.get().cocoStreamCooldownSeconds;
        RoleSkill.register(role,
                RoleSkill.skill(STREAM_ID, "skill.mozzarella.coco.stream", CocoLivestream::onStream)
                        .cooldownSeconds(cd)
                        .customAnnounce(SkillCooldowns.live(c -> c.cocoStreamCooldownSeconds))
                        .showOnHud(true).build(),
                RoleSkill.skill(GAZE_ID, "skill.mozzarella.coco.gaze", CocoLivestream::onGaze)
                        .shifted(true).build());
        registerNetworking();
    }

    private static void registerNetworking() {
        PayloadTypeRegistry.playS2C().register(LivestreamViewPayload.TYPE, LivestreamViewPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(OpenGazeSelectPayload.TYPE, OpenGazeSelectPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.CocoWitchStatePayload.TYPE,
                com.mozzarella.network.CocoWitchStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(LivestreamActionPayload.TYPE, LivestreamActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(LivestreamActionPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            player.getServer().execute(() -> handleAction(player, payload.action()));
        });
    }

    // ==================== 技能 ====================

    /** 开播：扣钱、放设备、全场提醒。 */
    private static boolean onStream(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer caster = ctx.player();
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        int cost = MozzarellaConfig.get().cocoStreamCost;
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(caster);
        if (shop.balance < cost) {
            msg(caster, "message.mozzarella.coco.no_coin");
            return false;
        }
        shop.addToBalance(-cost);

        // 顶掉上一台，保证同时只有一台。
        if (current != null && current.isAlive()) {
            endStream(current, "message.mozzarella.coco.stream_replaced");
        }
        everJoined.clear();

        LivestreamEntity device = new LivestreamEntity(ModEntities.LIVESTREAM, level);
        Vec3 pos = caster.position().add(caster.getLookAngle().scale(1.5).multiply(1, 0, 1));
        device.setPos(pos.x, caster.getY(), pos.z);
        device.setYRot(caster.getYRot());
        device.setOwner(caster.getUUID());
        level.addFreshEntity(device);
        current = device;

        // 全场开播提醒，所有人都能进。
        Component notice = Component.translatable("message.mozzarella.coco.stream_started",
                caster.getDisplayName());
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(notice, true);
        }
        msg(caster, "message.mozzarella.coco.stream_tip");
        return true;
    }

    /** Shift+技能键：打开凝视选择界面（名单由客户端本地的千里眼结果提供）。 */
    private static boolean onGaze(RoleSkill.RoleSkillContext ctx) {
        ServerPlayNetworking.send(ctx.player(), OpenGazeSelectPayload.INSTANCE);
        return false;
    }

    // ==================== 观众操作 ====================

    private static void handleAction(ServerPlayer player, int action) {
        switch (action) {
            case LivestreamActionPayload.JOIN -> join(player);
            case LivestreamActionPayload.LEAVE -> leave(player);
            case LivestreamActionPayload.TOGGLE_CAMERA -> toggleCamera(player);
            default -> {
            }
        }
    }

    /** 右键设备触发：不在直播间就进，已在就出。 */
    public static void toggleViewer(ServerPlayer viewer, LivestreamEntity device) {
        if (device == null || !device.isAlive()) {
            return;
        }
        if (device.getViewers().contains(viewer.getUUID())) {
            leave(viewer);
        } else {
            join(viewer);
        }
    }

    private static void join(ServerPlayer viewer) {
        if (current == null || !current.isAlive() || !GameUtils.isPlayerAliveAndSurvival(viewer)) {
            return;
        }
        if (!current.getViewers().add(viewer.getUUID())) {
            return;
        }
        ServerPlayNetworking.send(viewer, new LivestreamViewPayload(true, current.getId()));

        // 首次进入才给主播加钱。
        if (everJoined.add(viewer.getUUID())) {
            ServerPlayer owner = ownerOf(viewer);
            if (owner != null) {
                SREPlayerShopComponent.KEY.get(owner)
                        .addToBalance(MozzarellaConfig.get().cocoStreamViewerBonus);
                owner.displayClientMessage(Component.translatable(
                        "message.mozzarella.coco.stream_new_viewer", viewer.getDisplayName()), true);
            }
        }
    }

    private static void leave(ServerPlayer viewer) {
        if (current == null) {
            return;
        }
        current.getViewers().remove(viewer.getUUID());
        ServerPlayNetworking.send(viewer, new LivestreamViewPayload(false, current.getId()));
    }

    /** 主播切换出镜。出镜时观众计入千里眼。 */
    private static void toggleCamera(ServerPlayer caster) {
        if (current == null || !current.isAlive()
                || !caster.getUUID().equals(current.getOwner())) {
            return;
        }
        boolean on = !current.isOnCamera();
        current.setOnCamera(on);
        msg(caster, on ? "message.mozzarella.coco.on_camera" : "message.mozzarella.coco.off_camera");
    }

    // ==================== 结束 ====================

    /** 结束直播：把所有观众的视角还回去，移除设备，全场提示。 */
    public static void endStream(LivestreamEntity device, String reasonKey) {
        if (device == null || !(device.level() instanceof ServerLevel level)) {
            return;
        }
        for (UUID uuid : device.getViewers()) {
            ServerPlayer viewer = level.getServer().getPlayerList().getPlayer(uuid);
            if (viewer != null) {
                ServerPlayNetworking.send(viewer, new LivestreamViewPayload(false, device.getId()));
            }
        }
        device.getViewers().clear();
        Component notice = Component.translatable(reasonKey);
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(notice, true);
        }
        device.discardQuietly();
        if (current == device) {
            current = null;
        }
    }

    /** 代播：用自拍照右键设备，即使可可不在场也能开播（同样享受被动）。 */
    public static boolean proxyBroadcast(ServerPlayer user, LivestreamEntity device) {
        if (device == null || !device.isAlive()) {
            return false;
        }
        device.setOnCamera(true);
        Component notice = Component.translatable("message.mozzarella.coco.proxy_started",
                user.getDisplayName());
        if (device.level() instanceof ServerLevel level) {
            for (ServerPlayer p : level.players()) {
                p.displayClientMessage(notice, true);
            }
        }
        return true;
    }

    /** 当前设备（客户端判定千里眼是否计入观众时用不到，这是服务端侧查询）。 */
    public static LivestreamEntity current() {
        return current;
    }

    /** 开局清场。 */
    public static void reset() {
        if (current != null && current.isAlive()) {
            current.discardQuietly();
        }
        current = null;
        everJoined.clear();
    }

    private static ServerPlayer ownerOf(ServerPlayer any) {
        if (current == null || current.getOwner() == null) {
            return null;
        }
        return any.getServer().getPlayerList().getPlayer(current.getOwner());
    }

    private static boolean isCoco(ServerPlayer p) {
        return p.level() instanceof ServerLevel level
                && SREGameWorldComponent.KEY.get(level).getRole(p) instanceof SRERole role
                && role.identifier().equals(CocoRole.ID);
    }

    private static void msg(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args), true);
    }
}
