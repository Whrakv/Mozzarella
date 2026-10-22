package com.mozzarella;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import org.agmas.noellesroles.content.effects.SimpleMobEffect;

/**
 * Mozzarella 自定义状态效果。
 *
 * <p>{@link #HEART_RACING}【心跳加快】——运动员改造用：持续奔跑或不健康饮食后产生的负面观感效果，
 * 客户端表现为 FOV 心跳脉冲 + 附近可听见心跳声（见 {@code AthleteSprintMixin} /
 * {@code HeartRacingFovMixin}）。本身无属性修改，纯作为标记与客户端表现载体。</p>
 *
 * <p>{@link #SOYOKOKODA_PENALTY}【持枪惩罚】——警方 soyokokoda 举狙击枪时的<b>专属效果</b>
 * （Bug 修复 131 + 159）：自带缓慢（属性修饰符，随 amplifier 缩放）与失明/黑暗观感
 * （客户端 {@code SoyokokodaPenaltyOverlayMixin}），玩家身上不再出现原版三效果 →
 * 清除只 {@code removeEffect} 它自己，结构性避免误清他人效果（159）。配
 * {@code soyokokodaPenaltyLinger} 默认关时，放下枪立刻清除、惩罚随举枪而存在。
 * 参考 {@link com.mozzarella.content.effect.SoyokokodaPenaltyEffect} 与
 * {@link com.mozzarella.role.SoyokokodaRole}。</p>
 */
public final class ModEffects {

    public static final Holder<MobEffect> HEART_RACING = register("heart_racing");

    /** Bug 修复 131/159：警方 soyokokoda「持枪惩罚」专属效果（自带缓慢/失明/黑暗观感）。 */
    public static final Holder<MobEffect> SOYOKOKODA_PENALTY =
            Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
                    ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "soyokokoda_penalty"),
                    new com.mozzarella.content.effect.SoyokokodaPenaltyEffect(
                            MobEffectCategory.HARMFUL, 0x3A3A3A));

    private ModEffects() {
    }

    private static Holder<MobEffect> register(String id) {
        return Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, id),
                new SimpleMobEffect(MobEffectCategory.NEUTRAL, 0));
    }

    /** 触发本类静态初始化以完成效果注册。 */
    public static void init() {
    }
}
