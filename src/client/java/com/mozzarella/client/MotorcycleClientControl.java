package com.mozzarella.client;

import com.mozzarella.entity.MotorcycleEntity;
import com.mozzarella.network.MotorcycleControlPayload;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * 外卖摩托的骑乘输入采集（Bug 修复 13）。
 *
 * <p>1.21.1 服务端不向骑乘实体同步玩家移动输入，照「镜头」小车的做法：
 * 骑乘时每 tick 把 W/S/A/D 打包成 {@link MotorcycleControlPayload} 发给服务端，
 * 服务端校验后写入实体，由实体 tick 消费。只有控制乘客（{@code getControlledVehicle}）发包。</p>
 */
@Environment(EnvType.CLIENT)
public final class MotorcycleClientControl {

    /** 上一次发出去的按键位；-1 = 还没发过（上车后的第一帧必发）。 */
    private static int lastSentBits = -1;

    /**
     * 打包发送骑行输入：<b>只在按键位变化时发</b>，仍按住时每 4 tick 补一次心跳（1.13.2.24）。
     *
     * <p>为什么必须留心跳：服务端 {@code MotorcycleEntity.INPUT_TIMEOUT_TICKS = 5}——连续 5 tick
     * 收不到包就把输入清零（摩托会停下）。原来每 tick 都发（20 包/秒），绝大多数是同一份内容；
     * 现在静止时零包、行驶中约 5 包/秒，松手那一帧照发一次 0。</p>
     */
    private static void sendControl(LocalPlayer player, int bikeId, int bits) {
        if (bits == lastSentBits) {
            if (bits == 0 || player.tickCount % 4 != 0) {
                return;
            }
        }
        lastSentBits = bits;
        ClientPlayNetworking.send(new MotorcycleControlPayload(bikeId, bits));
    }

    private MotorcycleClientControl() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (player == null || client.level == null) {
                return;
            }
            if (!(player.getVehicle() instanceof MotorcycleEntity bike)) {
                return;
            }
            // Bug 修复 113：不要用 getControlledVehicle() 卡控制乘客——它是"车 → 控制乘客"的
            // 反向指针（vehicle.getControllingPassenger() == this），客户端乘员同步若有一帧延迟就
            // 返回 null，油门/转向包永远发不出去（照 RcCarClientControl 骑乘分支：只认 getVehicle()）。
            // 摩托交互里已限制只能有 1 名乘客（interact 判 getPassengers().isEmpty()），骑上必是控制者。
            int bits = 0;
            // Bug 修复 91：直读按键状态（options.keyX.isDown()）而不是 player.input——
            // 骑乘时 LocalPlayer 的 input 由原版骑乘逻辑接管，移动键未必写进去，
            // 导致服务端一直收不到油门/转向（照 RcCarClientControl 的镜头小车方案）。
            if (client.options.keyUp.isDown()) {
                bits |= MotorcycleControlPayload.BIT_FORWARD;
            }
            if (client.options.keyDown.isDown()) {
                bits |= MotorcycleControlPayload.BIT_BACK;
            }
            if (client.options.keyLeft.isDown()) {
                bits |= MotorcycleControlPayload.BIT_LEFT;
            }
            if (client.options.keyRight.isDown()) {
                bits |= MotorcycleControlPayload.BIT_RIGHT;
            }
            sendControl(player, bike.getId(), bits);
        });
    }
}
