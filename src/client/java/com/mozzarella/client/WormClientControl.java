package com.mozzarella.client;

import com.mozzarella.entity.WormEntity;
import com.mozzarella.network.WormCameraPayload;
import com.mozzarella.network.WormControlPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * 【蛆】的客户端操控端：发按键、画 HUD。
 *
 * <p><b>视角不归这里管</b>——服务端用的是原版的旁观者附身（{@code ServerPlayer#setCamera}），
 * 相机切换由原版的 {@code ClientboundSetCameraPacket} 自己完成，本体位置与区块加载也一并跟着走。
 * 这跟遥控摄影车那套（自己发相机包 + {@code setCameraEntity}）不一样：小车的遥控者是活人、
 * 站在原地不动，而这里的操控者是<b>死人</b>，让原版把他一路拖过去反而最省事。</p>
 *
 * <p>本体的移动输入由 {@code RcCarInputMixin} 一并冻结（旁观者本来就会飞，不冻的话
 * 按键会同时驱动蛆和自己）。Shift = 松手。</p>
 */
public final class WormClientControl {

    private static int controlledWormId = -1;
    /** 上一次发出去的按键位；-1 = 还没发过（开始操控时重置，保证第一帧必发）。 */
    private static int lastSentBits = -1;

    private WormClientControl() {
    }

    /**
     * 打包发送操控输入：<b>只在按键位变化时发</b>，仍按住时每 4 tick 补一次心跳（1.13.2.24）。
     *
     * <p>为什么必须留心跳：服务端 {@code WormEntity.INPUT_TIMEOUT_TICKS = 5}——连续 5 tick
     * 收不到包就把输入清零（蛆会停下）。原来每 tick 都发（20 包/秒），其中绝大多数是同一份内容。
     */
    private static void sendControl(int wormId, int bits, Minecraft mc) {
        if (bits == lastSentBits) {
            if (bits == 0 || mc.player == null || mc.player.tickCount % 4 != 0) {
                return; // 没变：静止不发；行驶中每 4 tick 续一次
            }
        }
        lastSentBits = bits;
        ClientPlayNetworking.send(new WormControlPayload(wormId, bits));
    }

    public static boolean isControlling() {
        return controlledWormId != -1;
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(WormCameraPayload.TYPE, (payload, context) -> {
            Minecraft mc = context.client();
            mc.execute(() -> {
                if (payload.enable()) {
                    controlledWormId = payload.wormId();
                    lastSentBits = -1;
                } else if (controlledWormId == payload.wormId()) {
                    controlledWormId = -1;
                }
            });
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (!isControlling()) {
                return;
            }
            if (mc.player == null || mc.level == null) {
                controlledWormId = -1;
                return;
            }
            Entity worm = mc.level.getEntity(controlledWormId);
            if (!(worm instanceof WormEntity) || worm.isRemoved()) {
                controlledWormId = -1;
                return;
            }
            int bits = 0;
            if (mc.options.keyUp.isDown()) {
                bits |= WormControlPayload.BIT_FORWARD;
            }
            if (mc.options.keyDown.isDown()) {
                bits |= WormControlPayload.BIT_BACK;
            }
            if (mc.options.keyLeft.isDown()) {
                bits |= WormControlPayload.BIT_LEFT;
            }
            if (mc.options.keyRight.isDown()) {
                bits |= WormControlPayload.BIT_RIGHT;
            }
            if (mc.options.keyJump.isDown()) {
                bits |= WormControlPayload.BIT_JUMP;
            }
            int wormId = controlledWormId;
            if (mc.options.keyShift.isDown()) {
                bits |= WormControlPayload.BIT_STOP;
                controlledWormId = -1; // 本地先松手，不等服务端回包
            }
            sendControl(wormId, bits, mc);
        });

        HudRenderCallback.EVENT.register((guiGraphics, tickCounter) -> {
            if (!isControlling()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            guiGraphics.drawCenteredString(mc.font,
                    Component.translatable("hud.mozzarella.worm.controlling"),
                    guiGraphics.guiWidth() / 2, 8, 0x9BE22D);
            guiGraphics.drawCenteredString(mc.font,
                    Component.translatable("hud.mozzarella.worm.hint"),
                    guiGraphics.guiWidth() / 2, guiGraphics.guiHeight() - 40, 0xE0E0E0);
        });
    }
}
