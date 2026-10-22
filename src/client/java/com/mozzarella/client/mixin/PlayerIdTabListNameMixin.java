package com.mozzarella.client.mixin;

import java.util.UUID;

import com.mozzarella.client.PlayerIdClientCache;
import com.mozzarella.id.PlayerIdAppearance;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 168 项（用户 2026/9/30）：让 ID 外观也出现在 <b>Tab 列表</b>上。
 *
 * <p>原版 Tab 那一行字由 {@code PlayerTabOverlay#getNameForDisplay(PlayerInfo)} 拼：
 * 先问 {@code PlayerInfo#getTabListDisplayName()}（1.21.1 的服务端 {@code ServerPlayer#getTabListDisplayName}
 * 已经**硬编码返回 null**），再退回 {@code PlayerTeam.formatNameForTeam(team, literal(profile.getName()))}
 * ——<b>全程不经过 {@code Player#getDisplayName}</b>，所以我们原先那两条注入对 Tab 完全无效。</p>
 *
 * <p>这里在 RETURN 上包一层：有样式就自绘（前缀 + 原名 + 后缀），没有就原样放行（保留原版的队伍格式）。
 * 客户端做的好处是<b>动画渐变每帧重算</b>（服务端烧录会把流动的渐变冻在发包那一刻）。</p>
 */
@Mixin(PlayerTabOverlay.class)
public class PlayerIdTabListNameMixin {

    @Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
    private void mozzarella$decorateTabName(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
        if (info == null || info.getProfile() == null) {
            return;
        }
        UUID id = info.getProfile().getId();
        PlayerIdAppearance.IdStyle style = PlayerIdClientCache.of(id);
        if (style == null) {
            return; // 没记录：保持原版（含队伍格式）
        }
        // 用户 2026/10/2："我们的样式应该覆盖队伍样式，而不是合在一起。"
        // 原版这一行的返回值是 Team.formatNameForTeam(team, literal(名字))——有队伍的玩家，
        // 里面已经带了**队伍色与队伍前后缀**；再往外套一层我们的样式，玩家就会同时看到
        // "队伍那套 + 我们那套"。所以有我们的样式时底用**纯名字**：整行按我们的样式渲染、
        // 队伍样式被覆盖掉（没样式的人上面已经提前 return，原版队伍格式照旧）。
        Component base = Component.literal(info.getProfile().getName());
        // 第 249 项：前缀/后缀是原版组件 JSON，样式覆盖统一在 decorate 里处理
        MutableComponent line = PlayerIdAppearance.decorate(base, style);
        // 2026/10/3（用户）：旁观者在 Tab 里要**和原版一模一样**。
        // 原版 `PlayerTabOverlay#decorateName(PlayerInfo, MutableComponent)` 只做一件事：
        // 目标处于旁观者模式时 `component.withStyle(ChatFormatting.ITALIC)`（已用 javap 核过字节码，
        // 只加斜体、**不**改颜色）。我们这一条是 RETURN 覆盖，把原版那一步的结果整个换掉了，
        // 于是有 ID 记录的旁观者在 Tab 里既不斜也不像旁观者 —— 这里补回同样的那一手。
        // 加在**根节点**上：前后缀自己 JSON 里写死的颜色/样式不受影响（覆盖不到它们设过的字段），
        // 没写样式的那部分则继承到斜体，所以"整段 ID 变斜"而"前后缀本身的字符不变"。
        if (info.getGameMode() == GameType.SPECTATOR) {
            line = line.withStyle(ChatFormatting.ITALIC);
        }
        cir.setReturnValue(line);
    }
}
