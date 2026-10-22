package com.mozzarella.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * 【千里眼·凝视】与【观看直播】共用的视角接管：把摄像机挂到别的实体上，
 * 与遥控摄影车 {@code RcCarClientControl} 用的是同一套 {@code setCameraEntity}。
 *
 * <p><b>已知限制</b>：客户端只加载自己周围的区块。凝视一个离得很远的人时，他那边的地形本地
 * 可能没有数据，画面会是空的——这不是 bug，是 Minecraft 的区块同步机制使然。近处凝视正常。</p>
 *
 * <p>随时按 Shift 退出；目标消失或死亡时自动收回视角。</p>
 */
public final class CocoGazeCamera {

    /** 正在凝视的目标；null = 没在凝视。 */
    private static Entity target;
    /** 进入凝视前的视角模式，退出时还原。 */
    private static CameraType previousCameraType;
    /** true = 观看直播（第一人称），false = 凝视玩家（第三人称）。 */
    private static boolean firstPerson;

    private CocoGazeCamera() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (target == null) {
                return;
            }
            // 目标没了 / 死了 / 自己死了 → 收回视角。
            if (!target.isAlive() || mc.player == null || !mc.player.isAlive()) {
                stop(mc);
                return;
            }
            // Shift 退出。
            if (mc.player.isShiftKeyDown()) {
                stop(mc);
            }
        });
    }

    /** 凝视一名玩家：第三人称跟随。 */
    public static void gazeAt(Entity who) {
        begin(who, false, "message.mozzarella.coco.gaze_begin");
    }

    /** 观看直播：以设备为第一人称。 */
    public static void watch(Entity device) {
        begin(device, true, "message.mozzarella.coco.watch_begin");
    }

    private static void begin(Entity who, boolean first, String tipKey) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || who == null) {
            return;
        }
        if (target == null) {
            previousCameraType = mc.options.getCameraType();
        }
        target = who;
        firstPerson = first;
        mc.options.setCameraType(first ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        mc.setCameraEntity(who);
        mc.player.displayClientMessage(Component.translatable(tipKey), true);
    }

    /** 收回视角。 */
    public static void stop(Minecraft mc) {
        if (target == null || mc == null) {
            return;
        }
        target = null;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        if (previousCameraType != null) {
            mc.options.setCameraType(previousCameraType);
            previousCameraType = null;
        }
    }

    public static boolean isActive() {
        return target != null;
    }

    /** 当前是否处于直播观看（而非凝视）状态。 */
    public static boolean isWatchingStream() {
        return target != null && firstPerson;
    }
}
