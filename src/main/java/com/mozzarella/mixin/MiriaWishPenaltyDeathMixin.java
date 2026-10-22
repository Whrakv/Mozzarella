package com.mozzarella.mixin;

import com.mozzarella.role.SaekiMiriaWish;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;

import org.agmas.noellesroles.init.events.NRDeathEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 第 133 项（后半）：有人死亡时，宿主 {@code NRDeathEvents#handleDeathPenalty} 会先扫全场
 * 找"有没有阴谋家/无我/无妄存活"，扫到才 {@code setPenalty(-1, true)}——也就是<b>施加</b>
 * 那一道死亡惩罚。米莉亚在场且没用过【未完成的心愿】时，这里要把同一格判成真，
 * 否则死者身上根本不会有惩罚，{@link MiriaWishPenaltyMixin} 那侧的"维持"也就无从谈起。
 *
 * <p>目标方法是 {@code static}，所以回调也必须是 {@code static}（非静态回调注入静态方法
 * 会在 APPLY 期抛 {@code InvalidInjectionException}）。</p>
 */
@Mixin(value = NRDeathEvents.class, remap = false)
public class MiriaWishPenaltyDeathMixin {

    @Redirect(method = "handleDeathPenalty(Lnet/minecraft/world/level/Level;Ljava/util/List;ZZ)V",
            at = @At(value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/cca/SREGameWorldComponent;isRole"
                            + "(Lnet/minecraft/world/entity/player/Player;Lio/wifi/starrailexpress/api/SRERole;)Z"),
            remap = false)
    private static boolean mozzarella$miriaCountsAsConspirator(SREGameWorldComponent gameWorld,
            Player player, SRERole role) {
        if (gameWorld.isRole(player, role)) {
            return true;
        }
        return SaekiMiriaWish.countsAsHidingRole(player, role);
    }

    /** 第 161 项：同 {@link MiriaWishPenaltyMixin}——"施加"这一侧的阴谋家文案也换成米莉亚的。 */
    @Redirect(method = "handleDeathPenalty(Lnet/minecraft/world/level/Level;Ljava/util/List;ZZ)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/chat/Component;translatable"
                            + "(Ljava/lang/String;[Ljava/lang/Object;)Lnet/minecraft/network/chat/MutableComponent;"),
            remap = false)
    private static MutableComponent mozzarella$miriaPenaltyText(String key, Object[] args) {
        if ("message.noellesroles.penalty.limit.god_job_couple".equals(key)
                && SaekiMiriaWish.hidingTextIsMiria()) {
            return Component.translatable("message.mozzarella.miria.penalty_limit");
        }
        return Component.translatable(key, args);
    }

    /**
     * 第 183 项（用户 10/1）：宿主实际调用的是<b>单参数</b>重载
     * {@code Component.translatable(String)}，上面那条变参版签名对不上、不会执行；
     * 这里补一条把单参数重载也接住（否则"施加"这一侧的聊天栏文案仍是阴谋家原文）。
     */
    @Redirect(method = "handleDeathPenalty(Lnet/minecraft/world/level/Level;Ljava/util/List;ZZ)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/chat/Component;translatable"
                            + "(Ljava/lang/String;)Lnet/minecraft/network/chat/MutableComponent;"),
            remap = false)
    private static MutableComponent mozzarella$miriaPenaltyTextSingle(String key) {
        if ("message.noellesroles.penalty.limit.god_job_couple".equals(key)
                && SaekiMiriaWish.hidingTextIsMiria()) {
            return Component.translatable("message.mozzarella.miria.penalty_limit");
        }
        return Component.translatable(key);
    }
}
