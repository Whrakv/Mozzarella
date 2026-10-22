package com.mozzarella.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 主菜单（宿主标题界面）旋转背景换成 mozzarella 自带的全景。
 *
 * <h3>为什么直接改渲染而不是放资源包</h3>
 * <p>宿主的全景是 {@code StarRailExpressTitleScreen.CUBE_MAP =
 * new CubeMap(SRE.id("textures/gui/title/background/panorama"))}，而那 6 张贴图由资源 mod
 * {@code sre-lib} 提供。1.13.2.6 曾用"内置资源包覆盖同名贴图"的办法，实测<b>没有生效</b>
 * （覆盖能否成功牵扯到资源包栈里 mod 资源与内置包的相对顺序，并不可靠）。</p>
 *
 * <h3>做法：重定向宿主的全景绘制调用</h3>
 * <p>宿主 {@code renderPanorama}（运行时名称 {@code method_57728}）里只有一处画旋转背景：</p>
 * <pre>
 *   getstatic  PANORAMA : Lnet/minecraft/class_766;
 *   ...        width / height / panoramaFade / delta
 *   invokevirtual net/minecraft/class_766.method_3317:(Lnet/minecraft/class_332;IIFF)V
 * </pre>
 * <p>本 mixin 只把这<b>一条调用</b>重定向到 mozzarella 自己命名空间下的
 * {@code mozzarella:textures/gui/title/background/panorama}（本 mod 独有，没有任何竞争者），
 * 参数原样透传。这样与资源包顺序、与 {@code sre-lib} 是否存在都无关。</p>
 *
 * <p><b>保留宿主原本的全部逻辑</b>：宿主"等待继续"时的黑幕分支、以及宿主自己的帧序列视频背景
 * 优先分支（{@code disableTitleScreenVideoBackground} + {@code FrameAnimationRenderer.hasFrames()}）
 * 都在同一个方法里、都不经过这条调用，因此完全不受影响——本 mixin 只在宿主<b>本该画全景</b>时替换素材。</p>
 *
 * <h3>1.13.2.8 修复：为什么不再用 @Shadow</h3>
 * <p>1.13.2.7 用 {@code @Shadow protected int width/height} 加 {@code @Inject(HEAD, cancellable)}。
 * 但 4.4.0/4.4.4 的 {@code StarRailExpressTitleScreen} 自己<b>不声明</b> width/height（继承自
 * {@code class_437}），而 mixin 注解处理器会把这两个名字 remap 成立方体字段名
 * {@code field_22789/field_22790}，运行时在目标类里找不到 —— {@code @Shadow} 缺失属于 <b>APPLY
 * 阶段硬失败</b>，{@code require = 0} 也拦不住，于是整个 mixin 应用失败并刷满 ERROR 日志
 * （游戏仍能进，但替换永不生效）。</p>
 * <p>现在改法：<b>不引用宿主任何字段</b>，只重定向调用本身，所需参数由栈上原值透传。
 * 因此注入失败只会静默降级（{@code require = 0} 留下一条 WARN），绝不会再把客户端拖进
 * MixinApplyError。</p>
 */
@Mixin(targets = "net.exmo.sre.loading.StarRailExpressTitleScreen", remap = false)
public abstract class MozzarellaTitlePanoramaMixin {

    /** 延迟构造：避免把纹理相关初始化塞进宿主 {@code <clinit>}，首次渲染时才建（渲染线程）。 */
    @Unique
    private static volatile PanoramaRenderer mozzarella$ownPanorama;

    @Unique
    private static PanoramaRenderer mozzarella$getOwnPanorama() {
        PanoramaRenderer renderer = mozzarella$ownPanorama;
        if (renderer == null) {
            renderer = new PanoramaRenderer(new CubeMap(ResourceLocation.fromNamespaceAndPath(
                    "mozzarella", "textures/gui/title/background/panorama")));
            mozzarella$ownPanorama = renderer;
        }
        return renderer;
    }

    /**
     * 把宿主对 {@code PANORAMA.render(graphics, width, height, fade, delta)} 的调用整条换成我们的全景。
     *
     * @param hostPanorama 原被调用实例（宿主 PANORAMA），此处不使用
     */
    @Redirect(
            method = "method_57728(Lnet/minecraft/class_332;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/class_766;method_3317(Lnet/minecraft/class_332;IIFF)V"),
            require = 0)
    private void mozzarella$useOwnPanorama(PanoramaRenderer hostPanorama, GuiGraphics graphics,
                                           int width, int height, float fade, float delta) {
        mozzarella$getOwnPanorama().render(graphics, width, height, fade, delta);
    }
}
