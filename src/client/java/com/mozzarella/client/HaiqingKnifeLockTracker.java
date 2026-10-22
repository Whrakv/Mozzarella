package com.mozzarella.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端侧的"我当前是蓝刀创伤还是红刀击杀"。由服务端每 10 tick 复核后推过来
 * （{@code HaiqingKnifeLockPayload}），客户端不自己数——别人的职业未必同步到客户端。
 *
 * <p>创伤模式（有击杀能力队友）时把刀染蓝（命中不击杀、静音）；击杀模式（无队友）
 * 染红（正常击杀、出声）。刀的模型都是 {@code item/generated} 派生的，layer0 自带
 * tintindex 0，所以注册一个物品着色器就能上色，不用替换材质或模型。</p>
 */
@Environment(EnvType.CLIENT)
public final class HaiqingKnifeLockTracker {

    /** 不上色。物品着色器约定：-1（0xFFFFFFFF）= 原色。 */
    private static final int NO_TINT = -1;

    /** 创伤模式（有击杀能力队友）的刀：蓝（Bug 修复 39：创伤阶段蓝色）。 */
    private static final int TRAUMA_BLUE = 0xFF4488FF;

    /** 可击杀阶段的刀：红（Bug 修复 39：能击杀目标阶段红色）。 */
    private static final int KILLABLE_RED = 0xFFFF4038;

    /** 是否收到过服务端的状态包（收到过 = 自己是命运少女）。 */
    private static boolean hasState;

    private static boolean locked;

    private HaiqingKnifeLockTracker() {
    }

    public static void set(boolean value) {
        locked = value;
        hasState = true;
    }

    public static void clear() {
        locked = false;
        hasState = false;
    }

    public static boolean isLocked() {
        return locked;
    }

    /**
     * 刀的着色：只染<b>自己</b>手里/包里的那把。
     *
     * <p>物品着色器拿不到"谁在拿这把刀"，只有 ItemStack。所以这里按对象同一性反查本地玩家的
     * 背包——否则她视野里其他杀手手上的刀也会跟着变色。</p>
     */
    public static int tint(ItemStack stack, int tintIndex) {
        if (!hasState || tintIndex != 0) {
            return NO_TINT;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !isOwn(player, stack)) {
            return NO_TINT;
        }
        // Bug 修复 74：只有自己当前还是命运少女才染色（换职业后不再染）
        if (io.wifi.starrailexpress.client.SREClient.gameComponent == null) {
            return NO_TINT;
        }
        var role = io.wifi.starrailexpress.client.SREClient.gameComponent.getRole(player);
        if (role == null || !com.mozzarella.role.HaiqingRole.ID.equals(role.identifier())) {
            return NO_TINT;
        }
        return locked ? TRAUMA_BLUE : KILLABLE_RED;
    }

    private static boolean isOwn(LocalPlayer player, ItemStack stack) {
        if (player.getMainHandItem() == stack || player.getOffhandItem() == stack) {
            return true;
        }
        for (ItemStack own : player.getInventory().items) {
            if (own == stack) {
                return true;
            }
        }
        return false;
    }
}
