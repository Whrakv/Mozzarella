package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.entity.FakerDummyEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * 假玩家挨打之后脸上那张【嗤笑面具】。
 *
 * <p>1.8.0.1 起直接挂在 {@link FakerDummyRenderer} 上——上一版因为假人是委托给玩家渲染器画的，
 * 只能给所有 {@code PlayerRenderer} 挂一层、再靠一个静态开关判断"现在画的是不是假人"，
 * 绕得毫无必要。现在假人有自己的渲染器，这层就是它自己的东西，真玩家碰都碰不到。</p>
 *
 * <p>面片绘制复用【卫！】那套（{@link WeiMaskRender#renderOnFace}，照搬宿主
 * {@code EmojiHelmetRenderer}），贴图换成小丑脸。1.9.6.0 起共四张，挨打时等概率抽一张。
 * 面片是<b>正方形</b>且 UV 铺满整图，所以贴图必须是正方形，否则会被拉扁——
 * 新素材都补了透明边框做成 256×256。</p>
 */
public class FakerMaskLayer extends RenderLayer<FakerDummyEntity, PlayerModel<FakerDummyEntity>> {

    /**
     * 四张嗤笑面具，挨打时由服务端等概率抽一张（见 {@code FakerDummyEntity#markHit}）。
     * 随机<b>不能</b>放在这里摇——这个 render 每帧都在跑，摇一次就换一次脸。
     */
    private static final ResourceLocation[] SNEER_MASKS = new ResourceLocation[FakerDummyEntity.MASK_COUNT];
    static {
        for (int i = 0; i < SNEER_MASKS.length; i++) {
            SNEER_MASKS[i] = ResourceLocation.fromNamespaceAndPath(
                    MozzarellaMod.MOD_ID, "textures/entity/faker/sneer_mask_" + (i + 1) + ".png");
        }
    }

    public FakerMaskLayer(RenderLayerParent<FakerDummyEntity, PlayerModel<FakerDummyEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int light,
            FakerDummyEntity entity, float limbSwing, float limbSwingAmount, float partialTick,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (!entity.isMasked()) {
            return;
        }
        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        WeiMaskRender.renderOnFace(SNEER_MASKS[entity.getMaskVariant()], poseStack, bufferSource);
        poseStack.popPose();
    }
}
