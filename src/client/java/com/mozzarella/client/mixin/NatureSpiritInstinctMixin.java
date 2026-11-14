package com.mozzarella.client.mixin;

import java.util.OptionalInt;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 2.8.6：方块躲猫猫里，<b>自然精灵看不到其他自然精灵</b>的本能轮廓。
 *
 * <p>自然精灵原本是杀手阵营，直觉会把其他玩家点亮；躲猫猫里所有躲藏方都是自然精灵，
 * 彼此全亮等于把"谁躲在哪"直接公布。所以这里在观察者与目标都是自然精灵时返回空高亮，
 * 其它情况完全不动（保持宿主原行为）。</p>
 */
@Mixin(targets = "org.agmas.noellesroles.client.utils.InstinctManager")
public abstract class NatureSpiritInstinctMixin {

    @Inject(method = "getInstinctHighlight", at = @At("RETURN"), cancellable = true)
    private static void mozzarella$hidersBlindToEachOther(Entity entity, CallbackInfoReturnable<OptionalInt> cir) {
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || entity == null || entity == self || !(entity instanceof Player target)) {
            return;
        }
        try {
            if (!(self.level() instanceof net.minecraft.client.multiplayer.ClientLevel level)) {
                return;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (game == null || !com.mozzarella.game.BlockHideAndSeekMode.isActive(game)) {
                return;
            }
            var selfRole = game.getRole(self);
            var targetRole = game.getRole(target);
            if (selfRole != null && targetRole != null
                    && ModRoles.NATURE_SPIRIT_ID.equals(selfRole.identifier())
                    && ModRoles.NATURE_SPIRIT_ID.equals(targetRole.identifier())) {
                cir.setReturnValue(OptionalInt.empty());
            }
        } catch (Throwable ignored) {
            // 取不到数据就保持宿主原行为
        }
    }
}
