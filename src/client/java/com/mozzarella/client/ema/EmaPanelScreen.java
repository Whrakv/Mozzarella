package com.mozzarella.client.ema;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * 阶段③「魔女杀手」的选人面板：点一名玩家 → 「确认击杀」→ 发 C2S。
 *
 * <p>按用户口径做<b>二次确认</b>：先选中（按钮高亮），再按确认才真的发出去，防误杀。</p>
 */
public class EmaPanelScreen extends Screen {

    private final List<UUID> candidates;
    private UUID selected;
    private Button confirm;

    public EmaPanelScreen(List<UUID> candidates) {
        super(Component.translatable("screen.mozzarella.ema_panel.title"));
        this.candidates = new ArrayList<>(candidates);
    }

    @Override
    protected void init() {
        int y = 56;
        for (UUID id : candidates) {
            String name = nameOf(id);
            addRenderableWidget(Button.builder(Component.literal(name), b -> {
                selected = id;
                refresh();
            }).bounds(this.width / 2 - 110, y, 220, 20).build());
            y += 24;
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
        graphics.drawCenteredString(this.font, this.title,
                this.width / 2, 24, 0xFFD0A0);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.mozzarella.ema_panel.hint"),
                this.width / 2, 40, 0xAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
