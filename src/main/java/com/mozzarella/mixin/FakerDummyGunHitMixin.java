package com.mozzarella.mixin;

import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.role.FakerDummyManager;

import io.wifi.starrailexpress.network.original.GunShootPayload;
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
 * 开枪打到【假玩家】时的服务端处理。
 *
 * <p>打<b>在</b>假人身上时<b>不 cancel</b>：宿主处理器的分支链里没有一条认得假人
 * （它要的是 {@code target instanceof ServerPlayer}），会一路落到末尾的"播枪声 + 枪口火焰"——
 * 这正是我们要的：枪响了、弹也算打出去了，但没有任何人死，警长也不会因误杀掉枪。</p>
 *
 * <p>命中判定走三条路，任一成立即可：</p>
 * <ol>
 *   <li>客户端算出的目标就是假人（靠我方给枪的射线加白名单）；</li>
 *   <li>客户端报的目标是<b>真玩家</b>，但假人正横在两人中间——<b>假人挡枪</b>，见下；</li>
 *   <li>客户端报的目标什么也不是（含打空的 {@code -1}）时，服务端自己再射一条线找假人。</li>
 * </ol>
 *
 * <p>第二条是 1.9.12.0 补的，也是整条链上唯一<b>权威</b>的一段。原先只有第一、三条：
 * 前者整个吊在一条客户端 mixin 上，一旦失效就是静默失灵；后者又特意给真玩家让路
 * （"客户端说打中了真人 → 那是真的击杀，别抢"），于是假人挡在前面时子弹照样穿过去把人打死。
 * 现在改成服务端自己量一遍距离：假人比那个人近，这一枪就是假人的。</p>
 *
 * <p>挡下来之后不能简单 {@code ci.cancel()}——那样这一枪等于没开：没枪声、不耗弹、不进冷却，
 * 比"子弹穿过去"还容易被看出来。做法是把目标换成假人，再让宿主自己把 {@code receive}
 * 从头走一遍：该响的响、该扣的扣，只是它拿到的目标不是人，于是谁也不会死。
 * 重进来的那一趟走的是第一条路，不会再改投，所以递归只有一层。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.GunShootPayload$Receiver", remap = false)
public class FakerDummyGunHitMixin {

    /** 与宿主枪的射线距离一致。 */
    @Unique
    private static final double GUN_RANGE = 20.0;

    @Inject(method = "receive", at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$shootFakerDummy(GunShootPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        ServerPlayer player = context.player();
        Entity reported = player.serverLevel().getEntity(payload.target());

        if (reported instanceof FakerDummyEntity dummy) {
            if (dummy.distanceTo(player) <= GUN_RANGE) {
                dummy.markHit(player);
            }
            return;
        }

        if (reported instanceof Player victim) {
            FakerDummyEntity blocker = FakerDummyManager.blockingDummy(player, victim, GUN_RANGE);
            if (blocker == null) {
                // 中间没人挡 → 这是一次货真价实的击杀，别抢
                return;
            }
            // markHit 是幂等的：改投之后重进来的那一趟还会再调一次，第二次自动作废
            blocker.markHit(player);
            mozzarella$redirectShot(context, new GunShootPayload(blocker.getId()));
            ci.cancel();
            return;
        }

        FakerDummyEntity dummy = FakerDummyManager.raycastDummy(player, GUN_RANGE);
        if (dummy != null) {
            dummy.markHit(player);
        }
    }

    /**
     * 把这一枪改投到假人身上：直接拿宿主自己的处理器再收一次包。
     *
     * <p>{@code this} 在运行期就是宿主那个 {@code Receiver}，它实现了 Fabric 的
     * {@code PlayPayloadHandler}，所以从接口那头调回去即可，不必去碰它的具体类型。</p>
     */
    @Unique
    @SuppressWarnings("unchecked")
    private void mozzarella$redirectShot(ServerPlayNetworking.Context context, GunShootPayload payload) {
        ((ServerPlayNetworking.PlayPayloadHandler<GunShootPayload>) (Object) this).receive(payload, context);
    }
}
