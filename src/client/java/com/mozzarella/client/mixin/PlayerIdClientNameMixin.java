package com.mozzarella.client.mixin;

import com.mozzarella.client.PlayerIdClientCache;
import com.mozzarella.id.PlayerIdAppearance;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ID 外观：<b>客户端</b>显示名。头顶名牌就是客户端拿显示名本地渲染的，所以这一条负责名牌。
 *
 * <p>样式来自 {@link PlayerIdClientCache}（服务端 {@code PlayerIdSyncPayload} 全量同步）；
 * 第 217 项（用户 10/1）起，服务端那条只负责<b>聊天栏发送者</b>（{@code PlayerIdChatSenderMixin}），
 * Tab / 记分板 / 准星各有自己的客户端注入，五处互不叠加。</p>
 *
 * <p>与宿主同理：{@code Player#getDisplayName} 的 HEAD + 高优先级，先读已有返回值再往外包一层。</p>
 */
@Mixin(value = Player.class, priority = 1500)
public class PlayerIdClientNameMixin {

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void mozzarella$decorateId(CallbackInfoReturnable<Component> cir) {
        Player self = (Player) (Object) this;
        PlayerIdAppearance.IdStyle style = PlayerIdClientCache.of(self.getUUID());
        if (style == null) {
            return;   // 没记录才放行；有记录就整行按我们的样式来（哪怕前缀后缀是空的）
        }
        Component base = cir.getReturnValue();
        if (base == null) {
            base = Component.literal(self.getName().getString());
        }
        // 第 249 项：前缀/后缀是原版组件 JSON，样式覆盖统一在 decorate 里处理
        cir.setReturnValue(PlayerIdAppearance.decorate(base, style));
    }
}
