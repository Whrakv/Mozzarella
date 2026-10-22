package com.mozzarella.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 旧宿主（4.3.6 / 早期 4.4.0）版本的加载背景替换：那时 {@code StarRailLoadingOverlay#render}
 * 自己直接 {@code blit} 背景图。新宿主（4.4.0 正式版起）已把这段挪进
 * {@code SreUiStyle#renderLoadingBackdrop}，由 {@link SreLoadingBackgroundMixin} 负责。
 *
 * <p>两条都写 {@code require = 0}：命中哪条用哪条，都不命中（宿主又改结构）时<b>只是不替换背景，
 * 绝不因 mixin 注入失败而崩启动</b>——这正是 1.13.1.2 修复的那次崩溃的教训。</p>
 */
@Mixin(targets = "net.exmo.sre.loading.StarRailLoadingOverlay")
public class SreLoadingBackgroundLegacyMixin {

    @Unique
    private static final ResourceLocation MOZZARELLA_LOADING_BG_LEGACY =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "textures/gui/loading_background.png");

    @Redirect(
            method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;blit(Lnet/minecraft/resources/ResourceLocation;IIFFIIII)V"),
            require = 0)
    private void mozzarella$redirectLoadingBackgroundLegacy(GuiGraphics graphics, ResourceLocation original,
            int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        graphics.blit(MOZZARELLA_LOADING_BG_LEGACY, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
