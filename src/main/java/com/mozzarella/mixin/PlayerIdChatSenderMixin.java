package com.mozzarella.mixin;

import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.id.PlayerIdAppearance;
import com.mozzarella.scoreboard.TopPigState;

import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 217 项（用户 10/1）：ID 样式<b>只保留在 5 个位置</b>——Tab 列表、记分板、准星注视、
 * 聊天栏发送者、头顶名牌；其余位置（死亡提示、击杀播报、进服退出提示、指令反馈……）一律显示原样名字。
 *
 * <p>原来的做法是在服务端 {@code Player#getDisplayName} 上包一层（{@code PlayerIdDisplayNameMixin}），
 * 那是"凡是取显示名的地方都加装饰"，所以上面说的那些系统文案也会带上 ID。
 * 现在改成只在<b>玩家发言</b>这一条路上加：原版聊天那行由
 * {@code ChatType#bind(ResourceKey, Entity)} 拼名字，而这个重载<b>只有</b>
 * {@code ServerGamePacketListenerImpl}（玩家发言）会调——已经用映射表 + 服务端 jar 的常量池核对过，
 * 除 {@code ChatType} 自己以外唯一调用者就是它。于是死亡提示、进服提示等走别的路径，
 * 天然不带装饰，不需要一个个去追。</p>
 *
 * <p>另外四个位置都在客户端各自挂钩（{@code PlayerIdTabListNameMixin} 管 Tab、
 * {@code PlayerIdScoreboardNameMixin} 管记分板、{@code PlayerIdClientNameMixin} 管头顶名牌、
 * {@code MozzarellaClient} 的 {@code RENDER_PLAYER_NAME} 管准星），它们读的是同步过来的样式缓存，
 * 不依赖服务端显示名，所以这里删掉那条全局注入不会把它们带坏。</p>
 *
 * <p><b>2026/10/3（用户）——旁观者在聊天栏交给宿主那套</b>：旁观者模式下，聊天栏里
 * <b>名片前缀（含宿主的旁观标签）替换我们的样式</b>，也就是直接放行宿主的显示名
 * （{@code PlayerPrefixMixin} 给的就是"名片 + 名字"），我们不再往上面套 ID 前缀后缀。
 * 理由是可分辨性：聊天栏里一眼看出谁是旁观者比看 ID 装饰更重要。
 * <b>只有聊天栏这样</b>——Tab / 记分板 / 名牌 / 准星的规则都不变。</p>
 *
 * <p>榜一如果是旁观者，宿主的 {@code [旁观]} 会被换成 {@link #TOP_SPECTATOR_TAG}
 * （{@code §7[最🐷旁观]}，颜色沿用宿主那份旁观灰，不覆盖）：替换是按<b>翻译键</b>做的
 * （认出 {@link #HOST_SPECTATOR_TAG} 那个组件再换成我们自己的键），所以每种语言的客户端
 * 都拿自己语言的标签，不会把中文写死进别的语言里。</p>
 */
@Mixin(ChatType.class)
public class PlayerIdChatSenderMixin {

    /** {@code ChatType#bind(ResourceKey, Entity)}：按键名 + 实体拼一行聊天的"说话人"部分。 */
    private static final String BIND =
            "bind(Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/world/entity/Entity;)"
                    + "Lnet/minecraft/network/chat/ChatType$Bound;";

    /** 宿主给旁观者加的名片标签（`NameTagInventoryComponent#generate` 里那个翻译键）。 */
    private static final String HOST_SPECTATOR_TAG = "starrailexpress.tag.spectator";

    /** 榜一 + 旁观者时替换成的标签（各语言各自一份，颜色与宿主那份旁观灰一致）。 */
    private static final String TOP_SPECTATOR_TAG = "tag.mozzarella.spectator_top";

    @Inject(method = BIND, at = @At("HEAD"), cancellable = true)
    private static void mozzarella$decorateChatSender(ResourceKey<ChatType> type, Entity entity,
                                                      CallbackInfoReturnable<ChatType.Bound> cir) {
        // 只处理"玩家说话"：普通聊天与 /me 那种动作行；指令反馈、进服提示等键名不同，直接放行。
        // 按 location 比较（而不是 == 同一性），免得将来宿主/原版换个键实例就静默失效。
        net.minecraft.resources.ResourceLocation key = type.location();
        if (!ChatType.CHAT.location().equals(key) && !ChatType.EMOTE_COMMAND.location().equals(key)) {
            return;
        }
        if (!(entity instanceof ServerPlayer player)) {
            return;
        }
        String name = player.getGameProfile() == null ? null : player.getGameProfile().getName();
        // 2026/10/3（用户，第二版口径）：旁观者在聊天栏 = **宿主的名片**（含 `[旁观]`；
        // 榜一则是 `[最🐷旁观]`）+ **我们的 ID 与后缀**——**前缀**让位给名片，但 ID 与后缀的样式照旧生效。
        // 上一版是"整行放行宿主显示名"，于是"ID 与后缀的各种样式也没了"；榜一那次更糟：
        // 替换标签时我把该节点的兄弟一起丢了（宿主的显示名结构是 `名片根节点.append(名字)`，
        // 而名片根节点本身就是那个旁观标签组件），ID 于是整个消失、只剩 `[最🐷旁观]`。
        if (player.isSpectator()) {
            Component tag = spectatorNameTag(player, name);
            PlayerIdAppearance.IdStyle style = PlayerIdAppearance.of(player.getUUID(), name);
            Component base = Component.literal(player.getName().getString());
            Component body = style == null ? base
                    : PlayerIdAppearance.decorate(base, withoutPrefix(style));
            cir.setReturnValue(ChatType.bind(type, entity.level().registryAccess(),
                    tag == null ? body : tag.copy().append(body)));
            return;
        }
        // 2026/10/3：把名字一起给过去——按 UUID 查不到时按名字兜底（UUID 会随离线/正版变化）
        PlayerIdAppearance.IdStyle style = PlayerIdAppearance.of(player.getUUID(), name);
        if (style == null) {
            return; // 没记录：保持宿主的显示名（含名片前缀）
        }
        // 用户 2026/10/2：中间段用**纯名字**——宿主那份显示名带着名片前缀，旁观者还会多一个
        // [Spectator] 标记，那些都会跟我们的样式"合在一起"；有 ID 记录就用纯名字，
        // 整段归我们的样式（覆盖，而不是叠加）。
        Component base = Component.literal(player.getName().getString());
        cir.setReturnValue(ChatType.bind(type, entity.level().registryAccess(),
                PlayerIdAppearance.decorate(base, style)));
    }

    /**
     * 旁观者的<b>名片</b>（就是宿主 {@code NameTagInventoryComponent#generate()} 那一份：
     * 旁观标签 + 他选的名片 + 尾随空格）。榜一则把里面的旁观标签换成"榜一版"。
     *
     * <p>为什么直接用宿主的组件 API、而不是去拆 {@code Player#getDisplayName()}：后者是
     * {@code 名片.append(名字)}，拆出来要丢掉尾巴上的名字，既脆又容易像上一版那样把兄弟丢掉。
     * 拿不到名片（读失败 / 返回 null）时返回 {@code null}，调用方就只显示 ID 与后缀。</p>
     */
    private static Component spectatorNameTag(ServerPlayer player, String name) {
        Component tag;
        try {
            var component = net.exmo.sre.nametag.NameTagInventoryComponent.KEY.get(player);
            tag = component == null ? null : component.generate();
        } catch (Throwable ex) {
            MozzarellaMod.LOGGER.warn("[ID] could not read {}'s name tag: {}", name, ex.toString());
            return null;
        }
        if (tag == null) {
            return null;
        }
        if (TopPigState.isTopPigName(name) || TopPigState.isTopPig(player.getUUID())) {
            tag = replaceSpectatorTag(tag, name);
        }
        // 用户 2026/10/3：**名片后面要空一格**，和原版 SRE 的格式一致（`§7[旁观] 名字`）。
        // 宿主 `generate()` 里本来就有 `append(" ")`，这里只是把它变成**显式保证**：
        // 万一将来宿主那份不带尾空格（或结构变了），也不会变成"`[旁观]名字`"贴在一起。
        if (!tag.getString().endsWith(" ")) {
            tag = tag.copy().append(" ");
        }
        return tag;
    }

    /**
     * 副本：<b>前缀让位给名片</b>，只留 ID 与后缀（颜色 / 渐变 / 彩虹照旧由 {@code decorate} 处理）。
     *
     * <p>前缀文字清空之后 {@code decorate} 自然就不会去拼它（也不会因为去重而把 base 当成带过前缀）。</p>
     */
    private static PlayerIdAppearance.IdStyle withoutPrefix(PlayerIdAppearance.IdStyle style) {
        PlayerIdAppearance.IdStyle out = style.copy();
        out.prefix = "";
        out.prefixStyle.clearAll();
        return out;
    }

    /**
     * 把宿主那份旁观标签换成"榜一版"（{@code §7[旁观]} → {@code §7[最🐷旁观]}）。
     *
     * <p>做法是<b>按翻译键认</b>：递归走一遍组件树，遇到内容是
     * {@link TranslatableContents} 且键为 {@link #HOST_SPECTATOR_TAG} 的节点，
     * 就换成我们自己的 {@link #TOP_SPECTATOR_TAG}。于是：</p>
     * <ul>
     *   <li><b>语言无关</b>：两个都是翻译键，各语言客户端各自解析（中文看到 {@code [最🐷旁观]}，
     *       英文看到 {@code [最🐷Spectator]}……），不会把中文写死进别的语言；</li>
     *   <li><b>颜色不动</b>：标签的颜色写在宿主与我们的翻译值里（都是 {@code §7} 那份旁观灰），
     *       我们只换文字、不套任何样式覆盖；</li>
     *   <li>其余部分（他选的名片、尾随空格）原样保留，所以只多一个"最🐷"。</li>
     * </ul>
     *
     * <p>⚠️ <b>2026/10/3 的坑（必须保留兄弟节点）</b>：宿主的显示名结构是
     * {@code 名片根节点.append(名字)}，而名片根节点<b>本身就是这个旁观标签组件</b>——
     * 所以替换到这里时如果把 {@code getSiblings()} 丢掉，名字（和别的名片）会一起消失
     * （用户报的"只剩 [最🐷旁观]、ID 整个没了"）。现在换掉文字的同时把样式与兄弟原样搬过去。</p>
     *
     * <p>万一没找到那个标签（宿主改键名了）就原样返回并打一条 WARN。</p>
     */
    private static Component replaceSpectatorTag(Component src, String who) {
        boolean[] found = {false};                     // 局部标记，不用静态字段（聊天虽是服务端线程，但状态就地更干净）
        Component replaced = replaceTag(src, found);
        if (replaced == null || !found[0]) {
            MozzarellaMod.LOGGER.warn(
                    "[ID] spectator tag '{}' not found in {}'s name tag; showing it unchanged",
                    HOST_SPECTATOR_TAG, who);
            return src;
        }
        return replaced;
    }

    /** 递归替换（返回 null = 整棵子树没有需要换的节点）。 */
    private static Component replaceTag(Component src, boolean[] found) {
        if (src == null) {
            return null;
        }
        boolean isHostTag = src.getContents() instanceof TranslatableContents t
                && HOST_SPECTATOR_TAG.equals(t.getKey());
        List<Component> children = src.getSiblings();
        if (isHostTag) {
            found[0] = true;
            MutableComponent out = Component.translatable(TOP_SPECTATOR_TAG);
            out.setStyle(src.getStyle());              // 只换文字：样式照搬
            for (Component child : children) {         // 兄弟一个都不能丢（名字就在这里面）
                Component replaced = replaceTag(child, found);
                out.append(replaced == null ? child : replaced);
            }
            return out;
        }
        if (children.isEmpty()) {
            return null;
        }
        MutableComponent out = MutableComponent.create(src.getContents());
        out.setStyle(src.getStyle());
        boolean changed = false;
        for (Component child : children) {
            Component replaced = replaceTag(child, found);
            changed |= replaced != null;
            out.append(replaced == null ? child : replaced);
        }
        return changed ? out : null;
    }
}
