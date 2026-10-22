package com.mozzarella.client;

import com.mozzarella.entity.RcCarEntity;
import com.mozzarella.network.RcCameraPayload;
import com.mozzarella.network.RcControlPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * “镜头”小车客户端遥控：
 * <ul>
 *   <li>{@link RcCameraPayload} 接收器——enable 时把视角切到车上（{@code setCameraEntity}，
 *       强制第一人称），disable 切回自己并还原视角模式；</li>
 *   <li>每 tick 采集 W/S/A/D + 动作键打包成 {@link RcControlPayload} 发给服务端
 *       （遥控与骑乘共用同一条包）；遥控时左键=拍照、右键=自爆、Shift=退出，
 *       点击在 START tick 就被吃掉，不会漏给手里的遥控器/本体；</li>
 *   <li>遥控中本体移动输入由 {@code RcCarInputMixin} 冻结（原地站桩，被摸到就是风险）；</li>
 *   <li>遥控 HUD：顶部状态 + 底部按键提示。</li>
 * </ul>
 */
public final class RcCarClientControl {

    /** 正在遥控的车实体 id，-1 = 未遥控。 */
    private static int controlledCarId = -1;
    private static CameraType previousCameraType;
    private static boolean photoQueued;
    private static boolean detonateQueued;
    /** 上一次发出去的按键位；-1 = 还没发过（进入遥控时重置，保证第一帧必发）。 */
    private static int lastSentBits = -1;

    // ---- 焦距变焦（滚轮，1x~4x）----
    private static final float ZOOM_MIN = 1.0f;
    private static final float ZOOM_MAX = 4.0f;
    private static final float ZOOM_STEP = 1.25f;
    private static float zoom = ZOOM_MIN;

    private RcCarClientControl() {
    }

    public static boolean isRemoteControlling() {
        return controlledCarId != -1;
    }

    /** 当前焦距倍率（GameRenderer FOV mixin 读，÷zoom；Exposure 截屏走当前 FOV，照片即变焦画面）。 */
    public static float getZoom() {
        return zoom;
    }

    /** 滚轮调焦（RcCarZoomMouseMixin 调）：向上放大、向下缩小，按 1.25 倍步进。 */
    public static void adjustZoom(double scrollDelta) {
        if (scrollDelta > 0) {
            zoom = Math.min(ZOOM_MAX, zoom * ZOOM_STEP);
        } else if (scrollDelta < 0) {
            zoom = Math.max(ZOOM_MIN, zoom / ZOOM_STEP);
        }
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(RcCameraPayload.TYPE, (payload, context) -> {
            Minecraft mc = context.client();
            mc.execute(() -> {
                if (payload.enable()) {
                    if (mc.level == null || mc.player == null) {
                        return;
                    }
                    Entity car = mc.level.getEntity(payload.carId());
                    if (car instanceof RcCarEntity) {
                        controlledCarId = payload.carId();
                        lastSentBits = -1;
                        photoQueued = false;
                        detonateQueued = false;
                        zoom = ZOOM_MIN;
                        previousCameraType = mc.options.getCameraType();
                        mc.options.setCameraType(CameraType.FIRST_PERSON);
                        mc.setCameraEntity(car);
                    }
                } else if (controlledCarId == payload.carId()) {
                    stopLocal(mc);
                }
            });
        });

        // START：抢在 handleKeybinds 前吃掉本 tick 的左右键点击 → 拍照/自爆
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (!isRemoteControlling()) {
                return;
            }
            while (mc.options.keyAttack.consumeClick()) {
                photoQueued = true;
            }
            while (mc.options.keyUse.consumeClick()) {
                detonateQueued = true;
            }
        });

        // END：打包发送本 tick 的驾驶输入（遥控或骑乘）
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.level == null) {
                if (controlledCarId != -1) {
                    controlledCarId = -1; // 退出世界兜底
                }
                return;
            }
            if (isRemoteControlling()) {
                Entity car = mc.level.getEntity(controlledCarId);
                if (!(car instanceof RcCarEntity) || car.isRemoved()) {
                    stopLocal(mc); // 车没了：本地先切回，服务端 tick 也会下发 disable
                    return;
                }
                int carId = controlledCarId; // stopLocal 会把 controlledCarId 置 -1，发包必须用退出前的 id
                int bits = movementBits(mc);
                if (photoQueued) {
                    bits |= RcControlPayload.BIT_PHOTO;
                }
                if (detonateQueued) {
                    bits |= RcControlPayload.BIT_DETONATE;
                }
                if (mc.options.keyShift.isDown()) {
                    bits |= RcControlPayload.BIT_STOP;
                    stopLocal(mc); // 本地立即退出，不等服务端回包
                }
                photoQueued = false;
                detonateQueued = false;
                sendControl(carId, bits);
            } else if (mc.player.getVehicle() instanceof RcCarEntity car) {
                // 骑乘驾驶：同一条输入包（服务端会滤掉骑乘者的动作位）
                sendControl(car.getId(), movementBits(mc));
            }
        });

        // 遥控 HUD（Exposure 截屏模板自带 hideGui，拍照瞬间整个 Gui 都不渲染，这些字不会进照片）
        HudRenderCallback.EVENT.register((guiGraphics, tickCounter) -> {
            if (!isRemoteControlling()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            var font = mc.font;
            Component title = Component.translatable("hud.mozzarella.rc_car.controlling");
            Component hint = Component.translatable("hud.mozzarella.rc_car.hint");
            guiGraphics.drawCenteredString(font, title,
                    guiGraphics.guiWidth() / 2, 8, 0x9BE22D);
            guiGraphics.drawCenteredString(font, hint,
                    guiGraphics.guiWidth() / 2, guiGraphics.guiHeight() - 40, 0xE0E0E0);
            // 剩余相纸（从被控车实体的同步数据读）
            if (mc.level != null
                    && mc.level.getEntity(controlledCarId) instanceof RcCarEntity car) {
                Component film = Component.translatable("hud.mozzarella.rc_car.film", car.getFilm());
                guiGraphics.drawCenteredString(font, film,
                        guiGraphics.guiWidth() / 2, guiGraphics.guiHeight() - 52,
                        car.getFilm() > 0 ? 0xFFFFFF : 0xFF5555);
            }
            // 焦距倍率（放大时显示）
            if (zoom > 1.001f) {
                Component z = Component.translatable("hud.mozzarella.rc_car.zoom",
                        String.format("%.1f", zoom));
                guiGraphics.drawCenteredString(font, z,
                        guiGraphics.guiWidth() / 2, 20, 0x9BE22D);
            }
        });
    }

    private static int movementBits(Minecraft mc) {
        int bits = 0;
        if (mc.options.keyUp.isDown()) {
            bits |= RcControlPayload.BIT_FORWARD;
        }
        if (mc.options.keyDown.isDown()) {
            bits |= RcControlPayload.BIT_BACK;
        }
        if (mc.options.keyLeft.isDown()) {
            bits |= RcControlPayload.BIT_LEFT;
        }
        if (mc.options.keyRight.isDown()) {
            bits |= RcControlPayload.BIT_RIGHT;
        }
        return bits;
    }

    /**
     * 打包发送驾驶输入：<b>只在按键位变化时发</b>，仍按住时每 4 tick 补一次心跳（1.13.2.24）。
     *
     * <p>为什么必须留心跳：服务端 {@code RcCarEntity.INPUT_TIMEOUT_TICKS = 5}——连续 5 tick 收不到包
     * 就把 inputBits 清零（车会自己停下）。原来每 tick 都发（20 包/秒），其中绝大多数是同一份内容；
     * 现在静止时零包、行驶中约 5 包/秒，且松手那一帧仍会照发一次 0（位变了）。
     */
    private static void sendControl(int carId, int bits) {
        if (bits == lastSentBits) {
            Minecraft mc = Minecraft.getInstance();
            if (bits == 0 || mc.player == null || mc.player.tickCount % 4 != 0) {
                return; // 没变：静止不发；行驶中每 4 tick 续一次
            }
        }
        lastSentBits = bits;
        ClientPlayNetworking.send(new RcControlPayload(carId, bits));
    }

    /** 本地退出遥控视角（服务端的 disable 回包对已退出的会话是幂等的）。 */
    private static void stopLocal(Minecraft mc) {
        controlledCarId = -1;
        lastSentBits = -1;
        photoQueued = false;
        detonateQueued = false;
        zoom = ZOOM_MIN;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
        }
        if (previousCameraType != null) {
            mc.options.setCameraType(previousCameraType);
            previousCameraType = null;
        }
    }
}
