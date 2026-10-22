package com.mozzarella.client.mixin;

import com.mozzarella.role.ViletaRole;

import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 维蕾塔能看见设陷师的泥沼陷阱（用户口径："能够看见陷阱与下毒痕迹"，
 * 且效果与宿主里看得见这些的职业一致）。
 *
 * <p>宿主原实现是"只有设陷者本人可见"：{@code MudTrapEntity#isVisibleTo(Player)} 只认所有者，
 * 客户端渲染器 {@code MudTrapEntityRenderer#render} 开头又用它早退一次。这里把判据扩成
 * "所有者<b>或</b>维蕾塔"——宿主的 {@code isInvisibleTo} 就是 {@code !isVisibleTo}，
 * 所以这一个返回值同时决定"渲染器画不画"与"实体同步给谁"。</p>
 *
 * <p>纯客户端（判据读 {@code SREClient.gameComponent} 里同步过来的职业），不发包、不加按键。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.content.entity.MudTrapEntity", remap = false)
public abstract class ViletaMudTrapVisionMixin {

    @Inject(method = "isVisibleTo", at = @At("HEAD"), cancellable = true, require = 0)
    private void mozzarella$viletaSeesMudTrap(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && isLocalVileta(player)) {
            cir.setReturnValue(true);
        }
    }

    /** 本地玩家是不是维蕾塔本人（同一台客户端才需要渲染别人的陷阱）。 */
    private static boolean isLocalVileta(Player player) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.player != player || SREClient.gameComponent == null) {
            return false;
        }
        var role = SREClient.gameComponent.getRole(client.player);
        return role != null && ViletaRole.ID.equals(role.identifier());
    }
}
