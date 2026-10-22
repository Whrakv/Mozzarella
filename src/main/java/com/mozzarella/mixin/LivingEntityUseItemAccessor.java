package com.mozzarella.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 写 {@code LivingEntity.useItemRemaining}——"这次右键还能按多久"的倒计时。
 *
 * <p>原版只在 {@code startUsingItem} 时用 {@code getUseDuration} 初始化它一次，之后逐 tick 自减，
 * 所以想在<b>使用途中</b>延长时长（堕化犹大遁影每穿过一个人 +0.5 秒），只能直接把这个数加回去。
 * 字段是 {@code protected}，普通类够不着，故开一个 accessor。</p>
 *
 * <p>只需要在服务端加：原版 {@code updateUsingItem} 里 {@code completeUsingItem} 那一句
 * 带着 {@code !level.isClientSide} 的判断，<b>什么时候算蓄满是服务端说了算</b>；
 * 客户端那份倒计时归零后不会自己收手，会一直等服务端的状态位。</p>
 */
@Mixin(LivingEntity.class)
public interface LivingEntityUseItemAccessor {

    @Accessor("useItemRemaining")
    void mozzarella$setUseItemRemaining(int ticks);

    /**
     * Bug 194：客户端姿态修复也要直接写 {@code useItem}——本地使用状态被宿主技能键附带调用清掉后，
     * 服务端 using flag 往往仍为 true，{@code LivingEntity.startUsingItem} 会因
     * {@code !isUsingItem()}（读 flag）不成立而拒绝重写 useItem/剩余，只有 startedUsingItem 被置回，
     * 姿态仍起不来。这里把 useItem 一并盖回（与主手刺刀一致）。
     */
    @Accessor("useItem")
    void mozzarella$setUseItem(net.minecraft.world.item.ItemStack stack);
}
