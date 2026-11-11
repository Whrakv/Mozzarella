package com.mozzarella.client.mixin;

import com.mozzarella.client.JudasSkin;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.4.0：噬影者手持【暗仪刺刀】时换成「里犹大」皮肤。
 *
 * <p>照 {@code RienSkinMixin} 的现成范式：在 {@code AbstractClientPlayer#getSkin} 的 HEAD 直接换返回值，
 * 身体、手臂、第三人称全部一起换（皮肤是整具模型的贴图来源）。</p>
 *
 * <p><b>优先级 1500</b>：宿主/本仓库已有的换皮按这个顺序叠——
 * {@code PigBoSkinMixin}(2000，被转化者) &gt; 本类(1500) &gt; {@code RienSkinMixin}/{@code FakerSkinSwapMixin}(默认 1000)。
 * 一个人不可能同时是被转化者与噬影者，所以实际不会打架，优先级只是把"谁说了算"写死。</p>
 */
@Mixin(value = AbstractClientPlayer.class, priority = 1500)
public abstract class JudasSkinMixin {

    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$judasSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        PlayerSkin skin = JudasSkin.skinFor((AbstractClientPlayer) (Object) this);
        if (skin != null) {
            cir.setReturnValue(skin);
        }
    }
}
