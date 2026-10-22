package com.mozzarella.client.mixin;

import java.util.UUID;

import com.mozzarella.role.OilCanApplesRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.content.vote.client.RoleRotationCache;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.utils.RoleUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pro.fazeclan.river.stupid_express.constants.SERoles;

/**
 * 轮抽界面里，富士犯<b>只在"公开结果"那一侧</b>显示成纵火犯（1.14.0.0-alpha.22 第 75 项）。
 *
 * <table>
 *   <tr><th>位置</th><th>显示</th><th>为什么</th></tr>
 *   <tr><td>左侧玩家列表的职业名（{@code selectedRoleText}）</td><td>纵火犯</td><td>所有玩家都看得见，不能暴露"有富士犯"</td></tr>
 *   <tr><td>鼠标悬停该行的提示 / 点开该行看到的职业介绍（{@code getConcreteRoleAtRow}）</td><td>纵火犯</td><td>同上：这是公开信息的那一侧</td></tr>
 *   <tr><td>自己那 3 选 1 的候选卡片、以及"我最终抽到什么"</td><td>富士犯</td><td>选的人必须知道自己选的是什么</td></tr>
 * </table>
 *
 * <p>alpha.21 那版是把整个 {@code getRoleByPath(String)} 出口都换掉，于是连"自己选的/自己抽到的"
 * 也显示成纵火犯——本轮按用户口径收窄到上面两条公开路径。</p>
 *
 * <p>与宿主自带的"显示为随机"（{@code inner.role_rotation.hidden}，姬海棠果那类用的）
 * 不是一回事：那个显示成「随机」，这里要显示成一位真实存在的职业。</p>
 *
 * <p>{@code require = 0}：宿主改了这两个私有方法只会静默失效（轮抽里重新露出"富士犯"），不会崩客户端。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.client.gui.screen.gamemode.role_rotation.RoleRotationScreen",
        remap = false)
public class RoleRotationFujiDisguiseMixin {

    /** 左侧列表里那一行显示的职业名。 */
    @Inject(
            method = "selectedRoleText(Ljava/util/UUID;)Lnet/minecraft/network/chat/Component;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void mozzarella$disguiseFujiInList(UUID uuid, CallbackInfoReturnable<Component> cir) {
        if (isFujiSelection(uuid)) {
            // 中立在高亮色里是金（宿主 RoleRotationScreen.GOLD），照它的口径上色
            cir.setReturnValue(RoleUtils.getRoleName(SERoles.ARSONIST)
                    .withStyle(style -> style.withColor(0xFFD4AF37)));
        }
    }

    /** 悬停左侧列表某一行时（提示框、点开的职业介绍）取到的职业。 */
    @Inject(
            method = "getConcreteRoleAtRow(I)Lio/wifi/starrailexpress/api/SRERole;",
            at = @At("RETURN"), cancellable = true, require = 0)
    private void mozzarella$disguiseFujiRow(int row, CallbackInfoReturnable<SRERole> cir) {
        SRERole role = cir.getReturnValue();
        if (role != null && OilCanApplesRole.isOilCanApples(role)) {
            cir.setReturnValue(SERoles.ARSONIST);
        }
    }

    /** 这个玩家的"已选职业"是不是富士犯（随机卡选出来的不算，那种本来就显示「随机」）。 */
    private static boolean isFujiSelection(UUID uuid) {
        if (uuid == null || RoleRotationCache.getRandomChoosers().contains(uuid)) {
            return false;
        }
        String path = RoleRotationCache.getSelectedRoles().get(uuid);
        if (path == null) {
            return false;
        }
        return path.equals(OilCanApplesRole.ID.toString())
                || path.equals(OilCanApplesRole.ID.getPath());
    }
}
