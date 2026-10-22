package com.mozzarella.client.model;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.entity.WormEntity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 【蛆】的模型：一个脑袋 + 四节身子，走路时整条身子像波浪一样扭。
 *
 * <p>照搬《细雨无声定格》的 {@code RainbowWormModel}，只把 26.2 的 render-state 写法翻回
 * 1.21.1：{@code EntityModel<T extends Entity>} 要自己实现 {@code renderToBuffer}，
 * {@code setupAnim} 也回到"直接吃实体 + 六个动画参数"的旧签名。</p>
 *
 * <p>几何原样保留：所有体节的底面都坐在模型 Y=24（即脚底），脑袋在 -Z 方向（实体正面），
 * 体节之间零间隙，整条虫以实体坐标居中——所以碰撞箱正好在身子中间。</p>
 */
public class WormModel extends EntityModel<WormEntity> implements HeadedModel {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "worm"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart[] body;

    public WormModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.body = new ModelPart[] {
                root.getChild("body0"),
                root.getChild("body1"),
                root.getChild("body2"),
                root.getChild("body3")
        };
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild("head",
                CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-4.0F, -2.5F, -1.5F, 8, 5, 3),
                PartPose.offset(0.0F, 21.5F, -6.0F));
        root.addOrReplaceChild("body0",
                CubeListBuilder.create().texOffs(0, 10)
                        .addBox(-4.0F, -6.0F, -1.5F, 8, 6, 3),
                PartPose.offset(0.0F, 24.0F, -3.0F));
        root.addOrReplaceChild("body1",
                CubeListBuilder.create().texOffs(0, 21)
                        .addBox(-4.5F, -7.0F, -1.5F, 9, 7, 3),
                PartPose.offset(0.0F, 24.0F, 0.0F));
        root.addOrReplaceChild("body2",
                CubeListBuilder.create().texOffs(0, 33)
                        .addBox(-4.0F, -6.0F, -1.5F, 8, 6, 3),
                PartPose.offset(0.0F, 24.0F, 3.0F));
        root.addOrReplaceChild("body3",
                CubeListBuilder.create().texOffs(0, 44)
                        .addBox(-3.5F, -5.0F, -1.5F, 7, 5, 3),
                PartPose.offset(0.0F, 24.0F, 6.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(WormEntity entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch) {
        float phase = limbSwing * 0.6F;
        float amount = Mth.clamp(limbSwingAmount, 0.0F, 1.0F);

        // 行波：每节比前一节晚 0.9 弧度，绕各自贴地的底面转，脑袋保持水平——
        // 不然戴在头上的玩家头颅会跟着一起甩。
        for (int i = 0; i < this.body.length; i++) {
            ModelPart segment = this.body[i];
            float f = phase + i * 0.9F;
            segment.yRot = Mth.sin(f) * amount * 0.45F;
            segment.xRot = Mth.sin(f + Mth.HALF_PI) * amount * 0.22F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
            int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }

    @Override
    public ModelPart getHead() {
        return this.head;
    }
}
