package com.mozzarella.client.ema;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * 阶段③「魔女杀手」的选人面板：<b>头像 + 名字</b>的瓷砖，点选后按「确认击杀」（二次确认）。
 */
public class EmaPanelScreen extends Screen {

    private static final int HEAD = 32;
    private static final int TILE_W = 72;
    private static final int TILE_H = 66;

    private final List<UUID> candidates;
    private final List<Tile> tiles = new ArrayList<>();
    private UUID selected;
    private Button confirm;

    public EmaPanelScreen(List<UUID> candidates) {
        super(Component.translatable("screen.mozzarella.ema_panel.title"));
        this.candidates = new ArrayList<>(candidates);
    }

    @Override
    protected void init() {
        tiles.clear();
        int n = Math.max(1, candidates.size());
        int gap = 8;
        int totalW = n * TILE_W + (n - 1) * gap;
        int startX = this.width / 2 - totalW / 2;
        int y = 60;
        int i = 0;
        for (UUID id : candidates) {
            Tile tile = new Tile(startX + i * (TILE_W + gap), y, id);
            tiles.add(tile);
            i++;
        }
        confirm = addRenderableWidget(Button.builder(
                Component.translatable("screen.mozzarella.ema_panel.confirm"), b -> submit())
                .bounds(this.width / 2 - 110, this.height - 58, 220, 20).build());
        addRenderableWidget(Button.builder(
                Component.translatable("screen.mozzarella.ema_panel.cancel"), b -> onClose())
                .bounds(this.width / 2 - 110, this.height - 32, 220, 20).build());
        refresh();
    }

    private void refresh() {
        if (confirm != null) {
            confirm.active = selected != null;
        }
    }

    private void submit() {
        if (selected == null) {
            return;
        }
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                new com.mozzarella.network.EmaPickPayload(selected));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 22, 0xFFD0A0);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.mozzarella.ema_panel.hint"),
                this.width / 2, 40, 0xAAAAAA);
        for (Tile tile : tiles) {
            tile.render(graphics, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (Tile tile : tiles) {
            if (tile.hit(mouseX, mouseY)) {
                selected = tile.id;
                refresh();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 一块"头像 + 名字"的瓷砖。 */
    private final class Tile {
        final int x;
        final int y;
        final UUID id;

        Tile(int x, int y, UUID id) {
            this.x = x;
            this.y = y;
            this.id = id;
        }

        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + TILE_W && my >= y && my <= y + TILE_H;
        }

        void render(GuiGraphics g, int mouseX, int mouseY) {
            boolean hover = hit(mouseX, mouseY);
            boolean chosen = id.equals(selected);
            int bg = chosen ? 0xC0402060 : (hover ? 0x90202028 : 0x90101018);
            g.fill(x, y, x + TILE_W, y + TILE_H, bg);
            g.renderOutline(x, y, TILE_W, TILE_H, chosen ? 0xFFFFD060 : (hover ? 0xFFC98CFF : 0xFF4A3A5A));

            AbstractClientPlayer target = clientPlayer(id);
            int headX = x + (TILE_W - HEAD) / 2;
            int headY = y + 5;
            if (target != null) {
                PlayerFaceRenderer.draw(g, target.getSkin().texture(), headX, headY, HEAD);
            }
            String name = nameOf(id);
            String shown = font.width(name) <= TILE_W - 6 ? name : font.plainSubstrByWidth(name, TILE_W - 12) + "…";
            g.drawCenteredString(font, shown, x + TILE_W / 2, headY + HEAD + 4,
                    chosen ? 0xFFFFD060 : 0xD8D8D8);
        }
    }

    private AbstractClientPlayer clientPlayer(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Player p = mc.level.getPlayerByUUID(id);
            if (p instanceof AbstractClientPlayer acp) {
                return acp;
            }
        }
        return null;
    }

    private String nameOf(UUID id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Player p = mc.level.getPlayerByUUID(id);
            if (p != null) {
                return p.getGameProfile().getName();
            }
        }
        return id.toString().substring(0, 8);
    }
}
