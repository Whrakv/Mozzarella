package com.mozzarella.client.mixin;

import java.util.UUID;

import com.mozzarella.client.PigBoClientState;
import com.mozzarella.client.SaekiMiriaSkinState;

import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.client.render.entity.PlayerBodyEntityRenderer;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 261 项（用户 10/2）：<b>伪装的尸体也要跟着"这个人此刻顶着的脸"</b>。
 *
 * <p>真的尸体有服务端那条路：{@code SaekiMiriaSwap#alignCorpseSkin} 在死亡定格时把
 * {@code PlayerBodyEntityComponent#skinUuid} 对齐到"他顶着的那位"，渲染器就按那个 UUID 取皮。
 * 伪装尸体没有这条路，而它们恰恰是用户点名要看的两类：</p>
 * <ul>
 *   <li><b>亡语杀手</b>那具：宿主 {@code InsaneKillerRenderMixin} 在<b>客户端</b>临时造一具
 *       {@code PlayerBodyEntity}（{@code playerUuid} = 本人、{@code isFakeBody = true}、
 *       {@code skinUuid} 为 null），服务端根本不知道它存在；</li>
 *   <li><b>葬仪</b>造的那具：服务端建的，但宿主只写了 {@code isFakeBody = true}，
 *       {@code skinUuid} 一样留空。</li>
 * </ul>
 *
 * <p>于是两者的贴图都只按主人的 UUID 去查<b>原皮</b>——本人被【魔法·互换】换了脸之后，
 * 他的假尸体却还是原来那张脸。这里补一条：<b>只对"伪装尸体 + 没有显式 skinUuid"</b>
 * 生效，把主人的 UUID 换成"他此刻顶着的脸"再取皮（{@link SaekiMiriaSkinState#skinOfFaceOf}）。</p>
 *
 * <p>为什么<b>不</b>对全部尸体生效：{@code skinUuid == null} 的真尸体里还包括那些<b>旧尸</b>
 * ——【未完成的心愿】默认口径故意把上一轮那具留下（{@code SaekiMiriaWish#perform} 里只有
 * "保留原身份"档才 discard），而米莉亚倒下前顶的正是那具主人的脸，旧尸体保持原皮才和
 * 现场对得上（用户第 160 项的口径："看起来正是一次互换"）。伪装尸体没有这个包袱：
 * 它本来就是"此刻这个人的样子"。</p>
 */
@Mixin(PlayerBodyEntityRenderer.class)
public class MiriaCorpseSkinMixin {

    @Inject(method = "getTextureLocation(Lio/wifi/starrailexpress/content/entity/PlayerBodyEntity;)Lnet/minecraft/resources/ResourceLocation;",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$swappedFakeBodySkin(PlayerBodyEntity body,
            CallbackInfoReturnable<ResourceLocation> cir) {
        if (body == null || body.isRemoved()) {
            return;
        }
        PlayerBodyEntityComponent comp = body.getComponent();
        // 只有"伪装尸体"这一档：真尸体的皮由服务端写 skinUuid（或不写，见类注释）。
        if (comp == null || !comp.isFakeBody) {
            return;
        }
        // 服务端 / 宿主已经指定了这张皮（葬仪之外还有别的职业会写）——不抢。
        if (comp.getSkinUuid() != null) {
            return;
        }
        UUID owner = body.getPlayerUuid();
        if (owner == null) {
            return;
        }
        // 猪博转化那条有自己的贴图表（并且它也是 HEAD 注入），转化优先。
        if (PigBoClientState.convertedTexture(owner) != null) {
            return;
        }
        PlayerSkin skin = SaekiMiriaSkinState.skinOfFaceOf(owner);
        if (skin != null && skin.texture() != null) {
            cir.setReturnValue(skin.texture());
        }
    }
}
