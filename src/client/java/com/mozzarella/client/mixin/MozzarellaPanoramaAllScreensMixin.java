package com.mozzarella.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.CubeMap;
import net.minecraft.client.renderer.PanoramaRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 第 236 项（用户 10/1）：让<b>所有</b>用默认全景背景的界面（单人游戏、多人游戏、设置、ModMenu…）
 * 都画我们自己的全景，而不是 SRE 那张 cube map。
 *
 * <h3>为什么原来只有标题屏被换掉</h3>
 * <p>宿主的 {@code io.wifi.mixins.client.PanoramaMixin} 在 {@code Screen.<clinit>} 的 TAIL 把全局静态字段
 * {@code Screen.PANORAMA} 换成 {@code new PanoramaRenderer(StarRailExpressTitleScreen.CUBE_MAP)}，
 * 于是<b>任何</b>用默认全景的界面都画 SRE 的 cube map；而我们的 {@code MozzarellaTitlePanoramaMixin}
 * 只钩了宿主标题屏自己那条 {@code renderPanorama} 覆写（{@code method_57728}），所以子界面照旧。</p>
 *
 * <h3>本 mixin 的做法</h3>
 * <p>在 {@code Screen#renderPanorama(GuiGraphics, float)}（运行时名 {@code method_57728}）的 <b>HEAD</b>
 * 上把我们自己的 {@link PanoramaRenderer} 幂等赋给那个静态字段；同时也在 {@code Screen.<clinit>} 的 TAIL
 * 先摆一次，让"还没画过任何全景"之前读该字段的代码也拿到我们的。</p>
 *
 * <p><b>为什么这样最稳</b>：</p>
 * <ul>
 *   <li>原版里 {@code Screen.PANORAMA} <b>只有 {@code Screen} 自己读</b>——就是 {@code renderPanorama} 里那一次
 *       （已用映射表 + 客户端 jar 逐个类的常量池核对：除 {@code Screen} 自身外没有别的原版类引用该字段）。
 *       于是在渲染前把字段换掉，等于"所有走标准背景路径的界面都换成我们的"。</li>
 *   <li><b>不依赖 mixin 优先级</b>：宿主的注入在 {@code <clinit>}，谁先谁后都无所谓——第一次画全景时我们再压一次，
 *       所以哪怕我们的 {@code <clinit>} 注入先跑、随后被宿主覆盖，渲染那一刻也会被本文的 HEAD 注入纠正。</li>
 *   <li>不删也不改 {@code MozzarellaTitlePanoramaMixin}：那条管的是宿主标题屏自己的覆写方法与"视频背景"分支。</li>
 *   <li>不碰加载界面（{@code SreLoadingBackgroundMixin} / {@code ...LegacyMixin} 保持原状）。</li>
 * </ul>
 */
@Mixin(Screen.class)
public abstract class MozzarellaPanoramaAllScreensMixin {

    /** 宿主的 {@code PanoramaMixin} 用同一套 {@code @Mutable @Final @Shadow} 写法改这个字段，已证明可行。 */
    @Mutable
    @Final
    @Shadow
    private static PanoramaRenderer PANORAMA;

    /** 我们自己的全景（延迟构造：别把纹理相关初始化塞进 {@code Screen.<clinit>}）。 */
    @Unique
    private static volatile PanoramaRenderer mozzarella$ownPanorama;

    @Unique
    private static PanoramaRenderer mozzarella$ownPanorama() {
        PanoramaRenderer renderer = mozzarella$ownPanorama;
        if (renderer == null) {
            renderer = new PanoramaRenderer(new CubeMap(ResourceLocation.fromNamespaceAndPath(
                    "mozzarella", "textures/gui/title/background/panorama")));
            mozzarella$ownPanorama = renderer;
        }
        return renderer;
    }

    /**
     * 标准背景路径：任何界面渲染默认全景时，先把全局字段切成我们的。
     *
     * <p>放在 HEAD（而不是重定向字段读取）是刻意的——换字段顺带也让"之后读这个字段的别的模组"看到我们的；
     * 赋值是幂等的（同一个实例），每帧一次比较的开销可以忽略。</p>
     */
    @Inject(method = "renderPanorama(Lnet/minecraft/client/gui/GuiGraphics;F)V", at = @At("HEAD"))
    private void mozzarella$useOwnPanoramaEverywhere(GuiGraphics graphics, float delta, CallbackInfo ci) {
        PanoramaRenderer own = mozzarella$ownPanorama();
        if (PANORAMA != own) {
            PANORAMA = own;
        }
    }

    /** 类初始化末尾先摆一次（与宿主的注入同点；顺序无所谓，渲染那一步会兜住）。 */
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void mozzarella$setOwnPanoramaAtClassInit(CallbackInfo ci) {
        PanoramaRenderer own = mozzarella$ownPanorama();
        if (PANORAMA != own) {
            PANORAMA = own;
        }
    }
}
