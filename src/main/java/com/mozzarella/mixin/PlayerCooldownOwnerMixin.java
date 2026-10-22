package com.mozzarella.mixin;

import com.mozzarella.role.ClusterCooldownDuck;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在 Player 构造末尾，把该玩家绑定到它的 {@link ItemCooldowns}（{@link ClusterCooldownDuck}），
 * 让 {@link ItemCooldownsMixin} 能在 addCooldown 时知道 owner 是谁、是否为集群。
 *
 * <p>Player 的 {@code cooldowns} 字段用字段初始化器（{@code createItemCooldowns()}，ServerPlayer 覆盖为服务端
 * 变体）赋值，在构造体之前完成，故构造 TAIL 时 {@link #getCooldowns()} 已可用。</p>
 */
@Mixin(Player.class)
public abstract class PlayerCooldownOwnerMixin {

    @Shadow
    public abstract ItemCooldowns getCooldowns();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void mozzarella$bindCooldownOwner(CallbackInfo ci) {
        if (this.getCooldowns() instanceof ClusterCooldownDuck duck) {
            duck.mozzarella$setOwner((Player) (Object) this);
        }
    }
}
