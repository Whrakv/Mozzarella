package com.mozzarella.client.render;

import com.mozzarella.entity.RcCarEntity;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * “镜头”小车模型——按参考图逐件搭建（模型面朝 -Z，与原版生物一致）：
 * 三层棱角车体（下窄/中宽/上收）+ 前后斜装甲板 + 四个黑色车轮（随移动滚动）+ 脖子转台 +
 * 方形摄像头头部（前脸大镜头圈 + 两侧小圆摄像头）+ 车尾细天线。绿色斜条纹画在贴图上。
 */
public class RcCarModel extends EntityModel<RcCarEntity> {

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath("mozzarella", "rc_car"), "main");

    private final ModelPart root;
    private final ModelPart wheelFrontLeft;
    private final ModelPart wheelFrontRight;
    private final ModelPart wheelBackLeft;
    private final ModelPart wheelBackRight;

    public RcCarModel(ModelPart bakedRoot) {
        // 所有部件都挂在名为 "root" 的子层下（它带 offset(0,24,0) 的地面枢轴），
        // 必须先下钻一层再找轮子——直接在烘焙顶层 getChild 会抛 "Can't find part"，
        // 渲染器创建失败会连坐整个资源重载（主界面乱码+黑屏），1.5.2.0 的事故就是这个。
        this.root = bakedRoot.getChild("root");
        this.wheelFrontLeft = this.root.getChild("wheel_fl");
        this.wheelFrontRight = this.root.getChild("wheel_fr");
        this.wheelBackLeft = this.root.getChild("wheel_bl");
        this.wheelBackRight = this.root.getChild("wheel_br");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot().addOrReplaceChild("root",
                CubeListBuilder.create(), PartPose.offset(0.0f, 24.0f, 0.0f));

        // ---- 车体三层（贴图上画阴影与绿条纹）----
        root.addOrReplaceChild("hull_bottom", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.0f, -6.0f, -7.0f, 10, 4, 14), PartPose.ZERO);
        root.addOrReplaceChild("hull_mid", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-6.5f, -9.0f, -6.5f, 13, 3, 13), PartPose.ZERO);
        root.addOrReplaceChild("hull_top", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-4.5f, -11.0f, -5.5f, 9, 2, 11), PartPose.ZERO);

        // ---- 前后斜装甲板 ----
        root.addOrReplaceChild("front_slope", CubeListBuilder.create()
                .texOffs(28, 47).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 4),
                PartPose.offsetAndRotation(0.0f, -9.5f, -6.0f, 0.55f, 0.0f, 0.0f));
        root.addOrReplaceChild("rear_slope", CubeListBuilder.create()
                .texOffs(28, 47).addBox(-4.5f, -1.0f, -0.5f, 9, 2, 4),
                PartPose.offsetAndRotation(0.0f, -9.5f, 6.0f, -0.55f, 0.0f, 0.0f));

        // ---- 四个车轮（枢轴在轮轴中心，滚动动画绕 X 轴转）----
        CubeListBuilder wheel = CubeListBuilder.create()
                .texOffs(48, 0).addBox(-1.5f, -2.5f, -2.5f, 3, 5, 5);
        root.addOrReplaceChild("wheel_fl", wheel, PartPose.offset(-6.5f, -3.5f, -4.0f));
        root.addOrReplaceChild("wheel_fr", wheel, PartPose.offset(6.5f, -3.5f, -4.0f));
        root.addOrReplaceChild("wheel_bl", wheel, PartPose.offset(-6.5f, -3.5f, 4.0f));
        root.addOrReplaceChild("wheel_br", wheel, PartPose.offset(6.5f, -3.5f, 4.0f));

        // ---- 脖子转台 + 头部 ----
        root.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(48, 10).addBox(-2.0f, -12.0f, -1.0f, 4, 1, 4), PartPose.ZERO);
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 47).addBox(-3.5f, -18.0f, -4.0f, 7, 6, 7), PartPose.ZERO);

        // ---- 头部装甲罩：左右薄板 + 顶盖（1px 厚，车体同款灰绿色，前脸留空露镜头；
        //      "后面"由上面的 head_back 斜板承担）----
        root.addOrReplaceChild("plate_left", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-4.5f, -19.0f, -4.5f, 1, 7, 8), PartPose.ZERO);
        root.addOrReplaceChild("plate_right", CubeListBuilder.create()
                .texOffs(0, 64).addBox(3.5f, -19.0f, -4.5f, 1, 7, 8), PartPose.ZERO);
        root.addOrReplaceChild("plate_top", CubeListBuilder.create()
                .texOffs(0, 79).addBox(-4.5f, -20.0f, -4.5f, 9, 1, 8), PartPose.ZERO);

        // ---- 前脸镜头圈（凸出）+ 两侧小圆摄像头（外移到装甲罩表面）----
        root.addOrReplaceChild("lens", CubeListBuilder.create()
                .texOffs(54, 34).addBox(-2.0f, -17.0f, -5.0f, 4, 4, 1), PartPose.ZERO);
        root.addOrReplaceChild("side_cam_l", CubeListBuilder.create()
                .texOffs(54, 39).addBox(-5.5f, -16.5f, -1.0f, 1, 2, 2), PartPose.ZERO);
        root.addOrReplaceChild("side_cam_r", CubeListBuilder.create()
                .texOffs(54, 39).addBox(4.5f, -16.5f, -1.0f, 1, 2, 2), PartPose.ZERO);

        // ---- 头后斜板（装甲罩的"后面"：从车体顶面后缘斜着一直包到顶盖，带散热缝）----
        root.addOrReplaceChild("head_back", CubeListBuilder.create()
                .texOffs(28, 53).addBox(-3.5f, -9.0f, -1.0f, 7, 9, 1),
                PartPose.offsetAndRotation(0.0f, -11.0f, 5.5f, 0.32f, 0.0f, 0.0f));

        // ---- 车尾天线（外移一格，避开头部后装甲板）----
        root.addOrReplaceChild("antenna", CubeListBuilder.create()
                .texOffs(54, 43).addBox(-0.5f, -7.0f, -0.5f, 1, 7, 1),
                PartPose.offset(-4.0f, -11.0f, 4.5f));

        // 贴图 64x96：y=64 以下是原有部件，64~96 是头部装甲罩三块板的展开
        return LayerDefinition.create(mesh, 64, 96);
    }

    /** limbSwing 传入插值后的车轮转角（弧度），其余参数不用。 */
    @Override
    public void setupAnim(RcCarEntity entity, float limbSwing, float limbSwingAmount,
            float ageInTicks, float netHeadYaw, float headPitch) {
        wheelFrontLeft.xRot = limbSwing;
        wheelFrontRight.xRot = limbSwing;
        wheelBackLeft.xRot = limbSwing;
        wheelBackRight.xRot = limbSwing;
    }

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poseStack,
            com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
