package com.mozzarella.client.render;

import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.role.HoushouMargoRole;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.util.ClientSkinCache;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * 【假玩家】的渲染器：一个顶着别人皮肤的玩家模型。
 *
 * <p><b>1.8.0.1 重写</b>。上一版照宿主傀戏傀儡的写法，每帧现造一个 {@code RemotePlayer} 代理、
 * 手动把位置/朝向/步伐拷过去再委托给玩家渲染器画。那条路有个躲不开的毛病：
 * {@code WalkAnimationState} 的 {@code speedOld}/{@code position} 没有公开写入口，
 * 拷不全，于是每帧的插值都在跳——表现就是<b>走路时浑身抽搐</b>。</p>
 *
 * <p>现在直接让本渲染器继承 {@link LivingEntityRenderer} 并用 {@link PlayerModel}。
 * 假人自己就是个会 tick 的实体，肢体摆动、朝向插值全部走原版那套，天然平滑；
 * 手臂姿势也终于能由我们说了算（蓄力刀就是靠这个摆出来的）。</p>
 */
public class FakerDummyRenderer extends LivingEntityRenderer<FakerDummyEntity, PlayerModel<FakerDummyEntity>> {

    /** 宽臂 / 细臂两套模型：皮肤是哪种就临时换上哪套，否则细臂皮肤套宽臂模型会错位。 */
    private final PlayerModel<FakerDummyEntity> wideModel;
    private final PlayerModel<FakerDummyEntity> slimModel;

    public FakerDummyRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new DummyModel(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.model;
        this.slimModel = new DummyModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        // 手持物：假人手里真的拿着一把刀/枪（服务端下发的装备），交给原版的手持物层去画。
        // 顺带白捡一个好处——宿主的 BipedEntityModelMixin 判定"是不是拿着枪"读的正是
        // getMainHandItem()，所以拿枪的假人会自动摆出举枪姿势，不用我们额外还原。
        this.addLayer(new ItemInHandLayer<>(this, ctx.getItemInHandRenderer()));
        this.addLayer(new FakerMaskLayer(this));
    }

    /**
     * <b>永远不画头顶名牌。</b>
     *
     * <p>光靠实体上的 {@code setCustomNameVisible(false)} 挡不住：原版
     * {@code EntityRenderer#shouldShowName} 还有第二条路——只要实体<b>有</b> CustomName
     * 且正被准星指着，名牌照画不误。而宿主对局里真玩家的头顶名牌是被
     * {@code PlayerEntityRendererMixin} 整个掐掉的（只有大厅才画），
     * 假人顶一个出来就是最扎眼的破绽。</p>
     *
     * <p>宿主看名字的方式是准星附近的 HUD（{@code RoleNameRenderer}），
     * 假人那一份由 {@link com.mozzarella.client.FakerDummyNameHud} 补上。</p>
     */
    @Override
    protected boolean shouldShowName(FakerDummyEntity entity) {
        return false;
    }

    /**
     * <b>「痕迹」的可见性</b>（宝生玛格【模仿·痕迹】）。
     *
     * <p>要的是<b>两种人看到两种东西</b>：</p>
     * <ul>
     *   <li><b>主人自己</b>与<b>旁观者 / 创造模式的非对局玩家</b>：看到完整的假玩家本体
     *       （"看戏的人什么都看得见"；主人还活着且仍是宝生玛格时也看得见，见
     *       {@link #canSeeTraceBody}）；</li>
     *   <li><b>开着直觉的对局内其他人</b>（典型是杀手）：只看到<b>一圈轮廓</b>——
     *       一具隐身的、看不出身份的身影；直觉没开的人什么也看不到。</li>
     * </ul>
     *
     * <p>落地方式就写在渲染类型上：看不见本体时一律不给本体纹理那一种类型——
     * 直觉亮着（{@code glowing}，宿主的 {@code shouldEntityAppearGlowing} 把
     * "有直觉高亮"也算成发光，见 {@code HoushouMargoTraceInstinctMixin}）时返回
     * <b>轮廓类型</b>（{@code super.getRenderType(entity, false, false, true)} =
     * {@code RenderType.outline}），否则返回 {@code null} 什么都不画。</p>
     *
     * <p>为什么不在 {@code shouldRender} 里按人过滤：那个钩子只回答"这具实体要不要渲染"，
     * 是<b>整具</b>的开关——挡掉就等于把本体与直觉轮廓（走的是同一份可见列表）一起挡掉。</p>
     */
    @Override
    protected RenderType getRenderType(FakerDummyEntity entity, boolean bodyVisible, boolean translucent,
            boolean glowing) {
        if (entity.isTrace() && !canSeeTraceBody(entity)) {
            return glowing ? super.getRenderType(entity, false, false, true) : null;
        }
        return super.getRenderType(entity, bodyVisible, translucent, glowing);
    }

    /**
     * 谁看得见「痕迹」的<b>本体</b>。
     *
     * <ul>
     *   <li><b>旁观 / 创造模式的非对局玩家</b>：看得见（第 119 项）——他们是看戏的人；</li>
     *   <li><b>主人自己</b>：还活着且仍是宝生玛格时看得见（第 110 项：换了职业就不再显示）；
     *       死亡之后同样是"看戏的人"，照旧看得见（第 111 项）；</li>
     *   <li>其余人（对局中的其他玩家）：只看到直觉给的那圈轮廓。</li>
     * </ul>
     */
    private static boolean canSeeTraceBody(FakerDummyEntity entity) {
        var self = Minecraft.getInstance().player;
        if (self == null) {
            return false;
        }
        if (self.isSpectator() || self.isCreative() || !self.isAlive()) {
            return true; // 第 111 / 119 项
        }
        if (!isLocalTraceOwner(entity)) {
            return false;
        }
        return SREClient.gameComponent != null
                && HoushouMargoRole.isHoushouMargo(SREClient.gameComponent.getRole(self));
    }

    /** 本地玩家是不是这具「痕迹」的主人。 */
    private static boolean isLocalTraceOwner(FakerDummyEntity entity) {
        var self = Minecraft.getInstance().player;
        return self != null && entity.getTraceOwner() != null
                && entity.getTraceOwner().equals(self.getUUID());
    }

    @Override
    public void render(FakerDummyEntity entity, float yaw, float partialTick, PoseStack poseStack,
            MultiBufferSource bufferSource, int light) {
        PlayerSkin skin = skinOf(entity);
        this.model = (skin != null && skin.model() == PlayerSkin.Model.SLIM) ? this.slimModel : this.wideModel;
        this.model.setAllVisible(true);

        // 手臂姿势。空手走默认，持枪由宿主的 BipedEntityModelMixin 按手持物自动抬手。
        //
        // 举刀（蓄力）这一档走的是<b>原版那条路</b>：假人服务端一直在"使用"手上的刀
        // （见 FakerDummyEntity#keepChargingKnife），于是这里照 PlayerRenderer.getArmPose
        // 的做法给 THROW_SPEAR，由 poseRightArm 在它该动手的时候把手臂掰上去。
        // 判据用原版自己同步的 isUsingItem()，与看真玩家时完全同源。
        HumanoidModel.ArmPose pose;
        if (entity.isUsingItem()) {
            pose = HumanoidModel.ArmPose.THROW_SPEAR;
        } else {
            pose = switch (entity.getHeld()) {
                case FakerDummyEntity.HELD_KNIFE, FakerDummyEntity.HELD_GUN -> HumanoidModel.ArmPose.ITEM;
                default -> HumanoidModel.ArmPose.EMPTY;
            };
        }
        this.model.rightArmPose = pose;
        this.model.leftArmPose = HumanoidModel.ArmPose.EMPTY;

        super.render(entity, yaw, partialTick, poseStack, bufferSource, light);
    }

    @Override
    public ResourceLocation getTextureLocation(FakerDummyEntity entity) {
        PlayerSkin skin = skinOf(entity);
        if (skin != null) {
            return skin.texture();
        }
        UUID id = entity.getSkinUuid();
        return id != null ? DefaultPlayerSkin.get(id).texture() : DefaultPlayerSkin.getDefaultTexture();
    }

    /**
     * 兜底：万一"举刀待捅"那个姿势没被 {@code poseRightArm} 应用上，就在 {@code setupAnim}
     * 全跑完之后自己补一次。
     *
     * <p>正常情况下这里什么都不做——姿势由原版的 {@code ArmPose.THROW_SPEAR} 出，
     * 见 {@link #render} 的注释。之所以还留这么一手：这个姿势在 1.9.1.2 与 1.9.6.0 两次
     * 都被报"没出来"，而静态上查不出是谁盖的（宿主 {@code BipedEntityModelMixin} 只管枪，
     * 我方两条 {@code setupAnim} 注入都只认 {@code Player}）。这里放在最末尾，谁都盖不掉。</p>
     *
     * <p>判据是<b>看结果</b>而不是看状态：{@code THROW_SPEAR} 会把 {@code xRot} 掰到 -π 附近，
     * 所以只要它已经小于 -1.5 就说明姿势到位了，不再重复施加（重复一次会变成
     * {@code (x*0.5-π)*0.5-π}，手臂反而歪掉）。袖子要补拷一次——{@code PlayerModel.setupAnim}
     * 里的 {@code copyFrom} 早在我们改手臂之前就做完了。</p>
     */
    private static final class DummyModel extends PlayerModel<FakerDummyEntity> {

        /** 认定"手臂已经举起来了"的阈值（弧度）。THROW_SPEAR 的结果在 -π 附近。 */
        private static final float RAISED_X_ROT = -1.5F;

        DummyModel(net.minecraft.client.model.geom.ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(FakerDummyEntity entity, float limbSwing, float limbSwingAmount,
                float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            int held = entity.getHeld();
            if ((held != FakerDummyEntity.HELD_CHARGED_KNIFE
                    && held != FakerDummyEntity.HELD_RUSH_KNIFE)
                    || this.rightArm.xRot < RAISED_X_ROT) {
                return;
            }
            this.rightArm.xRot = this.rightArm.xRot * 0.5F - (float) Math.PI;
            this.rightArm.yRot = 0.0F;
            this.rightSleeve.copyFrom(this.rightArm);
        }
    }

    private static PlayerSkin skinOf(FakerDummyEntity entity) {
        UUID id = entity.getSkinUuid();
        if (id == null) {
            return null;
        }
        PlayerInfo info = ClientSkinCache.getCachedPlayerInfo(id);
        return info == null ? null : info.getSkin();
    }
}
