package com.mozzarella.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.role.ViletaRole;
import com.mozzarella.role.vileta.ViletaCursePayload;
import com.mozzarella.role.vileta.ViletaXrayPayload;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.CanSeePoison;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * 维蕾塔的客户端接线。服务端已经算好了"谁在厄运里、谁被透视出来"，这里只做三件事：
 *
 * <ol>
 *   <li><b>接收</b> {@link ViletaCursePayload}（广播给所有人）与 {@link ViletaXrayPayload}（只发给本人），
 *       存成本地的"当前状态"，供渲染与视距那边查询；</li>
 *   <li><b>深紫高亮</b>：按用户口径，深紫 = {@link ViletaRole#COLOR}，用它覆盖宿主直觉体系里
 *       {@code InstinctManager#getInstinctHighlight} 的颜色——
 *       维蕾塔看陷阱（三个陷阱实体已由 {@code ViletaTrapCandidateMixin} 放进白名单）、
 *       维蕾塔看处于厄运中的玩家、受厄运者看 16 格内的维蕾塔。三条都在这里注册；</li>
 *   <li><b>下毒痕迹</b>：注册宿主公开事件 {@link CanSeePoison}（饮料盘那一档），
 *       维蕾塔看得见（马桶/床那两档没有事件，走各自的客户端 mixin）。</li>
 * </ol>
 */
public final class ViletaClient {

    /** 受厄运者 → 剩余刻数（服务端广播来的）。 */
    private static final Map<UUID, Integer> CURSED = new HashMap<>();
    /** 受厄运者 → 已被指定次数（用于 HUD/提示）。 */
    private static final Map<UUID, Integer> DESIGNATIONS = new HashMap<>();
    /** 【沉沦迷魇】透视出来的实体 id → 失效刻（客户端本地刻）。 */
    private static final Map<Integer, Long> XRAY = new HashMap<>();

    private ViletaClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(ViletaCursePayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (payload.player().equals(ViletaCursePayload.NONE)) {
                        CURSED.clear();
                        DESIGNATIONS.clear();
                        return;
                    }
                    if (payload.action() == ViletaCursePayload.CLEAR) {
                        CURSED.remove(payload.player());
                    } else {
                        CURSED.put(payload.player(), payload.ticks());
                    }
                    DESIGNATIONS.put(payload.player(), payload.designationCount());
                }));

        ClientPlayNetworking.registerGlobalReceiver(ViletaXrayPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    long now = context.client().level == null ? 0L : context.client().level.getGameTime();
                    XRAY.clear();
                    int[] targets = payload.targets() == null ? new int[0] : payload.targets();
                    for (int id : targets) {
                        XRAY.put(id, now + payload.ticks());
                    }
                }));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());

        // 厄运期间"可视距离 −50%"：直接压本地视距（记原值、结束恢复）。
        // 口径见 docs/roles/维蕾塔.md：受厄运者自己看东西变近，不影响别人。
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(ViletaClient::tickViewDistance);

        // 下毒痕迹（饮料盘那一档）：宿主唯一的公开扩展点。
        // 注意事件形参是 Entity（不是 Player），所以这里自己判一次类型。
        CanSeePoison.EVENT.register(entity -> entity instanceof Player player && isLocalVileta(player));

        // ==================== 深紫高亮三条链路 ====================
        // 注意：宿主的 InstinctManager 是"先算颜色、后判直觉开关"，这里不自己判 isInstinctEnabled，
        // 等价于"维蕾塔的这几条永远可见"（正合"能够看见陷阱与下毒痕迹"这条被动）。
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(ViletaRole.ID,
                (client, viewer, target, isInstinctEnabled) -> {
                    if (viewer == null || target == null) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    // 1) 维蕾塔看陷阱：与设陷者自己看到的一致（见两个可见性 mixin + 白名单 mixin）
                    if (isLocalVileta(viewer) && isTrap(target)) {
                        return TrueFalseAndCustomResult.custom(ViletaRole.COLOR);
                    }
                    // 2) 维蕾塔看处于厄运缭绕的玩家（【晦夜囚魇】第一条）
                    if (isLocalVileta(viewer) && target instanceof Player cursed && isCursed(cursed.getUUID())) {
                        return TrueFalseAndCustomResult.custom(ViletaRole.COLOR);
                    }
                    // 3) 受厄运者看 16 格内的维蕾塔（【晦夜囚魇】第二条：每个受厄运者各看各的）
                    if (viewer instanceof Player self && isCursed(self.getUUID()) && isVileta(target)
                            && target.distanceTo(self) <= com.mozzarella.role.vileta.ViletaLogic
                                    .CURSED_SEES_VILEta_RADIUS()) {
                        return TrueFalseAndCustomResult.custom(ViletaRole.COLOR);
                    }
                    return TrueFalseAndCustomResult.pass();
                });
    }

    private static void clear() {
        CURSED.clear();
        DESIGNATIONS.clear();
        XRAY.clear();
        restoreViewDistance();
    }

    // ==================== 厄运期间视距 −50% ====================

    /** 厄运开始前玩家自己的视距（null = 当前没有被我们压过）。 */
    private static Integer savedRenderDistance;

    /**
     * 每 tick 检查一次：处于厄运缭绕时把自己的视距压到原来的
     * {@code viletaCurseViewDistancePercent}（默认 50%），结束后恢复原值。
     *
     * <p>压的是玩家自己的客户端选项（原版 {@code Options#renderDistance}），所以只影响本人、
     * 服务端不做任何事；进出厄运各只改一次，不会每 tick 触发区块重建。</p>
     */
    private static void tickViewDistance(Minecraft client) {
        if (client == null || client.options == null) {
            return;
        }
        boolean cursed = localPlayerCursed();
        if (cursed && savedRenderDistance == null) {
            int original = client.options.renderDistance().get();
            savedRenderDistance = original;
            int pct = Math.clamp(com.mozzarella.config.MozzarellaConfig.get().viletaCurseViewDistancePercent,
                    10, 100);
            int reduced = Math.max(2, original * pct / 100);
            client.options.renderDistance().set(reduced);
        } else if (!cursed && savedRenderDistance != null) {
            restoreViewDistance();
        }
    }

    private static void restoreViewDistance() {
        if (savedRenderDistance == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.options != null) {
            client.options.renderDistance().set(savedRenderDistance);
        }
        savedRenderDistance = null;
    }

    // ==================== 给其它客户端件查询 ====================

    /** 这名玩家此刻是否处于 {@code <厄运缭绕>}（用于高亮与视距）。 */
    public static boolean isCursed(UUID player) {
        return player != null && CURSED.containsKey(player);
    }

    /** 本地玩家自己是否处于厄运缭绕（视距 −50% 用）。 */
    public static boolean localPlayerCursed() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && isCursed(client.player.getUUID());
    }

    /** 【沉沦迷魇】透视名单里有没有这个实体（服务端只发给维蕾塔本人）。 */
    public static boolean isXrayed(Entity entity) {
        if (entity == null || XRAY.isEmpty()) {
            return false;
        }
        Long until = XRAY.get(entity.getId());
        if (until == null) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        long now = client.level == null ? 0L : client.level.getGameTime();
        return until > now;
    }

    /** 本地玩家是不是维蕾塔（供其它客户端 mixin 调用，不要求传参）。 */
    public static boolean localPlayerIsVileta() {
        Minecraft client = Minecraft.getInstance();
        return client.player != null && isVileta(client.player);
    }

    /** 本地玩家是不是维蕾塔。 */
    public static boolean isLocalVileta(Player player) {
        Minecraft client = Minecraft.getInstance();
        if (player == null || client.player == null || player != client.player || SREClient.gameComponent == null) {
            return false;
        }
        return isVileta(player);
    }

    /** 这个实体是不是维蕾塔（客户端按同步下来的职业判定；供其它客户端 mixin 调用）。 */
    public static boolean isVileta(Entity entity) {
        if (!(entity instanceof Player player) || SREClient.gameComponent == null) {
            return false;
        }
        var role = SREClient.gameComponent.getRole(player);
        return role != null && ViletaRole.ID.equals(role.identifier());
    }

    private static boolean isTrap(Entity entity) {
        String name = entity.getClass().getName();
        return name.equals("org.agmas.noellesroles.content.entity.MudTrapEntity")
                || name.equals("org.agmas.noellesroles.content.entity.TripwireTrapEntity")
                || name.equals("org.agmas.noellesroles.content.entity.TrapperNetEntity");
    }

    /** HUD 用：本地玩家已被指定几次（0~2）。 */
    public static int localDesignationCount() {
        Minecraft client = Minecraft.getInstance();
        return client.player == null ? 0 : DESIGNATIONS.getOrDefault(client.player.getUUID(), 0);
    }

    /** 刻意留空：某些调用点只需要"类已加载"的副作用（保持与其它角色客户端类同样的形态）。 */
    public static void bootstrap() {
        // no-op
    }

    /** 让 {@link #CURSED} 的读写在调试时可见。 */
    public static Set<UUID> cursedSnapshot() {
        return new HashSet<>(CURSED.keySet());
    }
}
