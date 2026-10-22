package com.mozzarella.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.modifier.ModModifiers;

import io.wifi.starrailexpress.cca.SREWorldBlackoutComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import org.agmas.harpymodloader.component.WorldModifierComponent;

/**
 * 【卫！】修饰符的面具渲染层：给持有 {@link ModModifiers#WEI} 的玩家脸上叠一张表情包面具，
 * 贴图随状态切换：
 * <ul>
 *   <li>平常：奔跑 = 1、普通 = 2、蹲下 = 3；</li>
 *   <li>有人疯魔（{@code isPsychoActive}）或关灯（{@code isBlackoutActive}）：奔跑 = 4、普通 = 5、蹲下 = 6；</li>
 *   <li>死亡：7。</li>
 * </ul>
 * 面片绘制照搬宿主 {@code EmojiHelmetRenderer#renderOnFace}（贴在头部正前方、跟随头部旋转）。
 */
public class WeiMaskFeatureRenderer
        extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {

    public WeiMaskFeatureRenderer(
            RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource bufferSource, int light,
            AbstractClientPlayer player, float limbSwing, float limbSwingAmount, float partialTick,
            float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isInvisible()) {
            return;
        }
        if (!WorldModifierComponent.KEY.get(player.level()).isModifier(player, ModModifiers.WEI)) {
            return;
        }

        ResourceLocation texture = WeiMaskRender.texture(selectFace(player));

        poseStack.pushPose();
        this.getParentModel().head.translateAndRotate(poseStack);
        WeiMaskRender.renderOnFace(texture, poseStack, bufferSource);
        poseStack.popPose();
    }

    /** 依据存活/疯魔/关灯/移动姿态挑选 1~7 号表情。 */
    private static int selectFace(AbstractClientPlayer player) {
        if (!GameUtils.isPlayerAliveAndSurvival(player)) {
            return 7;
        }
        boolean special = (SREClient.gameComponent != null && SREClient.gameComponent.isPsychoActive())
                || SREWorldBlackoutComponent.KEY.get(player.level()).isBlackoutActive();
        int base = special ? 3 : 0;
        if (player.isSprinting()) {
            return base + 1; // 奔跑
        }
        if (player.isCrouching()) {
            return base + 3; // 蹲下
        }
        return base + 2; // 普通
    }
}
