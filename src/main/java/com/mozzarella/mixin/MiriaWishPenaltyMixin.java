package com.mozzarella.mixin;

import com.mozzarella.role.SaekiMiriaWish;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import org.agmas.noellesroles.component.DeathPenaltyComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 第 133 项（前半）：让"存在还没用过【未完成的心愿】的佐伯米莉亚"在宿主死亡惩罚里
 * <b>等价于"有阴谋家存活"</b>——于是旁观者（死者）看不到存活玩家的职业与名字、
 * 杀手直觉与视野也一并受限，与宿主阴谋家那套逐字一致，{@code /nr_free_cam} 照样能解除。
 *
 * <p>这里只改 {@code DeathPenaltyComponent#check()} 里那一格判定，不动
 * {@code SREGameWorldComponent#isRole} 本身——宿主另有五处用它判断"这人是不是阴谋家"
 * （阴谋家的能力门、击杀归因、直觉注册等），全局说谎会把米莉亚变成一个会猜身份的阴谋家。</p>
 *
 * <p>{@code check()} 是"维持/解除"惩罚的地方（只在 {@code penaltyExpiry != 0} 时干活），
 * 真正的"施加"在 {@code NRDeathEvents#handleDeathPenalty}——那一侧的同一格由
 * {@link MiriaWishPenaltyDeathMixin} 接管；两条缺一不可（只有这条，死者身上压根不会
 * 出现惩罚；只有那条，下一 tick 就会被这条判定撤掉）。</p>
 *
 * <p>目标 {@code check()} 是实例方法，所以回调也必须是实例方法；{@code @Redirect} 的回调
 * <b>不</b>用 {@code CallbackInfoReturnable}，返回值直接就是被重定向调用的返回类型
 * （{@code isRole} 返回 {@code boolean}）。</p>
 */
@Mixin(value = DeathPenaltyComponent.class, remap = false)
public class MiriaWishPenaltyMixin {

    @Redirect(method = "check", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/cca/SREGameWorldComponent;isRole"
                    + "(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;)Z"),
            remap = false)
    private boolean mozzarella$miriaKeepsPenalty(SREGameWorldComponent gameWorld, Player player,
            SRERole role) {
        if (gameWorld.isRole(player, role)) {
            return true;
        }
        return SaekiMiriaWish.countsAsHidingRole(player, role);
    }

    /**
     * 第 161 项：宿主那句"由于阴谋家存活…"要换成米莉亚的专属文案。
     *
     * <p>宿主在 {@code check()} 里用 {@code message.noellesroles.penalty.limit.god_job_couple}
     * 报这件事（聊天栏 + 快捷栏各一次）。确实是米莉亚造成的（场上没有真的阴谋家 / 无我 / 无妄）时，
     * 这里换成我们自己那条键，其余原样透传。</p>
     */
    @Redirect(method = "check", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable"
                    + "(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"),
            remap = false)
    private MutableComponent mozzarella$miriaPenaltyText(String key, Object[] args) {
        if ("message.noellesroles.penalty.limit.god_job_couple".equals(key)
                && SaekiMiriaWish.hidingTextIsMiria()) {
            return Component.translatable("message.mozzarella.miria.penalty_limit");
        }
        return Component.translatable(key, args);
    }

    /**
     * 第 183 项（用户 10/1）：宿主那句文案用的是<b>单参数</b>重载
     * {@code Component.translatable(String)}（不是上面那条变参版），所以上面那个 {@code @Redirect}
     * 的签名对不上、从来没执行过——聊天栏一直显示阴谋家原文就是这个原因。
     * 同一个注入点再补一条，把单参数重载也接住。
     */
    @Redirect(method = "check", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/network/chat/Component;translatable"
                    + "(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),
            remap = false)
    private MutableComponent mozzarella$miriaPenaltyTextSingle(String key) {
        if ("message.noellesroles.penalty.limit.god_job_couple".equals(key)
                && SaekiMiriaWish.hidingTextIsMiria()) {
            return Component.translatable("message.mozzarella.miria.penalty_limit");
        }
        return Component.translatable(key);
    }
}
