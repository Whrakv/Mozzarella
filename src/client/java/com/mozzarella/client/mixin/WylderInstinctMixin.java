package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import com.mozzarella.role.WylderRole;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.8.0.23：追踪者的本能透视——<b>能透视到其他追踪者</b>。
 *
 * <p>用户口径："本能透视功能向宿主看齐，只是能透视到的目标改为同职业玩家"。
 * 宿主的颜色在<b>观察者自己的客户端</b>算（{@code InstinctManager#getInstinctHighlight}），
 * 所以这里在返回时补一条：观察者与目标都是追踪者 → 返回追踪者职业色。</p>
 *
 * <p>夜视由服务端的 {@code setInstinctNightVision(true)} 提供，与本 mixin 无关。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager")
public abstract class WylderInstinctMixin {

    @Inject(method = "getInstinctHighlight", at = @At("RETURN"), cancellable = true)
    private static void mozzarella$wylderSeesWylder(Entity entity, CallbackInfoReturnable<OptionalInt> cir) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || entity == null || entity == self) {
            return;
        }
        if (!(entity instanceof Player target)) {
            return;
        }
        try {
            if (!(self.level() instanceof net.minecraft.client.multiplayer.ClientLevel level)) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null) {
                return;
            }
            var selfRole = game.getRole(self);
            var targetRole = game.getRole(target);
            if (selfRole == null || !WylderRole.ID.equals(selfRole.identifier())) {
                return; // 观察者不是追踪者：完全按宿主原样
            }
            // 2.8.0.25：追踪者只看得见"其他追踪者"，看不见自然精灵/其他任何人。
            if (targetRole != null && WylderRole.ID.equals(targetRole.identifier())) {
                cir.setReturnValue(OptionalInt.of(WylderRole.COLOR));
            } else {
                cir.setReturnValue(OptionalInt.empty());
            }
        } catch (Throwable ignored) {
            // 拿不到数据就不动，保持宿主原行为
        }
    }
}
