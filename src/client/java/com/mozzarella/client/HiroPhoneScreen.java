package com.mozzarella.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.role.NikaidoHiroRole;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 「希罗的手机」一级界面（1.14.0.0-alpha.35 第 126 项改版）：把「本局开局」记下的玩家
 * 排成头像墙。
 *
 * <h3>版式</h3>
 * <p>整屏背景是用户给的 {@code 魔裁手机.png}（774×1289 的竖屏素材），按窗口高度等比缩放居中。
 * 素材四周是机身、中间是亮屏，按亮度采样量出来的屏幕范围大约是
 * x ∈ [11.4%, 93%]、y ∈ [6.8%, 90.4%]——内容就摆进这个"屏幕"矩形里
 * （{@link #screenRect}），想微调只改那几个常量即可。</p>
 *
 * <h3>交互</h3>
 * <ul>
 *   <li>每格 = 头像 + <b>玩家名</b>（第 126 项：名字取代房间号）；点一下跳二级界面
 *       {@link HiroPhoneDetailScreen} 看具体信息。</li>
 *   <li>滚轮翻页（人多了才用得上）。</li>
 * </ul>
 */
public class HiroPhoneScreen extends Screen {

    /** 一条修饰符：翻译键（第 179 项）+ 文本兜底 + 自身颜色。 */
    public record Mod(String key, String text, int color) {
    }

    /** 一条情报。第 179/180 项：职业带翻译键，修饰符可能整条"不显示"。2.4.1 起带"已目击尸体"标记。 */
    public record Entry(UUID uuid, String name, int room, List<Mod> modifiers,
            String roleKey, String role, int roleColor, boolean modsShown, boolean dead) {
    }

    private static final ResourceLocation BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "textures/gui/hiro_phone.png");

    /** 素材原始尺寸（等比缩放用）。 */
    private static final float ART_W = 774.0F;
    private static final float ART_H = 1289.0F;

    /** 屏幕矩形在素材里的占比（亮度采样量出来的）。 */
    private static final float SCREEN_LEFT = 0.114F;
    private static final float SCREEN_RIGHT = 0.930F;
    private static final float SCREEN_TOP = 0.068F;
    private static final float SCREEN_BOTTOM = 0.904F;

    /** 屏幕矩形里再留一点内边距。 */
    private static final int PAD = 10;

    /** 每格：头像 24 + 名字 16。 */
    private static final int HEAD = 24;
    private static final int CELL_W = 46;
    private static final int CELL_H = HEAD + 16;

    private final List<Entry> entries;
    private final boolean showRoles;
    private int scroll;

    public HiroPhoneScreen(List<Entry> entries, boolean showRoles) {
        super(Component.translatable("screen.mozzarella.hiro_phone.title"));
        this.entries = entries;
        this.showRoles = showRoles;
    }

    /** 从服务端发来的 NBT 里拆出条目（已按房间号排序）。 */
    public static List<Entry> parse(CompoundTag tag) {
        List<Entry> list = new ArrayList<>();
        ListTag players = tag.getList("players", CompoundTag.TAG_COMPOUND);
        for (int i = 0; i < players.size(); i++) {
            CompoundTag item = players.getCompound(i);
            try {
                UUID uuid = item.getUUID("uuid");
                String name = item.getString("name");
                int room = item.getInt("room");
                String roleKey = item.contains("roleKey") ? item.getString("roleKey") : "";
                String role = item.getString("role");
                int roleColor = item.contains("roleColor") ? item.getInt("roleColor") : 0xFFFFFF;
                boolean modsShown = !item.contains("modsShown") || item.getBoolean("modsShown");
                List<Mod> mods = new ArrayList<>();
                ListTag modsTag = item.getList("mods", CompoundTag.TAG_COMPOUND);
                for (int j = 0; j < modsTag.size(); j++) {
                    CompoundTag mo = modsTag.getCompound(j);
                    mods.add(new Mod(mo.contains("key") ? mo.getString("key") : "",
                            mo.getString("name"),
                            mo.contains("color") ? mo.getInt("color") : 0xFFFFFF));
                }
                list.add(new Entry(uuid, name, room, mods, roleKey, role, roleColor, modsShown,
                        item.contains("dead") && item.getBoolean("dead")));
            } catch (Exception e) {
                MozzarellaMod.LOGGER.warn("Hiro phone: bad entry #{}", i, e);
            }
        }
        list.sort(Comparator.comparingInt(Entry::room).thenComparing(Entry::name));
        return list;
    }

    /** 这次是不是彩蛋模式（彩蛋才显示职业）。 */
    public static boolean showRoles(CompoundTag tag) {
        return tag.getBoolean("showRoles");
    }

    /**
     * 第 179 项（用户 9/30）：职业 / 修饰符名优先用**翻译键在客户端解析**。
     *
     * <p>服务端解析出来的文本只会是服务端的语言（默认 en_us），中文玩家的手机于是偶尔冒英文；
     * 键在客户端当前语言里不存在时（例如那个名字本来就是一段配置纯文本）才退回服务端给的文本。
     * 实现搬到公共的 {@link ClientText}（接单机那边也要用同一套）。</p>
     */
    public static Component label(String key, String fallback) {
        return ClientText.label(key, fallback);
    }

    // ==================== 版式 ====================

    /** 整张背景的矩形：按窗口高度等比缩放、水平居中。 */
    static int[] bgRect(int width, int height) {
        int h = height - 16;
        int w = Math.round(h * ART_W / ART_H);
        if (w > width - 16) {
            w = width - 16;
            h = Math.round(w * ART_H / ART_W);
        }
        return new int[] { (width - w) / 2, (height - h) / 2, w, h };
    }

    /** "屏幕"矩形（内容都摆在这上面）。 */
    static int[] screenRect(int width, int height) {
        int[] bg = bgRect(width, height);
        int x0 = bg[0] + Math.round(bg[2] * SCREEN_LEFT) + PAD;
        int x1 = bg[0] + Math.round(bg[2] * SCREEN_RIGHT) - PAD;
        int y0 = bg[1] + Math.round(bg[3] * SCREEN_TOP) + PAD;
        int y1 = bg[1] + Math.round(bg[3] * SCREEN_BOTTOM) - PAD;
        return new int[] { x0, y0, Math.max(40, x1 - x0), Math.max(40, y1 - y0) };
    }

    private int[] screenRect() {
        return screenRect(width, height);
    }

    /** 每页固定 3 列 × 6 行 = 18 人（第 130 项）。 */
    private int columns() {
        return 3;
    }

    private int rows() {
        return Math.min(6, Math.max(1, (screenRect()[3] - 40) / CELL_H));
    }

    private int maxScroll() {
        int totalRows = (entries.size() + columns() - 1) / columns();
        return Math.max(0, totalRows - rows());
    }

    private int cellX(int index) {
        int[] screen = screenRect();
        int gridW = columns() * CELL_W;
        return screen[0] + (screen[2] - gridW) / 2 + (index % columns()) * CELL_W;
    }

    private int cellY(int index) {
        int[] screen = screenRect();
        return screen[1] + 26 + (index / columns() - scroll) * CELL_H;
    }

    // ==================== 渲染 ====================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);

        int[] bg = bgRect(width, height);
        graphics.blit(BACKGROUND, bg[0], bg[1], 0.0F, 0.0F, bg[2], bg[3], bg[2], bg[3]);

        int[] screen = screenRect();
        graphics.drawCenteredString(font, title, screen[0] + screen[2] / 2, screen[1] + 6,
                NikaidoHiroRole.COLOR);

        if (entries.isEmpty()) {
            graphics.drawCenteredString(font,
                    Component.translatable("screen.mozzarella.hiro_phone.empty"),
                    screen[0] + screen[2] / 2, screen[1] + screen[3] / 2, 0xAAAAAA);
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        int top = screen[1] + 18;
        int bottom = screen[1] + screen[3];
        // 第 140 项（用户 9/30）：只画"本页这 18 个"（3 列 × rows() 行），越界的头像与名字一律不画。
        // 此前这里遍历的是全部 entries，唯一的裁剪是按像素 y 粗判，于是窗口高时屏幕上会画出
        // 远多于 18 人、甚至压到手机机身上（第 130 项只做了常量，渲染层没用上）。
        int pageSize = Math.max(1, columns() * rows());
        int from = Math.max(0, scroll) * columns();
        int to = Math.min(entries.size(), from + pageSize);
        for (int i = from; i < to; i++) {
            int x = cellX(i);
            int y = cellY(i);
            if (y + CELL_H < top || y > bottom - 10) {
                continue; // 纵向再兜一道（手机离屏时不画）
            }
            // 横向也夹一下：窗口很窄时格子会超出亮屏区域，压到机身上
            if (x < screen[0] - CELL_W || x > screen[0] + screen[2]) {
                continue;
            }
            boolean hover = mouseX >= x && mouseX < x + CELL_W && mouseY >= y && mouseY < y + CELL_H;
            if (hover) {
                graphics.fill(x, y - 2, x + CELL_W - 2, y + CELL_H - 4, 0x60FFFFFF);
            }
            int headX = x + (CELL_W - 2 - HEAD) / 2;
            PlayerFaceRenderer.draw(graphics, skinOf(entries.get(i).uuid()), headX, y, HEAD);
            // 2.4.1【存活状况查询】：被目击到尸体的人，头像右上角挂一枚骷髅头
            if (entries.get(i).dead()) {
                drawSkull(graphics, headX + HEAD - 6, y - 2);
            }
            // 第 126 项：头像下方显示玩家名（不再是房间号）
            String name = font.plainSubstrByWidth(entries.get(i).name(), CELL_W - 4);
            graphics.drawCenteredString(font, name, x + (CELL_W - 2) / 2, y + HEAD + 2, 0xFFFFFF);
        }

        graphics.drawCenteredString(font,
                Component.translatable("screen.mozzarella.hiro_phone.hint"),
                screen[0] + screen[2] / 2, bottom - 4, 0x909090);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /**
     * 2.4.1：一枚 10×9 的像素骷髅头（画在头像右上角）。
     *
     * <p>为什么自己画而不是打字符：原版字体没有 emoji（💀 与 ☠ 都不在 default 字体里，
     * 打出来是豆腐块）。几个 {@code fill} 拼一个白骨头骨 + 两枚眼窝，任何分辨率下都清楚。</p>
     */
    private static void drawSkull(GuiGraphics graphics, int x, int y) {
        final int bone = 0xFFF4F4F4;
        final int hollow = 0xFF1A1A1A;
        graphics.fill(x, y, x + 10, y + 9, hollow);       // 深色描边（浅色头像上也能看清）
        graphics.fill(x + 1, y + 1, x + 9, y + 7, bone);  // 颅骨
        graphics.fill(x + 2, y + 3, x + 4, y + 6, hollow); // 左眼窝
        graphics.fill(x + 6, y + 3, x + 8, y + 6, hollow); // 右眼窝
        graphics.fill(x + 3, y + 7, x + 7, y + 9, bone);   // 下颚
        graphics.fill(x + 4, y + 7, x + 5, y + 9, hollow); // 牙缝
    }

    /** 头像贴图：在线玩家用他本人的皮肤，离线玩家退化到原版默认皮肤。 */
    private static ResourceLocation skinOf(UUID uuid) {

        Minecraft client = Minecraft.getInstance();
        if (client.getConnection() != null) {
            PlayerInfo info = client.getConnection().getPlayerInfo(uuid);
            if (info != null) {
                return info.getSkin().texture();
            }
        }
        return DefaultPlayerSkin.get(uuid).texture();
    }

    // ==================== 输入 ====================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // 第 140 项：点击判定与渲染同口径——只有本页真正画出来的那 18 个格子能点
        int pageSize = Math.max(1, columns() * rows());
        int from = Math.max(0, scroll) * columns();
        int to = Math.min(entries.size(), from + pageSize);
        for (int i = from; i < to; i++) {
            int x = cellX(i);
            int y = cellY(i);
            if (mouseX >= x && mouseX < x + CELL_W && mouseY >= y && mouseY < y + CELL_H) {
                // 第 126 项：点头像 → 跳二级界面看具体信息
                Minecraft.getInstance().setScreen(
                        new HiroPhoneDetailScreen(this, entries.get(i), showRoles));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int next = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, maxScroll());
        if (next != scroll) {
            scroll = next;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
