package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.MeituanOrderBoardPayload;
import com.mozzarella.network.MeituanOrderRequestPayload;
import com.mozzarella.network.MeituanOrdersSyncPayload;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.block_entity.PlateTrayBlockEntity;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.ShopContent;
import io.wifi.starrailexpress.game.GameUtils.WinStatus;
import io.wifi.starrailexpress.game.modes.SREMurderGameMode;
import io.wifi.starrailexpress.cca.SREGameRoundEndComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/**
 * 外卖员的订单账本（纯服务端）。所有下单 / 取货 / 交付 / 超时 / 退款 / 胜利统计都在这一个类里，
 * 事件接线见 {@link MeituanDelivery}。
 *
 * <p><b>订单结构</b>：{@link Order} 记录顾客、种类（商店货 / 食物 / 饮品）、货物、实付与死线。
 * 商店货下单即有货；食物/饮品是<b>取货单</b>——外卖员右键对应托盘后才拿到货物。</p>
 *
 * <p><b>时间</b>：死线按 {@code level.getGameTime()} 记（时停 / 会议期间暂停，符合宿主约定），
 * 超时扣钱每 20 tick 一次（多单同时超时不叠加）。</p>
 *
 * <p><b>胜利统计</b>：{@link #COMPLETED} 记每人「完成交付」次数；外卖员本人之外，
 * 顾客死亡只取消订单、不清统计（裁定 ②：死者仍计数）。</p>
 */
public final class MeituanOrders {

    /** 金币清零时的死因（{@code forceKillPlayer} 绕过一切否决事件，包括他自己的免伤）。 */
    public static final ResourceLocation OVERTIME_DEATH =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "overtime");

    /** 订单种类。 */
    public enum Kind {
        SHOP, FOOD, DRINK
    }

    /** 订单机界面上的一格报价（下单价已折好）。 */
    public record Offer(Kind kind, ItemStack icon, int price) {
    }

    /** 一笔进行中的订单。 */
    public static final class Order {
        final int id;
        /** 接单的外卖员（1.13 Bug 修复 29：谁接单只能由谁来送，互换时转移）。 */
        UUID meituan;
        final UUID customer;
        final Kind kind;
        ItemStack goods;
        final int paid;
        /**
         * 到期时刻（gameTime）。Bug 修复 117：同外卖员所有订单共享同一到期（配送时间共通），
         * 后续接单顺延时全单同步刷新（{@link MeituanOrders#refreshDeadline}），故非 final。
         */
        long deadline;

        Order(int id, UUID meituan, UUID customer, Kind kind, ItemStack goods, int paid, long deadline) {
            this.id = id;
            this.meituan = meituan;
            this.customer = customer;
            this.kind = kind;
            this.goods = goods;
            this.paid = paid;
            this.deadline = deadline;
        }

        public UUID meituan() {
            return meituan;
        }

        public UUID customer() {
            return customer;
        }

        public Kind kind() {
            return kind;
        }

        public int paid() {
            return paid;
        }

        /** 货物是否已到手（商店货下单即有；取货单要等托盘取货）。 */
        public boolean hasGoods() {
            return goods != null && !goods.isEmpty();
        }

        public boolean isOverdue(long gameTime) {
            return gameTime >= deadline;
        }

        /** 剩余秒数（向上取整，客户端倒计时用）。 */
        public int remainingSeconds(long gameTime) {
            return Math.max(0, (int) ((deadline - gameTime + 19) / 20));
        }
    }

    private static int nextOrderId;
    private static final Map<Integer, Order> ORDERS = new LinkedHashMap<>();
    /** 顾客 UUID → 完成交付次数（展示与"是否有人下过单"用，开局才清）。 */
    private static final Map<UUID, Integer> COMPLETED = new HashMap<>();

    /**
     * 顾客 UUID → 其<b>已完成订单的总价</b>（实付金额累加）。
     *
     * <p>1.13.2.12 起，胜利判定与「最佳顾客」都以<b>总价</b>为准（原为完成<b>单数</b>）：
     * 送一堆便宜单不再强于送一笔大单。</p>
     */
    private static final Map<UUID, Integer> COMPLETED_VALUE = new HashMap<>();

    /**
     * Bug 修复 153：顾客 → 他<b>达到当前完成数</b>时所在的游戏刻（deliver 时更新）。
     * 只记"本次交付把该顾客的完成数推到多少"对应的时刻——并列最高时取最早达到者用。
     */
    private static final Map<UUID, Long> COMPLETED_AT = new HashMap<>();
    /**
     * Bug 修复 153：顾客 → 名字（交付完成那一刻记下；顾客离线后推送「最佳顾客」也能带名）。
     * 与 {@link #COMPLETED} 同步维护。
     */
    private static final Map<UUID, String> COMPLETED_NAMES = new HashMap<>();
    /** 上一次超时扣钱时的 gameTime。 */
    private static long lastPenaltyGameTime = Long.MIN_VALUE;

    /**
     * <b>订单 id</b> → 该订单连续超时已扣款的次数（{@code meituanOvertimePenaltyEscalation} 递增用）。
     *
     * <p>需求（用户裁定）：递增必须<b>按订单独立</b>——每笔订单从基础额起各自累加。
     * 旧实现按<b>外卖员</b>记一份计数，于是订单 A 超时把递增滚到 10 金币后，订单 B 一超时也从
     * 10 起扣，与"各单独立"的语义相悖。改为按订单 id 记：订单 B 首次超时照旧只扣
     * {@code meituanOvertimePenaltyCoins}（默认 1），完全不受 A 影响。</p>
     *
     * <p>订单完成 / 作废 / 对局重置时清掉对应条目（{@link #clearPenaltyStep}、{@link #reset}），
     * 条目不会随订单号一直增长而泄漏。</p>
     */
    private static final Map<Integer, Integer> PENALTY_STEPS = new HashMap<>();

    /**
     * 顾客 UUID → <b>待外卖员接 / 拒</b>的订单请求（1.13.2.12，需求 5）。
     *
     * <p>只有"最佳顾客的完成总价 ≥ {@code meituanRejectOrderMinAmount}（默认 500）"且下单者
     * <b>不是</b>那位最佳顾客时，订单才先落到这里等外卖员表态。表态有<b>两条路</b>：</p>
     * <ol>
     *   <li>服务端弹出的<b>接单界面</b>（{@link #pushOrderRequest} 推 S2C，客户端
     *       {@code MeituanOrderRequestScreen} 点「接单 / 拒单」回 C2S）——现在的正路。回包带
     *       界面显示那笔的顾客 UUID，服务端按标识定位请求后调带参重载
     *       {@link #acceptPending(ServerPlayer, PendingRequest)} /
     *       {@link #rejectPending(ServerPlayer, PendingRequest)}；</li>
     *   <li>右键空气 = 接单（照常成单），潜行 + 右键空气 = 拒单（订单作废并按配置退款，同时
     *       外卖员失去职业操守）——原备选操作，保留未删（见 {@code MeituanDelivery#onUseItem}）。
     *       它手上没有界面状态、指不出具体一笔，只能按"最新那笔"认账，故仍走单参重载。</li>
     * </ol>
     *
     * <p>本表<b>以顾客 UUID 为键</b>：一笔请求一位顾客，故顾客 UUID 就是请求的唯一标识
     * （界面回包与超时自动接单都按它指名到具体一笔）。</p>
     *
     * <p>超过 {@link #PENDING_TIMEOUT_TICKS} 没响应 → 自动接单，顾客的钱不会一直悬着。</p>
     */
    private static final Map<UUID, PendingRequest> PENDING = new LinkedHashMap<>();

    /** 待确认订单的自动接单时限（tick）。 */
    private static final long PENDING_TIMEOUT_TICKS = 30 * 20L;

    /** 一笔等外卖员表态的订单请求（对外可见，供事件接线读取）。 */
    public record PendingRequest(UUID customer, Offer offer, UUID meituan, long sinceGameTime) {
    }

    /**
     * 已经<b>失去职业操守</b>的外卖员（需求 5）：拒过单就会被记在这里，此后不再享有
     * 「身负订单免疫致死」（见 {@link MeituanDelivery#shouldBlock}）。本局有效，开局清空。
     *
     * <p>语义纠正后，失去操守<b>不再是</b>"被击杀就传送 + 拉黑"的前提——那是
     * {@link #punishBlockedAttack}（有操守时攻击被挡下）的后果；失去操守后的死亡与普通玩家无异。</p>
     */
    private static final Set<UUID> NO_INTEGRITY = new HashSet<>();

    /**
     * 因<b>攻击被职业操守挡下</b>（{@link #punishBlockedAttack}），被拉黑阵容的外卖员 →
     * 不再接这些阵容的订单（需求 6）。键是外卖员，值是阵容标识（见 {@link #factionKeyOf}）。
     */
    private static final Map<UUID, Set<String>> BANNED_FACTIONS = new HashMap<>();
    /**
     * Bug 修复 97→117：配送时间<b>按外卖员独立</b>——外卖员 UUID → 其名下<b>最新一笔订单的到期时刻</b>。
     *
     * <p>机制（用户 117 定稿）：接单时名下<b>无单</b> → 从 {@code now + 基础 20s} 起算；有单 →
     * 在该外卖员当前到期时刻上追加本单增量（普通单 +10s、取货单 +20s，首单也算即首单普通 = 30s）。
     * 名下订单全部完成/作废后移除条目（外卖员身上没单时不再有"死线"在走），下次接单重新从基础起算。
     * 某外卖员死亡/离开时其条目一并移除——新外卖员接单绝不会继承过期死线（修 109重/116）。</p>
     */
    private static final Map<UUID, Long> MEITUAN_DEADLINES = new HashMap<>();
    /** Bug 修复 100：已提示过超时的订单 id（超时提示只发一次）。 */
    private static final Set<Integer> NOTIFIED_OVERDUE = new HashSet<>();

    private MeituanOrders() {
    }

    // ==================== 状态 ====================

    public static int activeCount() {
        return ORDERS.size();
    }

    /**
     * Bug 修复 117：把某外卖员名下<b>全部订单</b>的到期时刻统一刷新为 {@code deadline}
     * （配送时间共通——同外卖员的单在同一时刻到期，接新单顺延时旧单一起顺延）。
     *
     * <p>仅在 {@code meituanIndependentDeliveryTime} 关闭（默认）时使用；开启独立计时时每笔订单
     * 各自计自己的工期，绝不改别人的死线。</p>
     */
    private static void refreshDeadline(UUID meituanUuid, long deadline) {
        for (Order o : ORDERS.values()) {
            if (o.meituan.equals(meituanUuid)) {
                o.deadline = deadline;
            }
        }
    }

    /**
     * Bug 修复 117：该外卖员名下订单全部完成/作废后移除其死线条目，
     * 这样"身上没单时没有死线在走"，下次接单重新从基础起算（修 109重/116）。
     */
    private static void pruneDeadline(UUID meituanUuid) {
        for (Order o : ORDERS.values()) {
            if (o.meituan.equals(meituanUuid)) {
                return; // 还有单，保留死线
            }
        }
        MEITUAN_DEADLINES.remove(meituanUuid);
    }

    public static boolean hasActiveOrders() {
        return !ORDERS.isEmpty();
    }

    public static List<Order> allOrders() {
        return new ArrayList<>(ORDERS.values());
    }

    public static int completedCount(UUID customer) {
        return COMPLETED.getOrDefault(customer, 0);
    }

    public static ServerPlayer findMeituan(MinecraftServer server) {
        List<ServerPlayer> all = findMeituans(server);
        return all.isEmpty() ? null : all.get(0);
    }

    /** 场上全部<b>存活且非旁观</b>的外卖员（Bug 修复 23：死者不参与接单）。 */
    public static List<ServerPlayer> findMeituans(MinecraftServer server) {
        List<ServerPlayer> list = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (MeituanRole.isMeituan(p) && GameUtils.isPlayerAliveAndSurvival(p)) {
                list.add(p);
            }
        }
        return list;
    }

    /** 离顾客最近的外卖员（Bug 修复 22；无可用返回 null）。 */
    public static ServerPlayer findNearestMeituan(ServerPlayer customer) {
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer p : findMeituans(customer.getServer())) {
            double d = p.distanceToSqr(customer);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    /** 该外卖员名下是否有进行中的订单（Bug 修复 20：免伤只认自己的单）。 */
    public static boolean hasActiveOrdersOf(UUID meituan) {
        for (Order o : ORDERS.values()) {
            if (o.meituan.equals(meituan)) {
                return true;
            }
        }
        return false;
    }

    /** 该顾客是否有「货已到手」的订单（供透视轮廓配色与右键交付判定）。 */
    public static boolean customerHasGoods(UUID customer) {
        for (Order o : ORDERS.values()) {
            if (o.customer.equals(customer) && o.hasGoods()) {
                return true;
            }
        }
        return false;
    }

    /** 该顾客是否还有进行中的订单（重复下单拦截依据）。 */
    public static boolean hasActiveOrdersBy(UUID customer) {
        for (Order o : ORDERS.values()) {
            if (o.customer.equals(customer)) {
                return true;
            }
        }
        return false;
    }

    /** Bug 修复 88：订单机冷却剩余秒数（改走物品冷却，宿主物品栏冷却 UI 自动显示）；0 = 可用。 */
    public static int cooldownRemainingSeconds(ServerPlayer player) {
        if (!(player.getCooldowns() instanceof CooldownQueryDuck duck)) {
            return 0;
        }
        return duck.mozzarella$remainingTicks(ModItems.ORDER_MACHINE) / 20;
    }

    /** Bug 修复 88：完成/作废订单后给顾客的订单机物品加冷却（UI 自动显示倒计时）。 */
    private static void setOrderMachineCooldown(ServerPlayer customer) {
        int seconds = MozzarellaConfig.get().meituanOrderMachineCooldownSeconds;
        if (seconds <= 0) {
            return;
        }
        customer.getCooldowns().addCooldown(ModItems.ORDER_MACHINE, seconds * 20);
    }

    // ==================== 下单 ====================

    /**
     * 打折：先按折扣百分比向下取整，再<b>四舍五入到 5 的倍数</b>（Bug 修复 9：6/7 → 5，8/9 → 10）。
     */
    public static int discounted(int price) {
        int percent = 100 - MozzarellaConfig.get().meituanDiscountPercent;
        int raw = price * percent / 100;
        return Math.max(0, Math.round(raw / 5f) * 5);
    }

    /** Bug 修复 21 + 86：购买即触发、不进背包的状态类条目（疯狂模式/停电/无处可逃）不出现在订单机。
     *
     * <p>Bug 修复 86 彻查了宿主 {@code RoleShopHandler} 全部 3647 行：凡是重写 {@code onBuy}、
     * 且行为不是"把展示物品塞进背包"的条目都是「购买即生效」类——顾客下单后拿不到实体货物，
     * 外卖员无从配送。判定分三层：</p>
     * <ol>
     *   <li><b>物品 id 黑名单</b>：关灯/监控失灵/疯狂模式等跨商店通用的即生效物品；</li>
     *   <li><b>{@code ITEM_NAME} 翻译键黑名单</b>：原版物品 + 自定义名的条目
     *       （隐身机会、下雨、唱片、音效、护盾层、法术等），只能靠名字键识别；</li>
     *   <li><b>重写 {@code onBuy} 判定</b>：匿名子类重写了购买行为的一律排除，白名单例外
     *       （宿主刀、秉烛人蜡烛、我方伪造枪/伪造食物/暗仪刺刀——它们重写 onBuy 但仍发货）。</li>
     * </ol>
     */
    private static final Set<net.minecraft.world.item.Item> INSTANT_ITEM_IDS = Set.of(
            io.wifi.starrailexpress.index.TMMItems.BLACKOUT,
            io.wifi.starrailexpress.index.TMMItems.MONITOR_BROKEN,
            io.wifi.starrailexpress.index.TMMItems.PSYCHO_MODE,
            org.agmas.noellesroles.init.ModItems.LIGHTUP,            // 钳工·开灯
            org.agmas.noellesroles.init.ModItems.MONITOR_RECOVERY,   // 钳工·监控恢复
            org.agmas.noellesroles.init.ModItems.DREAM_MASK,         // Dream·巨幕面具
            org.agmas.noellesroles.init.ModItems.REASONER_COMPASS,   // 推理师·罗盘（onBuy 只检查不发罗盘，宿主 bug）
            org.agmas.noellesroles.init.ModItems.STALKER_KNIFE_OFFHAND, // 潜行者·副手刀（放副手槽非背包）
            org.agmas.noellesroles.init.ModItems.FAKE_PSYCHO_MODE,   // 魔术师·假疯狂模式（发假球棒非展示物）
            org.agmas.noellesroles.init.ModItems.SINGER_MUSIC_DISC,  // 歌手·唱片（直接播放不发货）
            org.agmas.noellesroles.init.ModItems.TAOMUDING,          // 诡客·桃木钉
            com.mozzarella.item.ModItems.NOWHERE_TO_RUN,
            net.minecraft.world.item.Items.BARRIER);                  // 监察员/叛徒占位

    /** ITEM_NAME 翻译键黑名单（原版物品 + 自定义名的即生效条目）。 */
    private static final Set<String> INSTANT_NAME_KEYS = Set.of(
            "item.noellesroles.candlebearer.shop.invisibility_charge", // 秉烛人·隐身机会
            "item.noellesroles.water_ghost.rain",                      // 水鬼·下雨
            "item.noellesroles.shop.singer.display_name.root",         // 歌手·唱片（子键 .1~.5）
            "item.noellesroles.musician_phantom.knife_sound",          // 幻音师·出刀声
            "item.noellesroles.musician_phantom.revolver_sound",       // 幻音师·左轮声
            "item.noellesroles.musician_phantom.stalker_sound",        // 幻音师·潜行者觉醒声
            "item.noellesroles.musician_phantom.crowbar_sound",        // 幻音师·撬门声
            "item.noellesroles.musician_phantom.psycho_sound",         // 幻音师·狂暴声
            "item.noellesroles.musician_phantom.random_sound",         // 幻音师·随机音效
            "item.noellesroles.shadow_falcon.jump_boost",              // 影隼·跳跃提升2
            "itemstack.executioner.change_target.item_name",           // 执行者·切换目标
            "itemstack.executioner.psychoitem.item_name",              // 执行者·射击狂热
            "item.noellesroles.wraith_assassin.energy_exchange",       // 影杀者·能量交换
            "item.noellesroles.wraith_assassin.san_drain",             // 影杀者·吸魂
            "item.noellesroles.ma_chen_xu.turbid_rain",                // 布袋鬼·诡舍浊雨
            "item.noellesroles.ma_chen_xu.soul_bell",                  // 布袋鬼·诡舍镇魂铃
            "item.noellesroles.guest_ghost.stop_raining",              // 诡客·净雨符
            "item.noellesroles.guest_ghost.taomuding",                 // 诡客·桃木钉（键在，物品 id 也兜底）
            "item.noellesroles.mercenary_guard",                       // 雇佣兵·护盾层
            "item.noellesroles.lin_family_shield",                     // 林家子弟·一层护盾
            "gui.noellesroles.monitor.cooldown_item",                  // 监察员·屏障展示
            "shop.noellesroles.wizard.frost",                          // 巫师·冰霜法术
            "shop.noellesroles.wizard.shadow",                         // 巫师·暗影法术
            "shop.noellesroles.wizard.explosion",                      // 巫师·爆炸法术
            "shop.noellesroles.wizard.blink");                         // 巫师·闪现法术

    /** 重写 onBuy 但仍正常发货的条目（白名单，别误杀）。
     *
     * <p>注意：<b>限购一件</b>类（消防斧/灭火器等，onBuy = "已有则拒售"）刻意<b>不进</b>白名单——
     * 订单机不走 onBuy，放行会让玩家绕过"一局一件"反复下单，故维持"无法购买"。</p>
     */
    private static final Set<net.minecraft.world.item.Item> OVERRIDE_OK_ITEMS = Set.of(
            net.minecraft.world.item.Items.CANDLE,          // 秉烛人·蜡烛（onBuy = 塞包，不限购）
            com.mozzarella.item.ModItems.FAKE_GUN,         // 伪造枪（免费次数逻辑在 onBuy 里）
            com.mozzarella.item.ModItems.FAKE_FOOD,        // 伪造食物（同上）
            com.mozzarella.item.ModItems.SHADOW_BAYONET);  // 暗仪刺刀（withRepurchaseDiscount）

    /** 该条目是否重写 onBuy（反射查声明类，不触发购买副作用）。 */
    private static boolean overridesOnBuy(ShopEntry entry) {
        try {
            return entry.getClass().getMethod("onBuy", net.minecraft.world.entity.player.Player.class)
                    .getDeclaringClass() != ShopEntry.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    /** 条目的 ITEM_NAME 翻译键是否命中黑名单（含歌手唱片根键前缀匹配子键）。 */
    private static boolean hasInstantNameKey(ItemStack stack) {
        net.minecraft.core.component.DataComponentMap components = stack.getComponents();
        net.minecraft.network.chat.Component name = components.get(
                net.minecraft.core.component.DataComponents.ITEM_NAME);
        if (name == null) {
            return false;
        }
        if (name.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc) {
            String key = tc.getKey();
            if (INSTANT_NAME_KEYS.contains(key)) {
                return true;
            }
            return key.startsWith("item.noellesroles.shop.singer.display_name.root");
        }
        return false;
    }

    /** Bug 修复 21/86：购买即触发、不进背包的状态类条目不出现在订单机。
     *
     * <p>判定：物品 id 黑名单 / 名字键黑名单命中 → 即生效；其余<b>重写 {@code onBuy}</b> 的条目，
     * 只有属于宿主体系（sre / noellesroles / 原版 / 本模组）时才沿用"重写即即生效"的旧判定——
     * 宿主商店里那些匿名子类确实是购买即触发。1.13.0.3 修正：<b>第三方模组的实体物品</b>
     * （如 exposure 的相机，noellesroles 摄影师职业在卖）的条目也会重写 onBuy（做限购/计数等
     * 附加逻辑），但它们是真实发货的物品，按命名空间放行，否则订单机里永远没有它们。</p>
     */
    private static boolean isInstantEffect(io.wifi.starrailexpress.util.ShopEntry entry) {
        net.minecraft.world.item.Item item = entry.stack().getItem();
        if (INSTANT_ITEM_IDS.contains(item)) {
            return true;
        }
        if (hasInstantNameKey(entry.stack())) {
            return true;
        }
        // 宿主刀（KillerKnifeShopEntry）：重写 onBuy 但 super.onBuy 塞包 → 正常
        if (entry instanceof io.wifi.starrailexpress.game.KillerKnifeShopEntry) {
            return false;
        }
        if (OVERRIDE_OK_ITEMS.contains(item)) {
            return false;
        }
        if (!overridesOnBuy(entry)) {
            return false;
        }
        // 其余重写 onBuy 的条目：只对宿主体系的物品沿用"即生效"判定（教父子弹、唱片师、
        // 萤石粉、水鬼、执行者等）；第三方命名空间的物品按可配送实体物品放行。
        return isHostItemNamespace(item);
    }

    /** 该物品是否属于"即生效条目高发"的宿主体系命名空间（沿用 Bug 86 判定范围）。 */
    private static boolean isHostItemNamespace(net.minecraft.world.item.Item item) {
        String ns = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return ns.equals("minecraft") || ns.equals("starrailexpress")
                || ns.equals("noellesroles") || ns.equals("mozzarella");
    }

    /**
     * 给顾客算订单机报价：其职业商店的全部金币条目（打折）+ 固定「食物」「饮品」两条取货单。
     * 服务端每次都现算，客户端传来的下标永远对着这一份。
     */
    public static List<Offer> buildOffers(ServerPlayer customer) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<Offer> offers = new ArrayList<>();
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(customer.level());
        SRERole role = game == null ? null : game.getRole(customer);
        if (role != null) {
            for (ShopEntry entry : ShopContent.getShopEntries(role, customer)) {
                if (entry.currency() != ShopEntry.Currency.MONEY || entry.price() <= 0) {
                    continue;
                }
                if (isInstantEffect(entry)) {
                    continue; // Bug 修复 21
                }
                offers.add(new Offer(Kind.SHOP, entry.stack(), discounted(entry.price())));
            }
        }
        // 食物 = 苹果、饮品 = 香槟（宿主 TMMItems.CHAMPAGNE）。图标而已，实际货物仍走托盘取货。
        offers.add(new Offer(Kind.FOOD, new ItemStack(net.minecraft.world.item.Items.APPLE),
                discounted(cfg.meituanFoodPrice)));
        offers.add(new Offer(Kind.DRINK, new ItemStack(io.wifi.starrailexpress.index.TMMItems.CHAMPAGNE),
                discounted(cfg.meituanDrinkPrice)));
        return offers;
    }

    /**
     * 下单：校验 → 扣钱 → 建单 → 通知外卖员。返回 null = 下单不成立（钱未扣）。
     * 安全时间 / 外卖员死亡 / 本人是外卖员 / 旁观这几条在订单机打开时拦过一遍，这里再兜底一次
     * （网络包可能被直接伪造）。
     */
    public static Order placeOrder(ServerPlayer customer, int offerIndex) {
        if (!GameUtils.isPlayerAliveAndSurvival(customer) || MeituanRole.isMeituan(customer)
                || customer.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)
                || findMeituan(customer.getServer()) == null
                || cooldownRemainingSeconds(customer) > 0
                || (!MozzarellaConfig.get().meituanAllowRepeatOrders && hasActiveOrdersBy(customer.getUUID()))) {
            return null;
        }
        // 【恶性 Bug 修复：已有待表态请求时不能再下单，否则白扣一笔钱】请求一发出，顾客的钱就已经
        // 扣掉了（见下面的 shop.addToBalance(-price)），而 PENDING 以<b>顾客 UUID</b> 为键——
        // 此时再下一单会直接把旧请求覆盖掉：旧请求既不在订单账本里、也不在任何退款路径里，
        // 那笔实付只有"扣"没有记录，既不退款也不成单（金币凭空消失）。
        // 旧实现拦不住：hasActiveOrdersBy 只数已成立的订单，请求阶段的顾客在账本上"没有订单"，
        // 于是 meituanAllowRepeatOrders 开或关都能在 30 秒待表态窗口内连点两单。
        // 守卫放在扣钱之前，拒绝时不产生任何余额变动。
        if (PENDING.containsKey(customer.getUUID())) {
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.order_waiting"), true);
            return null;
        }
        List<Offer> offers = buildOffers(customer);
        if (offerIndex < 0 || offerIndex >= offers.size()) {
            return null;
        }
        Offer offer = offers.get(offerIndex);
        // Bug 修复 22/58/89/108重：找接单外卖员——最近的存活外卖员；外卖员<b>快捷栏（9 格）</b>
        // 有空位才能接（任何订单都要放货箱，满则顺位找下一个较近的）；
        // 全都不行则告知顾客「外卖员暂无法接单」（不扣钱）。
        List<ServerPlayer> candidates = findMeituans(customer.getServer());
        candidates.sort(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(customer)));
        ServerPlayer meituan = null;
        boolean anyCandidateNotBanned = false;
        for (ServerPlayer cand : candidates) {
            // 需求 6：被这个阵容击杀过的外卖员不再接他们的单（拉黑后仍会为别的阵容跑单）
            if (bansFaction(cand, customer)) {
                continue;
            }
            anyCandidateNotBanned = true;
            if (!isInventoryFull(cand)) {
                meituan = cand;
                break;
            }
        }
        if (meituan == null) {
            // 1.14.0.0-alpha.21 第 61 项：如果场上每一个外卖员都是"因为你方阵容才不接"，
            // 给一条专门的提示；其余无法接单的原因（快捷栏满、外卖员不在线）仍旧用原来那条，
            // 不能一并换掉。
            boolean onlyFactionBlocked = !candidates.isEmpty() && !anyCandidateNotBanned;
            customer.displayClientMessage(Component.translatable(onlyFactionBlocked
                    ? "message.mozzarella.meituan.faction_blocked_customer"
                    : "message.mozzarella.meituan.no_rider_available"), true);
            return null;
        }
        // 局内游戏币 = SREPlayerShopComponent.balance（PlayerEconomyManager 是网站经济，别混用）
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(customer);
        if (shop.balance < offer.price()) {
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.not_enough_coins"), true);
            return null;
        }
        shop.addToBalance(-offer.price());

        // 需求 5：最佳顾客金额达到阈值后，非最佳顾客的单先问外卖员接不接（接/拒见 MeituanDelivery
        // 的 UseItemCallback 与接单界面 MeituanOrderRequestScreen）。钱此刻已扣，拒单会按
        // meituanRefundPercent 退还给顾客。
        if (rejectsAllowed(customer, meituan)) {
            PendingRequest request = new PendingRequest(customer.getUUID(), offer,
                    meituan.getUUID(), customer.level().getGameTime());
            PENDING.put(customer.getUUID(), request);
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.order_waiting"), true);
            // 第 136 项：新订单只给"提醒"（actionbar + 音效），界面要她自己手持【接单机】右键开。
            meituan.displayClientMessage(Component.translatable("message.mozzarella.meituan.order_request",
                    orderDisplayName(offer), offer.price()), true); // actionbar：局内存活玩家看不到聊天栏
            meituan.playNotifySound(com.mozzarella.ModSounds.MEITUAN_NEW_ORDER, SoundSource.MASTER, 1.0f, 1.0f);
            // 窗口开着的话顺手刷新（open=false，不弹窗）
            sendOrderBoard(meituan, false);
            return null;
        }
        return createOrder(customer, offer, meituan, true);
    }

    /**
     * 真正成单：算死线 → 建单 → 通知双方 → 生成货箱 → 同步。
     * {@link #placeOrder}（顾客刚下单）与 {@link #acceptPending(ServerPlayer)}（外卖员接单）共用这一条路。
     *
     * @param announce 是否播"新订单"提醒。第 136 项起<b>只在顾客下单时</b>为 true——
     *                 外卖员自己接单那一下不该再响一次（用户口径："接单音效只在有新订单时触发"）。
     */
    private static Order createOrder(ServerPlayer customer, Offer offer, ServerPlayer meituan,
            boolean announce) {
        boolean pickup = offer.kind() != Kind.SHOP;
        MozzarellaConfig cfg = MozzarellaConfig.get();
        ItemStack goods = pickup ? ItemStack.EMPTY : offer.icon().copy();
        if (pickup) {
            // Bug 修复 24：接单时自动消耗外卖员背包里已有的同类食物/饮品并打包为货物（免去托盘取货）
            ItemStack packed = findAndConsumeFood(meituan, offer.kind());
            if (packed != null) {
                goods = packed;
            }
        }
        // Bug 修复 117：配送时间按外卖员独立（用户定稿公式）——
        // 接单时名下无单 → 从 now + 基础(20s) 起算；有单 → 在现有共享到期时刻上追加本单增量。
        // 普通单增量 = meituanOrderPerOrderSeconds（默认 10s）；取货单 = 额外 + 基础（10+10=20s）。
        // 首单也算 → 第一笔普通订单 = 20 + 10 = 30s；配送 5s 后接普通单 B = 30-5+10 = 35s；
        // 再 10s 后接取货单 C = 35-10+20 = 45s（每次都在"剩余总时长"上续，与用户示例逐条一致）。
        long now = customer.level().getGameTime();
        long baseTicks = cfg.meituanOrderBaseSeconds * 20L;
        long orderIncr = cfg.meituanOrderPerOrderSeconds * 20L;
        long pickupIncr = (cfg.meituanPickupExtraPerOrderSeconds + cfg.meituanOrderPerOrderSeconds) * 20L;
        long increment = pickup ? pickupIncr : orderIncr;
        // 1.13.1.7 定稿（用户口径）：meituanIndependentDeliveryTime = <b>外卖员自己的各笔订单是否独立计时</b>。
        //   开：每笔订单各自从<b>接单时刻</b>起算固定工期，互不影响
        //       （A 单 40s，5 秒后接 B 单 → A 剩 35s、B 有 40s）；
        //   关（默认）：沿用现状——同外卖员所有订单<b>共享一份</b>到期时刻，接新单在现有到期上续增量
        //       并顺延名下旧单（Bug 117 的行为）。
        boolean perOrderTimer = cfg.meituanIndependentDeliveryTime;
        long deadline = now + baseTicks + increment;
        if (!perOrderTimer) {
            Long currentExpiry = MEITUAN_DEADLINES.get(meituan.getUUID());
            if (currentExpiry != null) {
                deadline = Math.max(currentExpiry, now) + increment; // 有单：在现有共享到期上续时长
            }
            MEITUAN_DEADLINES.put(meituan.getUUID(), deadline);
        }

        Order order = new Order(nextOrderId++, meituan.getUUID(), customer.getUUID(), offer.kind(),
                goods, offer.price(), deadline);
        ORDERS.put(order.id, order);
        if (!perOrderTimer) {
            // 配送时间共通：接单顺延后，名下已有订单的到期时刻同步刷新（避免旧单先到期、新单后到期）。
            // 独立计时模式下<b>不动</b>其它订单的死线——那正是"独立"的含义。
            refreshDeadline(meituan.getUUID(), deadline);
        }

        customer.displayClientMessage(Component.translatable("message.mozzarella.meituan.order_placed",
                orderDisplayName(offer), offer.price()), true);

        meituan.displayClientMessage(Component.translatable("message.mozzarella.meituan.new_order"), true);
        if (announce) {
            meituan.playNotifySound(com.mozzarella.ModSounds.MEITUAN_NEW_ORDER, SoundSource.MASTER, 1.0f, 1.0f);
        }
        // Bug 修复 93/98：货箱与订单一一绑定——商店货下单、取货单（含接单时自动打包）都生成货箱。
        // 商店货的货箱内容 = 展示物品；取货单未取到货（goods 空）时不生成（要等托盘取货，见 pickupFromTray）。
        if (offer.kind() == Kind.SHOP || !goods.isEmpty()) {
            ItemStack box = goodsBoxFor(order.id, goods, customer.registryAccess());
            meituan.getInventory().add(box); // 接单前已保证有空位
        }
        sync(customer.getServer());
        return order;
    }

    /**
     * Bug 修复 24 / 用户 2026/10/3「吃喝订单与其货物反了」：从外卖员背包找并消耗一件
     * <b>与订单种类对的</b>食物/饮品，打包成货物。
     *
     * <p>旧写法只判"有没有 FOOD 组件"就算食物——而宿主的<b>酒水本身就是带 FOOD 组件的</b>：
     * {@code TMMItems.CHAMPAGNE} / {@code COSMOPOLITAN} 都是
     * {@code new CocktailItem(new Item.Properties().food(Foods.HONEY_BOTTLE))}，
     * 蜜瓶更是老牌"又是食物又是饮品"。于是外卖员包里只要有酒（很常见），
     * <b>「食物」订单就会把酒打包成货物</b>——用户看到的就是"吃喝订单与货物反了"。</p>
     *
     * <p>现在"食物"= 有 FOOD 组件<b>且不是饮品</b>（用 {@link #isDrink} 排除酒水/药水/蜜瓶/雪碧…），
     * "饮品"= 仍是 {@link #isDrink}（酒水、药水、蜜瓶、noellesroles 的 food_drink 标签、
     * SE 的 drinks 标签、我们的雪碧）。两个判定互斥，招出来的货物不会再串。</p>
     */
    private static ItemStack findAndConsumeFood(ServerPlayer meituan, Kind kind) {
        for (int i = 0; i < meituan.getInventory().getContainerSize(); i++) {
            ItemStack stack = meituan.getInventory().getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (kind == Kind.FOOD && !isFood(stack)) {
                continue;
            }
            if (kind == Kind.DRINK && !isDrink(stack)) {
                continue;
            }
            ItemStack goods = stack.copy();
            goods.setCount(1);
            stack.shrink(1);
            return goods;
        }
        return null;
    }

    /**
     * 食物判定（与 {@link #isDrink} 互斥）：有 FOOD 组件且不是饮品。
     *
     * <p>排除饮品这一步是必须的——宿主的鸡尾酒/香槟/大都会是 {@code food(HONEY_BOTTLE)} 做的，
     * 光看 FOOD 组件会把它们当成食物（用户 2026/10/3 报的"吃喝订单与其货物反了"就是这么来的）。</p>
     */
    private static boolean isFood(ItemStack stack) {
        return stack.get(net.minecraft.core.component.DataComponents.FOOD) != null && !isDrink(stack);
    }

    /**
     * 外卖员<b>快捷栏</b>（9 格：背包 0..8）是否已满（Bug 修复 108 重/用户裁定：
     * "物品栏即快捷栏，HUD 下方 9 格"）。满则<b>任何订单</b>都不能接。
     */
    private static boolean isInventoryFull(ServerPlayer player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /**
     * 饮品判定（Bug 修复 99）：与宿主 {@code MapStatusBarRuntime#isDrink} 同口径——凡是能完成
     * 宿主"喝点东西"任务（{@code drinkCocktail}）的饮品都算：鸡尾酒（CocktailItem）、原版药水、
     * 蜂蜜瓶、{@code noellesroles:food_drink} 标签、SE 的 {@code drinks} 标签；外加我们自己
     * 的雪碧（运动员改造饮品）。此前只认香槟/奶桶，外卖员背包里别的饮品不会被打包进订单。
     */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> NOELLES_DRINKS =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("noellesroles", "food_drink"));

    private static boolean isDrink(ItemStack stack) {
        net.minecraft.world.item.Item item = stack.getItem();
        return item instanceof io.wifi.starrailexpress.content.item.CocktailItem
                || item instanceof net.minecraft.world.item.PotionItem
                || item instanceof net.minecraft.world.item.HoneyBottleItem
                || stack.is(NOELLES_DRINKS)
                || stack.is(pro.fazeclan.river.stupid_express.constants.SEItems.DRINKS)
                || item == com.mozzarella.item.ModItems.SPRITE;
    }

    /**
     * Bug 修复 93/98：生成一只与订单绑定的货箱——{@code CUSTOM_DATA} 里写订单号与货物内容，
     * 交付/拆箱/转交都读这份数据，货箱不再是无差别计数。
     */
    private static ItemStack goodsBoxFor(int orderId, ItemStack goods,
            net.minecraft.core.HolderLookup.Provider registry) {
        ItemStack box = new ItemStack(ModItems.MEITUAN_GOODS);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("orderId", orderId);
        if (goods != null && !goods.isEmpty()) {
            tag.put("goods", goods.saveOptional(registry));
        }
        box.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
        return box;
    }

    // ==================== 取货（托盘） ====================

    /**
     * 外卖员右键食物/饮料托盘取货。每次右键只取<b>一笔</b>最老的对应取货单。
     *
     * @return true = 这次右键由我们吃掉（他有待取的对应订单，无论托盘有没有货）；false = 放行给默认行为
     */
    public static boolean pickupFromTray(ServerPlayer meituan, PlateTrayBlockEntity tray, boolean food) {
        Order target = null;
        for (Order o : ORDERS.values()) {
            // Bug 修复 29：只取自己名下的取货单
            if (!o.meituan.equals(meituan.getUUID())) {
                continue;
            }
            boolean matches = food ? o.kind == Kind.FOOD : o.kind == Kind.DRINK;
            if (matches && !o.hasGoods()) {
                target = o;
                break;
            }
        }
        if (target == null) {
            return false;
        }
        List<ItemStack> stored = tray.getStoredItems();
        if (stored.isEmpty()) {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.tray_empty"), true);
            return true;
        }
        // 用户 2026/10/3「吃喝订单与其货物反了」：托盘上的东西是玩家自己摆的，可能混着摆
        //（食物拼盘上摆酒、饮料托盘上摆苹果）。所以先只在"与订单种类对得上"的那些里抽一件；
        // 托盘上确实没有对得上的，才退回旧的"随便拿一件"（不改变原有兜底行为）。
        List<ItemStack> pool = new java.util.ArrayList<>();
        for (ItemStack candidate : stored) {
            if (food ? isFood(candidate) : isDrink(candidate)) {
                pool.add(candidate);
            }
        }
        if (pool.isEmpty()) {
            pool = stored;
        }
        ItemStack goods = pool.get(meituan.getRandom().nextInt(pool.size())).copy();
        goods.setCount(1);
        // Bug 修复 xxx（1.13.0.10 调查）：先装箱入包、成功后才把货物记上订单——
        // 旧顺序是「先 target.goods = goods 再 add(box)」，若背包已满 add 失败，订单已变成
        // hasGoods 但货箱根本没进背包，下一 tick checkStolenGoods 就会误判「货物被窃」作废
        // 该订单（顾客收到 stolen 提示、外卖员却无货可交的死局）。改成入包成功再记账：
        // add 失败 → 订单保持「待取货」，货箱未生成、不误判，玩家腾出格子后可再次取货。
        ItemStack box = goodsBoxFor(target.id, goods, meituan.registryAccess());
        if (!meituan.getInventory().add(box)) {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.my_inventory_full"), true);
            return true;
        }
        target.goods = goods;
        meituan.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.picked_up", goods.getHoverName()), true);
        meituan.playNotifySound(SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0f, 1.0f);
        sync(meituan.getServer());
        return true;
    }

    // ==================== 交付 ====================

    /**
     * 外卖员<b>手持货箱</b>右键顾客交付（Bug 修复 94）：
     * <ul>
     *   <li>手上没有货箱 → 不拦截（放行默认交互）；</li>
     *   <li>货箱绑定的订单顾客 ≠ 目标 → 提示「目标不是此货物的顾客」，拦截；</li>
     *   <li>货箱绑定的订单已不存在（作废）→ 提示作废原因，拦截；</li>
     *   <li>正确 → 货物拆封进顾客快捷栏最左空格，货款入账，订单完成，货箱消失。</li>
     * </ul>
     *
     * @return true = 这次右键由我们吃掉
     */
    public static boolean deliver(ServerPlayer meituan, ServerPlayer customer) {
        // Bug 修复 18：只有外卖员能交付（双保险，onUsePlayer 已拦过一遍）
        if (!MeituanRole.isMeituan(meituan)) {
            return false;
        }
        ItemStack box = meituan.getMainHandItem();
        if (!box.is(ModItems.MEITUAN_GOODS)) {
            return false; // 没拿货箱：不管（玩家拿别的物品右键我们不管）
        }
        int orderId = com.mozzarella.item.MeituanGoodsItem.orderIdOf(box);
        Order target = ORDERS.get(orderId);
        if (target == null) {
            // Bug 修复 96：订单已经作废（货箱应当也被清掉了；若还有残留，提示并吃掉这次右键）
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.order_voided.stolen"), true);
            return true;
        }
        if (!target.meituan.equals(meituan.getUUID()) || !target.customer.equals(customer.getUUID())) {
            // Bug 修复 181：与"自拆/对空气拆"统一成同一句提示（原 115/148 的"职业操守/不是此货物"
            // 双文案因右键链路被吞而表现混乱，合并后不再依赖具体走了哪条分支）。
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.goods_right_customer"), true);
            return true;
        }
        if (!target.hasGoods()) {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.not_ready_goods"), true);
            return true;
        }
        // 快捷栏 = 背包 0..8，最左空格优先（裁定 4）
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (customer.getInventory().getItem(i).isEmpty()) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.customer_inventory_full"), true);
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.my_inventory_full"), true);
            return true;
        }
        ItemStack goods = target.goods.copy();
        customer.getInventory().setItem(slot, goods);
        // 【报酬百分比】顾客实付不变，外卖员按配置比例入账（默认 25%）
        int reward = target.paid * MozzarellaConfig.get().meituanRewardPercent / 100;
        SREPlayerShopComponent.KEY.get(meituan).addToBalance(reward);
        // 1.13.2.12：胜利口径改为「完成订单总价」——这里把顾客实付累加进金额账本
        COMPLETED_VALUE.merge(customer.getUUID(), target.paid, Integer::sum);
        int newCount = COMPLETED.merge(customer.getUUID(), 1, Integer::sum);
        // Bug 修复 153：记下该顾客本次交付后达到的完成数的时间（并列最高时取最早达到者）。
        COMPLETED_AT.put(customer.getUUID(), meituan.serverLevel().getGameTime());
        COMPLETED_NAMES.put(customer.getUUID(), customer.getGameProfile().getName());
        pushTopCustomer(meituan.getServer()); // Bug 修复 153：交付后刷新「最佳顾客」HUD
        // 交单：货箱消失（手上的这一件缩 1）
        box.shrink(1);
        // 订单完成 → 顾客的订单机进入冷却（配置 0 = 无冷却）
        setOrderMachineCooldown(customer);
        if (hidesGoods(target)) {
            // 【隐藏货物信息】：只报交给谁、进账多少，不报送的是什么
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.delivered_hidden",
                            customer.getDisplayName(), reward),
                    true);
        } else {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.delivered",
                            customer.getDisplayName(), goods.getHoverName(), reward),
                    true);
        }
        customer.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.received",
                        goods.getHoverName()),
                true);
        ORDERS.remove(target.id);
        clearPenaltyStep(target.id); // 超时递增按订单独立：订单完成 → 丢掉它自己的递增计数
        pruneDeadline(target.meituan); // Bug 修复 117：送完最后一单 → 死线停止走动
        sync(meituan.getServer());
        return true;
    }

    /**
     * Bug 修复 93：<b>非外卖员</b>手持货箱右键玩家 → 把箱内物品给予目标玩家，货箱消失。
     * 货箱内容写在哪就看哪（订单号无所谓）。
     *
     * @return true = 这次右键由我们吃掉
     */
    public static boolean giveGoodsTo(ServerPlayer giver, ServerPlayer receiver) {
        ItemStack box = giver.getMainHandItem();
        if (!box.is(ModItems.MEITUAN_GOODS)) {
            return false;
        }
        ItemStack goods = com.mozzarella.item.MeituanGoodsItem.goodsOf(box, giver.registryAccess());
        if (goods.isEmpty()) {
            giver.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.empty_goods"), true);
            return true;
        }
        if (!receiver.getInventory().add(goods.copy())) {
            giver.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.customer_inventory_full"), true);
            receiver.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.my_inventory_full"), true);
            return true;
        }
        box.shrink(1);
        giver.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.gave_goods",
                        receiver.getDisplayName(), goods.getHoverName()), true);
        receiver.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.received_goods",
                        giver.getDisplayName(), goods.getHoverName()), true);
        return true;
    }

    // ==================== 超时 ====================

    /**
     * 需求：订单完成 / 作废 / 被作废式清理时丢掉它自己的超时递增计数。
     * 计数按<b>订单 id</b> 存（见 {@link #PENALTY_STEPS}），漏清会随订单号累积成泄漏，
     * 故所有 {@code ORDERS.remove(...)} 的地方都要顺手调一次。
     */
    private static void clearPenaltyStep(int orderId) {
        PENALTY_STEPS.remove(orderId);
    }

    public static void tick(MinecraftServer server) {
        List<ServerPlayer> meituans = findMeituans(server);
        // Bug 修复 92：外卖服切换与订单无关，必须在任何早退之前执行（无订单也要能脱下）
        for (ServerPlayer meituan : meituans) {
            tickSuit(meituan);
        }
        // 1.13.2.12：待确认订单的看护同样必须在早退之前——那时 ORDERS 很可能还是空的
        // （meituans 参数不再需要：tickPending 逐笔自查，见其注释）
        tickPending(server);
        // 第 2 项（1.14.0.0）：接单状态下外卖员获得「速度 II」。
        // 每 tick 只刷新 2 秒时长：订单结束后不再刷新、自然过期，不会与其它来源的速度效果打架
        // （ambient=true + visible=false：不冒粒子，只在状态栏留图标）。
        for (ServerPlayer meituan : meituans) {
            if (hasActiveOrdersOf(meituan.getUUID())) {
                meituan.addEffect(new MobEffectInstance(
                        MobEffects.MOVEMENT_SPEED, 40, 1, true, false, true));
            }
        }
        if (ORDERS.isEmpty()) {
            lastPenaltyGameTime = Long.MIN_VALUE;
            return;
        }
        if (meituans.isEmpty()) {
            // 外卖员全死了 / 被变换走 / 下线：订单全部作废（默认不退款）
            cancelAll(server, "meituan_gone");
            return;
        }
        // Bug 修复 19：商店货的「货物」箱被偷（数量对不上）→ 该外卖员最老一笔商店货订单作废
        // 1.13.2.24：从"每 tick"降到"每秒一次"——它要扫每个外卖员的 41 格背包（每格还要读一次
        // 货箱 NBT），而判定只看"货箱还在不在身上"，晚一秒发现不影响结果。
        if (server.getTickCount() % 20 == 0) {
            checkStolenGoods(meituans);
        }
        // Bug 修复 29：超时扣钱按外卖员分账——只扣"自己名下订单超时"的外卖员
        ServerLevel level = meituans.get(0).serverLevel();
        long gt = level.getGameTime();
        // Bug 修复 100：刚超时那一刻只提示 1 次（扣钱继续，静默）
        for (Order o : ORDERS.values()) {
            if (o.isOverdue(gt) && NOTIFIED_OVERDUE.add(o.id)) {
                ServerPlayer m = server.getPlayerList().getPlayer(o.meituan);
                if (m != null) {
                    m.displayClientMessage(
                            Component.translatable("message.mozzarella.meituan.overtime_start"), true);
                }
            }
        }
        boolean anyOverdue = false;
        for (Order o : ORDERS.values()) {
            if (o.isOverdue(gt)) {
                anyOverdue = true;
                break;
            }
        }
        if (!anyOverdue) {
            lastPenaltyGameTime = Long.MIN_VALUE;
            // 全场都没有超时订单了 → 递增计数归零，下次超时从基础值起算
            // （计数按订单 id 存，这里一并清掉；订单作废路径另有 clearPenaltyStep）
            PENALTY_STEPS.clear();
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (cfg.meituanOvertimePenaltyCoins <= 0) {
            return;
        }
        if (lastPenaltyGameTime == Long.MIN_VALUE || gt - lastPenaltyGameTime >= 20) {
            lastPenaltyGameTime = gt;
            for (ServerPlayer meituan : meituans) {
                // 需求：先收集该外卖员「当下超时」的订单——<b>每一笔各自持有自己的递增
                // 计数</b>（PENALTY_STEPS 按订单 id 记），下面逐笔算出"这笔订单当前每秒该扣多少"。
                List<Order> overdue = new ArrayList<>();
                for (Order o : ORDERS.values()) {
                    if (o.meituan.equals(meituan.getUUID()) && o.isOverdue(gt)) {
                        overdue.add(o);
                    }
                }
                if (overdue.isEmpty()) {
                    continue; // 他名下没有超时单 → 无需扣款（各订单的计数只在自己完成/作废时清理）
                }
                SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(meituan);
                if (shop.balance <= 0) {
                    killByOvertime(meituan);
                    continue;
                }
                // 【超时扣款递增】每笔订单的"当前每秒扣款额" =
                //   meituanOvertimePenaltyCoins + meituanOvertimePenaltyEscalation × 该单自己的已扣次数。
                // 默认（基础 1 / 递增 1）→ 单笔订单连续超时时按 1、2、3、4、5… 递增；<b>另一笔订单
                // 完全不受影响</b>，它自己从 1 起算（需求：各订单完全独立）。
                int sum = 0;
                int max = 0;
                for (Order o : overdue) {
                    int steps = PENALTY_STEPS.getOrDefault(o.id, 0);
                    int amount = cfg.meituanOvertimePenaltyCoins
                            + cfg.meituanOvertimePenaltyEscalation * steps;
                    PENALTY_STEPS.put(o.id, steps + 1);
                    sum += amount;
                    max = Math.max(max, amount);
                }
                // meituanOvertimePenaltyStacks 开 → 每秒扣「各超时订单当前额」之<b>和</b>；
                // 关（默认）→ 取其中<b>最大值</b>（多单同时超时也只扣一份，且结果与遍历顺序无关——
                // 旧实现"谁的计数先被读到谁影响结果"的隐患一并消除）。
                int want = cfg.meituanOvertimePenaltyStacks ? sum : max;
                int penalty = Math.min(want, shop.balance);
                shop.addToBalance(-penalty);
                if (shop.balance <= 0) {
                    killByOvertime(meituan);
                }
            }
        }
    }

    /**
     * Bug 修复 93/19：货箱与订单一一绑定——名下<b>已备好货</b>（商店货下单即备货、取货单取到货）
     * 的订单，其货箱不在自己背包里 = 被偷，作废<b>对应的那一笔</b>并告知顾客。
     * 不再按"货箱总数 < 商店货订单数"猜是哪笔（旧 checkStolenGoods 只数箱子）。
     */
    private static void checkStolenGoods(List<ServerPlayer> meituans) {
        for (ServerPlayer meituan : meituans) {
            // 名下已备好货的订单 → 背包里应有对应 orderId 的货箱
            java.util.Set<Integer> boxesInInv = new java.util.HashSet<>();
            for (int i = 0; i < meituan.getInventory().getContainerSize(); i++) {
                int id = com.mozzarella.item.MeituanGoodsItem.orderIdOf(
                        meituan.getInventory().getItem(i));
                if (id >= 0) {
                    boxesInInv.add(id);
                }
            }
            for (Order o : new ArrayList<>(ORDERS.values())) {
                if (!o.meituan.equals(meituan.getUUID()) || !o.hasGoods()) {
                    continue;
                }
                if (boxesInInv.contains(o.id)) {
                    continue;
                }
                // 1.13.0.10 诊断：stolen 误判现场还原——作废瞬间记录订单与背包全量货箱，
                // 用于定位"货箱明明在身上却被判被窃"的真实成因（含货箱是否丢失 orderId NBT、
                // 是否在盔甲/副手槽等扫描死角、或订单货与货箱 orderId 对不上等）。
                // 1.13.2.24：整段降到 debug 且仅在开启时才算——原来无条件拼整份背包字符串，
                // 是 tick 路径上白白花掉的分配。
                if (meituan.getServer() != null
                        && com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
                    StringBuilder invDump = new StringBuilder();
                    var inv = meituan.getInventory();
                    for (int i = 0; i < inv.getContainerSize(); i++) {
                        var st = inv.getItem(i);
                        if (st.isEmpty()) {
                            continue;
                        }
                        invDump.append('[').append(i).append(']')
                                .append(st.getHoverName().getString()).append('x').append(st.getCount())
                                .append("(oid=").append(
                                        com.mozzarella.item.MeituanGoodsItem.orderIdOf(st)).append(')');
                    }
                    com.mozzarella.MozzarellaMod.LOGGER.debug(
                            "[MeituanStolenDBG] 判定货物被窃: 外卖员={}, 订单id={}, 种类={}, 顾客={}, "
                                    + "背包货箱集合={}, 背包全量={}",
                            meituan.getScoreboardName(), o.id, o.kind, o.customer, boxesInInv, invDump);
                }
                ORDERS.remove(o.id);
                NOTIFIED_OVERDUE.remove(o.id);
                clearPenaltyStep(o.id); // 超时递增按订单独立：作废 → 清掉该订单的递增计数
                notifyVoided(o, meituan.getServer(), "stolen");
                refund(o, meituan.getServer());
                pruneDeadline(meituan.getUUID()); // Bug 修复 117：作废后名下无单 → 死线停止
            }
            if (meituan.getServer() != null) {
                sync(meituan.getServer());
            }
        }
    }

    // ==================== 外卖员服装（Bug 修复 35） ====================

    /** 配送中穿全套黄色染色皮革盔甲「外卖员服装」，配送结束脱下并还原原盔甲。 */
    private static final java.util.Map<UUID, net.minecraft.world.item.ItemStack[]> SUIT_SAVED_ARMOR =
            new java.util.HashMap<>();

    /**
     * 外卖员穿/脱「外卖员服装」。
     *
     * <p>1.14.0.0-alpha.25 第 89 项：穿戴条件从"<b>是否在配送订单</b>"改成"<b>是否还具备职业操守</b>"——
     * 保有职业操守就一直穿着（不管手头有没有订单），拒单失去操守后脱下并还原原盔甲。</p>
     */
    private static void tickSuit(ServerPlayer meituan) {
        boolean wearingSuit = !hasLostIntegrity(meituan.getUUID());
        UUID id = meituan.getUUID();
        if (wearingSuit && !SUIT_SAVED_ARMOR.containsKey(id)) {
            // Bug 修复 133：只穿有材质的<b>上半套</b>（头盔 + 胸甲，meituan_layer_1.png），
            // 裤/鞋没有对应材质——1.21.1 的 HumanoidArmorLayer 按槽位取 layer_2/其它，裤/鞋
            // 没有专属纹理时显示异常，用户裁定不再全套硬穿，只穿会正常显示的上半套。
            net.minecraft.world.item.ItemStack[] saved = new net.minecraft.world.item.ItemStack[4];
            var armor = meituan.getInventory().armor;
            for (int i = 2; i < 4; i++) {
                saved[i] = armor.get(i).copy();
            }
            SUIT_SAVED_ARMOR.put(id, saved);
            net.minecraft.world.item.ItemStack helmet = dyedLeather(net.minecraft.world.item.Items.LEATHER_HELMET);
            net.minecraft.world.item.ItemStack chest = dyedLeather(net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
            // Bug 修复 123：custom_name 组件默认渲染成斜体，外卖服名字关掉斜体
            net.minecraft.network.chat.Component suitName =
                    net.minecraft.network.chat.Component.translatable("item.mozzarella.meituan.suit")
                            .withStyle(s -> s.withItalic(false));
            helmet.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, suitName);
            chest.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, suitName);
            armor.set(3, helmet);
            armor.set(2, chest);
            // legs/boots（0/1）保留玩家原盔甲：无对应外卖服材质，不替换。
        } else if (!wearingSuit && SUIT_SAVED_ARMOR.containsKey(id)) {
            net.minecraft.world.item.ItemStack[] saved = SUIT_SAVED_ARMOR.remove(id);
            var armor = meituan.getInventory().armor;
            for (int i = 2; i < 4; i++) {
                if (i < saved.length && saved[i] != null) {
                    armor.set(i, saved[i]);
                }
            }
        }
    }

    private static net.minecraft.world.item.ItemStack dyedLeather(net.minecraft.world.item.Item item) {
        net.minecraft.world.item.ItemStack stack = new net.minecraft.world.item.ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
                new net.minecraft.world.item.component.DyedItemColor(0xE1E347, false));
        // 外卖服贴图标记（1.21.1 无 EquipmentAsset，客户端 MeituanSuitArmorMixin 按此标记
        // 把皮革盔甲渲染换成外卖服纹理）
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.putBoolean("meituan_suit", true);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
        return stack;
    }

    /** 外卖员死亡 / 被卸下职业：脱下并还原服装。 */
    public static void removeSuit(ServerPlayer meituan) {
        net.minecraft.world.item.ItemStack[] saved = SUIT_SAVED_ARMOR.remove(meituan.getUUID());
        if (saved == null) {
            return;
        }
        var armor = meituan.getInventory().armor;
        // Bug 修复 166：saved 只存过被替换的头盔/胸甲（2..3，Bug 修复 133 起），0/1 可能为
        // null——NonNullList.set 拒绝 null，全量 set 会 NPE 崩服（外卖员配送中死亡路径）。
        // 与 tickSuit 脱下分支同口径：只还原「确实存过且非空」的槽位。
        for (int i = 0; i < 4; i++) {
            if (i < saved.length && saved[i] != null) {
                armor.set(i, saved[i]);
            }
        }
    }

    private static void killByOvertime(ServerPlayer meituan) {
        // Bug 修复 111 + 150：先作废订单再处死——
        // ① forceKillPlayer 会同步触发 OnPlayerDeath → MeituanDelivery 按 reason 作废订单；
        //    若先杀后作废，顾客看到的是"外卖员离世"而非"配送超时"（reason=timeout 送不达）；
        // ② 身上还有进行中订单时处死，会先撞上配送免伤（AfterShield* 分支按"有单"拦致死并播
        //    破盾音效「职业操守」）——超时死亡不该有这个音效（150 反馈）。先清单让 shouldBlock
        //    判 false，forceKill 干净落地。
        // Bug 182：作废订单时<b>跳过清货箱</b>（第 4 个参数 false）——宿主 forceKillPlayer
        //    先 spawnBodyEntity（把存活背包复制进尸体）再触发 OnPlayerDeath；若这里先把货箱
        //    从存活背包清掉，尸体复制时自然没有货箱（"带货物外卖员死亡后尸体没货"的根因）。
        //    订单作废/退款/死线清理/空快照推送照旧，reason=timeout 语义不变。
        cancelMeituanOrders(meituan, meituan.getServer(), "timeout", false);
        // Bug 修复 26：超时死亡要留尸体
        com.mozzarella.util.KillSettlement.request(meituan, true, null, OVERTIME_DEATH, true, outcome -> {
            // SRE 4.5 defers corpse creation. Only clear the living inventory after its copy exists.
            if (outcome.confirmed()) {
                removeOrphanGoodsBoxes(meituan);
                meituan.displayClientMessage(Component.translatable("message.mozzarella.meituan.overtime_death"), true);
            }
        });
    }

    /**
     * Bug 182：清掉玩家背包里"订单号已不在账本上"的孤儿货箱。超时死亡在 forceKill 之后调用——
     * 订单已提前作废、账本里没有它们的号了，尸体已经复制完毕不受影响，删的只是活体残留。
     */
    private static void removeOrphanGoodsBoxes(ServerPlayer meituan) {
        if (meituan == null || meituan.isRemoved()) {
            return;
        }
        var inventory = meituan.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            int orderId = com.mozzarella.item.MeituanGoodsItem.orderIdOf(stack);
            if (orderId >= 0 && !ORDERS.containsKey(orderId)) {
                stack.shrink(1);
                i--; // 同一格可能还有同号货箱（不叠堆的话 shrink 后即空，多扫一格无妨）
            }
        }
    }

    // ==================== 作废 / 退款 ====================

    /** 取消该顾客全部订单，按配置退实付的百分比（裁定 3：默认 0 = 不退款）。 */
    public static void cancelCustomerOrders(UUID customer, MinecraftServer server) {
        List<Order> mine = new ArrayList<>();
        for (Order o : ORDERS.values()) {
            if (o.customer.equals(customer)) {
                mine.add(o);
            }
        }
        for (Order o : mine) {
            ORDERS.remove(o.id);
            NOTIFIED_OVERDUE.remove(o.id);
            clearPenaltyStep(o.id); // 超时递增按订单独立：作废 → 清掉该订单的递增计数
            notifyVoided(o, server, "customer_death");
            refund(o, server);
            // Bug 修复 96：顾客死亡作废订单 → 外卖员背包里对应货箱一并消失
            removeGoodsBoxByOrder(o, server);
            // Bug 修复 117：若外卖员因此名下无单 → 死线停止走动
            pruneDeadline(o.meituan);
        }
        if (!mine.isEmpty() && server != null) {
            if (MozzarellaConfig.get().meituanVoidOrderCooldown) {
                ServerPlayer p = server.getPlayerList().getPlayer(customer);
                if (p != null) {
                    setOrderMachineCooldown(p);
                }
            }
            sync(server);
        }
    }

    /** 作废指定外卖员名下全部订单（该外卖员死亡/卸职），提示原因默认为外卖员离世。 */
    public static void cancelMeituanOrders(ServerPlayer meituan, MinecraftServer server) {
        cancelMeituanOrders(meituan, server, "meituan_death", true);
    }

    /** Bug 修复 95：作废指定外卖员名下全部订单（该外卖员死亡/卸职），不牵连其他外卖员。 */
    public static void cancelMeituanOrders(ServerPlayer meituan, MinecraftServer server, String reason) {
        cancelMeituanOrders(meituan, server, reason, true);
    }

    /**
     * Bug 182：作废指定外卖员名下全部订单（该外卖员死亡/卸职），不牵连其他外卖员。
     *
     * @param removeGoodsBoxes 是否连同背包里对应订单号的货箱一起清。默认 true（死亡善后 /
     *                         卸职 / 互换交出都清，Bug 96）；超时处死的<b>先行作废</b>传 false——
     *                         货箱得留在身上才能被 forceKill 复制进尸体（Bug 182），
     *                         尸体复制完成后再由 killByOvertime 里的孤儿清扫兜底。
     */
    public static void cancelMeituanOrders(ServerPlayer meituan, MinecraftServer server, String reason,
            boolean removeGoodsBoxes) {
        List<Order> mine = new ArrayList<>();
        for (Order o : ORDERS.values()) {
            if (o.meituan.equals(meituan.getUUID())) {
                mine.add(o);
            }
        }
        for (Order o : mine) {
            ORDERS.remove(o.id);
            NOTIFIED_OVERDUE.remove(o.id);
            clearPenaltyStep(o.id); // 超时递增按订单独立：作废 → 清掉该订单的递增计数
            notifyVoided(o, server, reason);
            refund(o, server);
        }
        // Bug 修复 117：该外卖员订单作废完 → 死线条目移除，新外卖员/下次接单不会继承过期死线
        pruneDeadline(meituan.getUUID());
        if (server != null) {
            if (!mine.isEmpty()) {
                // Bug 修复 96：作废后外卖员背包里对应订单号的货箱一并消失（一一对应，不数个数）
                if (removeGoodsBoxes) {
                    for (Order o : mine) {
                        removeGoodsBox(meituan, o.id);
                    }
                }
                if (MozzarellaConfig.get().meituanVoidOrderCooldown) {
                    for (Order o : mine) {
                        ServerPlayer p = server.getPlayerList().getPlayer(o.customer);
                        if (p != null) {
                            setOrderMachineCooldown(p);
                        }
                    }
                }
            }
            // Bug 修复 149/151：作废后把（空）快照直接送达当事人本人——他此刻可能已是
            // spectator（死亡）或已被换职成非外卖员（卸职/互换交出），sync(server) 只发给
            // 在任外卖员，覆盖不到他；不推的话客户端会永久残留作废前的旧订单（复活/换回后
            // HUD 与透视轮廓照旧显示，正是 149/151 的报告现象）。无单卸职也照发：一条小空包
            // 把客户端状态校正为"没单"，事件低频可接受。
            pushOrdersTo(meituan);
            sync(server); // 其余在任外卖员（如有）照常刷新
        }
    }

    /** 从外卖员背包里移除指定订单号的那只货箱（找到第一只就缩 1）。 */
    private static void removeGoodsBox(ServerPlayer meituan, int orderId) {
        for (int i = 0; i < meituan.getInventory().getContainerSize(); i++) {
            ItemStack stack = meituan.getInventory().getItem(i);
            if (com.mozzarella.item.MeituanGoodsItem.orderIdOf(stack) == orderId) {
                stack.shrink(1);
                return;
            }
        }
    }

    /** 按订单找其外卖员，从背包里清掉该订单号的货箱（Bug 修复 96）。 */
    private static void removeGoodsBoxByOrder(Order o, MinecraftServer server) {
        if (server == null) {
            return;
        }
        ServerPlayer meituan = server.getPlayerList().getPlayer(o.meituan);
        if (meituan != null) {
            removeGoodsBox(meituan, o.id);
        }
    }

    /**
     * 作废<b>全部</b>待表态请求：逐笔按 {@code meituanRefundPercent} 退款、关掉外卖员的接单界面、
     * 最后清空 {@link #PENDING}。对局结束（{@link #cancelAll}）与新一局开局（{@link #reset}）共用
     * 这<b>同一条</b>路径，避免两份实现各走各的、日后走样。
     *
     * <p><b>为什么 reset 也必须退款</b>：正常局末已由 {@link #cancelAll} 作废并退款，但上一局若
     * <b>没有触发 {@code OnGameEnd}</b> 就直接开了新局（换图 / 重载 / 指令开局一类路径），旧
     * reset 只关窗、只清表——那笔在 {@link #placeOrder} 里下单时就已扣掉的实付既不退款也不成单，
     * 顾客的钱凭空蒸发。请求作废与订单作废必须是同一套退款口径。</p>
     *
     * <p><b>顺序</b>：退款与关窗都跑在 {@code PENDING.clear()} <b>之前</b>（旧 reset 是先 clear
     * 再遍历，表已空 → 循环体一次都不执行，界面关不掉、钱也不退）。顺序固定在本方法内部一处，
     * 调用方不必再关心。</p>
     *
     * @param reason 作废原因，仅用于日志留痕——请求阶段的作废提示没有对应翻译键（订单作废走
     *               {@code message.mozzarella.meituan.order_voided.*}），故不发给顾客
     */
    private static void voidPendingRequests(MinecraftServer server, String reason) {
        if (PENDING.isEmpty()) {
            return;
        }
        int count = PENDING.size();
        for (PendingRequest p : new ArrayList<>(PENDING.values())) {
            // 关窗：界面纯属客户端状态，服务端不推就会一直挂在屏幕上（点「接单 / 拒单」只会走到
            // "找不到该请求"的分支，白挡着操作）。
            closeOrderRequest(server == null ? null : server.getPlayerList().getPlayer(p.meituan()));
            // 钱在下单时已扣（见 placeOrder），作废而不退即凭空蒸发
            refundPendingRequest(server, p);
        }
        PENDING.clear();
        MozzarellaMod.LOGGER.info("[Meituan] 作废 {} 笔待表态订单请求（原因={}，退款比例={}%）",
                count, reason, MozzarellaConfig.get().meituanRefundPercent);
    }

    /** 取消全部订单 + 全部待表态请求（对局结束 / 外卖员不在场）。 */
    public static void cancelAll(MinecraftServer server, String reason) {
        // 【为什么必须把 PENDING 一并作废并重置】对局结束不会停 ServerTick，而结算通常也不杀玩家
        // ——局末这 30 秒里顾客与外卖员往往都还活着，tickPending 的"超时自动接单"于是照旧触发：
        // 它走 acceptPending → createOrder 真的成单、真的把货箱（<货物>）塞进外卖员背包。
        // 可下一局 reset() 只清 ORDERS，<b>不清玩家背包里的货箱</b> → 那件货物永久留在背包里：
        // 账本上没有这笔单，交付 / 作废 / 回收哪条路径都不会再认它，成为跨局残留的死物。
        // 故此处口径与 reset() 对齐，并交给 voidPendingRequests 一次做完：请求作废 + 逐笔退款
        // （钱在下单时已扣，不退即凭空蒸发）+ 推 active=false 关掉外卖员的接单界面。
        java.util.Set<UUID> affected = new java.util.HashSet<>();
        java.util.Set<UUID> affectedMeituans = new java.util.HashSet<>();
        // 1.13.2.25：这一段里任何一步抛异常都会让下面的清表整体跳过——订单、超时递增计数（罚金）
        // 与死线就留在账本里跨局了。所以包一层：出错只记日志，账本照清。
        try {
            voidPendingRequests(server, reason);
            for (Order o : ORDERS.values()) {
                affected.add(o.customer);
                affectedMeituans.add(o.meituan);
                NOTIFIED_OVERDUE.remove(o.id);
                notifyVoided(o, server, reason);
                refund(o, server);
                // Bug 修复 96：对局结束作废订单 → 外卖员背包里对应货箱一并消失
                removeGoodsBoxByOrder(o, server);
            }
        } catch (Exception ex) {
            MozzarellaMod.LOGGER.error("[外卖员] 作废订单时出错（继续清账）", ex);
        }
        ORDERS.clear();
        MEITUAN_DEADLINES.clear(); // Bug 修复 117：全部作废 → 所有外卖员死线清空
        PENALTY_STEPS.clear();     // 超时递增按订单独立：全部作废 → 各订单的递增计数一并清空
        lastPenaltyGameTime = Long.MIN_VALUE;
        if (server != null) {
            if (MozzarellaConfig.get().meituanVoidOrderCooldown) {
                for (UUID uuid : affected) {
                    ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                    if (p != null) {
                        setOrderMachineCooldown(p);
                    }
                }
            }
            // Bug 修复 149/151：全量作废同样要直达<b>每个涉事外卖员本人</b>——死掉/离场的
            // 外卖员不在 findMeituans 里，sync(server) 覆盖不到（详见 pushOrdersTo 注释）。
            for (UUID uuid : affectedMeituans) {
                ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                if (p != null) {
                    pushOrdersTo(p);
                }
            }
            sync(server);
        }
    }

    /** Bug 修复 25/101：订单作废时告知顾客（快捷栏标题提示，带原因）。 */
    private static void notifyVoided(Order o, MinecraftServer server, String reason) {
        if (server == null) {
            return;
        }
        ServerPlayer customer = server.getPlayerList().getPlayer(o.customer);
        if (customer != null) {
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.order_voided." + reason), true);
        }
    }

    private static void refund(Order o, MinecraftServer server) {
        int percent = MozzarellaConfig.get().meituanRefundPercent;
        if (percent <= 0 || o.paid <= 0 || server == null) {
            return;
        }
        int refund = o.paid * percent / 100;
        if (refund <= 0) {
            return;
        }
        ServerPlayer customer = server.getPlayerList().getPlayer(o.customer);
        if (customer != null) {
            SREPlayerShopComponent.KEY.get(customer).addToBalance(refund);
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.refund", refund), true);
        }
    }

    // ==================== 同步 ====================

    /** 把当前订单推给<b>各自名下</b>的外卖员（Bug 修复 29：只显示自己的单；外卖员不在线则跳过）。 */
    public static void sync(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer meituan : findMeituans(server)) {
            pushOrdersTo(meituan);
        }
    }

    /**
     * Bug 修复 149/151：把某玩家名下当前订单（通常为空）整份推给他本人，<b>不要求他存活、
     * 当前仍是外卖员</b>。
     *
     * <p>作废订单（死亡 / 卸职 / 互换交出）的当事人此刻要么已被宿主转成 spectator、要么已
     * 被换职成非外卖员——{@link #sync} 只发给 {@link #findMeituans}（存活 + 在任外卖员），
     * 覆盖不到他。不推的话客户端订单列表与透视轮廓会<b>永久残留作废前的旧快照</b>（复活 /
     * 换回后也没有任何重推来纠正），这就是 149"复活后订单还在"与 151"换回后仍有订单文本
     * 但超时不扣钱"的共同根因。</p>
     */
    public static void pushOrdersTo(ServerPlayer p) {
        if (p == null || p.connection == null || p.isRemoved()) {
            return; // 掉线/已移除：跳过（重进由开局 reset/sync 兜底）
        }
        long gt = p.serverLevel().getGameTime();
        List<MeituanOrdersSyncPayload.Entry> entries = new ArrayList<>();
        for (Order o : ORDERS.values()) {
            if (!o.meituan.equals(p.getUUID())) {
                continue;
            }
            entries.add(entryOf(o, p.serverLevel().getServer(), gt));
        }
        ServerPlayNetworking.send(p, new MeituanOrdersSyncPayload(entries));
    }

    /**
     * 这笔订单的货物信息是否对外卖员隐藏：配置 {@code meituanHideGoodsInfo} 开启 + <b>普通订单</b>
     * （{@code Kind.SHOP}，下单机直接买好的货）。取货订单（食物 / 饮料）始终可见——外卖员本来就得
     * 知道去托盘取什么，取到货也照旧提示「已取货：X」。
     */
    private static boolean hidesGoods(Order o) {
        return MozzarellaConfig.get().meituanHideGoodsInfo && o.kind == Kind.SHOP;
    }

    /** 单条订单 → 同步条目（顾客名仅在 {@code meituanKnowCustomer} 时携带；货物见 {@link #hidesGoods}）。 */
    private static MeituanOrdersSyncPayload.Entry entryOf(Order o, MinecraftServer server, long gt) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        String name = "";
        if (cfg.meituanKnowCustomer && server != null) {
            ServerPlayer customer = server.getPlayerList().getPlayer(o.customer);
            if (customer != null) {
                name = customer.getGameProfile().getName();
            }
        }
        // 【隐藏货物信息】：连货物栈都不下发（客户端是真的无从得知），只带一个标记
        boolean hideGoods = hidesGoods(o);
        return new MeituanOrdersSyncPayload.Entry(o.customer, name, (byte) o.kind.ordinal(),
                o.hasGoods() && !hideGoods ? o.goods.copy() : ItemStack.EMPTY,
                o.remainingSeconds(gt), o.hasGoods(), hideGoods);
    }

    /**
     * Bug 修复 110重：订单在提示里的显示名——FOOD/DRINK 的图标只是苹果/香槟占位，
     * 不能把图标名念给玩家听，订单机 UI 早已按 kind 处理，这里补上。
     */
    private static Component orderDisplayName(Offer offer) {
        return switch (offer.kind()) {
            case FOOD -> Component.translatable("item.mozzarella.meituan.food");
            case DRINK -> Component.translatable("item.mozzarella.meituan.drink");
            case SHOP -> offer.icon().getHoverName();
        };
    }

    /** 完成订单总价最高的顾客（并列取最早达到者，与胜利判定同一口径）；无人完成过返回 null。 */
    private static UUID topCustomerUuid() {
        return topCustomerUuid(null);
    }

    /**
     * 第 186 项（用户 10/1）：<b>按外卖员算</b>的最佳顾客。
     *
     * <p>拉黑是"这名外卖员被某阵容击杀过、此后不接那阵容的单"，是**各外卖员独立**的；
     * 那么"最佳顾客"也该按人算——他拉黑过的阵容里的顾客不参与<b>他自己</b>的最佳顾客评选，
     * 别的外卖员照旧看得见那位顾客。{@code forMeituan == null} 时按全局口径（胜利判定用这个）。</p>
     */
    private static UUID topCustomerUuid(ServerPlayer forMeituan) {
        Set<String> banned = forMeituan == null ? null : BANNED_FACTIONS.get(forMeituan.getUUID());
        // 第 213 项（用户 10/1）：拉黑是按**顾客**判的，而顾客可能已经离线/死亡——
        // 用 SREGameWorldComponent#getRole(UUID) 直接按 UUID 取职业（不依赖实体在线），
        // 这样"被拉黑阵容的顾客"在任何时候都进不了评选；若因此没有别人可顺延，就是"无最佳顾客"。
        io.wifi.starrailexpress.cca.SREGameWorldComponent game = forMeituan == null ? null
                : io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(forMeituan.level());
        UUID top = null;
        int best = 0;
        for (Map.Entry<UUID, Integer> e : COMPLETED_VALUE.entrySet()) {
            if (banned != null && !banned.isEmpty() && e.getKey() != null
                    && banned.contains(factionKeyOf(game, e.getKey()))) {
                continue;
            }
            if (e.getValue() > best) {
                best = e.getValue();
                top = e.getKey();
            }
        }
        if (top == null) {
            return null;
        }
        long bestAt = COMPLETED_AT.getOrDefault(top, Long.MAX_VALUE);
        for (Map.Entry<UUID, Integer> e : COMPLETED_VALUE.entrySet()) {
            if (e.getValue() != best || e.getKey() == null) {
                continue;
            }
            if (banned != null && !banned.isEmpty()
                    && banned.contains(factionKeyOf(game, e.getKey()))) {
                continue;
            }
            long at = COMPLETED_AT.getOrDefault(e.getKey(), Long.MAX_VALUE);
            if (at < bestAt) {
                bestAt = at;
                top = e.getKey();
            }
        }
        return top;
    }

    /**
     * 这一单是否可以交给外卖员拒（需求 5）：门槛 &gt; 0，且「最佳顾客」的完成总价已达门槛，
     * 且下单者<b>不是</b>那位最佳顾客。门槛设 0 = 关闭拒单。
     */
    private static boolean rejectsAllowed(ServerPlayer customer) {
        return rejectsAllowed(customer, null);
    }

    /** 第 186 项：带外卖员的版本——"最佳顾客"按这名外卖员自己的拉黑名单算。 */
    private static boolean rejectsAllowed(ServerPlayer customer, ServerPlayer forMeituan) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (cfg.meituanRejectOrderMinAmount <= 0) {
            return false;
        }
        UUID best = topCustomerUuid(forMeituan);
        if (best == null || best.equals(customer.getUUID())) {
            return false;
        }
        return COMPLETED_VALUE.getOrDefault(best, 0) >= cfg.meituanRejectOrderMinAmount;
    }

    /**
     * 该外卖员手上等待表态的订单请求；没有则 null。同一外卖员同时挂着多笔时返回<b>最新推送</b>的那笔。
     *
     * <p><b>谁还在用它</b>：① 右键空气那条备选路径（{@code MeituanDelivery#onUseItem}）手上没有
     * 界面状态、指不出具体一笔，只能按"界面上写着哪笔就接哪笔"认账——而界面显示的永远是最新推给
     * 他的那笔；② {@link #refreshOrderRequest} 用它挑"该把哪笔重新推上界面"。</p>
     *
     * <p><b>界面按钮那条正路不再靠本方法</b>：回包（{@code MeituanOrderDecisionPayload}）现在带
     * 界面显示那笔的顾客 UUID，服务端按标识定位请求（见 {@link #pendingRequestOf}），不再依赖
     * "界面显示的最新一笔 = 本方法返回的那笔"这个不变式——一旦给同一外卖员重推旧请求，那个不变式
     * 就会破，认账口径与屏幕上写的内容错位。</p>
     *
     * <p>多笔只可能来自<b>不同顾客</b>——同一顾客再下一单会被 {@link #placeOrder} 里的
     * "已有待表态请求即不予受理"守卫挡着（PENDING 又按顾客 UUID 为键，一笔一顾客）。</p>
     *
     * <p>超时自动接单<b>不再</b>靠本方法挑"最早那笔"，改由 {@link #tickPending} 逐笔按各自的
     * {@code sinceGameTime} 独立判断、并指定具体请求（见 {@link #acceptPending(ServerPlayer, PendingRequest)}）。</p>
     */
    public static PendingRequest pendingFor(UUID meituan) {
        PendingRequest latest = null;
        for (PendingRequest p : PENDING.values()) {
            if (p.meituan().equals(meituan)) {
                latest = p; // 不提前 return：PENDING 按插入顺序遍历，最后命中的即最新那笔
            }
        }
        return latest;
    }

    /**
     * 按<b>顾客 UUID</b>（请求的唯一标识）取该外卖员名下对应的那笔待表态请求；不存在则 null。
     *
     * <p><b>为什么需要它</b>：接单界面的回包带的是"界面上显示那笔"的顾客 UUID，服务端据此认账
     * ——界面显示哪笔就处理哪笔，不再依赖"界面显示的最新一笔 = {@link #pendingFor} 返回的那笔"。
     * 顺带做一次<b>归属校验</b>：包可能被直接伪造，别人名下的请求不能被这名外卖员接/拒。</p>
     */
    public static PendingRequest pendingRequestOf(UUID meituan, UUID customer) {
        if (meituan == null || customer == null) {
            return null;
        }
        PendingRequest p = PENDING.get(customer);
        return p != null && p.meituan().equals(meituan) ? p : null;
    }

    /** 该外卖员此刻能否收包（掉线 / 已移除则不能；重连后由新的请求或右键备选路径兜底）。 */
    private static boolean canSendTo(ServerPlayer meituan) {
        return meituan != null && meituan.connection != null && !meituan.isRemoved();
    }

    /**
     * 通知外卖员收起那套"一笔一笔弹出来的请求界面"（{@code active=false}）。
     *
     * <p>第 136 项起，新订单<b>不再自动弹窗</b>（改成玩家手持【接单机】右键自己开），所以这里
     * 通常已经无事可做；留着它是为了兜住"升级前就已经弹在屏幕上的那种局面"。</p>
     */
    private static void closeOrderRequest(ServerPlayer meituan) {
        if (!canSendTo(meituan)) {
            return;
        }
        ServerPlayNetworking.send(meituan, new MeituanOrderRequestPayload(
                MeituanOrderRequestPayload.NO_REQUEST, "", 0, (byte) 0, false));
    }

    /**
     * 一笔请求结束后的界面收尾：该外卖员<b>还有</b>别的待表态请求 → 把剩余那笔
     * （{@link #pendingFor} 的最新一笔）重新推上界面；一笔都不剩 → 推 {@code active=false} 关窗。
     *
     * <p><b>为什么不能像旧实现那样无条件关窗</b>：同一外卖员可能同时挂着多笔请求（不同顾客）。
     * 旧实现在接/拒之后无条件推 {@code active=false}，于是"接掉一笔"顺手把另一笔还活着的请求的
     * 界面一起关掉了——那笔请求仍在 PENDING 里等 30 秒超时自动接单，外卖员却只剩"右键空气接单"
     * 这条不显眼的备选路径，屏幕上什么都没有（用户报告：接单后另一笔的请求界面消失）。</p>
     *
     * <p>界面究竟对应哪笔由包里的顾客 UUID 决定，故重推一笔<b>更旧</b>的剩余请求也不会让按钮
     * 接错单（见 {@link #pushOrderRequest}）。</p>
     */
    public static void refreshOrderRequest(ServerPlayer meituan) {
        // 第 136 项：接单界面不再自动弹出（也不再自动关闭）——一笔请求结束时只把
        // 【接单机】窗口"开着的话顺手刷新一下"（open=false，客户端不会主动弹窗）。
        sendOrderBoard(meituan, false);
    }

    // ==================== 【接单机】窗口（第 136 项） ====================

    /** 手持【接单机】右键：把"待接取"整份推给本人并让他开窗。 */
    public static void openOrderBoard(ServerPlayer meituan) {
        sendOrderBoard(meituan, true);
    }

    /**
     * 推一份【接单机】窗口的内容。
     *
     * @param open true = 让客户端开窗（玩家刚右键）；false = 只在窗口已经开着时刷新
     */
    private static void sendOrderBoard(ServerPlayer meituan, boolean open) {
        if (!canSendTo(meituan)) {
            return;
        }
        long now = meituan.level().getGameTime();
        java.util.List<MeituanOrderBoardPayload.Entry> entries = new java.util.ArrayList<>();
        for (PendingRequest p : PENDING.values()) {
            if (!p.meituan().equals(meituan.getUUID())) {
                continue;
            }
            ServerPlayer customer = meituan.getServer() == null ? null
                    : meituan.getServer().getPlayerList().getPlayer(p.customer());
            // 顾客名与保密发货（meituanKnowCustomer）同一口径：关着就是空串 = 匿名
            String name = MozzarellaConfig.get().meituanKnowCustomer && customer != null
                    ? customer.getGameProfile().getName() : "";
            int remaining = (int) Math.max(0, (PENDING_TIMEOUT_TICKS - (now - p.sinceGameTime())) / 20);
            // 第 179 项：货物名带上翻译键，客户端按自己的语言解析（服务端只会给 en_us）
            Component display = orderDisplayName(p.offer());
            entries.add(new MeituanOrderBoardPayload.Entry(p.customer(), name,
                    com.mozzarella.util.DisplayText.keyOf(display),
                    com.mozzarella.util.DisplayText.fallbackOf(display),
                    p.offer().price(), (byte) p.offer().kind().ordinal(), remaining));
        }
        ServerPlayNetworking.send(meituan, new MeituanOrderBoardPayload(entries, open));
    }

    /**
     * 外卖员接单：接下<b>当前 {@link #pendingFor} 那笔</b>——也就是接单界面上显示的那一笔。
     *
     * <p>只有<b>右键空气</b>这条备选路径还用它：那条路手上没有界面状态，指不出具体一笔，只能按
     * "界面上写着哪笔就接哪笔"认账（见 {@code MeituanDelivery#onUseItem}）。界面按钮那条正路
     * 由回包带着顾客 UUID 走下面的带参重载。</p>
     */
    public static boolean acceptPending(ServerPlayer meituan) {
        return acceptPending(meituan, pendingFor(meituan.getUUID()));
    }

    /**
     * 外卖员接单（<b>指定具体请求</b>）：把该笔待确认请求转成正式订单
     * （与直接下单走同一条 {@link #createOrder}）。
     *
     * <p>重载存在的理由：同一外卖员可能同时挂着多笔请求（不同顾客），而（①）接单界面回包带着
     * 界面显示那笔的顾客 UUID，（②）超时自动接单必须对<b>到期的那一笔</b>生效——两条路都得能
     * 指名到具体一笔，不能跟着"当前 {@code pendingFor}"走（那可能是另一笔请求）。
     * {@link #tickPending} 逐笔判断超时后调用的就是这个重载。</p>
     *
     * <p>入参校验：{@code p} 必须是 PENDING 里<b>该顾客当下</b>的那一笔（同一性比较）。拿一笔已被
     * 接/拒（或已被对局结束作废）的旧请求进来时直接返回 false——否则会顺手删掉该顾客新请求的条目，
     * 让那笔新请求退款路径断掉。</p>
     */
    public static boolean acceptPending(ServerPlayer meituan, PendingRequest p) {
        if (p == null || PENDING.get(p.customer()) != p) {
            return false;
        }
        PENDING.remove(p.customer());
        ServerPlayer customer = meituan.getServer() == null ? null
                : meituan.getServer().getPlayerList().getPlayer(p.customer());
        if (customer == null || !GameUtils.isPlayerAliveAndSurvival(customer)) {
            refundPendingRequest(meituan.getServer(), p);
            // 这笔请求到此为止 → 界面收尾：还有别的请求就把那笔重推上去，一笔都没有才关窗
            refreshOrderRequest(meituan);
            return false;
        }
        createOrder(customer, p.offer(), meituan, false);
        // 本笔已结束，但这位外卖员可能还挂着别的请求（不同顾客）——那种情况必须把剩余那笔重推上
        // 界面，否则旧实现会把它一并关掉，只剩"右键空气接单"这条不显眼的备选路径。
        refreshOrderRequest(meituan);
        return true;
    }

    /**
     * 外卖员拒单（需求 5）：拒掉<b>当前 {@link #pendingFor} 那笔</b>（= 接单界面显示的那笔）——
     * 请求作废 → 按 {@code meituanRefundPercent} 退款给顾客 → 外卖员<b>失去职业操守</b>
     * （此后不再免疫致死；有操守时攻击被挡下才另有后果，见需求 6）。与接单同理，这条单参重载只给
     * 右键空气那条指不出具体一笔的备选路径用。
     */
    public static boolean rejectPending(ServerPlayer meituan) {
        return rejectPending(meituan, pendingFor(meituan.getUUID()));
    }

    /**
     * 外卖员拒单（<b>指定具体请求</b>）：与 {@link #acceptPending(ServerPlayer, PendingRequest)}
     * 同一套重载理由与入参校验——界面回包按顾客 UUID 指名到界面显示的那笔，超时自动接单等内部
     * 路径同样能指名某一笔。
     */
    public static boolean rejectPending(ServerPlayer meituan, PendingRequest p) {
        if (p == null || PENDING.get(p.customer()) != p) {
            return false;
        }
        PENDING.remove(p.customer());
        refundPendingRequest(meituan.getServer(), p);
        ServerPlayer customer = meituan.getServer() == null ? null
                : meituan.getServer().getPlayerList().getPlayer(p.customer());
        if (customer != null) {
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.order_rejected"), true);
        }
        loseIntegrity(meituan);
        // 本笔已结束 → 界面收尾：还挂着别的请求就重推那笔（拒掉一笔不该连带关掉另一笔的界面），
        // 一笔都没有才关窗。放在最后，保证外层逻辑（退款 / 提示 / 失去操守）先跑完。
        refreshOrderRequest(meituan);
        return true;
    }

    /** 把一笔未被接下的请求的钱按配置退还给顾客（拒单与外卖员离场共用）。 */
    private static void refundPendingRequest(MinecraftServer server, PendingRequest p) {
        if (server == null) {
            return;
        }
        ServerPlayer customer = server.getPlayerList().getPlayer(p.customer());
        int percent = MozzarellaConfig.get().meituanRefundPercent;
        int refund = p.offer().price() * percent / 100;
        if (customer != null && refund > 0) {
            SREPlayerShopComponent.KEY.get(customer).addToBalance(refund);
            customer.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.refund", refund), true);
        }
    }

    /** 该外卖员是否已失去职业操守（拒过单）。 */
    public static boolean hasLostIntegrity(UUID meituan) {
        return NO_INTEGRITY.contains(meituan);
    }

    private static void loseIntegrity(ServerPlayer meituan) {
        if (NO_INTEGRITY.add(meituan.getUUID())) {
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.integrity_lost"), false);
            // 1.14.0.0-alpha.27 第 97 项：再补一条**快捷栏标题**（动作栏）提示，
            // 免得拒单之后只看到聊天栏那行字、盔甲悄悄脱下来却没注意。
            meituan.displayClientMessage(
                    Component.translatable("message.mozzarella.meituan.integrity_lost_tip"), true);
        }
    }

    /**
     * 需求 6（语义纠正，用户裁定）：<b>有职业操守时攻击被挡下</b>的后果——
     * 把外卖员送回出生房间，并停止接攻击者所属阵容的订单，外加一句 actionbar 提示。
     *
     * <p>触发点只有一处：{@link MeituanDelivery} 的 {@code AfterShieldAllowPlayerDeathWithKiller}
     * 回调里 {@code shouldBlock(...) == true} 的那个分支——那正是"外卖员有职业操守，攻击被职业操守
     * 挡下"的事件。旧实现把后果挂在 {@code OnPlayerDeathWithKiller} 上、以 {@code hasLostIntegrity}
     * 为条件（"失去操守后被杀"），与用户澄清的语义相反，已删除：失去操守后被杀死现在是<b>完全正常</b>
     * 的死亡，不传送、不拉黑、不做任何额外处理。</p>
     *
     * <p>出生房间走宿主公开 API {@code GameUtils.teleportBackToRoom}（与雾影「送回出生房间」同一入口）；
     * 它内部对"房间号/坐标取不到"和"非对局中"都有兜底，这里不再另加判断。</p>
     *
     * <p>阵容按宿主 5 分类（{@link io.wifi.starrailexpress.cca.SREGameWorldComponent#getRoleType}）折算成
     * 稳定标识存入 {@link #BANNED_FACTIONS}；此后该阵容的顾客下单时，
     * {@link #placeOrder} 会跳过这名外卖员（见 {@link #bansFaction}）。击杀者为空（毒/环境致死
     * 被挡下）时没有阵容可拉黑，只做传送与提示。</p>
     */
    public static void punishBlockedAttack(ServerPlayer meituan, net.minecraft.world.entity.player.Player killer) {
        Component factionName = Component.translatable(factionNameKey(
                killer == null ? "unknown" : factionKeyOf(killer)));
        if (killer != null) {
            String key = factionKeyOf(killer);
            BANNED_FACTIONS.computeIfAbsent(meituan.getUUID(), k -> new HashSet<>()).add(key);
            meituan.displayClientMessage(Component.translatable(
                    "message.mozzarella.meituan.faction_banned", factionName), true);
            // 第 213 项（用户 10/1）：拉黑之后要**立刻**重算并刷新这位外卖员的「最佳顾客」HUD。
            // 原来只在交付后推一次，于是"刚被某阵容打、该阵容的顾客还是最佳顾客"会一直挂在右下角；
            // 若被拉黑的那位正是唯一的最佳顾客、又没有别人可顺延，这里推的就是"无最佳顾客"（HUD 隐藏）。
            pushTopCustomer(meituan.getServer());
        }
        GameUtils.teleportBackToRoom(meituan);
        // 1.14.0.0-alpha.21 第 60 项：回出生房间那条提示里也带上"被哪方阵营击杀"
        // （击杀者为空时用"未知阵营"，与 factionKeyOf 的兜底一致）。
        meituan.displayClientMessage(
                Component.translatable("message.mozzarella.meituan.integrity_death_room", factionName), true);
    }

    /** 宿主 5 分类 → 稳定阵容标识（1 乘客 / 2 独立中立 / 3 杀手方中立 / 4 杀手 / 5 义警）。 */
    private static String factionKeyOf(net.minecraft.world.entity.player.Player player) {
        io.wifi.starrailexpress.cca.SREGameWorldComponent game =
                io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(player.level());
        return factionKeyOf(game, player.getUUID());
    }

    /**
     * 第 213 项（用户 10/1）：按 UUID 取阵容（玩家离线也能取到）——
     * 直接复用宿主自己的 {@code RoleUtils.getRoleType(SRERole)}
     * （{@code SREGameWorldComponent#getRoleType(Player)} 内部就是它），口径不会漂。
     */
    private static String factionKeyOf(io.wifi.starrailexpress.cca.SREGameWorldComponent game, UUID uuid) {
        if (game == null || uuid == null) {
            return "unknown";
        }
        io.wifi.starrailexpress.api.SRERole role = game.getRole(uuid);
        int type = role == null ? -1 : org.agmas.noellesroles.utils.RoleUtils.getRoleType(role);
        return switch (type) {
            case 1 -> "innocent";
            case 2 -> "neutral";
            case 3 -> "neutral_killer";
            case 4 -> "killer";
            case 5 -> "vigilante";
            default -> "unknown";
        };
    }

    /** 阵容标识 → 文案键（lang 里每个阵容一个名字）。 */
    private static String factionNameKey(String key) {
        return "faction.mozzarella.meituan." + key;
    }

    /** 这名外卖员是否已拉黑该顾客的阵容（需求 6：被该阵容击杀过就不再接他们的单）。 */
    private static boolean bansFaction(ServerPlayer meituan, ServerPlayer customer) {
        Set<String> banned = BANNED_FACTIONS.get(meituan.getUUID());
        return banned != null && banned.contains(factionKeyOf(customer));
    }

    /**
     * 待确认请求的看护：外卖员不在了就退款作废，超时未表态就照常成单。
     *
     * <p><b>超时为什么改为逐笔独立判断</b>：同一外卖员可能同时挂着多笔请求（多笔必来自不同顾客）。
     * {@link #PENDING_TIMEOUT_TICKS} 是"<b>每笔请求各自</b>从发出时刻起算"的时限，而旧实现是拿
     * {@code pendingFor} 挑出的"最早插入那笔"的时间戳代表整个外卖员（超时后又调单参
     * {@code acceptPending(meituan)}，接的仍是最早那笔）。{@code pendingFor} 改成"最新那笔"
     * （与接单界面同口径）后，这套挑一笔代表的写法必然错位：用最新请求的时间戳判断，会让更早、
     * 已该到期的请求永远等不到超时，甚至刚推来的新请求被立刻自动接单。故这里<b>对每一笔</b>按
     * <b>它自己的</b> {@code sinceGameTime} 判断，到期就把<b>这一笔</b>交给
     * {@link #acceptPending(ServerPlayer, PendingRequest)}——每笔都在自己发出后的 30 秒被正确
     * 自动接单，互不影响。自动接单成功后同样做界面收尾：他此刻还挂着别的请求就把那笔重新推上界面
     * （见 {@link #refreshOrderRequest}），不会把另一笔的界面连带关掉。</p>
     */
    private static void tickPending(MinecraftServer server) {
        if (PENDING.isEmpty() || server == null) {
            return;
        }
        long gt = server.overworld().getGameTime();
        for (PendingRequest p : new ArrayList<>(PENDING.values())) {
            ServerPlayer meituan = server.getPlayerList().getPlayer(p.meituan());
            if (meituan == null || !GameUtils.isPlayerAliveAndSurvival(meituan)) {
                PENDING.remove(p.customer());
                // 人还在线（只是刚被打成旁观）时把接单界面关掉——请求已经不存在了，
                // 界面留着也点不动（点按钮只会走到 acceptPending/rejectPending 的 false 分支）。
                // 这里<b>不</b>用 refreshOrderRequest 重推剩余请求：这位外卖员已不在场（离线 /
                // 旁观），他名下别的请求在同一次循环里也会被逐笔作废，重推只会把一笔马上要作废的
                // 请求又弹到他脸上。
                closeOrderRequest(meituan);
                refundPendingRequest(server, p);
                continue;
            }
            if (gt - p.sinceGameTime() >= PENDING_TIMEOUT_TICKS) {
                // 指定这一笔：不能调单参版本（它会重新取 pendingFor，可能接到"最新那笔"上去）。
                // 自动接单成功后的界面收尾（还挂着别的请求就把那笔重推上界面，一笔都没有才关窗）
                // 在带参重载里做。
                acceptPending(meituan, p);
            }
        }
    }

    /**
     * Bug 修复 153：把当前「完成订单总价最高」的顾客推给<b>所有外卖员</b>（各自客户端
     * 右下角渲染「最佳顾客」）。没人完成过 → 推 null（客户端不显示）。随交付同步调用，
     * 排行榜变化即时可见。1.13.2.12 起口径由"完成单数"改为"完成订单总价"。
     */
    private static void pushTopCustomer(MinecraftServer server) {
        if (server == null) {
            return;
        }
        // 第 186 项（用户 10/1）：改成**按人推**——拉黑是各外卖员独立的，最佳顾客自然也按人算：
        // 被自己拉黑过的阵容里的顾客不计入自己的最佳顾客，别的外卖员照旧看得见那位。
        for (ServerPlayer meituan : findMeituans(server)) {
            UUID top = topCustomerUuid(meituan);
            int best = top == null ? 0 : COMPLETED_VALUE.getOrDefault(top, 0);
            ServerPlayNetworking.send(meituan, new com.mozzarella.network.MeituanTopCustomerPayload(
                    top, top == null ? null : COMPLETED_NAMES.get(top), best));
        }
    }

    // ==================== 胜利 ====================

    /**
     * 外卖员的胜利判定（挂在 {@code AllowPlayerWin} 上，只对外卖员生效）：
     * <ol>
     *   <li>找出「完成订单总价」最高的人（死者仍计数；1.13.2.12 由完成单数改为总价）。</li>
     *   <li>并列第一（多人）→ 跟随<b>最早达到</b>该总价的人（Bug 修复 153，取代裁定 ③"直接胜"）。</li>
     *   <li>无人完成过交付 → 默认不胜；配 {@code meituanWinWithNoOrders} 时跟随平民阵营胜。</li>
     *   <li>否则让宿主递归判定那名玩家的胜负（{@code SREMurderGameMode.isPlayerTheWinner}）——
     *       杀手/平民/独立中立三种都覆盖（裁定 ④）。</li>
     * </ol>
     */
    public static boolean isWinner(ServerLevel world, ServerPlayer meituan, SRERole role, WinStatus winStatus,
            SREGameRoundEndComponent roundEnd, SREGameWorldComponent gameComponent) {
        // Bug 修复 34：死亡外卖员判败（用户裁定）——死亡后不再跟随获胜
        if (!GameUtils.isPlayerAliveAndSurvival(meituan)) {
            return false;
        }
        int max = 0;
        for (int v : COMPLETED_VALUE.values()) {
            max = Math.max(max, v);
        }
        if (max <= 0) {
            return MozzarellaConfig.get().meituanWinWithNoOrders
                    && (winStatus == WinStatus.PASSENGERS || winStatus == WinStatus.TIME);
        }
        List<UUID> tops = new ArrayList<>();
        for (Map.Entry<UUID, Integer> e : COMPLETED_VALUE.entrySet()) {
            if (e.getValue() == max) {
                tops.add(e.getKey());
            }
        }
        if (tops.size() > 1) {
            // Bug 修复 153（替代裁定 ③"平局直接胜"）：并列最高 → 跟随<b>最早达到</b>该单数
            // 的顾客。原裁定③是一并判定胜利——但那时没有"按时间"这一维度，用户实测后要求
            // 区分先后：谁先跑完这单数谁才是大客户。
            UUID earliest = tops.get(0);
            long earliestAt = COMPLETED_AT.getOrDefault(earliest, Long.MAX_VALUE);
            for (int i = 1; i < tops.size(); i++) {
                long at = COMPLETED_AT.getOrDefault(tops.get(i), Long.MAX_VALUE);
                if (at < earliestAt) {
                    earliestAt = at;
                    earliest = tops.get(i);
                }
            }
            tops.clear();
            tops.add(earliest);
        }
        ServerPlayer top = world.getServer().getPlayerList().getPlayer(tops.get(0));
        if (top == null) {
            return false;
        }
        SRERole topRole = gameComponent.getRole(top);
        // 递归调用是安全的：top 不是外卖员，监听器对他返回 PASS
        return SREMurderGameMode.isPlayerTheWinner(world, top, topRole, roundEnd, gameComponent);
    }

    // ==================== 开局 / 结算 ====================

    public static void reset(MinecraftServer server) {
        // 新一局：待表态的请求全部作废——与对局结束（{@link #cancelAll}）走<b>同一条</b>路径
        // （voidPendingRequests：逐笔按 meituanRefundPercent 退款 + 关掉接单界面 + 清空 PENDING）。
        //
        // 【为什么 reset 也必须退款】正常局末已由 cancelAll 作废并退款，但上一局若<b>没有触发
        // OnGameEnd</b> 就直接开了新局（换图 / 重载 / 指令开局一类路径），旧实现只关窗、只清表：
        // 那笔在 placeOrder 里下单时就已扣掉的实付既不退款也不成单，顾客的钱凭空蒸发。
        // 故这里不再自己写一份，直接复用订单作废那套退款口径，两份实现不会走样。
        //
        // 【关窗顺序】退款与关窗都跑在 PENDING.clear() 之前（见 voidPendingRequests 内部）：
        // 旧实现先 PENDING.clear() 再遍历关窗，表已空 → 循环体一次都不执行，关窗形同虚设，
        // 上局结束还开着接单界面的外卖员进新局后界面永远关不掉（那笔请求已不在 PENDING 里，
        // 点「接单 / 拒单」只会走到 fail 分支：不生效也不关窗），屏幕挡住操作，只能自己按 Esc。
        // 1.13.2.25：退款/关窗这一段一旦抛异常，下面的清表就一行都不会执行——上一局的订单、
        // 超时递增计数（罚金）与死线会原封不动带进新一局（跨局继承）。所以退款包一层，
        // 出事只记日志，账本照清不误。
        try {
            voidPendingRequests(server, "reset");
        } catch (Exception ex) {
            MozzarellaMod.LOGGER.error("[外卖员] 重置账本时作废待表态请求出错（继续清表）", ex);
        }
        ORDERS.clear();
        COMPLETED.clear();
        COMPLETED_VALUE.clear(); // 1.13.2.12：胜利/最佳顾客口径改为「完成订单总价」
        PENALTY_STEPS.clear();   // 1.13.2.12：超时扣款递增计数（按订单 id 记）
        // PENDING 已由 voidPendingRequests 作废并清空（退款 + 关窗都在它内部完成）
        NO_INTEGRITY.clear();    // 1.13.2.12：职业操守丢失状态
        BANNED_FACTIONS.clear(); // 1.13.2.12：拉黑阵容
        COMPLETED_AT.clear(); // Bug 修复 153
        COMPLETED_NAMES.clear(); // Bug 修复 153
        nextOrderId = 0;
        lastPenaltyGameTime = Long.MIN_VALUE;
        MEITUAN_DEADLINES.clear(); // Bug 修复 117：新一局死线从零开始
        NOTIFIED_OVERDUE.clear();
        SUIT_SAVED_ARMOR.clear();
        if (server != null) {
            // 1.13.2.25：订单机冷却记在 vanilla ItemCooldowns 上（见 setOrderMachineCooldown），
            // 宿主开局只清物品、不清冷却表——上一局残留的冷却会让新一局一开局订单机就"冷却中"。
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                p.getCooldowns().removeCooldown(ModItems.ORDER_MACHINE);
            }
            // 顺带把空快照推给外卖员，客户端订单列表不会带着上一局残留进新一局
            sync(server);
        }
    }

    public static void onGameEnd(MinecraftServer server) {
        // 只清订单，不清 COMPLETED（结算统计在 OnGameEnd 之前已完成；下次开局统一清）
        cancelAll(server, "game_end");
    }
}
