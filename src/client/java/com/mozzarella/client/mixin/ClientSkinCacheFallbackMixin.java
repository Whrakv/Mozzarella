package com.mozzarella.client.mixin;

import java.util.UUID;

import io.wifi.starrailexpress.client.util.ClientSkinCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 224 项（用户 10/1）：宿主 {@code ClientSkinCache.PLAYER_ENTRIES_CACHE} 只在收到
 * {@code ADD_PLAYER} 时写入，而且<b>跳过本机玩家</b>——于是"观察者正好是皮肤主人"时，
 * 按那个 UUID 永远查不到 {@code PlayerInfo}，宿主的尸体渲染器
 * （{@code PlayerBodyEntityRenderer#getTextureLocation}）就静默回落成尸体本人的原皮。
 * 用户看到的"两者都死后其中一具换回原皮"，根因就在这里（服务端每一处都写对了
 * {@code skinUuid}，客户端只是取不到那张皮）。
 *
 * <p>这里只补一条兜底：缓存没命中时改问玩家名单
 * （{@code ClientPacketListener#getPlayerInfo}，它连本机玩家也在内）。所有消费者
 * ——尸体渲染、玩偶、帽子、以及我们自己的 {@code SaekiMiriaSkinState}——一起被治好，
 * 不需要 accessor，也不必逐处改宿主渲染器。</p>
 */
@Mixin(ClientSkinCache.class)
public class ClientSkinCacheFallbackMixin {

    @Inject(method = "getCachedPlayerInfo", at = @At("RETURN"), cancellable = true)
    private static void mozzarella$fallbackToPlayerList(UUID uid, CallbackInfoReturnable<PlayerInfo> cir) {
        if (cir.getReturnValue() != null || uid == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // 没连服务器（主菜单 / 正在断开）时名单也是空的，直接放行，别抛异常。
        if (mc == null || mc.getConnection() == null) {
            return;
        }
        PlayerInfo info = mc.getConnection().getPlayerInfo(uid);
        if (info != null) {
            cir.setReturnValue(info);
        }
    }
}
