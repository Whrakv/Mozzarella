package com.mozzarella.client.mixin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.UUID;

import com.mozzarella.client.PlayerIdClientCache;
import com.mozzarella.id.PlayerIdAppearance;
import com.mozzarella.scoreboard.PigLeaderboard;
import com.mozzarella.scoreboard.TopPigState;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 168 项（用户 2026/9/30）：让 ID 外观也出现在<b>计分板侧边栏</b>上。
 *
 * <p>侧边栏的画法是原版 {@code Gui#displayScoreboardSidebar} → {@code Scoreboard#listPlayerScores(Objective)}
 * → {@code Gui} 内部把 {@code PlayerScoreEntry#ownerName()} 交给
 * {@code PlayerTeam.formatNameForTeam(team, ...)}。<b>宿主完全没有计分板代码</b>，所以我们自己接这一处。</p>
 *
 * <p>这里在 RETURN 上重写每个条目的 {@code display}：{@code ownerName()} 会优先用 {@code display}，
 * 于是侧边栏那一行就跟着变了。{@code owner()} 只有登录名字符串（没有 UUID），
 * 第 251 项起先按名字查同步过来的样式（离线也查得到），查不到再退回"在线玩家列表反查 UUID"。</p>
 *
 * <h2>第 266 项（用户 2026/10/2 实测）：为什么只有记分板会把榜一的粉色盖掉</h2>
 *
 * <p>五处显示面里只有这一处的 base 不是"现算"的：{@code entry.ownerName()} 是<b>服务端在设置分数
 * 那一刻</b>发下来的显示名<b>快照</b>（{@code Score#display()} → {@code ClientboundSetScorePacket}，
 * 空的才会退回登录名），里面可能已经带着<b>当时</b>那份装饰——旧前缀、旧颜色，甚至是别人当时设的
 * 渐变。而 {@code decorate} 里有第 243 项那条"base 已经带过这个前缀就不再重复加"的去重，
 * 于是那份**旧快照**留了下来：榜一的 {@code [最🐷之人] } 就变成了"他当时那份样式"的样子
 * （用户实测：他自己设过 {@code all rainbow}，于是强制的粉前缀被渲染成彩虹色）。
 * Tab / 聊天栏 / 准星 / 名牌四处都是每帧现算的，所以只有记分板坏——这正是用户那句
 * "只有记分板的位置会导致粉色样式被覆盖"。</p>
 *
 * <p>修法：在线玩家一律用**实体当前的显示名**当 base（和聊天栏那条 {@code PlayerIdChatSenderMixin}
 * 的口径一致——名牌那条注入已经按当前的强制样式装饰过，去重后不会重复加前缀）；
 * 只能拿到快照的离线玩家（榜上还留着他的分数），如果这一行是榜一的强制前缀，
 * 就**直接丢掉快照、用纯登录名重建**，免得旧样式把粉色压住。</p>
 */
@Mixin(Scoreboard.class)
public class PlayerIdScoreboardNameMixin {

    @Inject(method = "listPlayerScores(Lnet/minecraft/world/scores/Objective;)Ljava/util/Collection;",
            at = @At("RETURN"), cancellable = true)
    private void mozzarella$decorateSidebar(Objective objective,
            CallbackInfoReturnable<Collection<PlayerScoreEntry>> cir) {
        Collection<PlayerScoreEntry> original = cir.getReturnValue();
        if (original == null || original.isEmpty()) {
            return;
        }
        ArrayList<PlayerScoreEntry> out = new ArrayList<>(original.size());
        boolean changed = false;
        for (PlayerScoreEntry entry : original) {
            String owner = entry.owner();
            // 第 251 项（用户 2026/10/2）：先用"按名字"的查法——离线玩家不在在线列表里，
            // 旧写法（只查在线）会让他这一行的 ID 样式消失；样式现在跟着名字一起同步过来了。
            PlayerIdAppearance.IdStyle style = PlayerIdClientCache.byName(owner);
            UUID id = resolve(owner);
            if (style == null) {
                style = id == null ? null : PlayerIdClientCache.of(id);
            }
            if (style == null) {
                out.add(entry);
                continue;
            }
            // 第 266 项：base 取"当前"的名字，而不是那份可能早就过期的快照；
            // 用户 2026/10/2：连快照也不用了——那份里可能带着旧样式或队伍样式（SRE 死亡后的
            // [Spectator] 那种），而我们的样式要**覆盖**它，所以这一行一律用纯登录名重建。
            Component base = liveDisplayName(owner);
            if (base == null) {
                base = Component.literal(owner);
            }
            // 第 243 项那个"重复前缀"的坑（base 已经带过前缀时不再重复加）由
            // PlayerIdAppearance.decorate 统一去重，这里只管塞回去。
            out.add(new PlayerScoreEntry(owner, entry.value(),
                    PlayerIdAppearance.decorate(base, style), entry.numberFormatOverride()));
            changed = true;
        }
        if (changed) {
            cir.setReturnValue(out);
        }
    }

    /**
     * 这名玩家此刻的<b>实时</b>显示名（第 266 项）：客户端世界里的那个实体算出来的，
     * 已经过名牌那条注入（{@code PlayerIdClientNameMixin}）按当前样式装饰。
     * 拿不到实体（离线 / 还没加进来）返回 {@code null}，调用方退回快照。
     */
    private static Component liveDisplayName(String scoreboardName) {
        Player player = findOnline(scoreboardName);
        return player == null ? null : player.getDisplayName();
    }

    /** 这一行是不是榜一的强制粉色（第 266 项）：在线看 UUID，离线只能看前缀文字对不对得上。 */
    private static boolean isTopPigRow(UUID id, PlayerIdAppearance.IdStyle style) {
        if (id != null && TopPigState.isTopPig(id)) {
            return true;
        }
        if (style == null) {
            return false;
        }
        String visible = style.visibleTextOf(PlayerIdAppearance.PREFIX);
        // 新版没有尾随空格；老存档里那份带空格的也认（用户 2026/10/2 删掉了那个空格）
        return PigLeaderboard.TOP_PREFIX_TEXT.equals(visible)
                || PigLeaderboard.TOP_PREFIX_TEXT_LEGACY.equals(visible);
    }

    /** 计分板的键是登录名（scoreboardName），按客户端的在线玩家列表反查 UUID。 */
    private static UUID resolve(String scoreboardName) {
        Player player = findOnline(scoreboardName);
        return player == null ? null : player.getUUID();
    }

    /** 按登录名找客户端世界里的玩家实体（拿不到就 {@code null}）。 */
    private static Player findOnline(String scoreboardName) {
        if (scoreboardName == null || scoreboardName.isEmpty()) {
            return null;
        }
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return null;
        }
        for (Player player : level.players()) {
            if (player != null && player.getGameProfile() != null
                    && scoreboardName.equals(player.getGameProfile().getName())) {
                return player;
            }
        }
        return null;
    }
}
