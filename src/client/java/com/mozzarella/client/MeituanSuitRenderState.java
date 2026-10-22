package com.mozzarella.client;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * 外卖员服装渲染的共享状态（mixin 跨类传递）。
 *
 * <p>mixin 类不允许非 private 字段，而两个外卖服 mixin 需要共享"当前渲染的物品/槽位"，
 * 所以放在<b>普通类</b>里（mixin → 普通类引用合法；普通类 → mixin 包类才被禁）。
 * {@code HumanoidArmorLayer} 每渲染一件盔甲先 {@link #record}，随后
 * {@code ArmorMaterial.Layer.texture()} 的 mixin 按 {@link #current}/{@link #currentSlot}
 * 决定是否换成外卖服贴图。</p>
 */
public final class MeituanSuitRenderState {

    private static final ThreadLocal<ItemStack> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<EquipmentSlot> CURRENT_SLOT = new ThreadLocal<>();
    /**
     * 当前这件盔甲是不是外卖服（1.13.2.24）。
     *
     * <p>原来 {@code ArmorMaterial.Layer.texture()} 的 mixin 每次都重新 {@code current()} →
     * {@link #isSuit} 读一遍 {@code CUSTOM_DATA}；而 {@link #record} 是每帧每件盔甲都会调的，
     * 等于同一件东西的组件被反复读。改成记的时候算一次、贴图分支只读这个布尔。</p>
     */
    private static final ThreadLocal<Boolean> CURRENT_SUIT = new ThreadLocal<>();

    private MeituanSuitRenderState() {
    }

    /** 记录当前正在渲染盔甲层的物品与槽位（渲染线程 ThreadLocal）。 */
    public static void record(ItemStack stack, EquipmentSlot slot) {
        CURRENT.set(stack);
        CURRENT_SLOT.set(slot);
        CURRENT_SUIT.set(isSuit(stack));
    }

    /** 当前渲染的盔甲是否外卖服（见 {@link #CURRENT_SUIT}）。 */
    public static boolean currentIsSuit() {
        return Boolean.TRUE.equals(CURRENT_SUIT.get());
    }

    public static ItemStack current() {
        return CURRENT.get();
    }

    public static EquipmentSlot currentSlot() {
        return CURRENT_SLOT.get();
    }

    /** 该物品是否穿着外卖服（自定义盔甲贴图标记）。 */
    public static boolean isSuit(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.getUnsafe().getBoolean("meituan_suit");
    }
}
