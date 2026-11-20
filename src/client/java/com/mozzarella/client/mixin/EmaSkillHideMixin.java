package com.mozzarella.client.mixin;

import java.util.List;

import com.mozzarella.client.ema.EmaClientState;
import com.mozzarella.role.SakurabaEmaRole;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【被动·自认平凡】的另一半：觉醒前技能栏里不该有「体力汲取」。
 *
 * <p>服务端那边技能是注册好的（不注册就没法在觉醒后立刻可用），所以这里只把<b>本地玩家</b>
 * 看到的那份列表清空；服务端处理按键时仍会拒绝（{@code EmaRuntime} 里 {@code revealed=false}）。</p>
 */
@Mixin(value = RoleSkill.class, remap = false)
public class EmaSkillHideMixin {

    @Inject(method = "getDefinitions(Lio/wifi/starrailexpress/api/SRERole;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$hideByRole(SRERole role,
            CallbackInfoReturnable<List<RoleSkill.Definition>> cir) {
        if (shouldHide() && SakurabaEmaRole.isEma(role)) {
            cir.setReturnValue(List.of());
        }
    }

    @Inject(method = "getDefinitions(Lnet/minecraft/resources/ResourceLocation;)Ljava/util/List;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$hideById(ResourceLocation id,
            CallbackInfoReturnable<List<RoleSkill.Definition>> cir) {
        if (shouldHide() && SakurabaEmaRole.ID.equals(id)) {
            cir.setReturnValue(List.of());
        }
    }

    private static boolean shouldHide() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !EmaClientState.active() && SakurabaEmaRole.isEma(mc.player);
    }
}
