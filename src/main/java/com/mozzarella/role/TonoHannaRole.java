package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 远野汉娜（tono_hanna）——<b>平民阵营</b>，主动技能【飘浮】（见 {@code TonoHannaFloat}）：
 * 关掉自己的重力，贴着地面平移，体力条按手上的东西加速消耗。
 *
 * <h3>本角色的三件套</h3>
 * <ul>
 *   <li><b>职业色</b>：{@code #f2dac2 ↔ #8f9256} 两端往返渐变（照 {@code SansiRole}/{@code NatsumeRole}
 *       那套 {@code color()}／{@code getColor()} 覆写，公告、职业介绍、直觉高亮一起渐变）；</li>
 *   <li><b>专属商店</b>：{@linkplain #getShopEntries() 【扫帚】100 与【为扫帚附魔】250}
 *       （价格可配，见 {@code MozzarellaConfig.tonoHannaBroomPrice} / {@code tonoHannaBroomEnchantPrice}）；</li>
 *   <li><b>技能</b>：{@link TonoHannaFloat}——飘浮期间体力消耗倍率（可配：空手 150% / 扫帚 125% /
 *       魔法扫帚 75%），并且对局内活人的直觉隐形；开启的那一刻持魔法扫帚还能把 2 格内最近的一名玩家
 *       一起抬起来。</li>
 * </ul>
 *
 * <p>体力（{@code maxSprintTime}）用普通平民的标准值
 * （{@code TMMRoles.CIVILIAN_MAX_SPRINT_TICKS} = 10 秒）；1.14.0.0-alpha.22 第 78 项起
 * <b>不再提供"体力时长"配置项</b>，想调手感请调那三条消耗倍率。</p>
 */
public class TonoHannaRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "tono_hanna");

    /** 非渐变场合（公告底色等）用的基准色：渐变浅端 {@code #f2dac2}。 */
    public static final int COLOR = 0xF2DAC2;

    /** 第 77 项：商店刷新包的延迟（刻）——留给背包同步包一点时间。 */
    private static final int SHOP_REFRESH_DELAY_TICKS = 5;

    /** 第 77 项：待发送的商店刷新（玩家 → 到期刻）。 */
    private static final java.util.Map<java.util.UUID, Long> PENDING_SHOP_REFRESH =
            new java.util.HashMap<>();

    /** 渐变两端：米白 {@code #f2dac2} ↔ 橄榄绿 {@code #8f9256}。 */
    private static final int GRADIENT_LIGHT = 0xF2DAC2;
    private static final int GRADIENT_DARK = 0x8F9256;
    /** 一个完整来回（浅→深→浅）的周期（毫秒）。 */
    private static final float CYCLE_MS = 2000f;

    public TonoHannaRole(int maxSprintTime) {
        super(
                ID,
                COLOR,
                true,           // isInnocent = 平民阵营
                false,          // canUseKiller = 无杀手能力
                MoodType.REAL,  // 真心情（平民默认）
                maxSprintTime,
                false           // 不可见局内时间（平民默认）
        );
        // 商店要花钱，得看得见金币（同夏目安安/作家）。
        setCanSeeCoin(true);
    }

    // ==================== 渐变职业色（#f2dac2 ↔ #8f9256） ====================
    // 宿主一切用到职业色的地方——职业公告、职业介绍、征召/回放屏，以及杀手直觉的穿墙高亮——
    // 都读 color()/getColor()，返回随时间往返的插值即可让它们一起渐变，不需要 mixin 名字牌。

    @Override
    public int color() {
        return cycleColor();
    }

    @Override
    public int getColor() {
        return cycleColor();
    }

    /** 三角波 0→1→0，浅↔深平滑往返。 */
    private static int cycleColor() {
        float phase = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS; // [0,1)
        float frac = phase < 0.5f ? phase * 2f : (1f - phase) * 2f;              // [0,1] 往返
        return lerpColor(GRADIENT_LIGHT, GRADIENT_DARK, frac);
    }

    private static int lerpColor(int from, int to, float frac) {
        int r = (int) (((from >> 16) & 0xFF) + frac * (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)));
        int g = (int) (((from >> 8) & 0xFF) + frac * (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)));
        int b = (int) ((from & 0xFF) + frac * ((to & 0xFF) - (from & 0xFF)));
        return (r << 16) | (g << 8) | b;
    }

    // ==================== 商店 ====================

    /**
     * 汉娜的商店（1.14.0.0-alpha.21 第 63/64 项定稿）。
     *
     * <p><b>扫帚与魔法扫帚至多各一把</b>，所以商店按"手里已经有什么"来上架：</p>
     *
     * <table>
     *   <tr><th>汉娜身上</th><th>商店</th></tr>
     *   <tr><td>什么都没有</td><td>【扫帚】＋【为扫帚附魔】</td></tr>
     *   <tr><td>有扫帚</td><td>只剩【为扫帚附魔】（不再卖第二把扫帚）</td></tr>
     *   <tr><td>有魔法扫帚</td><td>什么都不上架（两件都不能再拿）</td></tr>
     * </table>
     *
     * <p>【为扫帚附魔】卖的不是魔法扫帚这件物品，而是"把背包里那把扫帚变成魔法扫帚"这件事：
     * 它显示的名字是"为扫帚附魔"（写在这份展示栈的 {@code DataComponents.ITEM_NAME} 上，
     * 不用 {@code CUSTOM_NAME}，免得名字带上默认斜体），{@code onBuy} 自己吃掉一把扫帚、
     * 自己发一把魔法扫帚，失败原因走 {@code setFailedMessage} 并且<b>不扣钱</b>。
     * {@code canDisplay} 在"没有扫帚 / 已经有魔法扫帚"时干脆不显示——避免摆一条永远买不成的商品。</p>
     *
     * <p>没有玩家上下文时（{@code getShopEntries()}）两条都摆出来，真正的取舍交给
     * {@code canDisplay}：宿主的 {@code ShopContent#getShopEntries(role, player)} 在两侧都会带上玩家，
     * 显示与购买才不会错位。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        return buildShop(MozzarellaConfig.get(), new ArrayList<>(2), null);
    }

    @Override
    public List<ShopEntry> getShopEntries(Player player) {
        return buildShop(MozzarellaConfig.get(), new ArrayList<>(2), player);
    }

    private List<ShopEntry> buildShop(MozzarellaConfig cfg, List<ShopEntry> entries, Player player) {
        boolean hasMagic = findMagicBroom(player) != null;
        boolean hasBroom = findBroom(player) >= 0;

        // 扫帚：身上一件扫帚类物品都没有时才上架（第 63/64 项：至多一把，已有扫帚就只卖附魔）
        if (!hasMagic && !hasBroom && cfg.tonoHannaBroomPrice > 0) {
            entries.add(new ShopEntry(ModItems.BROOM.getDefaultInstance(),
                    cfg.tonoHannaBroomPrice, ShopEntry.Type.TOOL) {
                @Override
                public boolean canDisplay(Player viewer) {
                    return !holdsAnyBroom(viewer); // 已经有一件了就不卖第二件
                }

                @Override
                public boolean onBuy(Player buyer) {
                    boolean ok = super.onBuy(buyer);
                    if (ok) {
                        // 第 65 项：买完商店内容就变了（这条不再上架、只剩附魔），
                        // 让本人客户端立刻重建一次商品格子。
                        requestShopRefresh(buyer);
                    }
                    return ok;
                }
            });
        }

        // 为扫帚附魔：有扫帚、且还没有魔法扫帚时才上架
        if (cfg.tonoHannaBroomEnchantPrice > 0 && hasBroom && !hasMagic) {
            ItemStack display = ModItems.MAGIC_BROOM.getDefaultInstance();
            // 第 64 项：商店里这一条的名字是"为扫帚附魔"，不是物品本身的名字。
            // 用 ITEM_NAME（"改默认名"）而不是 CUSTOM_NAME——后者会让名字变成斜体。
            display.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                    Component.translatable("item.mozzarella.broom.enchant"));
            entries.add(new ShopEntry(display, cfg.tonoHannaBroomEnchantPrice, ShopEntry.Type.TOOL) {
                @Override
                public boolean canDisplay(Player viewer) {
                    return findBroom(viewer) >= 0 && findMagicBroom(viewer) == null;
                }

                @Override
                public boolean onBuy(Player player) {
                    if (!(player instanceof ServerPlayer sp)) {
                        return false;
                    }
                    if (countBrooms(sp) <= 0) {
                        setFailedMessage(Component.translatable("message.mozzarella.tono_hanna.enchant_no_broom"));
                        return false;
                    }
                    if (findMagicBroom(sp) != null) {
                        setFailedMessage(Component.translatable("message.mozzarella.tono_hanna.enchant_has_magic"));
                        return false;
                    }
                    if (!consumeOneBroom(sp)) {
                        setFailedMessage(Component.translatable("message.mozzarella.tono_hanna.enchant_no_broom"));
                        return false;
                    }
                    // 先给新扫帚：背包满到塞不下就直接放弃并把那把扫帚还回去，避免"钱白花"。
                    if (!sp.getInventory().add(ModItems.MAGIC_BROOM.getDefaultInstance())) {
                        sp.getInventory().add(ModItems.BROOM.getDefaultInstance());
                        setFailedMessage(Component.translatable("message.mozzarella.tono_hanna.enchant_full"));
                        return false;
                    }
                    sp.displayClientMessage(
                            Component.translatable("message.mozzarella.tono_hanna.enchant_ok"), true);
                    requestShopRefresh(sp); // 第 65 项
                    return true;
                }
            });
        }

        return entries;
    }

    /**
     * 第 63 项：扫帚与魔法扫帚<b>至多各一把</b>——身上已经有任意一件时，地上的同类物品不许捡。
     *
     * <p>照宿主"平民至多一把左轮"的做法（{@code ItemEntityMixin} 里那条
     * {@code hasItem(player, TMMItemTags.GUNS) → return}）：宿主给职业留了同一个出口
     * {@link SRERole#onPickUpItem(Player, ItemStack)}，返回 {@code FALSE} 就地取消拾取，
     * 所以这里不需要自己写 mixin。</p>
     */
    @Override
    public io.wifi.starrailexpress.util.TrueFalseResult onPickUpItem(Player player, ItemStack stack) {
        if (stack != null && (stack.is(ModItems.BROOM) || stack.is(ModItems.MAGIC_BROOM))
                && holdsAnyBroom(player)) {
            return io.wifi.starrailexpress.util.TrueFalseResult.FALSE;
        }
        return super.onPickUpItem(player, stack);
    }

    /** 身上是否已经有扫帚或魔法扫帚（含主手/副手与全部背包格）。 */
    public static boolean holdsAnyBroom(Player player) {
        return player != null && (findBroom(player) >= 0 || findMagicBroom(player) != null);
    }

    /**
     * 第 65/77 项：请客户端重建一次背包界面里的商店格子（服务端改动背包后调用）。
     *
     * <p><b>为什么延迟几刻再发</b>：商店格子是按<b>客户端那份背包</b>算的
     * （{@code canDisplay} 读玩家背包），而服务端刚把物品塞进背包时，背包同步包还没到客户端——
     * 立刻发刷新，客户端只会拿旧背包重建一次，表现为"价格刷新了、物品却没刷新"
     * （1.14.0.0-alpha.22 第 77 项用户实测）。所以这里只登记一个到期刻，
     * 由 {@link #tickShopRefresh} 在几刻之后真正发包。</p>
     */
    public static void requestShopRefresh(Player player) {
        if (player instanceof ServerPlayer sp) {
            PENDING_SHOP_REFRESH.put(sp.getUUID(),
                    sp.level().getGameTime() + SHOP_REFRESH_DELAY_TICKS);
        }
    }

    /** 每次服务端 tick 推进：到期的刷新包才真的发出去（{@link #requestShopRefresh} 只登记）。 */
    public static void tickShopRefresh(net.minecraft.server.MinecraftServer server) {
        if (PENDING_SHOP_REFRESH.isEmpty() || server == null) {
            return;
        }
        long now = server.overworld() == null ? 0L : server.overworld().getGameTime();
        List<java.util.UUID> due = new ArrayList<>(2);
        for (java.util.Map.Entry<java.util.UUID, Long> e : PENDING_SHOP_REFRESH.entrySet()) {
            if (now >= e.getValue()) {
                due.add(e.getKey());
            }
        }
        for (java.util.UUID id : due) {
            PENDING_SHOP_REFRESH.remove(id);
            ServerPlayer sp = server.getPlayerList().getPlayer(id);
            if (sp != null) {
                net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(
                        sp, new com.mozzarella.network.TonoHannaShopRefreshPayload());
            }
        }
    }

    /** 开局清一次（掉线／换局时残留的登记没意义）。 */
    public static void clearShopRefreshQueue() {
        PENDING_SHOP_REFRESH.clear();
    }

    // ==================== 扫帚工具方法（商店与技能共用） ====================

    /** 背包（含副手/护甲槽之外的全部格子）里有几把普通扫帚。 */
    public static int countBrooms(Player player) {
        return count(player, ModItems.BROOM);
    }

    public static int count(Player player, net.minecraft.world.item.Item item) {
        if (player == null) {
            return 0;
        }
        int n = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(item)) {
                n += s.getCount();
            }
        }
        return n;
    }

    /** 背包里第一把普通扫帚所在的格子下标；没有则 -1。 */
    private static int findBroom(Player player) {
        if (player == null) {
            return -1;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(ModItems.BROOM)) {
                return i;
            }
        }
        return -1;
    }

    private static ItemStack findMagicBroom(Player player) {
        if (player == null) {
            return null;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(ModItems.MAGIC_BROOM)) {
                return s;
            }
        }
        return null;
    }

    /** 消耗掉背包里一把普通扫帚。 */
    private static boolean consumeOneBroom(ServerPlayer player) {
        int slot = findBroom(player);
        if (slot < 0) {
            return false;
        }
        ItemStack s = player.getInventory().getItem(slot);
        s.shrink(1);
        if (s.isEmpty()) {
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        player.getInventory().setChanged();
        return true;
    }

    // ==================== 便捷判定 ====================

    /** 这个职业是不是远野汉娜。 */
    public static boolean isTonoHanna(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isTonoHanna(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isTonoHanna(game.getRole(player));
    }
}
