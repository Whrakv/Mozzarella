package com.mozzarella.mixin;

import com.mozzarella.role.JudasShadow;

import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Bug 修复 169（兼 157 加固）：技能键遁影期间客户端没按住右键会反复发 {@code RELEASE_USE_ITEM}，
 * 服务端若照常处理会清掉 using 状态——假举刀每 tick 被顶回，第一人称右手在举刀/未举刀间
 * 高频闪烁。这里把<b>遁影技能键模式</b>（{@code toggleEndAt} 在案）下的 RELEASE 直接吞掉：
 * 服务端举刀状态持续稳定，收尾只认技能键 / 到点 / 死亡。右键蓄力模式不受影响，照常松手收尾
 * （1.12.2.24 客户端状态日志已证实：右键蓄力中按技能键不会结束遁影，收尾只发生在真实松开
 * 右键之后——故只吞技能键模式，右键模式的 RELEASE 一律放行）。
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class JudasReleaseSwallowMixin {

    @Shadow
    private ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void mozzarella$swallowReleaseInToggleShadow(ServerboundPlayerActionPacket packet, CallbackInfo ci) {
        if (packet.getAction() != ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM) {
            return;
        }
        if (player != null && JudasShadow.isInShadow(player)) {
            // 169：技能键模式吞 RELEASE 保持举刀。
            // Bug 194：右键蓄力模式中，若 RELEASE 落在"刚按过技能键 ≤2 tick"的窗口内，
            // 是宿主技能键附带的取消（真实松右键远晚于此）→ 一并吞掉，技能键无法结束右键遁影。
            boolean toggleMode = JudasShadow.isToggleMode(player);
            boolean window = JudasShadow.inRmbSkillPressWindow(player);
            // 诊断日志降到 debug（原 Bug194 定位用）：客户端会反复发 RELEASE，默认级别不落盘
            if (com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
                com.mozzarella.MozzarellaMod.LOGGER.debug(
                        "[Bug194X-S] RELEASE_USE_ITEM 遁影中: toggleMode={} window={} using={} → {}",
                        toggleMode, window, player.isUsingItem(),
                        toggleMode || window ? "吞掉" : "放行收尾");
            }
            if (toggleMode || window) {
                ci.cancel();
            }
        }
    }
}
