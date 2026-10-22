package com.mozzarella.role;

import net.minecraft.world.entity.player.Player;

/**
 * 给 vanilla {@link net.minecraft.world.item.ItemCooldowns} 注入的接口（由
 * {@code com.mozzarella.mixin.ItemCooldownsMixin} 实现）：记录该冷却表所属玩家，
 * 并提供"清空全部冷却"入口，供集群的冷却重置链使用。
 *
 * <p>注意：不能放在 {@code com.mozzarella.mixin} 包里——mixins.json 声明的 mixin 包
 * 禁止被普通类加载引用（会触发 IllegalClassLoadError 崩溃）。</p>
 */
public interface ClusterCooldownDuck {

    /** 绑定所属玩家（在 {@code PlayerCooldownOwnerMixin} 的 Player 构造末尾调用）。 */
    void mozzarella$setOwner(Player player);

    /** 清空该玩家当前所有正在冷却的物品（逐个 removeCooldown，服务端会连带下发冷却结束包）。 */
    void mozzarella$resetAll();

    /**
     * 确保某物品的冷却<b>至少</b>为 {@code ticks}：若当前剩余冷却已更长则不动，否则设为 {@code ticks}。
     * 供命运少女【命运的指引】互换后"双方 N 秒内不能用任何道具"使用——逐个道具调用即可锁定，
     * 且不会把原本更长的冷却缩短。{@code ticks<=0} 时不操作。
     */
    void mozzarella$ensureCooldown(net.minecraft.world.item.Item item, int ticks);
}
