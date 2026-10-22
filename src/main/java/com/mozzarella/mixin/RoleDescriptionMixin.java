package com.mozzarella.mixin;

import com.mozzarella.config.ConfigText;

import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 职业介绍里的数字跟着配置走：把 <code>${配置项名}</code> 换成当前值。见 {@link ConfigText}。
 *
 * <p><b>为什么挂在这里而不是各个职业里各写一遍</b>：{@code getDescription} /
 * {@code getSimpleDescription} 是 {@code SRERole} 上的普通方法，我方十几个职业逐个覆写也行，
 * 但那是十几处一模一样的样板，而且以后新加职业容易忘。挂一条就全包了，还顺带管住了
 * 修饰符 / 资源包覆写里可能出现的 token。</p>
 *
 * <p>宿主自己的职业不受影响：它们的 lang 里没有 <code>${…}</code>，
 * {@code hasTokens} 那一句直接就返回了，连正则都不会跑。</p>
 *
 * <p>返回的是 {@link Component#literal} 而不是可翻译文本——数字已经在这一刻填进去了，
 * 再留成可翻译的反而会在别处被重新解析成没填过的原文。介绍界面本来就是把它
 * {@code getString()} 出来按行切的，换成 literal 不影响排版。</p>
 */
@Mixin(value = SRERole.class, remap = false)
public class RoleDescriptionMixin {

    @Inject(method = "getDescription", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$fillDescription(CallbackInfoReturnable<Component> cir) {
        mozzarella$fill(cir);
    }

    @Inject(method = "getSimpleDescription", at = @At("RETURN"), cancellable = true, remap = false)
    private void mozzarella$fillSimpleDescription(CallbackInfoReturnable<Component> cir) {
        mozzarella$fill(cir);
    }

    private static void mozzarella$fill(CallbackInfoReturnable<Component> cir) {
        Component original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        String text = original.getString();
        if (!ConfigText.hasTokens(text)) {
            return;
        }
        cir.setReturnValue(Component.literal(ConfigText.fill(text)));
    }
}
