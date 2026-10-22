package com.mozzarella.role;

import net.minecraft.world.item.Item;

/**
 * 读取 {@code ItemCooldowns} 内部冷却表的 duck 接口（服务端）。
 *
 * <p>mixin 包内的类不能被普通类引用（{@code IllegalClassLoadError} 教训），
 * 因此 {@code ItemCooldownsMixin} 通过实现本接口把"某物品剩余冷却 tick"暴露出来——
 * 当前使用方：小骑士三四【第六感】返还攻击者武器冷却的 75%（{@code SansiRole#allowDeath}）。</p>
 */
public interface CooldownQueryDuck {

    /** 某物品当前剩余冷却（tick）；不在冷却中返回 0。 */
    int mozzarella$remainingTicks(Item item);
}
