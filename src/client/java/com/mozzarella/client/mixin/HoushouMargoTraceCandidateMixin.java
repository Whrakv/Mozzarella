package com.mozzarella.client.mixin;

import com.mozzarella.entity.FakerDummyEntity;

import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把「痕迹」塞进宿主的<b>直觉高亮候选白名单</b>。
 *
 * <p>{@code SREClient#getCachedInstinctHighlight} 先问一句
 * {@code isInstinctHighlightCandidate(target)}，只有通过的目标才会去算颜色、才会被写进
 * {@code cachedHighLightMap}；而后面 {@code MinecraftClientMixin#shouldEntityAppearGlowing}
 * 读的正是这张表。那张白名单是写死的七类实体（标牌、玩家、尸体、掉落物、傀儡、鞭炮、展示框），
 * 我们的痕迹是 {@code PathfinderMob}，不在里面——不补这一条，就算
 * {@link HoushouMargoTraceInstinctMixin} 把颜色算出来也<b>永远不会被渲染成轮廓</b>。</p>
 *
 * <p>只放行"痕迹"，普通假人（伪造家那具）照旧不参与直觉——它的隐蔽性由伪造家自己的玩法决定。</p>
 */
@Mixin(value = SREClient.class, remap = false)
public class HoushouMargoTraceCandidateMixin {

    @Inject(method = "isInstinctHighlightCandidate", at = @At("HEAD"), cancellable = true, require = 0)
    private static void mozzarella$traceIsCandidate(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!(target instanceof FakerDummyEntity dummy)) {
            return;
        }
        if (dummy.isTrace()) {
            cir.setReturnValue(true);
            return;
        }
        // 第 205 项（用户 10/1）：**旁观者 / 创造模式**的观察者连伪造家那具普通假人也该看得见轮廓
        //（他们本来就不在局内，"看得见"不破坏任何玩法；原来这些人什么都看不到）。
        if (com.mozzarella.client.FakerClientState.viewerAlwaysSeesFakePlayers()) {
            cir.setReturnValue(true);
        }
    }
}
