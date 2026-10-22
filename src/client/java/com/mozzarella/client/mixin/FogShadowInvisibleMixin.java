package com.mozzarella.client.mixin;

import com.mozzarella.client.FogShadowClientState;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把"隐匿中的雾影"在本地客户端上的可见性拧成想要的样子——<b>两个方向都要拧</b>。
 *
 * <p>服务端给雾影挂的是原版 {@code MobEffects.INVISIBILITY}（不挂不行：宿主的
 * {@code CollisionRules} 认的就是这个效果，不挂就"人看不见、碰撞体积还在"）。但原版隐身有两个
 * 副作用：{@code LivingEntityRenderer} 要 {@code isInvisible()} 与
 * {@code isInvisibleTo(本地玩家)} <b>同时</b>成立才连轮廓都不画，于是<b>雾影自己</b>在第三人称下
 * 也看不见自己；<b>旁观者</b>同理什么都看不到。</p>
 *
 * <p>所以这里按观察者身份直接改写返回值：</p>
 * <ul>
 *   <li>观察者 = 雾影本人 / 旁观者 → 强制 {@code false}，看得见；</li>
 *   <li>其他人 → 强制 {@code true}，彻底看不见（也是防"效果被别的机制摘掉"的兜底）。</li>
 * </ul>
 *
 * <p>{@code level().isClientSide()} 那道闸不能省：单机（集成服）里客户端与服务端<b>共用同一份类</b>，
 * 不加判断的话服务端逻辑（碰撞规则、生物索敌）也会被这段影响。</p>
 *
 * <p>手持物与名字牌另有出口：{@code AllowItemShowInHand} / {@code AllowNameRender}，
 * 都在 {@code MozzarellaClient#registerFogShadow} 里注册。</p>
 */
@Mixin(Entity.class)
public class FogShadowInvisibleMixin {

    @Inject(method = "isInvisible", at = @At("HEAD"), cancellable = true)
    private void mozzarella$fogShadowInvisible(CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide()) {
            return;
        }
        if (!(self instanceof net.minecraft.world.entity.player.Player target)
                || !FogShadowClientState.isHidden(target.getUUID())) {
            return;
        }
        cir.setReturnValue(FogShadowClientState.isHiddenFromLocal(self));
    }
}
