package com.mozzarella.client;

import com.mozzarella.role.HoushouMargoData;
import com.mozzarella.role.HoushouMargoRole;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 宝生玛格的客户端部分：右下角【魔力】计数 + 直觉里能看到自己留下的「痕迹」边框。
 *
 * <p>魔力那一份数据是 {@link HoushouMargoData} 同步过来的（RoleData 自带同步），
 * 所以这里不需要额外发包；显示位置、字号、阴影全部照 {@link OilCanApplesHud} 与宿主 HUD 的写法
 * （右下角、距底一个行高 + 10）。</p>
 */
public final class HoushouMargoClient {

    private HoushouMargoClient() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(HoushouMargoRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player == null || SREClient.gameComponent == null) {
                return;
            }
            if (!SREClient.gameComponent.isRunning()
                    || !GameUtils.isPlayerAliveAndSurvival(client.player)) {
                return;
            }
            HoushouMargoData data = HoushouMargoData.of(client.player);
            if (data == null) {
                return;
            }
            int mana = data.manaOrDefault();
            int max = HoushouMargoData.maxMana();
            var font = client.font;
            // 第 103 项：不满时一并显示"距离下 1 点还差几秒"，满了就不显示倒计时。
            Component text = mana >= max
                    ? Component.translatable("hud.mozzarella.houshou_margo.mana", mana, max)
                    : Component.translatable("hud.mozzarella.houshou_margo.mana_regen", mana, max,
                            (data.ticksUntilNextMana() + 19) / 20);
            int x = context.guiWidth() - 10 - font.width(text);
            int y = context.guiHeight() - font.lineHeight - 10;
            context.drawString(font, text, x, y, HoushouMargoRole.COLOR, true);
        });
    }
}
