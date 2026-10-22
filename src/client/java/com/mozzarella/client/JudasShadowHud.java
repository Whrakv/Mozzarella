package com.mozzarella.client;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ShadowBayonetItem;
import com.mozzarella.role.JudasRole;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 【暗仪刺刀】蓄力（＝遁影）期间，给犹大自己的屏幕四边镶一圈暗影边框。
 *
 * <p>遁影这套能力在<b>自己</b>这一侧几乎没有反馈：模型是别人看不见的，爬行姿势是第三人称才看得出的，
 * 血条旁那根蓄力条又细又不在视线里。人在暗影里穿人群的那几秒，最需要知道的偏偏是"我还剩多久"。
 * 这圈边框就是干这个的——它<b>只画给自己看</b>（{@code RoleHudRenderCallback} 本来就只在
 * 本地玩家是这个职业时才触发），不会泄露给任何人。</p>
 *
 * <p>剩余时间编码在<b>浓度</b>而不是<b>厚度</b>上：刚遁进去最浓，越接近强制现形越淡，
 * 最后一秒开始明暗闪动。之所以不做成"越到后面框越厚"那种收拢感——那样最挡视线的时刻，
 * 正好是他贴着人穿过去的时刻，用起来是添乱。</p>
 *
 * <p>颜色取职业本身那条近黑↔血红的往复渐变（{@link JudasRole#gradientColor()}），
 * 所以边框自己也在缓慢地一明一暗。</p>
 */
public final class JudasShadowHud {

    /** 边缘最浓处的不透明度上限（0~255）。 */
    private static final int PEAK_ALPHA = 190;

    /** 剩余时间见底时仍保留的浓度比例——淡，但不能淡到看不出自己还在影子里。 */
    private static final float FLOOR = 0.30F;

    /** 最后这么多刻开始闪。 */
    private static final int FLASH_TICKS = 20;

    private JudasShadowHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(JudasRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.player == null || client.player.isSpectator()) {
                return;
            }
            MozzarellaConfig cfg = MozzarellaConfig.get();
            if (!cfg.judasShadowBorderEnabled) {
                return;
            }
            LocalPlayer player = client.player;
            if (!player.isUsingItem()) {
                return;
            }
            ItemStack using = player.getUseItem();
            if (!(using.getItem() instanceof ShadowBayonetItem)) {
                return;
            }

            // 直接问物品自己还剩几刻，不去读配置：这两个数本来就是同一个来源，
            // 但走物品这条路，将来蓄力时长换成别的算法也不用回来改这里。
            int duration = using.getUseDuration(player);
            int remaining = player.getUseItemRemainingTicks();
            if (duration <= 0 || remaining <= 0) {
                return;
            }
            float left = Mth.clamp(remaining / (float) duration, 0F, 1F);

            float strength = FLOOR + (1F - FLOOR) * left;
            if (remaining <= FLASH_TICKS) {
                // 收尾的那一秒：明暗各半地闪两下，余光里也躲不过去
                float phase = (remaining % 10) / 10F;
                strength *= 0.55F + 0.45F * Mth.cos(phase * Mth.TWO_PI);
            }

            drawBorder(context, context.guiWidth(), context.guiHeight(),
                    Math.max(1, cfg.judasShadowBorderThickness),
                    JudasRole.gradientColor(), (int) (PEAK_ALPHA * strength));
        });
    }

    /**
     * 四条边各画一圈，由外向内一层一层地淡出。
     *
     * <p>拿到的不是原版 {@code GuiGraphics} 而是宿主包的 {@code FakeGuiGraphics}（它拿自己那套
     * 文字渲染做优化）——{@code RoleHudRenderCallback} 给的就是这个，{@code fill} / {@code guiWidth}
     * 这些都原样转发给真的那个，照用即可。</p>
     *
     * <p>没用 {@code fillGradient}：它只做<b>竖直</b>方向的渐变，左右两条边要的是横向的。
     * 一像素一条地铺，四条边写法还能统一，这点开销在 HUD 上可以忽略。
     * 衰减取平方，让浓的部分紧贴屏幕边缘，中间该看清的地方不受影响。</p>
     */
    private static void drawBorder(FakeGuiGraphics context, int width, int height, int thickness,
            int rgb, int peakAlpha) {
        for (int i = 0; i < thickness; i++) {
            float fade = 1F - (float) i / thickness;
            int alpha = (int) (peakAlpha * fade * fade);
            if (alpha <= 2) {
                continue;
            }
            int color = (alpha << 24) | (rgb & 0xFFFFFF);
            context.fill(0, i, width, i + 1, color);
            context.fill(0, height - i - 1, width, height - i, color);
            context.fill(i, 0, i + 1, height, color);
            context.fill(width - i - 1, 0, width - i, height, color);
        }
    }
}
