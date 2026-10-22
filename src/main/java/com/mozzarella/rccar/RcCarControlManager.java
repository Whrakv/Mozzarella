package com.mozzarella.rccar;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.RcCarEntity;
import com.mozzarella.network.RcCameraPayload;
import com.mozzarella.network.RcControlPayload;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * “镜头”小车的服务端遥控会话管理（静态单例，参考集群 {@code ClusterTeam} 的做法）。
 *
 * <p>会话 = 遥控者 UUID → 车实体 id。开始时下发 {@link RcCameraPayload}(enable) 切视角，
 * 结束（主动 Shift / 距离超限 / 车没了 / 人死了）时下发 disable 切回。遥控期间本体站在原地
 * 不能动（客户端 {@code RcCarInputMixin} 冻结输入），是暴露风险的代价。
 * 输入包身份校验：发送者必须是该车的当前遥控者，或正骑在该车上。</p>
 */
public final class RcCarControlManager {

    /** 遥控者 UUID → 被控车的实体 id。 */
    private static final Map<UUID, Integer> SESSIONS = new HashMap<>();

    private RcCarControlManager() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(RcCameraPayload.TYPE, RcCameraPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(RcControlPayload.TYPE, RcControlPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(RcControlPayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> handleInput(context.player(), payload)));

        ServerTickEvents.END_SERVER_TICK.register(RcCarControlManager::tick);
    }

    /** 遥控距离上限（格），走配置。 */
    private static double maxRange() {
        return Math.max(8, MozzarellaConfig.get().rcCarControlRangeBlocks);
    }

    public static boolean isControlling(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    /** 开始遥控。校验距离与归属（调用方保证 car 是该玩家自己的车）。 */
    public static boolean start(ServerPlayer player, RcCarEntity car) {
        if (car.isRemoved()) {
            return false;
        }
        // 已有会话（含客户端异常退出残留的旧会话）：先幂等结束再照常开始，避免"只能遥控一次"
        if (isControlling(player)) {
            stop(player);
        }
        if (player.distanceToSqr(car) > maxRange() * maxRange()) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.rc_car.too_far"), true);
            return false;
        }
        SESSIONS.put(player.getUUID(), car.getId());
        ServerPlayNetworking.send(player, new RcCameraPayload(car.getId(), true));
        return true;
    }

    /** 结束遥控并通知客户端切回视角。 */
    public static void stop(ServerPlayer player) {
        Integer carId = SESSIONS.remove(player.getUUID());
        if (carId != null) {
            ServerPlayNetworking.send(player, new RcCameraPayload(carId, false));
        }
    }

    /** 车被摧毁/收回/自爆时结束它身上的所有会话。 */
    public static void onCarRemoved(RcCarEntity car) {
        Iterator<Map.Entry<UUID, Integer>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            if (e.getValue() == car.getId()) {
                it.remove();
                ServerPlayer controller = car.level().getServer() == null ? null
                        : car.level().getServer().getPlayerList().getPlayer(e.getKey());
                if (controller != null) {
                    ServerPlayNetworking.send(controller, new RcCameraPayload(car.getId(), false));
                }
            }
        }
    }

    /** 输入包入口：校验身份（遥控者或骑乘者）后转交实体。 */
    private static void handleInput(ServerPlayer player, RcControlPayload payload) {
        Entity entity = player.serverLevel().getEntity(payload.carId());
        if (!(entity instanceof RcCarEntity car) || car.isRemoved()) {
            return;
        }
        boolean isController = SESSIONS.getOrDefault(player.getUUID(), -1) == payload.carId();
        boolean isRider = car.hasPassenger(player);
        if (!isController && !isRider) {
            return;
        }
        if (isController && (payload.bits() & RcControlPayload.BIT_STOP) != 0) {
            stop(player);
            return;
        }
        // 骑乘者不能拍照/自爆（那是遥控者的能力），滤掉动作位
        int bits = isController ? payload.bits()
                : payload.bits() & (RcControlPayload.BIT_FORWARD | RcControlPayload.BIT_BACK
                        | RcControlPayload.BIT_LEFT | RcControlPayload.BIT_RIGHT);
        car.acceptInput(player, bits);
    }

    /** 每 tick 校验所有会话：车没了 / 人下线或死亡 / 距离超限 → 结束。 */
    private static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            Entity entity = player.serverLevel().getEntity(e.getValue());
            boolean invalid = !(entity instanceof RcCarEntity car)
                    || car.isRemoved()
                    || !GameUtils.isPlayerAliveAndSurvival(player)
                    || player.distanceToSqr(entity) > maxRange() * maxRange();
            if (invalid) {
                it.remove();
                ServerPlayNetworking.send(player, new RcCameraPayload(e.getValue(), false));
            }
        }
    }

    /** 局间清理（换世界/服务器关闭防泄漏，可从 mod 初始化处挂 OnGameEnd）。 */
    public static void clearAll() {
        SESSIONS.clear();
    }
}
