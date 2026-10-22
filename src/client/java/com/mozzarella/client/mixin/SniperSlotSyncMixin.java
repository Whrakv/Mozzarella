package com.mozzarella.client.mixin;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 快速切栏会让狙击枪的<b>射击 / 装弹 / 装卸倍镜</b>表现异常（用户 2026/10/3 报的问题修复之一）。
 *
 * <h3>为什么会这样（1.21.1 实测字节码）</h3>
 * <p>宿主的狙击枪这几件事走的是<b>自己的自定义包</b> {@link SniperShootPayload}
 * （开火在 {@code MouseHandler#onPress} 的回调里发、装弹在按键里发），而香草客户端的
 * "把手上的槽位告诉服务端"那一步只挂在 {@code MultiPlayerGameMode#ensureHasSentCarriedItem()} 上，
 * 由 <b>香草动作</b>（useItem / attack / interact …）或每刻的 {@code MultiPlayerGameMode#tick()}
 * 顺带触发 —— 自定义包<b>完全不走那条路</b>。</p>
 *
 * <p>于是"刚切到狙击枪就开火"这类操作里，自定义包可能<b>先于</b>槽位同步到达：
 * 服务端 {@code SniperShootPayload.Receiver} 第一句就是</p>
 * <pre>{@code
 * ItemStack mainHandStack = player.getMainHandItem();
 * if (!mainHandStack.is(TMMItems.SNIPER_RIFLE)) return;   // 静默丢弃
 * }</pre>
 * <p>整发子弹被悄悄吞掉，而客户端在发完包以后已经自己扣了子弹 + 挂了 80 tick 冷却
 * （{@code SniperRifleItem#shoot}）—— 玩家白亏一发还吃冷却，且没有任何提示。</p>
 *
 * <h3>修法</h3>
 * <p>在<b>包真正发出去之前</b>补一个 {@link ServerboundSetCarriedItemPacket}，
 * 把客户端此刻手上的槽位告诉服务端，于是这一发包一定按"玩家看到的那件武器"判定。
 * 挂钩点是 {@code ClientCommonPacketListenerImpl#send(Packet)}（所有客户端发包的必经之路），
 * 只对 {@link SniperShootPayload} 生效 —— 因为它是<b>唯一</b>会这么发动作的载荷，
 * 而且三条路径（开火 / 装弹 / 装卸倍镜）都从这里过，一处收口、也不依赖 mixin 的先后顺序。</p>
 *
 * <p>槽位没变时多发一个也是<b>无害</b>的：服务端 {@code handleSetCarriedItem} 只在槽位真的变了时才
 * 打断"正在使用"，其余就是一次赋值 + 重置闲置计时。</p>
 */
@Mixin(ClientCommonPacketListenerImpl.class)
public class SniperSlotSyncMixin {

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void mozzarella$syncSlotBeforeSniperAction(Packet<?> packet, CallbackInfo ci) {
        if (!(packet instanceof ServerboundCustomPayloadPacket custom)
                || !(custom.payload() instanceof SniperShootPayload sniper)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.getConnection() == null) {
            return;
        }
        int slot = mc.player.getInventory().selected;
        // 走同一个 send（这就是本注入的目标方法），把槽位排在狙击动作之前。
        // 这一发包不是自定义载荷，所以不会绕回本注入。
        mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
        MozzarellaMod.LOGGER.debug("[Sniper] synced hotbar slot {} before a sniper action", slot);
        // 狙击枪诊断：这一枪/这一次装弹真的发出去了（见 SniperDiag）
        com.mozzarella.client.SniperDiag.onPayload(sniper);
    }
}
