package com.mozzarella.client.mixin;

import io.wifi.starrailexpress.api.ChargeableItemRegistry;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 右键蓄力的"按下"照常与方块交互，蓄力<b>过程中</b>才不与任何方块交互。
 *
 * <h3>按下那刻：方块优先（与拉弓一致）</h3>
 * <p>原版 {@code Minecraft#startUseItem} 的顺序是<b>先方块、后物品</b>：拿到
 * {@code HitResult.Type.BLOCK} 就先 {@code gameMode.useItemOn(...)}，只有它没吃掉这一下
 * 才继续 {@code gameMode.useItem(...)} 起蓄力。所以对着箱子、柜子、门按右键时，方块会正常打开、
 * 这一下不会起蓄力——和"手持弓对着箱子按右键"的表现一致，本注入<b>不介入</b>。</p>
 *
 * <h3>蓄力中：不与方块交互</h3>
 * <p>蓄力已经开始之后，准星扫到方块上再按右键（或按住不放时的重复判定）不应该去开界面、
 * 也不应该打断蓄力，于是这一路返回 {@link InteractionResult#PASS}
 * （PASS 表示"我没处理，请继续"，{@code startUseItem} 顺势维持 {@code useItem} 的蓄力）。</p>
 *
 * <p>判定用宿主公开的 {@link ChargeableItemRegistry#isChargeableStack}，覆盖刀、大地之鞭、毒针、
 * 手雷、大剑等全部蓄力物品；主/副手任一都算（含技能键举起蓄力的情形）。
 * 手里不是蓄力物品时本注入完全不介入。</p>
 */
@Mixin(MultiPlayerGameMode.class)
public class ChargeBlockInteractMixin {

    @Inject(method = "useItemOn(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/InteractionHand;"
            + "Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private void mozzarella$skipBlockUseWhileCharging(LocalPlayer player, InteractionHand hand,
            BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        if (!mozzarella$isCharging(player)) {
            return;
        }
        cir.setReturnValue(InteractionResult.PASS);
    }

    /** @return 是否正握着蓄力物品蓄力（true = 这一下右键不与方块交互） */
    @Unique
    private static boolean mozzarella$isCharging(LocalPlayer player) {
        return player.isUsingItem() && ChargeableItemRegistry.isChargeableStack(player.getUseItem());
    }
}
