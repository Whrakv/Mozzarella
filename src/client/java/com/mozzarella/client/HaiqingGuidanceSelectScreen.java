package com.mozzarella.client;

import java.util.List;

import com.mozzarella.network.HaiqingGuidanceSelectPayload;
import com.mozzarella.network.OpenHaiqingGuidanceSelectPayload;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 命运少女右键【命运的指引】后的选择窗口（1.13.2 第二批）。
 *
 * <p>名单由服务端算好推下来（{@link OpenHaiqingGuidanceSelectPayload}）：只含存活的杀手同伙
 * （杀手阵营 + 杀手方中立）、不含她自己。点一个名字 = 把邀请发给他，然后关窗；
 * 认不认这份邀请仍由服务端 {@code HaiqingInvite.select} 说了算。</p>
 */
public class HaiqingGuidanceSelectScreen extends Screen {

    private static final int BTN_W = 170;
    private static final int BTN_H = 20;
    private static final int GAP = 4;

    private final List<OpenHaiqingGuidanceSelectPayload.Entry> candidates;

    public HaiqingGuidanceSelectScreen(OpenHaiqingGuidanceSelectPayload payload) {
        super(Component.translatable("screen.mozzarella.haiqing.guidance_select"));
        this.candidates = payload.candidates();
    }

    @Override
    protected void init() {
        int total = candidates.size() * (BTN_H + GAP) - GAP;
        int y = this.height / 2 - total / 2;
        for (OpenHaiqingGuidanceSelectPayload.Entry entry : candidates) {
            addRenderableWidget(Button.builder(Component.literal(entry.name()), button -> {
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
                        .send(new HaiqingGuidanceSelectPayload(entry.uuid()));
                onClose();
            }).bounds(this.width / 2 - BTN_W / 2, y, BTN_W, BTN_H).build());
            y += BTN_H + GAP;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.5 起 Screen#render 第一句就是 renderBackground，自绘必须放在 super 之后
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2,
                this.height / 2 - 60, 0xFFA0CBF5);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
