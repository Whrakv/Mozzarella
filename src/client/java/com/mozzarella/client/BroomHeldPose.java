package com.mozzarella.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import com.mojang.math.Axis;

/**
 * 2.5.3.2：扫帚在<b>第三人称</b>的握持姿态改为<b>运行时由配置决定</b>，方便在游戏里直接调。
 *
 * <p>为什么这么干：这张卡的握持姿态已经来回调了五六个版本，每轮都是「改模型 JSON → 重新构建 →
 * 进游戏看一眼」，一轮几分钟。把姿态挪到配置里之后，改一个数字就能立刻看到效果，
 * 定稿时再把最终数值写回模型 JSON、删掉这条覆盖即可。</p>
 *
 * <p>模型侧配合：四个扫帚模型的 \`thirdperson_*\` 槽位都是 <b>identity</b>（不做任何变换），
 * 所以这里叠上去的变换就是<b>唯一</b>的姿态来源，不会和模型里的数字互相打架。
 * 第一人称仍走模型里自己的那套值（\`firstperson_*\`），不受本类影响。</p>
 */
public final class BroomHeldPose {

    private BroomHeldPose() {
    }

    /** 这件物品是不是走"运行时姿态"的扫帚（含魔法扫帚）。 */
    public static boolean isBroom(ItemStack stack) {
        return stack.is(ModItems.BROOM) || stack.is(ModItems.MAGIC_BROOM);
    }

    /** 只接管第三人称的左右手；第一人称与其它展示位保持模型自带的值。 */
    public static boolean isThirdPerson(ItemDisplayContext context) {
        return context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }

    /**
     * 把配置里的姿态叠加到当前 PoseStack 上。
     *
     * <p>单位口径（与模型 JSON 一致）：平移按<b>模型单位</b>记（1 单位 = 1/16 格），
     * 配置里以 0.1 单位为一档（\`broomHeldOffsetXTenths = 31\` 即 3.1 单位）；
     * 旋转按角度；缩放按百分比。</p>
     */
    public static void apply(PoseStack poseStack, ItemDisplayContext context) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 左手镜像：左右平移取反、偏航取反，右手调好的手感在左手上才是对称的
        boolean left = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        float sign = left ? -1.0F : 1.0F;

        poseStack.translate(
                sign * cfg.broomHeldOffsetXTenths / 10.0F / 16.0F,
                cfg.broomHeldOffsetYTenths / 10.0F / 16.0F,
                cfg.broomHeldOffsetZTenths / 10.0F / 16.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(sign * cfg.broomHeldYawDegrees));
        poseStack.mulPose(Axis.XP.rotationDegrees(cfg.broomHeldPitchDegrees));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sign * cfg.broomHeldRollDegrees));

        float scale = Math.max(0.01F, cfg.broomHeldScalePercent / 100.0F)
                * Math.max(0.01F, cfg.broomSizePercent / 100.0F);
        poseStack.scale(scale, scale, scale);
    }
}
