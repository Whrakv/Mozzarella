package com.mozzarella.mixin;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.MeituanOrders;
import com.mozzarella.role.MeituanRole;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 125（重写 10/11/90 的旧实现）：配送中外卖员的<b>小伤害吸收</b>。
 *
 * <p><b>旧实现（1.12.2.17）在 {@code hurt@HEAD} 直接 cancel</b>，导致原版 {@code Player#attack}
 * 判定"未命中"——左键打上去没有击退、没有红闪、没有受击音效，外卖员像一团空气（Bug 125）。
 * 宿主机制里小伤害（持刀左键 1 点、双节棍 1 点等）走<b>真 vanilla hurt</b>，
 * 击杀才走 {@code GameUtils.killPlayer}（不碰 hurt）——所以配送免疫分两层：</p>
 * <ul>
 *   <li><b>本 mixin（hurt 层）</b>：配送中且非虚空 → <b>放行不 cancel</b>，让 hurt 正常执行
 *       （击退/红闪/受击反馈全齐），随后在 RETURN 把掉的血补回——小伤害打不穿配送中的外卖员，
 *       但每次命中都有正常反馈。</li>
 *   <li><b>致死层</b>（见 MeituanDelivery 挂的 {@code AfterShieldAllowPlayerDeathWithKiller}）：
 *       刀刺/枪击等 killPlayer 致死走宿主 GameMode 管线，在护盾检查（含破盾 FX）之后由我们兜底
 *       否决，保证配送中不死（Bug 126）。</li>
 * </ul>
 *
 * <p>虚空伤害（掉出列车）不吸收，让掉车死亡路径照常（配送免伤豁免掉车/挂机）。</p>
 */
@Mixin(LivingEntity.class)
public abstract class MeituanHurtMixin {

    /** hurt 前的血量（配送中吸收用；非配送/非外卖员不记录）。 */
    @Unique
    private float mozzarella$meituanHealthBefore;

    @Inject(method = "hurt", at = @At("HEAD"))
    private void mozzarella$recordHealthBefore(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof ServerPlayer sp)) {
            return;
        }
        if (!MeituanRole.isMeituan(sp)) {
            return;
        }
        if (MozzarellaConfig.get().meituanKillableWhileDelivering) {
            return;
        }
        if (!MeituanOrders.hasActiveOrdersOf(sp.getUUID())) {
            return;
        }
        // 虚空伤害不吸收（掉车死亡路径照常）
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return;
        }
        mozzarella$meituanHealthBefore = sp.getHealth();
    }

    @Inject(method = "hurt", at = @At("RETURN"))
    private void mozzarella$restoreHealthAfter(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if (mozzarella$meituanHealthBefore <= 0.0F) {
            return;
        }
        if (!((Object) this instanceof ServerPlayer sp)) {
            mozzarella$meituanHealthBefore = 0.0F;
            return;
        }
        if (!MeituanRole.isMeituan(sp)) {
            mozzarella$meituanHealthBefore = 0.0F;
            return;
        }
        if (MozzarellaConfig.get().meituanKillableWhileDelivering) {
            mozzarella$meituanHealthBefore = 0.0F;
            return;
        }
        // hurt 走完但没死（小伤害）：把血补回——配送中打不掉外卖员的血。
        if (cir.getReturnValue() && sp.isAlive()) {
            sp.setHealth(mozzarella$meituanHealthBefore);
        }
        mozzarella$meituanHealthBefore = 0.0F;
    }
}
