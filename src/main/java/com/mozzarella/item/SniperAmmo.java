package com.mozzarella.item;

import java.util.ArrayList;
import java.util.List;

import io.wifi.starrailexpress.content.item.SniperRifleItem;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 狙击枪里装的是哪一种马格南——凑so / 亡命凑so 的弹药共用的那套记账。
 *
 * <p>宿主的狙击枪只记<b>发数</b>（{@code SREDataComponentTypes.AMMO_COUNT}，最多 2），
 * 不记种类。所以我们在同一把枪上再挂一个自己的组件
 * （{@link ModDataComponents#SNIPER_AMMO}）记下<b>已装填那几发的种类、按装填顺序</b>，
 * 长度与宿主的发数保持一致：装填时往后追加，开火时弹出第 0 个（先装先打）。
 * 弹种：普通（宿主）、消音、穿墙、贯穿、亡命（Bug 修复 186）、爆破（第 271 项）。</p>
 *
 * <p>组件挂在 ItemStack 上，所以<b>客户端也读得到</b>——穿墙弹要在客户端改射线，
 * 靠的就是这一点（见 {@code FakerDummyGunTargetMixin} 里那条链）。</p>
 *
 * <p>别人（特警、强盗之类）用的还是宿主那套：他们的枪上没有这个组件，
 * {@link #peek} 一律返回 {@link #NORMAL}，行为与原版一致。</p>
 */
public final class SniperAmmo {

    /** 宿主原版的马格南子弹。 */
    public static final int NORMAL = 0;

    /** 消音马格南：声音只传六格，且不会让自己高亮。 */
    public static final int SILENCED = 1;

    /** 穿墙马格南：射线无视地形，代价是高亮时间翻好几倍。 */
    public static final int PIERCING = 2;

    /** 贯穿马格南：穿过第一个人继续飞，同一条枪线上的第二个人一起带走。 */
    public static final int PENETRATING = 3;

    /**
     * 亡命马格南（Bug 修复 186，亡命凑so 专属）：贯穿人数<b>无上限</b>——
     * 只要还站在同一条枪线上就一直串下去，但<b>不能穿墙</b>，墙挡得住它。
     */
    public static final int DESPERADO = 4;

    /**
     * 爆破马格南（第 271 项，凑so 商店专属）：命中<b>墙体或玩家</b>就在弹着点爆炸，
     * 爆炸那一套参数照抄宿主手榴弹（半径 4 / 击杀口径 / 音效粒子，见
     * {@code BadSoyokokodaExplosion}）。
     *
     * <p>它<b>不串人</b>（链长与普通弹一样是 1）、<b>不穿墙</b>（走宿主那条会被墙挡住的射线），
     * 所以能力上和其它三种弹不重叠：它换的是"这一枪带一片"，代价是价格与手榴弹一致。</p>
     */
    public static final int EXPLOSIVE = 5;

    private SniperAmmo() {
    }

    // ==================== 物品 ↔ 种类 ====================

    /** 这一格是不是狙击枪能用的弹药（六种都算）。 */
    public static boolean isAmmo(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.is(TMMItems.MAGNUM_BULLET)
                || stack.is(ModItems.SILENCED_MAGNUM)
                || stack.is(ModItems.PIERCING_MAGNUM)
                || stack.is(ModItems.PENETRATING_MAGNUM)
                || stack.is(ModItems.EXPLOSIVE_MAGNUM)
                || stack.is(ModItems.DESPERADO_MAGNUM));
    }

    public static int typeOf(ItemStack stack) {
        if (stack.is(ModItems.SILENCED_MAGNUM)) {
            return SILENCED;
        }
        if (stack.is(ModItems.PIERCING_MAGNUM)) {
            return PIERCING;
        }
        if (stack.is(ModItems.PENETRATING_MAGNUM)) {
            return PENETRATING;
        }
        if (stack.is(ModItems.EXPLOSIVE_MAGNUM)) {
            return EXPLOSIVE;
        }
        if (stack.is(ModItems.DESPERADO_MAGNUM)) {
            return DESPERADO;
        }
        return NORMAL;
    }

    // ==================== 枪里那几发 ====================

    /** 枪里已装填的种类，按装填顺序。没有组件（别人的枪 / 还没装过我们的弹）就是空表。 */
    public static List<Integer> loaded(ItemStack rifle) {
        return rifle.getOrDefault(ModDataComponents.SNIPER_AMMO, List.of());
    }

    /** 下一发会打出去的是哪一种；空枪或没记账都按普通弹算。 */
    public static int peek(ItemStack rifle) {
        List<Integer> types = loaded(rifle);
        return types.isEmpty() ? NORMAL : types.get(0);
    }

    /** 装填一发：往队尾追加。调用方负责同步宿主的 {@code AMMO_COUNT}。 */
    public static void push(ItemStack rifle, int type) {
        List<Integer> types = new ArrayList<>(loaded(rifle));
        types.add(type);
        rifle.set(ModDataComponents.SNIPER_AMMO, List.copyOf(types));
    }

    /** 打出一发：弹出队首并返回它的种类。 */
    public static int pop(ItemStack rifle) {
        List<Integer> types = new ArrayList<>(loaded(rifle));
        if (types.isEmpty()) {
            return NORMAL;
        }
        int type = types.remove(0);
        if (types.isEmpty()) {
            rifle.remove(ModDataComponents.SNIPER_AMMO);
        } else {
            rifle.set(ModDataComponents.SNIPER_AMMO, List.copyOf(types));
        }
        return type;
    }

    /**
     * 把记账对回宿主的发数。
     *
     * <p>宿主自己那条装填分支（别的职业、或者我们没接管到的路径）只会动 {@code AMMO_COUNT}，
     * 两边就对不上了。开火与装填前各校一次：多了就砍掉队尾，少了就按普通弹补齐。</p>
     */
    public static void reconcile(ItemStack rifle) {
        int count = SniperRifleItem.getAmmoCount(rifle);
        List<Integer> types = loaded(rifle);
        if (types.size() == count) {
            return;
        }
        List<Integer> fixed = new ArrayList<>(types);
        while (fixed.size() > count) {
            fixed.remove(fixed.size() - 1);
        }
        while (fixed.size() < count) {
            fixed.add(NORMAL);
        }
        if (fixed.isEmpty()) {
            rifle.remove(ModDataComponents.SNIPER_AMMO);
        } else {
            rifle.set(ModDataComponents.SNIPER_AMMO, List.copyOf(fixed));
        }
    }

    // ==================== 找弹药 ====================

    /**
     * 按 R 时该装哪一发：<b>副手拿着什么就装什么</b>，副手空着才按物品栏顺序找第一发。
     *
     * <p>宿主原版只认普通马格南、只会扫物品栏，所以想装什么全看格子顺序。凑so 有六种弹，
     * 得让他自己挑——副手那一格既是现成的"选择器"，又不占用任何按键。</p>
     *
     * @return 要消耗的那一格（直接就是背包里的引用，调用方 {@code shrink(1)} 即可）；没有则 null
     */
    public static ItemStack findAmmo(Player player) {
        ItemStack offhand = player.getItemInHand(InteractionHand.OFF_HAND);
        if (isAmmo(offhand)) {
            return offhand;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (isAmmo(stack)) {
                return stack;
            }
        }
        return null;
    }
}
