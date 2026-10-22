package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.role.HoushouMargoRole;

import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.client.utils.InstinctManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「痕迹」在直觉里的轮廓，<b>直接借用宿主对它主人（一名普通平民）算出来的颜色</b>
 * （1.14.0.0-alpha.28 第 110 项、alpha.29 复核）。
 *
 * <h3>为什么不是自己写死一个颜色</h3>
 * <p>痕迹是伪造家的 {@link FakerDummyEntity} 复用来的（靠 {@code isTrace()} 区分），
 * 而宿主的直觉高亮只认写死的几类目标，非玩家实体一律走到最后那句
 * {@code return OptionalInt.empty()}——所以我们得在 {@code getInstinctHighlight} 的最前面接管。</p>
 * <p>但"该显示什么颜色"这件事**只有宿主知道**，而且随观察者变化：</p>
 * <ul>
 *   <li>普通玩家（杀手等）看平民 → 平民轮廓色 {@code TMMRoles.CIVILIAN.color()}；</li>
 *   <li>旁观 / 创造模式看的人 → 目标的<b>职业色</b>（第 110 项原话：当前的职业紫色）；</li>
 *   <li>有专属直觉配色的职业（纵火犯、小丑、古明地恋……）看人 → <b>他们自己那套颜色</b>
 *       （纵火犯看没被泼油的人是灰的，不是平民的黄绿）——alpha.28 写死平民色时正是栽在这里。</li>
 * </ul>
 * <p>所以这里干脆<b>拿主人去问宿主</b>：痕迹的主人宝生玛格就是一名普通平民玩家，
 * 于是 {@code InstinctManager#getInstinctHighlight(主人)} 返回的正是
 * "这名观察者眼中的一名普通平民该长什么样"——一次调用把上面三种情况全包了。</p>
 *
 * <p>主人不在场时（理论上痕迹也会随之消散）退化成平民轮廓色，作为兜底。</p>
 *
 * <p>写法与 {@link MeituanInstinctHighlightMixin} 同一范式：宿主类是 {@code remap = false} 的
 * {@code targets} 写法，方法描述符按 yarn 名书写，{@code require = 0} 兜底——
 * 宿主若改了签名，这里只静默失效，不会崩客户端。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager", remap = false)
public class HoushouMargoTraceInstinctMixin {

    @Inject(
            method = "getInstinctHighlight(Lnet/minecraft/world/entity/Entity;)Ljava/util/OptionalInt;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$traceOutline(Entity target, CallbackInfoReturnable<OptionalInt> cir) {
        if (!(target instanceof FakerDummyEntity trace) || !trace.isTrace()) {
            return; // 不是痕迹（例如伪造家那具普通假人）：一切照旧
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null) {
            return;
        }
        Player owner = trace.getTraceOwner() == null ? null
                : client.level.getPlayerByUUID(trace.getTraceOwner());
        if (owner != null) {
            // 第 110 项（alpha.30）：**主人已经不再是宝生玛格了**（职业被换走 / 被转化）→
            // 这具痕迹不再有任何直觉表现（服务端也会在体检里把它收掉）。
            // 第 111 项（alpha.31）：**死亡变旁观者 / 创造模式**不算"换职业"——那时候
            // 宿主自己的"死者怎么被看见"分支就够用了，所以那两种情况下不做这个判断。
            boolean roleMatters = owner.isAlive() && !owner.isSpectator() && !owner.isCreative();
            if (roleMatters && SREClient.gameComponent != null
                    && !HoushouMargoRole.isHoushouMargo(SREClient.gameComponent.getRole(owner))) {
                cir.setReturnValue(OptionalInt.empty());
                return;
            }
            // 注意：这里传进去的是**玩家**，不会再命中本注入（只拦痕迹），不会递归。
            OptionalInt color = InstinctManager.getInstinctHighlight(owner);
            if (color.isEmpty() && com.mozzarella.client.FakerClientState.viewerAlwaysSeesFakePlayers()) {
                // 第 205 项（用户 10/1）：旁观者 / 创造模式的观察者不受直觉开关限制——
                // 宿主对这两种人不给高亮（直觉关着），于是"所有旁观者与创造模式玩家都看不见假玩家轮廓"，
                // 连以旁观 / 创造状态在场上的宝生玛格自己也看不到自己的痕迹。这里补一个兜底色。
                cir.setReturnValue(OptionalInt.of(mozzarella$ownerColor(owner)));
                return;
            }
            cir.setReturnValue(color); // 宿主对主人不给高亮（直觉关着等）→ 痕迹同样不给
            return;
        }
        if (SREClient.isInstinctEnabled()
                || com.mozzarella.client.FakerClientState.viewerAlwaysSeesFakePlayers()) {
            cir.setReturnValue(OptionalInt.of(TMMRoles.CIVILIAN.color()));
        }
    }

    /** 主人此刻的职业色（观察者自己那份快照）；拿不到就退平民轮廓色。 */
    private static int mozzarella$ownerColor(Player owner) {
        if (SREClient.gameComponent != null
                && SREClient.gameComponent.getRole(owner) != null) {
            return SREClient.gameComponent.getRole(owner).color();
        }
        return TMMRoles.CIVILIAN.color();
    }
}
