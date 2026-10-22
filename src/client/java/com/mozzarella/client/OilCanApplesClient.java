package com.mozzarella.client;

import com.mozzarella.role.OilCanApplesData;
import com.mozzarella.role.OilCanApplesRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.RoleInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * 富士犯的<b>客户端</b>部分：直觉高亮 + "局内是否有富士犯"的判断
 * （后者给 {@link com.mozzarella.client.mixin.OilCanApplesItemSkinMixin} 决定要不要换物品材质）。
 *
 * <p>高亮规则照抄宿主纵火犯那一套（{@code RoleInstinctRegister} 里挂着
 * {@code RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT}）：</p>
 * <ul>
 *   <li>超过 {@link OilCanApplesRole#INSTINCT_RANGE} 格 → 不给高亮（"仅能透视 40 格内的玩家"）；</li>
 *   <li>已被喂苹果的玩家 → 苹果红（{@link OilCanApplesRole#COLOR}）；</li>
 *   <li>其余玩家 → 灰色。</li>
 * </ul>
 *
 * <p>"被喂过苹果"这件事由 {@link OilCanApplesData} 同步过来（RoleData 的 sync NBT），
 * 所以客户端直接读自己的那份数据即可。</p>
 */
public final class OilCanApplesClient {

    private OilCanApplesClient() {
    }

    public static void register() {
        // 右下角"喂食进度 / 饱腹感已就绪"（第 58 项）。
        OilCanApplesHud.register();
        RoleInstinctEvents.OBSERVER_HIGHLIGHT_EVENT.register(OilCanApplesRole.ID,
                (client, self, target, hasInstinct) -> {
                    if (!hasInstinct || self == null) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (!(target instanceof Player targetPlayer)) {
                        return TrueFalseAndCustomResult.pass();
                    }
                    if (targetPlayer.distanceToSqr(self)
                            > OilCanApplesRole.INSTINCT_RANGE * OilCanApplesRole.INSTINCT_RANGE) {
                        return TrueFalseAndCustomResult.disallow();
                    }
                    OilCanApplesData data = OilCanApplesData.of(self);
                    boolean fed = data != null && data.isFed(targetPlayer.getUUID());
                    return fed
                            ? TrueFalseAndCustomResult.custom(OilCanApplesRole.COLOR)
                            : TrueFalseAndCustomResult.custom(0x808080); // 灰色：与纵火犯同一套
                });
    }

    /** 本局场上是否有富士犯（决定红富士/古典鸡尾酒要不要换成汽油桶/打火机的材质）。 */
    public static boolean isPresent() {
        if (SREClient.gameComponent == null) {
            return false;
        }
        var roles = SREClient.gameComponent.getRoles();
        if (roles == null) {
            return false;
        }
        for (SRERole role : roles.values()) {
            if (OilCanApplesRole.isOilCanApples(role)) {
                return true;
            }
        }
        return false;
    }

    /** 供 mixin 使用：当前本地玩家是不是富士犯（自己看自己的物品也该是换过的材质）。 */
    public static boolean viewerIsOilCanApples() {
        if (Minecraft.getInstance().player == null || SREClient.gameComponent == null) {
            return false;
        }
        return OilCanApplesRole.isOilCanApples(
                SREClient.gameComponent.getRole(Minecraft.getInstance().player));
    }

    /** 未使用的占位，避免"仅 register 被调用"时被优化掉的可读性提示。 */
    static void ensureLoaded(Entity ignored) {
    }
}
