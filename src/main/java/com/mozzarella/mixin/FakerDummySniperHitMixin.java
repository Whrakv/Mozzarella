package com.mozzarella.mixin;

import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.role.FakerDummyManager;

import io.wifi.starrailexpress.network.original.SniperShootPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 狙击枪版的「假人挡枪」，与 {@link FakerDummyGunHitMixin} 同一套路数——
 * 狙击枪不发 {@code GunShootPayload} 而是自己那条 {@code SniperShootPayload}，
 * 少了这一条，别的枪都被假人挡住了，唯独狙还能隔着假人点死后面的人。
 *
 * <p>只管 {@code SHOOT} 那一档，装/卸瞄准镜和上膛不碰。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.SniperShootPayload$Receiver", remap = false)
public class FakerDummySniperHitMixin {

    /** 与宿主狙击枪的射线距离一致。 */
    @Unique
    private static final double SNIPER_RANGE = 200.0;

    @Inject(method = "receive(Lio/wifi/starrailexpress/network/original/SniperShootPayload;"
            + "Lnet/fabricmc/fabric/api/networking/v1/ServerPlayNetworking$Context;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$sniperBlockedByDummy(SniperShootPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        if (payload.action() != SniperShootPayload.Action.SHOOT) {
            return;
        }
        ServerPlayer player = context.player();
        Entity reported = player.serverLevel().getEntity(payload.targetOrShooterId());
        if (!(reported instanceof Player victim)) {
            return;
        }
        FakerDummyEntity blocker = FakerDummyManager.blockingDummy(player, victim, SNIPER_RANGE);
        if (blocker == null) {
            return;
        }
        blocker.markHit(player);
        mozzarella$redirectShot(context,
                new SniperShootPayload(payload.action(), blocker.getId(), payload.hitBlockPos()));
        ci.cancel();
    }

    /** 见 {@code FakerDummyGunHitMixin#mozzarella$redirectShot}：换个目标让宿主自己再收一次。 */
    @Unique
    @SuppressWarnings("unchecked")
    private void mozzarella$redirectShot(ServerPlayNetworking.Context context, SniperShootPayload payload) {
        ((ServerPlayNetworking.PlayPayloadHandler<SniperShootPayload>) (Object) this).receive(payload, context);
    }
}
