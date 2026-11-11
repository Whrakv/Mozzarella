package com.mozzarella.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.network.HaiqingGuidanceSelectPayload;
import com.mozzarella.network.OpenHaiqingGuidanceSelectPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 命运少女右键【命运的指引】后的玩家选择窗口（2.4.0：从"选 1 名杀手同伙"改为"选 2 名存活玩家"）。
 *
 * <p>名单由服务端算好推下来（{@link OpenHaiqingGuidanceSelectPayload}）：<b>全部存活玩家</b>，
 * 含她自己（"她自己 + 杀手队友"那条例外流程要先选中她本人）。交互是"点一下选中、再点一下取消，
 * 选满 2 人后点确认"；点确认才把两个 UUID 发回服务端，认不认仍由 {@code HaiqingInvite.select}
 * 说了算（存活 / 互斥矩阵 / 是否走旧版邀请函，都在服务端判）。</p>
 *
 * <p>绘制风格与原来的单选框一致：默认背景 + 居中标题 + 同宽按钮，不自造主题。
 * 名单较长（一局十几人）时自动排成两列，避免按钮被挤到屏幕外。</p>
 */
public class HaiqingGuidanceSelectScreen extends Screen {

    private static final int BTN_H = 20;
    private static final int GAP = 4;
    private static final int COL_GAP = 8;
    /** 表头 + 确认键 + 进度行预留的垂直空间。 */
    private static final int CHROME_H = 90;
    /** 选中人数上限（需求固定为 2）。 */
    private static final int MAX_PICKED = 2;
    /** 命运少女主题色 #A0CBF5。 */
    private static final int MAIDEN_COLOR = 0xFFA0CBF5;

    private final List<OpenHaiqingGuidanceSelectPayload.Entry> candidates;
    /** 已勾选的玩家（按点击顺序，最多 {@link #MAX_PICKED} 个）。 */
    private final List<UUID> picked = new ArrayList<>();
    /** UUID → 该玩家那一行的按钮，用来改"已选中"标记。 */
    private final Map<UUID, Button> buttons = new HashMap<>();

    private Button confirmButton;
    /** 确认按钮的 y 坐标（render 里画"已选 N / 2"用，避免依赖控件的 getY）。 */
    private int confirmTop;

    public HaiqingGuidanceSelectScreen(OpenHaiqingGuidanceSelectPayload payload) {
        super(Component.translatable("screen.mozzarella.haiqing.swap_select"));
        this.candidates = payload.candidates();
    }

    @Override
    protected void init() {
        // 一局十几人：按可用高度自动分列，保证名单 + 确认键都留在屏幕内。
        int maxRows = Math.max(3, (this.height - CHROME_H) / (BTN_H + GAP));
        int columns = Math.max(1, (candidates.size() + maxRows - 1) / maxRows);
        int rows = (candidates.size() + columns - 1) / columns;
        int listH = rows * (BTN_H + GAP) - GAP;
        int totalW = Math.min(this.width - 40, 200 * columns + (columns - 1) * COL_GAP);
        int btnW = (totalW - (columns - 1) * COL_GAP) / columns;
        int top = 28 + Math.max(0, ((this.height - CHROME_H) - listH) / 2);
        int left = this.width / 2 - totalW / 2;

        for (int i = 0; i < candidates.size(); i++) {
            OpenHaiqingGuidanceSelectPayload.Entry entry = candidates.get(i);
            int column = i / rows;
            int row = i % rows;
            Button button = Button.builder(label(entry, picked.contains(entry.uuid())), b -> toggle(entry, b))
                    .bounds(left + column * (btnW + COL_GAP), top + row * (BTN_H + GAP), btnW, BTN_H)
                    .build();
            buttons.put(entry.uuid(), button);
            addRenderableWidget(button);
        }

        confirmTop = top + listH + 8;
        confirmButton = Button.builder(Component.translatable("screen.mozzarella.haiqing.swap_confirm"),
                b -> submit())
                .bounds(this.width / 2 - Math.min(200, btnW) / 2, confirmTop, Math.min(200, btnW), BTN_H)
                .build();
        confirmButton.active = picked.size() == MAX_PICKED;
        addRenderableWidget(confirmButton);
    }

    private static Component label(OpenHaiqingGuidanceSelectPayload.Entry entry, boolean selected) {
        return Component.literal((selected ? "◆ " : "") + entry.name());
    }

    private void toggle(OpenHaiqingGuidanceSelectPayload.Entry entry, Button button) {
        UUID id = entry.uuid();
        if (picked.remove(id)) {
            button.setMessage(label(entry, false));
        } else {
            if (picked.size() >= MAX_PICKED) {
                return; // 已选满 2 人：先取消一个再选
            }
            picked.add(id);
            button.setMessage(label(entry, true));
        }
        if (confirmButton != null) {
            confirmButton.active = picked.size() == MAX_PICKED;
        }
    }

    private void submit() {
        if (picked.size() != MAX_PICKED) {
            return;
        }
        // 只是提议；服务端会再校验存活与阵营互斥
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new HaiqingGuidanceSelectPayload(picked.get(0), picked.get(1)));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.5 起 Screen#render 第一句就是 renderBackground，自绘必须放在 super 之后
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 16, MAIDEN_COLOR);
        if (confirmButton != null) {
            Component progress = Component.literal(picked.size() + " / " + MAX_PICKED);
            graphics.drawCenteredString(this.font, progress, this.width / 2,
                    confirmTop - 12, 0xFFB0B0B0);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
