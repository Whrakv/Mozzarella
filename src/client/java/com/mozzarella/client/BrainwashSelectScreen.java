package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mozzarella.network.BrainwashSelectPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;

/**
 * 夏目安安【洗脑】的选人窗口（由服务端 {@code OpenBrainwashSelectPayload} 触发弹出）。
 * 参考阴谋家的选择屏：列出场上其他存活玩家的按钮，点选后回传 {@link BrainwashSelectPayload}。
 *
 * <ul>
 *   <li>使用物品(0)：选 1 名玩家 → 提交；</li>
 *   <li>切换物品(1)：先选玩家，再选 0-8 的物品栏格 → 提交；</li>
 *   <li>瞄准(2)：先选"转向者"，再选"朝向目标" → 提交。</li>
 * </ul>
 */
public class BrainwashSelectScreen extends Screen {

    private final int mode;
    private int phase = 0;

    private UUID first;
    private String firstName = "";

    public BrainwashSelectScreen(int mode) {
        super(Component.translatable("screen.mozzarella.natsume.title"));
        this.mode = mode;
    }

    @Override
    protected void init() {
        super.init();
        clearWidgets();
        if (mode == 1 && phase == 1) { // 切换物品的第二阶段：选 0-8 格号
            buildSlotButtons();
        } else {
            buildPlayerButtons();
        }
    }

    private List<AbstractClientPlayer> alivePlayers() {
        List<AbstractClientPlayer> list = new ArrayList<>();
        if (minecraft == null || minecraft.level == null || minecraft.player == null) {
            return list;
        }
        for (AbstractClientPlayer p : minecraft.level.players()) {
            if (p.getUUID().equals(minecraft.player.getUUID()) || p.isSpectator()) {
                continue;
            }
            // 瞄准第二阶段：排除已选的"转向者"。
            if (mode == 2 && phase == 1 && first != null && p.getUUID().equals(first)) {
                continue;
            }
            list.add(p);
        }
        return list;
    }

    private void buildPlayerButtons() {
        List<AbstractClientPlayer> players = alivePlayers();
        if (players.isEmpty()) {
            onClose();
            return;
        }
        int cols = Math.min(6, players.size());
        int bw = 64;
        int bh = HEAD_SIZE + 18;
        int sx = 6;
        int sy = 6;
        int rows = (int) Math.ceil(players.size() / (double) cols);
        int totalW = cols * (bw + sx) - sx;
        int totalH = rows * (bh + sy) - sy;
        int startX = (width - totalW) / 2;
        int startY = (height - totalH) / 2;
        for (int i = 0; i < players.size(); i++) {
            AbstractClientPlayer p = players.get(i);
            int col = i % cols;
            int row = i / cols;
            int x = startX + col * (bw + sx);
            int y = startY + row * (bh + sy);
            addRenderableWidget(new PlayerHeadButton(x, y, bw, bh, p));
        }
    }

    /** 头像尺寸（像素）。 */
    private static final int HEAD_SIZE = 24;

    /**
     * 带皮肤头像的选人按钮：上方画玩家头像、下方画名字，与宿主阴谋家
     * {@code ConspiratorPlayerWidget} 用的是同一套 {@link PlayerFaceRenderer}。
     */
    private class PlayerHeadButton extends Button {

        private final AbstractClientPlayer target;

        PlayerHeadButton(int x, int y, int w, int h, AbstractClientPlayer target) {
            super(x, y, w, h, Component.literal(target.getName().getString()),
                    b -> {
                    }, DEFAULT_NARRATION);
            this.target = target;
        }

        @Override
        public void onPress() {
            onPickPlayer(target.getUUID(), target.getName().getString());
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float delta) {
            boolean hover = isHovered();
            g.fill(getX(), getY(), getX() + width, getY() + height,
                    hover ? 0xC0402060 : 0x90101018);
            g.renderOutline(getX(), getY(), width, height,
                    hover ? 0xFFC98CFF : 0xFF4A3A5A);

            int headX = getX() + (width - HEAD_SIZE) / 2;
            int headY = getY() + 3;
            PlayerFaceRenderer.draw(g, target.getSkin().texture(), headX, headY, HEAD_SIZE);

            // 名字过长就截断，避免糊出按钮外。
            String name = target.getName().getString();
            String shown = font.width(name) <= width - 4 ? name : font.plainSubstrByWidth(name, width - 10) + "…";
            g.drawCenteredString(font, shown, getX() + width / 2,
                    headY + HEAD_SIZE + 3, hover ? 0xFFFFFF : 0xC8C8C8);
        }
    }

    private void buildSlotButtons() {
        int bw = 28;
        int bh = 24;
        int sx = 6;
        int totalW = 9 * (bw + sx) - sx;
        int startX = (width - totalW) / 2;
        int y = height / 2 - bh / 2;
        for (int n = 0; n <= 8; n++) {
            int slot = n;
            int x = startX + n * (bw + sx);
            addRenderableWidget(Button.builder(Component.literal(String.valueOf(n)), b -> onPickSlot(slot))
                    .bounds(x, y, bw, bh).build());
        }
    }

    private void onPickPlayer(UUID uuid, String name) {
        switch (mode) {
            case 0 -> { // 使用物品
                send(0, uuid, null, 0);
                onClose();
            }
            case 1 -> { // 切换物品：进入选格阶段
                first = uuid;
                firstName = name;
                phase = 1;
                rebuild();
            }
            case 2 -> { // 瞄准
                if (phase == 0) {
                    first = uuid;
                    firstName = name;
                    phase = 1;
                    rebuild();
                } else {
                    send(2, first, uuid, 0);
                    onClose();
                }
            }
            default -> onClose();
        }
    }

    private void onPickSlot(int slot) {
        send(1, first, null, slot);
        onClose();
    }

    private void rebuild() {
        clearWidgets();
        init();
    }

    private void send(int m, UUID a, UUID b, int slot) {
        ClientPlayNetworking.send(new BrainwashSelectPayload(m, a, b, slot));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        // super.render 内部已经画过背景了，别重复调，否则模糊/压暗叠两层
        super.render(g, mouseX, mouseY, delta);
        Component title = Component.translatable(titleKey()).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD);
        g.drawCenteredString(font, title, width / 2, 24, 0xFFFFFF);
    }

    private String titleKey() {
        return switch (mode) {
            case 0 -> "screen.mozzarella.natsume.use_item";
            case 1 -> phase == 0 ? "screen.mozzarella.natsume.switch_player" : "screen.mozzarella.natsume.switch_slot";
            case 2 -> phase == 0 ? "screen.mozzarella.natsume.aim_actor" : "screen.mozzarella.natsume.aim_target";
            default -> "screen.mozzarella.natsume.title";
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
