package com.mozzarella.client.mixin;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.client.InputHandler;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 把"手上不是狙击枪时按下的 R"清掉，别让它攒到下次切枪时才补出来。
 *
 * <p>宿主 {@code InputHandler#onClientTick} 里那段是这样的：</p>
 * <pre>{@code
 * if (client.player != null && client.player.getMainHandItem().is(TMMItems.SNIPER_RIFLE)) {
 *     ...
 *     if (sniperReloadKeybind.consumeClick()) { SniperRifleItem.tryReloadFromKeybind(client.player); }
 * } else {
 *     wasRightDown = false;      // ← 只是复位开镜状态，键根本没读
 * }
 * }</pre>
 *
 * <p>也就是说：手上不是狙击枪的时候按 R，宿主<b>既不读也不消费</b>这个键位，原版
 * {@code KeyMapping.clickCount} 就会一直攒着（{@code KeyMapping#consumeClick} 每次只减 1）。
 * 等玩家下一次把狙击枪拿到手上，那几拍会一个接一个地"补"出来——表现是<b>凭空装一次弹</b>，
 * 顺带给客户端挂上 5 秒的装弹冷却；而宿主的装弹音效本身是坏的
 * （{@code starrailexpress:item.sniper_rifle.reload} 的音频文件缺失，游戏只打印
 * "Unable to play empty soundEvent"），玩家听不到任何声音，只会觉得"切过来第一枪怎么打不出来"。</p>
 *
 * <p>修法：在这段逻辑跑完之后收尾——只要手上不是狙击枪，就把这个键位残留的点击全部吃掉。
 * 手上是狙击枪时不碰（那正是宿主自己要读的场合，包括"先按 R 再切枪"这种顺手操作：
 * 下一拍手上已经是狙击枪，宿主会正常装弹）。{@code InputHandler#onClientTick} 是私有的静态方法，
 * 只有 {@code InputHandler} 自己引用这个键位（宿主全仓仅 2 处：定义与那次 {@code consumeClick}），
 * 所以在这里清理不会影响任何别的功能。</p>
 */
@Mixin(value = InputHandler.class, remap = false)
public class SniperReloadKeyDrainMixin {

    /** 一次性日志：确认真的有残留点击被清掉（也用于确认钩子挂上了）。 */
    @Unique
    private static boolean mozzarella$reloadDrainLogged;

    @Inject(method = "onClientTick(Lnet/minecraft/client/Minecraft;)V", at = @At("RETURN"), remap = false)
    private static void mozzarella$drainStaleReloadClick(Minecraft client, CallbackInfo ci) {
        if (client == null || client.player == null) {
            return;
        }
        ItemStack mainHand = client.player.getMainHandItem();
        if (mainHand.is(TMMItems.SNIPER_RIFLE)) {
            return;
        }
        int drained = 0;
        while (InputHandler.sniperReloadKeybind.consumeClick()) {
            drained++;
        }
        if (drained > 0 && !mozzarella$reloadDrainLogged) {
            mozzarella$reloadDrainLogged = true;
            MozzarellaMod.LOGGER.info("[Sniper] 清掉了 {} 次「手上没枪时按的 R」残留，避免切枪后凭空的装弹冷却",
                    drained);
        }
    }
}
