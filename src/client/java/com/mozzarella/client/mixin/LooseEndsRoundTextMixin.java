package com.mozzarella.client.mixin;

import com.mozzarella.role.LooseKoishiGameMode;
import com.mozzarella.role.LooseSoyokokodaGameMode;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameRoundEndComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.util.ClientSkinCache;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.mojang.blaze3d.vertex.PoseStack;

/**
 * Bug 修复 139 + 162：亡命凑so / 恋跳恋 模式的<b>结算画面</b>。宿主 {@code RoundTextRenderer}
 * 的结算三行逐帧现算现画（不缓存）：
 * <ul>
 *   <li><b>顶行</b>{@code getEndText} 与<b>中行</b>{@code getWinMessage} 的 LOOSE_END 分支 →
 *       HEAD 拦截换成 mozzarella 自有键（139；同键跨 mod lang 覆盖合并顺序不可靠是旧根因）；
 *       Bug 修复 162：顶行深红 dark_red、中行红色 red（宿主 drawString 的白/默认色会被组件
 *       自带颜色覆盖）。</li>
 *   <li><b>底行</b>{@code renderLooseEndsOverlay}：宿主的「亡命徒 %s 获胜！」把职业名写死在
 *       键值里，换键改不了职业名，且内联绘制无法用 @Inject 改局部量 → 对本模组两模式整段复刻：
 *       「&lt;职业名&gt; %s 获胜！」（红色）+ 照字节码原样画头像网格（@Shadow
 *       {@code drawHeadTexture}），版式与宿主一致。</li>
 * </ul>
 */
@Mixin(io.wifi.starrailexpress.client.gui.RoundTextRenderer.class)
public abstract class LooseEndsRoundTextMixin {

    @Shadow
    private static void drawHeadTexture(FakeGuiGraphics context, ResourceLocation texture, float alpha) {
        throw new IllegalStateException("shadow");
    }

    /** 当前游戏模式是不是本模组两个亡命模式（照抄 LooseEndsWelcomeMixin 的判定）。 */
    private static boolean mozzarella$isOwnLooseMode() {
        if (SREClient.gameComponent == null || SREClient.gameComponent.getGameMode() == null) {
            return false;
        }
        var modeId = SREClient.gameComponent.getGameMode().identifier;
        return LooseSoyokokodaGameMode.ID.equals(modeId) || LooseKoishiGameMode.ID.equals(modeId);
    }

    /** 结算顶行：亡命模式 LOOSE_END 标题 → 自有键 + 深红（Bug 修复 139/162）。 */
    @Inject(method = "getEndText", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$looseEndTitle(SRERole winnerRole, GameUtils.WinStatus winStatus,
            Component defaultText, SREGameRoundEndComponent roundEnd,
            CallbackInfoReturnable<Component> cir) {
        if (winStatus != GameUtils.WinStatus.LOOSE_END || !mozzarella$isOwnLooseMode()) {
            return;
        }
        cir.setReturnValue(Component.translatable("announcement.mozzarella.loose_end.win_title")
                .withStyle(ChatFormatting.DARK_RED));
    }

    /** 结算中行：同样的模式/状态命中 → 自有键 + 红色（Bug 修复 139/162）。 */
    @Inject(method = "getWinMessage", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$looseEndMessage(SREGameRoundEndComponent roundEnd, String winnerName,
            CallbackInfoReturnable<Component> cir) {
        if (roundEnd == null || roundEnd.getWinStatus() != GameUtils.WinStatus.LOOSE_END
                || !mozzarella$isOwnLooseMode()) {
            return;
        }
        cir.setReturnValue(Component.translatable("announcement.mozzarella.loose_end.win_message")
                .withStyle(ChatFormatting.RED));
    }

    /**
     * 结算底行整段复刻（Bug 修复 139③ + 162）：命中本模组两亡命模式时按职业名显示
     * 「&lt;职业名&gt; %s 获胜！」（红色），头像网格绘制顺序与宿主字节码一致
     * （6 个一排，间距 12，放大 2 倍；死者头像半透明并叠红 x）。
     */
    @Inject(method = "renderLooseEndsOverlay", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$looseEndsOverlay(Font font, FakeGuiGraphics ctx,
            SREGameRoundEndComponent roundEnd, String winner, CallbackInfo ci) {
        if (!mozzarella$isOwnLooseMode()) {
            return;
        }
        ci.cancel();

        // 底行文本：有胜者 → <职业名> %s 获胜！（黄色，Bug 修复 179）；无胜者 → 保持宿主回退键。
        Component line;
        if (winner != null) {
            line = Component.translatable(mozzarella$winnerKey(), winner)
                    .withStyle(ChatFormatting.YELLOW);
        } else {
            line = Component.translatable("announcement.star.win.loose_ends");
        }
        int w = font.width(line);
        ctx.drawString(font, line, -w / 2, 14, 0xFFFF55);

        // 头像网格（照宿主字节码顺序：push → scale(2) → translate(fx,fy,0) → 头像 → 死者叠红 x → pop）
        int index = 0;
        PoseStack pose = ctx.pose();
        for (SREGameRoundEndComponent.RoundEndData data : roundEnd.players) {
            float fx = ((index % 6) - 3.5f) * 12.0f;
            float fy = 14.0f + (index / 6) * 12.0f;
            index++;
            PlayerInfo info = ClientSkinCache.getCachedPlayerInfo(data.player().getId());
            if (info == null) {
                continue;
            }
            PlayerSkin skin = info.getSkin();
            ResourceLocation tex = skin == null ? null : skin.texture();
            if (tex == null) {
                continue;
            }
            float alpha = data.wasDead() ? 0.4f : 1.0f;
            pose.pushPose();
            pose.scale(2.0f, 2.0f, 1.0f);
            pose.translate(fx, fy, 0.0f);
            drawHeadTexture(ctx, tex, alpha);
            if (data.wasDead()) {
                pose.translate(13.0f, 0.0f, 0.0f);
                pose.scale(2.0f, 1.0f, 1.0f);
                String mark = "x";
                ctx.drawString(font, mark, -font.width(mark) / 2, 0, 0xE10000);
            }
            pose.popPose();
        }
    }

    /** 按当前模式挑「&lt;职业名&gt; %s 获胜！」的键。 */
    private static String mozzarella$winnerKey() {
        if (SREClient.gameComponent != null && SREClient.gameComponent.getGameMode() != null) {
            var modeId = SREClient.gameComponent.getGameMode().identifier;
            if (LooseSoyokokodaGameMode.ID.equals(modeId)) {
                return "announcement.mozzarella.loose_soyokokoda.winner";
            }
            if (LooseKoishiGameMode.ID.equals(modeId)) {
                return "announcement.mozzarella.loose_koishi.winner";
            }
        }
        return "announcement.mozzarella.loose_end.win_title";
    }
}
