package com.mozzarella.client;

import com.mozzarella.role.OilCanApplesData;
import com.mozzarella.role.OilCanApplesRole;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 富士犯的右下角 HUD（1.14.0.0-alpha.21 第 58 项）：喂食进度 / 饱腹感已就绪。
 *
 * <p>照抄宿主纵火犯的 HUD（{@code StupidExpressClient} 里那条 {@code RoleHudRenderCallback}）：
 * 同样的右下角位置（距右 10、距底 {@code font.lineHeight + 10}）、同样的两态——
 * 够了就显示"已就绪"，不够就显示"进度 a/b"。区别只有：</p>
 * <ul>
 *   <li>进度数字读的是我们自己的 {@link OilCanApplesData#fedCount}（RoleData 同步过来，不需要额外发包）；</li>
 *   <li>所需人数 = <b>⌊存活人数 × 30%⌋</b>，与<b>服务端激发判定同一个公式</b>
 *       （{@link OilCanApplesRole#requiredFed(int)}）；存活人数按宿主纵火犯 HUD 那三条判定数
 *       （`!旁观 && !创造 && 血量>0`）——客户端只能看到本维度的玩家，这是与宿主一致的最佳近似。
 *       1.14.0.0-alpha.22 第 72 项修过一次（⌈⌉→⌊⌋），alpha.25 又修了存活口径
 *       （原先用 `GameUtils.isPlayerAliveAndSurvival`，它在客户端会把死者的血量算成活人）；</li>
 *   <li>颜色用富士犯自己的职业色（苹果红），不是纵火犯的橙。</li>
 * </ul>
 */
public final class OilCanApplesHud {

    private OilCanApplesHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(OilCanApplesRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || SREClient.gameComponent == null) {
                return;
            }
            if (!SREClient.gameComponent.isRunning()
                    || !GameUtils.isPlayerAliveAndSurvival(client.player)) {
                return;
            }
            OilCanApplesData data = OilCanApplesData.of(client.player);
            int fed = data != null ? data.fedCount : 0;

            // 与服务端/纵火犯 HUD 同口径：客户端只能看到本维度的玩家，所以用宿主 HUD 那三条判定
            // （!旁观、!创造、血量>0）。alpha.22 曾用 GameUtils.isPlayerAliveAndSurvival，但那个
            // 判定在客户端会把手上有血量的死者也算成"存活"（它的兜底只看是不是旁观/创造），
            // 于是分母偏大、进度对不上（第 72 项实测）。
            int alive = 0;
            for (var p : client.player.level().players()) {
                if (!p.isSpectator() && !p.isCreative() && p.getHealth() > 0) {
                    alive++;
                }
            }
            int required = OilCanApplesRole.requiredFed(alive);

            var font = client.font;
            int xBase = context.guiWidth() - 10;
            int yBase = context.guiHeight() - font.lineHeight - 10;
            Component text = fed >= required
                    ? Component.translatable("hud.mozzarella.oil_can_apples.satiety_ready")
                    : Component.translatable("hud.mozzarella.oil_can_apples.feed_progress", fed, required);
            context.drawString(font, text, xBase - font.width(text), yBase, OilCanApplesRole.COLOR, true);
        });
    }
}
