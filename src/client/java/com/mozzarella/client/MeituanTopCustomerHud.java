package com.mozzarella.client;

import java.util.UUID;

import com.mozzarella.role.MeituanRole;

import io.wifi.utils.client.betterrender.FakeGuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 外卖员右下角「最佳顾客」HUD（Bug 修复 153）：显示当前完成交付单数最多的顾客——
 * 名字 + 玩家头像。参考宿主复仇者（AvengerHud：{@code drawPlayerFace} 画 12px 头像）。
 *
 * <p>数据由服务端在每次交付后推送 {@code MeituanTopCustomerPayload}（并列最高取最早达到者，
 * 与胜利判定同一口径）；顾客离线时只画名字不画头像。放在右下角：外卖员右侧订单列表
 * 从屏幕中部往下排，底部这条位线与雾影/伪造家 HUD 同类。</p>
 */
public final class MeituanTopCustomerHud {

    private static final int FACE_SIZE = 12;

    private static UUID customer;
    private static String name;
    private static int amount;

    private MeituanTopCustomerHud() {
    }

    public static void accept(UUID customer, String name, int amount) {
        MeituanTopCustomerHud.customer = customer;
        MeituanTopCustomerHud.name = name;
        MeituanTopCustomerHud.amount = amount;
    }

    public static void reset() {
        customer = null;
        name = null;
        amount = 0;
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(MeituanRole.ID, MeituanTopCustomerHud::render);
    }

    private static void render(FakeGuiGraphics context, DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null || client.level == null) {
            return;
        }
        if (client.player.isSpectator()) {
            return;
        }
        if (customer == null) {
            return; // 还没人完成过交付
        }
        Font font = client.font;
        String shown = (name == null || name.isEmpty()) ? "???" : name;
        Component line = Component.translatable("hud.mozzarella.meituan.top_customer",
                Component.literal(shown), amount);

        int faceX = context.guiWidth() - 10 - FACE_SIZE;
        int faceY = context.guiHeight() - 10 - FACE_SIZE;
        int textRight = faceX - 4;

        // 头像：顾客实体在加载范围里才画（不在就不画，只留名字）
        // 1.13.2.24：不再自己遍历玩家表，直接按 UUID 取。
        net.minecraft.resources.ResourceLocation face = null;
        net.minecraft.world.entity.player.Player customerPlayer = client.level.getPlayerByUUID(customer);
        if (customerPlayer instanceof net.minecraft.client.player.AbstractClientPlayer acp) {
            face = acp.getSkin().texture();
        }
        if (face != null) {
            context.drawPlayerFace(face, faceX, faceY, FACE_SIZE);
        } else {
            textRight = context.guiWidth() - 10;
        }

        int textX = textRight - font.width(line);
        int textY = faceY + Math.max(0, (FACE_SIZE - font.lineHeight) / 2);
        context.drawString(font, line, textX, textY, 0xFFE1E347);
    }
}
