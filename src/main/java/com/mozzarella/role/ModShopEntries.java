package com.mozzarella.role;

import io.wifi.starrailexpress.cca.DynamicShopComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 商店里那几件<b>买下即生效、不进背包</b>的东西。
 *
 * <p>宿主的 {@code ShopEntry} 默认 {@code onBuy} 是"把这件物品塞进空格子"，所以
 * {@code new ShopEntry(某物品, 价格, 类型)} 一写就是普通道具。有些东西不该是道具，
 * 覆写 {@code onBuy} 干点别的再返回 true 即可——照样算购买成功、照样扣钱、但不发物品。</p>
 */
public final class ModShopEntries {

    private ModShopEntries() {
    }

    /**
     * 普通道具，但<b>买过一次之后再买就便宜了</b>。
     *
     * <p>不必自己记次数：宿主自带 {@code DynamicShopComponent}（每人一份，记着每件物品的购买次数
     * 与价格修正）。{@code SREPlayerShopComponent.tryBuy} 扣钱时读的是
     * {@code effectivePrice(entry)}，商店界面上的标价也读它，所以只要在<b>首次</b>购买成功后
     * 挂一条百分比折扣，第二次起的价格和显示都会自动跟上。</p>
     *
     * <p>范本是宿主的刀（{@code KillerKnifeShopEntry.applyFirstPurchaseDiscount}，减 50%）
     * 与强盗的飞斧（{@code ThrowingAxeShopEntry}，减 70%）。注意
     * {@code setPercentDiscount} 传的是<b>减免的百分比</b>，不是"打几折"——传 50 = 半价。</p>
     *
     * <p>折扣挂在<b>物品 id</b> 上而不是条目上，所以同一件物品在别处上架也会跟着便宜；
     * 暗仪刺刀和大地之鞭都用这条，各自的物品 id 独立，不冲突。</p>
     *
     * @param discountPercent 第二次起减免的百分比；&lt;= 0 则与普通条目无异
     */
    public static ShopEntry withRepurchaseDiscount(ItemStack stack, int price, ShopEntry.Type type,
            int discountPercent) {
        return new ShopEntry(stack, price, type) {
            @Override
            public boolean onBuy(Player player) {
                if (!RoleUtils.insertStackInFreeSlot(player, stack().copy())) {
                    return false;
                }
                if (discountPercent > 0) {
                    DynamicShopComponent shop = DynamicShopComponent.KEY.get(player);
                    // 宿主 4.5 起价格键是 String（DynamicShopComponent#keyOf 会优先取自定义列车物品的 id），
                    // 就用宿主自己的 keyOf，别自己拼 Registry 名——宿主自家的折扣条目（KillerKnifeShopEntry /
                    // ThrowingAxeShopEntry / ToxinShopEntry）现在都这么写。
                    String key = DynamicShopComponent.keyOf(stack());
                    if (shop.getPurchaseCount(key) == 0) {
                        shop.setPercentDiscount(key, discountPercent);
                    }
                    shop.recordPurchase(key);
                }
                return true;
            }
        };
    }

    /**
     * 【停电】：买下<b>立刻黑</b>，不发道具。
     *
     * <p>这是宿主自家商店的写法（{@code ShopContent$2.onBuy → SREPlayerShopComponent.useBlackout}），
     * 全场每个职业的停电都是这么买的；只有寻找者那条特殊，额外再给全场来一记短致盲。
     * 我方三个职业原先直接 {@code new ShopEntry(TMMItems.BLACKOUT...)}，落到基类默认实现上，
     * 于是变成"买一个停电道具、再右键用掉"，跟别人都不一样——1.9.12.2 改回来。</p>
     *
     * <p>{@code useBlackout} 返回 false（正黑着 / 还在冷却）时这里也返回 false：
     * 购买不成立、钱不扣，同样与宿主一致。</p>
     */
    /**
     * 普通道具，但买完之后<b>这件东西在他这儿要过一阵子才能再买</b>。
     *
     * <p>不必自己记时间：宿主商店本来就带这套。{@code SREPlayerShopComponent.tryBuy} 在动手之前
     * 会先问一句 {@code player.getCooldowns().isOnCooldown(entry.stack().getItem())}，
     * 冷却没好就直接判购买失败，还会自己弹一句"购买失败：冷却中"（宿主的
     * {@code message.tip.purchase_failed.cooldown}）。所以这里只要在买成之后给这件物品
     * 打上冷却就行，剩下的宿主全包了——手榴弹、疯狂模式走的都是这条路。</p>
     *
     * <p>要留意冷却<b>顺带会挡住哪些用法</b>：原版 {@code ServerPlayerGameMode} 的
     * {@code useItem} 与 {@code useItemOn} 开头就查这条冷却（客户端 {@code MultiPlayerGameMode}
     * 也查一遍，所以包都不会发出去），也就是<b>朝空气右键和朝方块右键会被挡住</b>；
     * 而<b>朝实体右键不会</b>——{@code interact} / {@code interactLivingEntity} 那条路两端都没查。
     * 伪造食物的掉包正是朝人右键，所以买来即用不受影响；而"咬一口"走的是 use，
     * 但冷却记在买家身上，中招的人身上没有冷却，照吃不误。</p>
     *
     * <p>拿这个工厂挂别的物品之前先想一遍这条：给一件<b>朝空气用</b>的道具挂购买冷却，
     * 等于连着把它的使用也锁住了。</p>
     *
     * @param cooldownSeconds 两次购买之间的间隔（秒）；&lt;= 0 则与普通条目无异
     */
    public static ShopEntry withPurchaseCooldown(ItemStack stack, int price, ShopEntry.Type type,
            int cooldownSeconds) {
        return new ShopEntry(stack, price, type) {
            @Override
            public boolean onBuy(Player player) {
                // 这一句就是基类的默认实现：塞进第一个空格子，塞不下则购买不成立
                if (!RoleUtils.insertStackInFreeSlot(player, stack().copy())) {
                    return false;
                }
                if (cooldownSeconds > 0) {
                    player.getCooldowns().addCooldown(stack().getItem(), cooldownSeconds * 20);
                }
                return true;
            }
        };
    }

    /**
     * <b>买下即触发、不发物品</b>的通用条目。
     *
     * <p>基类的 {@code onBuy} 是"塞进空格子"，这里换成执行 {@code action}：返回 true = 购买成立、
     * 照常扣钱、但背包里什么也不多；返回 false = <b>购买不成立、钱不扣</b>，
     * 所以条件不满足（例如雾影还没被人打过盾）时让 {@code action} 返回 false 即可，
     * 不必自己退钱。宿主的停电就是这个路子。</p>
     *
     * <p>{@code icon} 只用来当图标、当商店里的名字（{@code CUSTOM_NAME}），
     * <b>并且是购买冷却的键</b>——宿主 {@code tryBuy} 会先查
     * {@code player.getCooldowns().isOnCooldown(entry.stack().getItem())}。
     * 东西既然不进背包，"物品冷却会挡住右键"那条副作用就无从谈起，
     * 但仍要挑一件这个职业<b>不会真的拿在手上</b>的物品当键。</p>
     *
     * @param action          真正要干的事；false = 购买不成立
     * @param cooldownSeconds 两次购买之间的间隔（秒）；&lt;= 0 = 不限
     */
    public static ShopEntry instantAction(ItemStack icon, int price, ShopEntry.Type type,
            java.util.function.Predicate<Player> action, int cooldownSeconds) {
        return new ShopEntry(icon, price, type) {
            @Override
            public boolean onBuy(Player player) {
                if (!action.test(player)) {
                    return false;
                }
                if (cooldownSeconds > 0) {
                    player.getCooldowns().addCooldown(stack().getItem(), cooldownSeconds * 20);
                }
                return true;
            }
        };
    }

    public static ShopEntry blackout(int price) {
        return new ShopEntry(TMMItems.BLACKOUT.getDefaultInstance(), price, ShopEntry.Type.TOOL) {
            @Override
            public boolean onBuy(Player player) {
                return SREPlayerShopComponent.useBlackout(player);
            }
        };
    }
}
