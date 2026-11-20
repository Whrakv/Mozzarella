package com.mozzarella.client.mixin;

import com.mozzarella.client.ema.EmaClientState;
import com.mozzarella.role.SakurabaEmaRole;

import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 【被动·自认平凡】：宿主的<b>点名工具</b>绕过了 {@code SRERole#getDisplayName}。
 *
 * <p>开局"欢迎登车 XXX"横幅和职业图鉴左侧列表都走
 * {@code RoleUtils.getRoleName*(...)}（按<b>职业 id</b> 查表，不经过职业对象），
 * 所以之前挂 {@code getDisplayName} 完全拦不到。这里把这四个静态方法一并拦截。</p>
 */
@Mixin(value = org.agmas.noellesroles.utils.RoleUtils.class, remap = false)
public class EmaRoleNameMixin {

    @Inject(method = "getRoleName(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/network/chat/MutableComponent;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$nameById(ResourceLocation id, CallbackInfoReturnable<MutableComponent> cir) {
        if (hidden(id)) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    @Inject(method = "getRoleName(Lio/wifi/starrailexpress/api/SRERole;)Lnet/minecraft/network/chat/MutableComponent;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$nameByRole(SRERole role, CallbackInfoReturnable<MutableComponent> cir) {
        if (hidden(role == null ? null : role.identifier())) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    @Inject(method = "getRoleNameWithColor(Lnet/minecraft/resources/ResourceLocation;)Lnet/minecraft/network/chat/Component;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$coloredById(ResourceLocation id, CallbackInfoReturnable<Component> cir) {
        if (hidden(id)) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    @Inject(method = "getRoleNameWithColor(Lio/wifi/starrailexpress/api/SRERole;)Lnet/minecraft/network/chat/Component;",
            at = @At("RETURN"), cancellable = true, remap = false)
    private static void mozzarella$coloredByRole(SRERole role, CallbackInfoReturnable<Component> cir) {
        if (hidden(role == null ? null : role.identifier())) {
            cir.setReturnValue(Component.translatable("announcement.star.role.civilian"));
        }
    }

    /** 只有"本地玩家就是还没觉醒的艾玛"时替换。 */
    private static boolean hidden(ResourceLocation id) {
        if (id == null || !SakurabaEmaRole.ID.equals(id)) {
            return false;
        }
        if (EmaClientState.active()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && SakurabaEmaRole.isEma(mc.player);
    }
}
