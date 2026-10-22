package com.mozzarella.mixin;

import com.mozzarella.role.BadSoyokokodaLogic;
import com.mozzarella.role.BadSoyokokodaRole;

import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 凑so 开火 / 装填走自己那一套，见 {@link BadSoyokokodaLogic}（那里写了为什么要整段接管）。
 *
 * <p>只接管 {@code SHOOT} 与 {@code RELOAD} 两档；装 / 卸瞄准镜不碰，宿主那份就够用。</p>
 *
 * <p><b>优先级 1200</b> 是为了排在 {@link FakerDummySniperHitMixin}（默认 1000）后面：
 * 假人挡枪那条会把这一枪改派到假人身上再递归调一次 {@code receive}，
 * 递归进来时目标已经不是玩家了，我们这边照常扣弹、响枪、高亮——挨骗开的枪也是枪。
 * 要是我们排在前面先 cancel 了，假人就挡不住狙了。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.SniperShootPayload$Receiver",
        remap = false, priority = 1200)
public class BadSoyokokodaSniperMixin {

    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/SniperShootPayload;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$badSoyokokodaSniper(SniperShootPayload payload,
            ServerPlayNetworking.Context context, CallbackInfo ci) {
        ServerPlayer player = context.player();
        // 狙击枪诊断（配置 sniperDiagnostics）：先记"服务端到底收到了什么"——包括
        // 「收到了但手上不是狙击枪」这种（上一轮修的就是这一类：服务端槽位还没跟上）。
        // 客户端那边记的是"发出去"，对应关系见 client/SniperDiag 与 tools/sniper_diag_report.py。
        if (com.mozzarella.config.MozzarellaConfig.get().sniperDiagnostics) {
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "[SniperDiag] SRV recv action={} slot={} mainHand={} spectator={} ammo={}",
                    payload.action(),
                    player.getInventory().selected + 1,
                    player.getMainHandItem().getItem(),
                    player.isSpectator(),
                    io.wifi.starrailexpress.content.item.SniperRifleItem
                            .getAmmoCount(player.getMainHandItem()));
        }
        if (player.isSpectator() || !player.getMainHandItem().is(TMMItems.SNIPER_RIFLE)) {
            return;
        }
        // Bug 修复 66：亡命凑so（loose_soyokokoda）也要接管——它的 identifier 与凑so 不同，
        // 只查 isBadSoyokokoda 会漏掉，让宿主原版的开火/装填冷却（6 秒装填 / 5 秒射击）照常生效。
        if (!BadSoyokokodaRole.isBadSoyokokoda(player)
                && !com.mozzarella.role.LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            return;
        }
        boolean handled = switch (payload.action()) {
            case SHOOT -> BadSoyokokodaLogic.handleShoot(player, payload);
            case RELOAD -> BadSoyokokodaLogic.handleReload(player);
            default -> false;
        };
        if (handled) {
            ci.cancel();
        }
    }
}
