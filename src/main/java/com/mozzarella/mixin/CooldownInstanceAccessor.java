package com.mozzarella.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读取 {@code ItemCooldowns$CooldownInstance.endTime}（tick 单位，绝对时刻）。
 *
 * <p>该内部类是包私有的，普通类无法引用其类型，故用字符串目标注入 accessor；
 * 供 {@link ItemCooldownsMixin} 计算某物品的剩余冷却，以便命运少女互换后
 * "N 秒内不能用道具"时判断是否需要覆写冷却（避免缩短已有更长冷却）。</p>
 */
@Mixin(targets = "net.minecraft.world.item.ItemCooldowns$CooldownInstance")
public interface CooldownInstanceAccessor {

    @Accessor("endTime")
    int mozzarella$getEndTime();
}
