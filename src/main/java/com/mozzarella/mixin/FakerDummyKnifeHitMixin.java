package com.mozzarella.mixin;

import com.mozzarella.entity.FakerDummyEntity;

import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.original.KnifeStabPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 捅到【假玩家】时的服务端处理。
 *
 * <p>这里<b>故意不 cancel</b>：宿主的处理器往下走会先试着把目标当成玩家、再当成傀儡本体，
 * 两个都不是就 {@code if (target == null) return;} 干净地退出去。
 * 于是"不计击杀、不触发误杀惩罚、不扣刀耐久、不进刀冷却"全部自动成立——
 * 那条裁定不需要我们拦任何东西，只需要什么都别让它做。</p>
 *
 * <p>代价是捅刀的音效和挥手动作也一起没了，所以在这里自己补上。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.network.original.KnifeStabPayload$Receiver", remap = false)
public class FakerDummyKnifeHitMixin {

    @Inject(method = "receive", at = @At("HEAD"), remap = false)
    private void mozzarella$stabFakerDummy(KnifeStabPayload payload, ServerPlayNetworking.Context context,
            CallbackInfo ci) {
        ServerPlayer player = context.player();
        Entity target = player.serverLevel().getEntity(payload.target());
        if (!(target instanceof FakerDummyEntity dummy) || dummy.distanceTo(player) > 4.0) {
            return;
        }
        // 音效与挥手不看 markHit 的返回值：客户端那条 FakerDummyHitPayload 一般会<b>先</b>到
        // （它是在 getKnifeTarget 里就发的，比宿主的 KnifeStabPayload 早一步），
        // 这里再调 markHit 就是幂等的 false——若把反馈挂在它上面，捅刀反倒没声了。
        dummy.markHit(player);
        dummy.level().playSound(null, dummy.blockPosition(), TMMSounds.ITEM_KNIFE_STAB,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        player.swing(InteractionHand.MAIN_HAND);
    }
}
