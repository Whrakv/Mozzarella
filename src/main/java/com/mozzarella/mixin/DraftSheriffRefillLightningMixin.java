package com.mozzarella.mixin;

import io.wifi.starrailexpress.game.modes.funny.rotation.LightningDraftState;
import net.minecraft.server.level.ServerLevel;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 闪电轮抽：补上宿主漏掉的警卫上限设置。完整原因见
 * {@link DraftSheriffRefillSingleSelectMixin}（两个轮抽模式是同一个 bug）。
 *
 * <p><b>这里刻意不抽公共方法</b>：mixin 包内的类不能被直接引用，抽出去再调用会在运行时抛
 * {@code IllegalClassLoadError}。</p>
 */
@Mixin(value = LightningDraftState.class, remap = false)
public class DraftSheriffRefillLightningMixin {

    @Inject(method = "initializeRolePool(Lnet/minecraft/server/level/ServerLevel;)V",
            at = @At("HEAD"), remap = false)
    private void mozzarella$raiseSheriffMax(ServerLevel world, CallbackInfo ci) {
        Harpymodloader.setRoleMaximum(ModRoles.SHERIFF_ID, 100);
    }
}
