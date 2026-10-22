package com.mozzarella.content.effect;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.agmas.noellesroles.content.effects.SimpleMobEffect;

/**
 * Bug 修复 159（131 改版）：警方 soyokokoda 的「持枪惩罚」<b>专属效果</b>。
 *
 * <p>旧实现是"持枪时给原版失明/黑暗/缓慢三件套、松手时清三件套"，靠"剩余时长 ≤ 单次刷新
 * 时长"猜哪些是自己加的——会误清别的来源（松鼠诺亚等）给的同类效果（159 反馈）。
 * 159 起改成<b>自带观感</b>的单一专属效果，玩家身上不再有原版三效果：</p>
 * <ul>
 *   <li><b>缓慢</b>：效果自带移动速度属性修饰符（amount -0.15 / ADD_MULTIPLIED_TOTAL，
 *       LivingEntity 按 amplifier+1 自动缩放 → 等级 N ↔ 缓慢 N 级一致）；</li>
 *   <li><b>失明（全屏黑）/ 黑暗</b>：客户端 {@code SoyokokodaPenaltyOverlayMixin} 在本地
 *       玩家带本效果时绘制等效黑幕（原版观感走雾系统，专属效果无法直接复用，见该 mixin）。</li>
 * </ul>
 * 服务端清除时只 {@code removeEffect(SOYOKOKODA_PENALTY)}，结构性避免误清他人效果。
 */
public class SoyokokodaPenaltyEffect extends SimpleMobEffect {

    private static final ResourceLocation SLOW_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "soyokokoda_penalty_slow");

    public SoyokokodaPenaltyEffect(MobEffectCategory category, int color) {
        super(category, color);
        // 与宿主"缓慢"的注册参数一致：amount 会被 (amplifier + 1) 自动缩放。
        this.addAttributeModifier(Attributes.MOVEMENT_SPEED, SLOW_ID, -0.15,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}
