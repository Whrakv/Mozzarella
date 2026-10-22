package com.mozzarella.client.render;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.client.model.WormModel;
import com.mozzarella.entity.WormEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * 【蛆】的渲染器。彩虹蛆与 Bug蛆只差一张贴图，所以同一个类注册两次、构造时把材质传进来。
 *
 * <p>头上那颗玩家脑袋交给原版 {@code CustomHeadLayer}——实体头部装备栏里放的就是一个真的
 * 玩家头颅物品（见 {@link WormEntity#setHeadOwner}），皮肤解析、离线回退全是原版的事。</p>
 *
 * <p><b>不要照抄原作那三个数</b>（{@code 0.25 / 0.157 / 1.0}）：26.2 里它们是
 * {@code CustomHeadLayer.Transforms} 的偏移/缩放语义，而 1.21.1 的三参构造是
 * <b>{@code scaleX / scaleY / scaleZ}</b>——照抄的结果是脑袋被压成 25%×15.7% 的薄片。
 * 更糟的是 1.21.1 的 {@code render} 里 {@code scale(...)} 排在
 * {@code getHead().translateAndRotate(...)} <b>之前</b>，连头部骨骼的位移一起缩了，
 * 于是脑袋还飘到了离身体一米开外。所以这里用不带缩放的三参构造（等于 1/1/1）。</p>
 */
public class WormRenderer extends MobRenderer<WormEntity, WormModel> {

    public static final ResourceLocation RAINBOW_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "textures/entity/worm/rainbow_worm.png");
    public static final ResourceLocation BUG_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "textures/entity/worm/bug_worm.png");

    private final ResourceLocation texture;

    public WormRenderer(EntityRendererProvider.Context ctx, ResourceLocation texture) {
        super(ctx, new WormModel(ctx.bakeLayer(WormModel.LAYER)), 0.3F);
        this.texture = texture;
        this.addLayer(new CustomHeadLayer<>(this, ctx.getModelSet(), ctx.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(WormEntity entity) {
        return this.texture;
    }
}
