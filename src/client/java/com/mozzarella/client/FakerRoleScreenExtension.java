package com.mozzarella.client;

import java.awt.Point;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.FakerSkinSelectPayload;

import io.wifi.starrailexpress.client.gui.screen.ingame.LimitedInventoryScreen;
import io.wifi.starrailexpress.client.gui.screen.ingame.RoleScreenHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;

import org.agmas.noellesroles.client.rolescreen.PlayerListRoleScreenExtension;

/**
 * 伪造家的背包界面扩展：一排头像，事先定好<b>下一具假人顶谁的脸</b>。
 *
 * <p>1.11.8.0 以前是【伪造】第二段弹一个选脸窗口。改成事先选的理由与古怪神探那次一样：
 * 埋好标记按下技能的那一下正是最紧张的时候，弹窗打断人；而且顶谁的脸本来就是<b>提前想好</b>
 * 的事——「我要让他们以为 A 在这边」。顺带还解决了一个副作用：开窗那一下技能返回 {@code false}
 * 不进冷却，冷却得在 {@code onSkinPicked} 里手写一份，现在整段可以删掉了。</p>
 *
 * <p>没选人（或选中的人出局了）就<b>随机一名存活玩家</b>——和旧版本一样，绝不让技能白废一次。</p>
 *
 * <p>候选名单取自<b>玩家列表</b>而不是 {@code level.players()}——后者只含加载范围内的玩家，
 * 而伪造家埋标记时多半离别人很远，拿它建池会漏掉半场人。</p>
 */
public final class FakerRoleScreenExtension extends PlayerListRoleScreenExtension<UUID> {

    @Override
    protected RoleScreenHelper<UUID> createHelper(LocalPlayer player) {
        RoleScreenHelper<UUID> helper = new RoleScreenHelper<>(
                player,
                com.mozzarella.MozzarellaMod.fakerRole(),
                this::createWidget,
                TEXT_PROVIDER,
                this::drawHint,
                this::eligiblePlayers);
        helper.setNameExtractor(this::nameOf);      // 开搜索框（顺带按名排序）
        helper.setSort(java.util.Comparator                 // 再覆盖成"活人排前面，同组按名"
                .<UUID, Integer>comparing(u -> isAlive(Minecraft.getInstance()
                        .getConnection().getPlayerInfo(u)) ? 0 : 1)
                .thenComparing(this::nameOf, String.CASE_INSENSITIVE_ORDER));
        return helper;
    }

    private String nameOf(UUID uuid) {
        PlayerInfo info = Minecraft.getInstance().getConnection().getPlayerInfo(uuid);
        return info == null ? "" : info.getProfile().getName();
    }

    private Button createWidget(LimitedInventoryScreen screen, int x, int y, UUID uuid, int index) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return null;
        }
        PlayerInfo info = client.player.connection.getPlayerInfo(uuid);
        if (info == null) {
            return null;
        }
        HeadPickWidget widget = new HeadPickWidget(screen, x, y, uuid, info,
                FakerSkinState::isTarget,
                on -> on
                        ? Component.translatable("widget.mozzarella.faker.deselect")
                        : Component.translatable("widget.mozzarella.faker.select",
                                info.getProfile().getName()),
                target -> ClientPlayNetworking.send(new FakerSkinSelectPayload(target)));
        screen.addRoleWidget(widget);
        return widget;
    }

    /** 列表下方那一行：下一具假人顶谁的脸。 */
    private void drawHint(GuiGraphics context, Point center) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.font == null) {
            return;
        }
        UUID target = FakerSkinState.target();
        Component line = target == null
                ? Component.translatable("hud.mozzarella.faker.skin_random")
                : Component.translatable("hud.mozzarella.faker.skin_picked", nameOf(target));
        context.drawString(client.font, line,
                center.x - client.font.width(line) / 2, center.y + 40, 0xC98CFF);
    }

    /**
     * 全部在线玩家。
     *
     * <p>出局的人<b>照样列出来</b>——"人少了一个"本身就是情报，列表缺一格等于替别人数人头。
     * 真选了个死人，服务端 {@code FakerDummyManager.resolveSkinOwner} 会退回随机并说一声。</p>
     *
     * <p>自己列不列看 {@code fakerDummySelfSkinEnabled}（默认列）：顶着自己的脸放一个出去
     * 是有用的——别人看见"他"站在那边，就不会去别处找他。</p>
     */
    private List<UUID> eligiblePlayers() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) {
            return List.of();
        }
        UUID self = client.player.getUUID();
        boolean allowSelf = MozzarellaConfig.get().fakerDummySelfSkinEnabled;
        return client.player.connection.getListedOnlinePlayers().stream()
                .map(info -> info.getProfile().getId())
                .filter(uuid -> allowSelf || !uuid.equals(self))
                .collect(Collectors.toList());
    }

    /** 客户端侧的粗略存活判定：宿主把局内存活玩家放在冒险模式。仅供排序，裁定权在服务端。 */
    static boolean isAlive(PlayerInfo info) {
        return info != null && info.getGameMode() == GameType.ADVENTURE;
    }
}
