package com.mozzarella.client;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.role.NikaidoHiroRole;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * 「希罗的手机」二级界面（1.14.0.0-alpha.35 第 126 项）：看一名玩家的具体信息。
 *
 * <p>版式与一级界面同一张手机背景、同一个"屏幕"矩形；内容居中一条一条排：
 * 头像 + 名字，然后 房间号 / （彩蛋模式：职业）/ 修饰符。</p>
 *
 * <h3>配色（第 126 项的要求）</h3>
 * <ul>
 *   <li>标签「房间号」「职业：」「修饰符：」→ <b>希罗的职业色</b>；</li>
 *   <li>具体职业 → <b>该职业自己的颜色</b>（服务端在快照里一起发过来）；</li>
 *   <li>具体修饰符 → <b>各自修饰符自己的颜色</b>。</li>
 * </ul>
 *
 * <p>Esc 或点空白处返回一级界面。</p>
 */
public class HiroPhoneDetailScreen extends Screen {

    private static final ResourceLocation BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "textures/gui/hiro_phone.png");

    /** 第 180 项：修饰符"不显示"时那行淡灰的「未知」用的颜色。 */
    private static final int MODIFIER_UNKNOWN_COLOR = 0xFFAAAAAA;

    private final Screen parent;
    private final HiroPhoneScreen.Entry entry;
    private final boolean showRoles;

    public HiroPhoneDetailScreen(Screen parent, HiroPhoneScreen.Entry entry, boolean showRoles) {
        super(Component.translatable("screen.mozzarella.hiro_phone.detail_title"));
        this.parent = parent;
        this.entry = entry;
        this.showRoles = showRoles;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        int[] bg = HiroPhoneScreen.bgRect(width, height);
        graphics.blit(BACKGROUND, bg[0], bg[1], 0.0F, 0.0F, bg[2], bg[3], bg[2], bg[3]);

        int[] screen = HiroPhoneScreen.screenRect(width, height);
        int centerX = screen[0] + screen[2] / 2;
        int labelColor = NikaidoHiroRole.COLOR;
        int y = screen[1] + 10;

        graphics.drawCenteredString(font, title, centerX, y, labelColor);
        y += 20;

        // 头像 + 名字
        int head = 32;
        PlayerFaceRenderer.draw(graphics, skinOf(), centerX - head / 2, y, head);
        y += head + 4;
        graphics.drawCenteredString(font, entry.name(), centerX, y, 0xFFFFFF);
        y += 16;

        // 房间号（标签用职业色，数值保持白色）
        y = drawLine(graphics, y, "screen.mozzarella.hiro_phone.room_label",
                Component.literal(entry.room() > 0 ? String.valueOf(entry.room()) : "?"), 0xFFFFFF);

        // 职业（仅彩蛋模式；数值用职业自己的颜色，名字按客户端语言解析——第 179 项）
        if (showRoles && entry.role() != null && !entry.role().isBlank()) {
            y = drawLine(graphics, y, "screen.mozzarella.hiro_phone.role_label",
                    HiroPhoneScreen.label(entry.roleKey(), entry.role()), entry.roleColor());
        }

        // 修饰符
        graphics.drawString(font, Component.translatable("screen.mozzarella.hiro_phone.modifiers"),
                screen[0] + 6, y, labelColor);
        y += 14;
        if (!entry.modsShown()) {
            // 第 180 项：这一位不在"显示修饰符"的那一半里 → 淡灰的「未知」
            graphics.drawString(font,
                    Component.translatable("screen.mozzarella.hiro_phone.modifier_unknown"),
                    screen[0] + 12, y, MODIFIER_UNKNOWN_COLOR);
        } else if (entry.modifiers().isEmpty()) {
            // 第 199 项（用户 10/1）：没有修饰符（上一局没数据 / 这一局确实没有）用**白色**的「无」。
            graphics.drawString(font, Component.translatable("screen.mozzarella.hiro_phone.none"),
                    screen[0] + 12, y, 0xFFFFFFFF);
        } else {
            for (HiroPhoneScreen.Mod mod : entry.modifiers()) {
                MutableComponent text = Component.literal("· ")
                        .append(HiroPhoneScreen.label(mod.key(), mod.text()));
                drawClipped(graphics, text, screen[0] + 12, y, screen[2] - 20, mod.color());
                y += 12;
            }
        }

        graphics.drawCenteredString(font,
                Component.translatable("screen.mozzarella.hiro_phone.back_hint"),
                centerX, screen[1] + screen[3] - 4, 0x909090);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** 画一行「标签：数值」，标签固定用职业色、数值用给定颜色；返回下一行的 y。 */
    private int drawLine(GuiGraphics graphics, int y, String labelKey, Component value, int valueColor) {
        int[] screen = HiroPhoneScreen.screenRect(width, height);
        int x = screen[0] + 6;
        Component label = Component.translatable(labelKey);
        graphics.drawString(font, label, x, y, NikaidoHiroRole.COLOR);
        drawClipped(graphics, value, x + font.width(label) + 2, y,
                screen[2] - font.width(label) - 10, valueColor);
        return y + 14;
    }

    /**
     * 画一行可能过长的文本：按宽度拆行后只画第一行（第 179 项：值现在是 {@code Component}——
     * 职业/修饰符名要在客户端按自己的语言解析，不能再用 {@code plainSubstrByWidth} 切字符串）。
     */
    private void drawClipped(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        if (text == null || text.getString().isEmpty()) {
            return;
        }
        var lines = font.split(text, Math.max(20, maxWidth));
        if (!lines.isEmpty()) {
            graphics.drawString(font, lines.get(0), x, y, color);
        }
    }

    private ResourceLocation skinOf() {
        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() != null) {
            PlayerInfo info = client.getConnection().getPlayerInfo(entry.uuid());
            if (info != null) {
                return info.getSkin().texture();
            }
        }
        return DefaultPlayerSkin.get(entry.uuid()).texture();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 点任意处返回一级界面（比只认 Esc 顺手）
        Minecraft.getInstance().setScreen(parent);
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
