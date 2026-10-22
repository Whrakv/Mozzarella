package com.mozzarella.role;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 亡命徒模式（loose_soyokokoda / loose_koishi）初始携带清理（1.13.0.5）。
 *
 * <p>钥匙 / 信件是<b>每个职业开局都会通用发放</b>的基础物品；宿主的亡命徒模式在
 * {@code WTLooseEndsGameMode#initPlayerItems} 里靠"清空背包 + 只发亡命物品组"把它们挡掉。
 * 我们的两个亡命变体把 {@code initPlayerItems} 改成了空实现（角色物品改由 RoleInitialItems
 * 链路发放），于是漏掉了这一步——亡命凑so / 恋跳恋开局会带着钥匙和信件。</p>
 *
 * <p>这里按同样的目标做<b>针对性回收</b>：开局窗口（约 6 秒）内把玩家背包里的钥匙 / 门钥匙 /
 * 信件移除（保留职业物品），并覆盖开局后一小段由地图/其它流程补发的情况。只在这两个
 * 亡命模式里生效，普通模式不受影响。</p>
 */
public final class LooseKeyLetterGuard {

    /** 本次亡命局的开局 gameTime（-1 = 不在回收窗口）。 */
    private static long startTick = -1;

    private LooseKeyLetterGuard() {
    }

    public static void register() {
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> noteStart(level));
        io.wifi.starrailexpress.event.OnGameTrueStarted.EVENT.register(level -> noteStart(level));
        ServerTickEvents.END_SERVER_TICK.register(LooseKeyLetterGuard::tick);
    }

    /** 由两个亡命 GameMode 的 {@code initPlayerItems} 直接调用（角色物品已就位后再回收）。 */
    public static void stripAll(List<ServerPlayer> players) {
        for (ServerPlayer player : players) {
            strip(player);
        }
    }

    /** 移除该玩家背包/盔甲/副手里的钥匙与信件（保留其它物品）。 */
    public static void strip(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(TMMItems.KEY) || stack.is(TMMItems.IRON_DOOR_KEY)
                    || stack.is(TMMItems.LETTER)) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    private static void noteStart(ServerLevel level) {
        if (isLooseMode(level)) {
            startTick = level.getGameTime();
        }
    }

    /** 回收窗口内每 tick 兜底（防地图/其它流程在开局后一两秒补发）。 */
    private static void tick(MinecraftServer server) {
        if (startTick < 0) {
            return;
        }
        boolean keepWindow = false;
        for (ServerLevel level : server.getAllLevels()) {
            if (!isLooseMode(level)) {
                continue;
            }
            long elapsed = level.getGameTime() - startTick;
            if (elapsed >= 0 && elapsed <= 120) { // 开局后约 6 秒内持续兜底
                stripAll(level.players());
                keepWindow = true;
            }
        }
        if (!keepWindow) {
            startTick = -1; // 窗口结束（或本局已不是亡命局）
        }
    }

    private static boolean isLooseMode(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || !game.isRunning()) {
            return false;
        }
        io.wifi.starrailexpress.api.GameMode mode = game.getGameMode();
        return mode == LooseSoyokokodaGameMode.instance
                || mode == LooseKoishiGameMode.instance;
    }
}
