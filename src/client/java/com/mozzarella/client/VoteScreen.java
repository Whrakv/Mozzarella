package com.mozzarella.client;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;

import com.mozzarella.network.OpenVoteScreenPayload;
import com.mozzarella.network.SubmitVotePayload;
import com.mozzarella.vote.VoteCategory;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 角色投票窗口：单个全宽可滚动列表，内部按四栏（狼/警/中立/平民）分组——每栏一个表头行 + 若干可点选的角色行。
 * 点角色行切换选择（单选栏会替换、平民栏最多 3 个），至少选 1 个"确认"即可用（1.6.21.0 起不要求
 * 各栏选满），提交 {@link SubmitVotePayload} 给服务端。见 {@code docs/投票系统.md}。
 */
public class VoteScreen extends Screen {

    private static final int HEADER_COLOR = 0xFFFF55;
    private static final int SELECTED_MARK_COLOR = 0x55FF55;

    private final EnumMap<VoteCategory, List<RoleEntry>> byCat = new EnumMap<>(VoteCategory.class);
    private final EnumMap<VoteCategory, LinkedHashSet<String>> selected = new EnumMap<>(VoteCategory.class);

    private VoteList list;
    private Button confirm;

    private record RoleEntry(String id, Component name, int color) {
    }

    public VoteScreen(List<OpenVoteScreenPayload.Entry> options) {
        super(Component.translatable("screen.mozzarella.vote.title"));
        for (VoteCategory c : VoteCategory.values()) {
            byCat.put(c, new ArrayList<>());
            selected.put(c, new LinkedHashSet<>());
        }
        for (OpenVoteScreenPayload.Entry e : options) {
            VoteCategory cat = VoteCategory.byOrdinal(e.category());
            if (cat == null) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(e.roleId());
            SRERole role = id == null ? null : TMMRoles.ROLES.get(id);
            Component name = role != null ? role.getName() : Component.literal(e.roleId());
            int color = role != null ? (role.getColor() | 0xFF000000) : 0xFFFFFFFF;
            byCat.get(cat).add(new RoleEntry(e.roleId(), name, color));
        }
        prefillFromMemory();
    }

    /** 本地记忆预选：上次提交过的角色若仍在本次可投列表中则自动勾上（不超过各栏上限）。 */
    private void prefillFromMemory() {
        for (String savedId : VoteMemory.load()) {
            for (VoteCategory cat : VoteCategory.values()) {
                boolean inOptions = byCat.get(cat).stream().anyMatch(r -> r.id().equals(savedId));
                if (!inOptions) {
                    continue;
                }
                LinkedHashSet<String> sel = selected.get(cat);
                if (sel.size() < cat.required) {
                    sel.add(savedId);
                }
                break;
            }
        }
    }

    @Override
    protected void init() {
        list = new VoteList(minecraft, width, height - 72, 40, 18);
        for (VoteCategory c : VoteCategory.values()) {
            list.addRow(new VoteRow(c, null, categoryHeader(c), HEADER_COLOR, true));
            for (RoleEntry r : byCat.get(c)) {
                list.addRow(new VoteRow(c, r.id(), r.name(), r.color(), false));
            }
        }
        addRenderableWidget(list);

        confirm = Button.builder(Component.translatable("screen.mozzarella.vote.confirm"), b -> submit())
                .bounds(width / 2 - 154, height - 28, 150, 20).build();
        addRenderableWidget(confirm);
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(width / 2 + 4, height - 28, 150, 20).build());

        updateConfirm();
    }

    private Component categoryHeader(VoteCategory c) {
        return Component.translatable("screen.mozzarella.vote.category." + c.name().toLowerCase(),
                selected.get(c).size(), c.required);
    }

    private void toggle(VoteCategory category, String roleId) {
        LinkedHashSet<String> sel = selected.get(category);
        if (sel.contains(roleId)) {
            sel.remove(roleId);
        } else {
            if (category.required == 1) {
                sel.clear();
            }
            if (sel.size() < category.required) {
                sel.add(roleId);
            }
        }
        updateConfirm();
    }

    private boolean isSelected(VoteCategory category, String roleId) {
        return selected.get(category).contains(roleId);
    }

    private void updateConfirm() {
        // 1.6.21.0 起不要求各栏选满：至少选 1 个即可提交（各栏数量仍受上限约束）
        int total = 0;
        for (VoteCategory c : VoteCategory.values()) {
            total += selected.get(c).size();
        }
        confirm.active = total > 0;
    }

    private void submit() {
        List<String> ids = new ArrayList<>();
        for (VoteCategory c : VoteCategory.values()) {
            ids.addAll(selected.get(c));
        }
        VoteMemory.save(ids);
        ClientPlayNetworking.send(new SubmitVotePayload(ids));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawCenteredString(font, title, width / 2, 16, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("screen.mozzarella.vote.hint"),
                width / 2, 28, 0xAAAAAA);
    }

    // ==================== 列表 ====================

    private class VoteList extends ObjectSelectionList<VoteRow> {
        VoteList(Minecraft mc, int width, int height, int y, int itemHeight) {
            super(mc, width, height, y, itemHeight);
        }

        void addRow(VoteRow row) {
            addEntry(row);
        }

        @Override
        public int getRowWidth() {
            return 300;
        }

        @Override
        protected int getScrollbarPosition() {
            return width / 2 + 152;
        }
    }

    private class VoteRow extends ObjectSelectionList.Entry<VoteRow> {
        private final VoteCategory category;
        private final String roleId; // header 行为 null
        private final Component label;
        private final int color;
        private final boolean header;

        VoteRow(VoteCategory category, String roleId, Component label, int color, boolean header) {
            this.category = category;
            this.roleId = roleId;
            this.label = label;
            this.color = color;
            this.header = header;
        }

        @Override
        public void render(GuiGraphics g, int index, int top, int left, int rowWidth, int rowHeight,
                int mouseX, int mouseY, boolean hovering, float partialTick) {
            if (header) {
                g.drawString(font, categoryHeader(category), left, top + 4, HEADER_COLOR);
                return;
            }
            boolean sel = isSelected(category, roleId);
            String mark = sel ? "■ " : "□ "; // ■ / □
            g.drawString(font, mark, left + 8, top + 4, sel ? SELECTED_MARK_COLOR : 0x888888);
            g.drawString(font, label, left + 22, top + 4, color);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (header || button != 0) {
                return false;
            }
            toggle(category, roleId);
            return true;
        }

        @Override
        public Component getNarration() {
            return label;
        }
    }
}
