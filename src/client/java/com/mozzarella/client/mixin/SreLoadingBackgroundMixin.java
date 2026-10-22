package com.mozzarella.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 把 SRE 加载界面（星轨进度条那个资源加载覆盖层）的<strong>回退背景图</strong>换成 mod 自带的整图。
 *
 * <p>原本 SRE 用 {@code starrailexpress:background.png}，但那张贴图绑定的是 {@code ConfigTexture}——
 * 从磁盘 {@code config/sre/background.png} 读、不走资源包，所以光把图打进 jar 无效。这里改在渲染时
 * 直接把那次 {@code GuiGraphics.blit} 的贴图重定向到 {@code mozzarella:textures/gui/loading_background.png}，
 * 从而让所有装本 mod 的人都看到自带的加载背景（无需往配置目录放文件）。</p>
 *
 * <p><b>1.13.1.2 适配新宿主（修复启动崩溃）：</b>宿主 4.4.0 起把加载页背景绘制从
 * {@code StarRailLoadingOverlay#render} 挪进了 {@code SreUiStyle#renderLoadingBackdrop}
 * （覆盖层的 render 现在只调用后者）。旧的 {@code @Redirect} 因此扫描到 0 个目标，
 * 触发 {@code InjectionError} → <b>游戏启动即崩</b>。现在改注新位置，并把 {@code require} 设为 0：
 * 若将来宿主再挪位置 / 改签名，本 mixin 只是不生效（背景回退成宿主原图），
 * <b>不会再把客户端崩在启动阶段</b>。旧宿主（blit 仍在 Overlay 里）由
 * {@link SreLoadingBackgroundLegacyMixin} 兜住，两条都容错。</p>
 */
@Mixin(targets = "net.exmo.sre.loading.SreUiStyle")
public class SreLoadingBackgroundMixin {

    @Unique
    private static final ResourceLocation MOZZARELLA_LOADING_BG =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/gui/loading_background.png");

    @Redirect(
            method = "renderLoadingBackdrop(Lnet/minecraft/client/gui/GuiGraphics;IIFF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"),
            require = 0)
    private static void mozzarella$redirectLoadingBackground(GuiGraphics graphics, ResourceLocation original,
            int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        // 沿用原本的整屏拉伸参数，只替换贴图。
        // 注意：目标 SreUiStyle#renderLoadingBackdrop 是 <b>static</b> 方法，
        // mixin 要求回调也必须是 static（非静态回调注入静态方法会抛
        // InvalidInjectionException，1.13.1.4 修的正是这个）。
        graphics.blit(MOZZARELLA_LOADING_BG, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
