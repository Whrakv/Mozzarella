package com.mozzarella.client;

import com.mozzarella.network.PaintingDonePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/**
 * 「画板」界面（第 171 项）：16×16 的格子，<b>涂到一半（128 格）即完成</b>。
 *
 * <h3>为什么画面一点都不往服务端送</h3>
 * <p>用户口径是"只做完成即结束，不保存画面"。所以这里只在<b>涂够 {@link #REQUIRED} 格</b>时回一条
 * {@link PaintingDonePayload}（只带画板坐标），服务端据此结算宿主的绘画任务；
 * 关掉界面＝这幅画作废，没有任何存档。</p>
 *
 * <h3>操作</h3>
 * <ul>
 *   <li>左键（可按住拖动）＝用当前颜色涂；右键＝擦掉；</li>
 *   <li>下方一排色块＝选色（左键点一下），右边「清空」＝整幅重来；</li>
 *   <li>涂够一半的瞬间自动完成，稍停一下自动关闭。</li>
 * </ul>
 */
public class PaintingScreen extends Screen {

    /** 格子边长（格）。 */
    private static final int SIZE = 16;

    /**
     * 完成阈值：格子总数的 50%（用户 2026/10/3 口径："画画调整为不需要画满，50% 即可"）。
     * 进度行与这一条用同一个数，所以到 128/128 就显示"绘画完毕"。
     */
    private static final int REQUIRED = SIZE * SIZE / 2;

    /** 调色板（12 色 + 右键当橡皮）。 */
    private static final int[] PALETTE = {
            0xFFFFFF, 0xD8D8D8, 0x8A8A8A, 0x2B2B2B,
            0xE04B4B, 0xE8903C, 0xF2D64B, 0x6EC46E,
            0x4BC7D6, 0x4B7BE0, 0x9B6BE0, 0xE06BB4,
    };

    /** 0 = 没涂。 */
    private static final int EMPTY = 0;

    /** 完成后的停留（刻）——让玩家看见"满了"。 */
    private static final int FINISH_HOLD_TICKS = 15;

    private final BlockPos pos;

    /** 16×16 的格子，存 ARGB；0 表示空白。 */
    private final int[] cells = new int[SIZE * SIZE];

    private int filled;
    private int selected;
    private int cellSize = 12;
    private int gridX;
    private int gridY;

    private boolean done;
    private int doneTicks;

    public PaintingScreen(BlockPos pos) {
        super(Component.translatable("screen.mozzarella.painting.title"));
        this.pos = pos;
    }

    @Override
    protected void init() {
        layout();
        // 「清空」摆在标题那一行的右端（别和中间的调色板挤在一起）
        addRenderableWidget(Button.builder(Component.translatable("screen.mozzarella.painting.clear"),
                b -> clear())
                .bounds(gridX + SIZE * cellSize - 54, gridY - 28, 54, 18)
                .build());
    }

    /** 按窗口算一次版式：格子尽量大，但整幅画要留得下调色板与标题。 */
    private void layout() {
        int room = Math.min(width - 80, height - 110);
        cellSize = Math.max(6, Math.min(16, room / SIZE));
        int grid = SIZE * cellSize;
        gridX = (width - grid) / 2;
        gridY = (height - grid) / 2 - 12;
    }

    private void clear() {
        java.util.Arrays.fill(cells, EMPTY);
        filled = 0;
        done = false;
        doneTicks = 0;
    }

    // ==================== 渲染 ====================

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int grid = SIZE * cellSize;

        graphics.drawCenteredString(font, title, width / 2, gridY - 22, 0xFFFFFF);

        // 画布底：先铺一层深色，再逐格上色
        graphics.fill(gridX - 2, gridY - 2, gridX + grid + 2, gridY + grid + 2, 0xFF101010);
        for (int row = 0; row < SIZE; row++) {
            for (int col = 0; col < SIZE; col++) {
                int x = gridX + col * cellSize;
                int y = gridY + row * cellSize;
                int color = cells[row * SIZE + col];
                graphics.fill(x, y, x + cellSize, y + cellSize,
                        color == EMPTY ? 0xFFEFEFEF : 0xFF000000 | color);
            }
        }
        // 网格线：格子小的时候省掉，免得糊成一片
        if (cellSize >= 8) {
            for (int i = 0; i <= SIZE; i++) {
                int x = gridX + i * cellSize;
                int y = gridY + i * cellSize;
                graphics.fill(x, gridY, x + 1, gridY + grid, 0x40000000);
                graphics.fill(gridX, y, gridX + grid, y + 1, 0x40000000);
            }
        }
        // 悬停的格子描个边
        int hoverCol = (mouseX - gridX) / Math.max(1, cellSize);
        int hoverRow = (mouseY - gridY) / Math.max(1, cellSize);
        if (hoverCol >= 0 && hoverCol < SIZE && hoverRow >= 0 && hoverRow < SIZE) {
            int x = gridX + hoverCol * cellSize;
            int y = gridY + hoverRow * cellSize;
            graphics.fill(x, y, x + cellSize, y + 1, 0xFFFFFFFF);
            graphics.fill(x, y + cellSize - 1, x + cellSize, y + cellSize, 0xFFFFFFFF);
            graphics.fill(x, y, x + 1, y + cellSize, 0xFFFFFFFF);
            graphics.fill(x + cellSize - 1, y, x + cellSize, y + cellSize, 0xFFFFFFFF);
        }

        // 进度：按"完成所需格数"报，到 REQUIRED/REQUIRED 就是可以收工了
        graphics.drawCenteredString(font,
                Component.translatable("screen.mozzarella.painting.progress",
                        Math.min(filled, REQUIRED), REQUIRED),
                width / 2, gridY + grid + 6, 0xFFD27F);

        // 调色板
        int paletteY = gridY + grid + 22;
        int swatch = 14;
        int paletteWidth = PALETTE.length * (swatch + 2) - 2;
        int paletteX = width / 2 - paletteWidth / 2;
        for (int i = 0; i < PALETTE.length; i++) {
            int x = paletteX + i * (swatch + 2);
            graphics.fill(x - 1, paletteY - 1, x + swatch + 1, paletteY + swatch + 1,
                    i == selected ? 0xFFFFFFFF : 0x80000000);
            graphics.fill(x, paletteY, x + swatch, paletteY + swatch, 0xFF000000 | PALETTE[i]);
        }

        if (done) {
            graphics.drawCenteredString(font,
                    Component.translatable("screen.mozzarella.painting.done"),
                    width / 2, gridY - 8, 0x55FF55);
        } else {
            graphics.drawCenteredString(font,
                    Component.translatable("screen.mozzarella.painting.hint"),
                    width / 2, height - 14, 0x909090);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void tick() {
        if (!done) {
            return;
        }
        if (++doneTicks >= FINISH_HOLD_TICKS) {
            // 完成：告诉他一声并关掉（画面本身不保存）
            ClientPlayNetworking.send(new PaintingDonePayload(pos));
            done = false;
            onClose();
        }
    }

    // ==================== 输入 ====================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (done) {
            return true;
        }
        // 调色板
        int paletteY = gridY + SIZE * cellSize + 22;
        int swatch = 14;
        int paletteWidth = PALETTE.length * (swatch + 2) - 2;
        int paletteX = width / 2 - paletteWidth / 2;
        if (mouseY >= paletteY && mouseY <= paletteY + swatch) {
            for (int i = 0; i < PALETTE.length; i++) {
                int x = paletteX + i * (swatch + 2);
                if (mouseX >= x && mouseX <= x + swatch) {
                    selected = i;
                    return true;
                }
            }
        }
        if (paintAt(mouseX, mouseY, button == 1)) {
            return true;
        }
        // 拖动要靠 mouseDragged 自己接，这里不许 Screen 把点击吃掉
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (paintAt(mouseX, mouseY, button == 1)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    /** 涂 / 擦一格；返回是否落在画布上。 */
    private boolean paintAt(double mouseX, double mouseY, boolean erase) {
        int col = (int) Math.floor((mouseX - gridX) / (double) cellSize);
        int row = (int) Math.floor((mouseY - gridY) / (double) cellSize);
        if (col < 0 || col >= SIZE || row < 0 || row >= SIZE) {
            return false;
        }
        int index = row * SIZE + col;
        int next = erase ? EMPTY : PALETTE[selected];
        if (cells[index] != next) {
            boolean wasEmpty = cells[index] == EMPTY;
            cells[index] = next;
            if (wasEmpty && next != EMPTY) {
                filled++;
            } else if (!wasEmpty && next == EMPTY) {
                filled--;
            }
        }
        if (filled >= REQUIRED && !done) {
            done = true;
            doneTicks = 0;
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
