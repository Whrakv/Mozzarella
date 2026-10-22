package com.mozzarella.client;

import com.mozzarella.entity.FakerDummyEntity;

import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.client.OnRenderRoleName;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 准星指着假人时，在准星下方显示它冒充的那个名字——把宿主看名字那套补给假人。
 *
 * <p>宿主对局里<b>没有头顶名牌</b>（{@code PlayerEntityRendererMixin} 把真玩家的整个掐掉了，
 * 只有大厅才画），认人靠的是凑近了拿准星指——{@code RoleNameRenderer#renderHud} 在准星下方
 * 画一行小字，默认射程只有 2 格（拿望远镜 16 格、旁观/创造 8 格）。</p>
 *
 * <p>假人不是 {@code Player}，宿主那条射线的筛选器 {@code entity instanceof Player} 收不到它，
 * 于是"指着它没有名字"本身就成了破绽——比头顶挂个名牌还好认。这里照同样的射程、同样的位置
 * 与缩放补一行，让它在这条认人路径上也和真人一模一样。</p>
 *
 * <p>挂的是宿主的 {@code RENDER_START} 事件而不是 mixin——{@code RoleNameRenderer} 类头就写着
 * "有一堆 events 在 OnRenderRoleName 里可以注册。请避免 mixin 和直接修改本类"。</p>
 */
public final class FakerDummyNameHud {

    private FakerDummyNameHud() {
    }

    public static void register() {
        OnRenderRoleName.RENDER_START.register(FakerDummyNameHud::render);
    }

    private static void render(Player self, float range, io.wifi.utils.client.betterrender.FakeGuiGraphics ctx,
            net.minecraft.client.DeltaTracker tickCounter, Font font) {
        if (!hasAnyDummy(self)) {
            return; // 1.13.0.4 优化：场上根本没有假人时，不做逐帧实体射线
        }
        FakerDummyEntity dummy = aimedDummy(self, range);
        if (dummy == null) {
            return;
        }
        Component name = dummy.getCustomName();
        if (name == null) {
            return;
        }
        // 位置、缩放、颜色全部照抄 RoleNameRenderer 里画玩家名字那几行，肉眼分辨不出差别。
        ctx.pose().pushPose();
        ctx.pose().translate(ctx.guiWidth() / 2f, ctx.guiHeight() / 2f + 6, 0);
        ctx.pose().scale(SREClient.playerHUDScale, SREClient.playerHUDScale, 1f);
        ctx.drawString(font, name, -font.width(name) / 2, 16, Mth.color(1f, 1f, 1f) | (255 << 24));
        ctx.pose().popPose();
    }

    /** 准星射程内指着的假人；没有则返回 null。射程用宿主算好的那个值，望远镜/旁观的加成一并沿用。 */
    private static FakerDummyEntity aimedDummy(Player self, float range) {
        if (ProjectileUtil.getHitResultOnViewVector(self, e -> e instanceof FakerDummyEntity,
                range) instanceof EntityHitResult hit
                && hit.getEntity() instanceof FakerDummyEntity dummy) {
            return dummy;
        }
        return null;
    }

    /** 1.13.0.4 优化：场上是否至少有一个假人（客户端加载范围内）。每 10 tick 刷一次——
     * 假人出现/消失后最多 0.5s 恢复/停掉逐帧射线，名字提示无感；省掉无假人时的全实体射线。 */
    private static long anyDummyScanTick = Long.MIN_VALUE;
    private static boolean anyDummy;

    private static boolean hasAnyDummy(Player self) {
        net.minecraft.client.multiplayer.ClientLevel level =
                (net.minecraft.client.multiplayer.ClientLevel) self.level();
        long tick = level == null ? 0L : level.getGameTime();
        if (level == null || tick - anyDummyScanTick >= 10) {
            anyDummyScanTick = tick;
            anyDummy = false;
            if (level != null) {
                for (net.minecraft.world.entity.Entity e : level.entitiesForRendering()) {
                    if (e instanceof FakerDummyEntity) {
                        anyDummy = true;
                        break;
                    }
                }
            }
        }
        return anyDummy;
    }
}
