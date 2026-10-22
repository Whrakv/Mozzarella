package com.mozzarella.client.mixin;

import com.mozzarella.role.ViletaRole;

import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 维蕾塔能看见设陷师的<b>绊线陷阱激光</b>。
 *
 * <p>宿主原实现：{@code TripwireTrapEntityRenderer#canSeeLaser()} 只放行"杀手阵营或偏狼中立"
 * （{@code role.canUseKiller() || role.isNeutralForKiller()}），墙面锚点那个小方片才是所有人可见。
 * 这里把判据补上维蕾塔，让她看到的与设陷者自己看到的一致（同样的橙色激光、同样的几何）。</p>
 *
 * <p>纯客户端：判据读 {@code SREClient.gameComponent} 里已同步的职业，不发包、不加按键。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.renderer.TripwireTrapEntityRenderer", remap = false)
public abstract class ViletaTripwireVisionMixin {

    @Inject(method = "canSeeLaser", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$viletaSeesTripwire(CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || SREClient.gameComponent == null) {
            return;
        }
        var role = SREClient.gameComponent.getRole(client.player);
        if (role != null && ViletaRole.ID.equals(role.identifier())) {
            cir.setReturnValue(true);
        }
    }
}
