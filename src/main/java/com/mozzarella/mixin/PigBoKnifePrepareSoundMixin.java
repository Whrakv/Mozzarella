package com.mozzarella.mixin;

import com.mozzarella.item.EarthWhipItem;
import com.mozzarella.role.PigBoAttack;
import io.wifi.starrailexpress.content.item.KnifeItem;
import net.minecraft.sounds.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** 直接替换宿主 KnifeItem.use 中的准备音，客户端本地和服务端广播都走同一调用点。 */
@Mixin(value = KnifeItem.class, remap = false)
public class PigBoKnifePrepareSoundMixin {
    @ModifyArg(method = "use", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/player/Player;playSound(Lnet/minecraft/sounds/SoundEvent;FF)V",
            remap = true), index = 0, remap = false)
    private SoundEvent mozzarella$whipTension(SoundEvent original) {
        return (Object) this instanceof EarthWhipItem ? PigBoAttack.WHIP_WINDUP : original;
    }
}
