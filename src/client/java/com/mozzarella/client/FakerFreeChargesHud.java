package com.mozzarella.client;

import com.mozzarella.role.FakerRole;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 伪造家右下角 HUD：常驻显示免费【伪造枪】/【伪造食物】的剩余次数（Bug 修复 87）。
 *
 * <p>次数由服务端 {@code FakerKillState} 记账，每次变化推 {@code FakerFreeChargesPayload}，
 * 这里维护本地副本。有免费次数才画（没次数不占屏幕），画在技能面板同一行的左下侧空隙里
 * （宿主技能面板锚定 guiHeight()-panelH-20，底部留 20px，与集群生命数同一行位）。</p>
 */
public final class FakerFreeChargesHud {

    private static int gunCharges;
    private static int foodCharges;

    private FakerFreeChargesHud() {
    }

    public static void accept(int gun, int food) {
        gunCharges = gun;
        foodCharges = food;
    }

    public static void reset() {
        gunCharges = 0;
        foodCharges = 0;
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(FakerRole.ID, FakerFreeChargesHud::render);
    }

    private static void render(FakeGuiGraphics context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.player.isSpectator()
                || client.player.isCreative()) {
            return;
        }
        // Bug 修复 140：免费次数<b>常驻显示</b>（0 次也显示），不再只在有次数时才画。
        var font = client.font;
        Component text = Component.translatable("hud.mozzarella.faker.free_charges",
                Math.max(0, gunCharges), Math.max(0, foodCharges));
        context.drawString(font, text,
                context.guiWidth() - font.width(text) - 10,
                context.guiHeight() - 10 - font.lineHeight,
                0xFFD4AF37);
    }
}
