package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 宝生玛格的职业数据：目前只有【魔力】一项（投稿表：【模仿】两个技能各消耗 1 点，
 * 每 60 秒恢复 1 点，至多存 2 点）。
 *
 * <p>走 {@code RoleData} 而不是 CCA（项目约定），字段随宿主同步给客户端——
 * 右下角那个"魔力 x / y" HUD 读的就是客户端这一份，不必额外发包。</p>
 */
public class HoushouMargoData extends SimpleRoleData {

    /** 未初始化哨兵：职业数据每局新建，第一次读到时按配置的"开局魔力"填上。 */
    private static final int UNINITIALIZED = -1;

    /** 当前魔力。 */
    public int mana = UNINITIALIZED;

    /** 距离下一次恢复还有多少刻（到点归零重记）。同步给客户端，HUD 的倒计时读的就是它。 */
    public int regenTicks = 0;

    public HoushouMargoData(RoleDataContext context) {
        super(context);
    }

    @Nullable
    public static HoushouMargoData of(Player player) {
        return RoleData.getNullable(HoushouMargoData.class, player);
    }

    public static int maxMana() {
        return Math.max(1, MozzarellaConfig.get().houshouMargoMaxMana);
    }

    /** 开局魔力：配置值夹到 [0, 上限]（1.14.0.0-alpha.27 第 103 项，默认 1 点）。 */
    public static int startMana() {
        return Math.max(0, Math.min(maxMana(), MozzarellaConfig.get().houshouMargoStartMana));
    }

    /** 恢复 1 点所需的刻数。 */
    public static int regenIntervalTicks() {
        return Math.max(1, MozzarellaConfig.get().houshouMargoManaRegenSeconds) * 20;
    }

    /** 第一次读到时按配置填上开局魔力。 */
    public int manaOrDefault() {
        if (mana < 0) {
            mana = startMana();
        }
        return mana;
    }

    /** 距离下 1 点魔力还有多少刻（0 = 下一 tick 就到）。HUD 倒计时与"魔力不足时的冷却"都用它。 */
    public int ticksUntilNextMana() {
        if (manaOrDefault() >= maxMana()) {
            return 0;
        }
        return Math.max(0, regenIntervalTicks() - regenTicks);
    }

    /** 花掉 {@code cost} 点魔力；不够则返回 false 且不扣。 */
    public boolean spend(int cost) {
        int current = manaOrDefault();
        if (current < cost) {
            return false;
        }
        mana = current - cost;
        sync();
        return true;
    }

    public void add(int amount) {
        mana = Math.min(maxMana(), Math.max(0, manaOrDefault() + amount));
        sync();
    }

    /**
     * 每刻调用一次：按配置的间隔回魔力。
     *
     * <p>第 175 项（用户 9/30）：<b>满魔力时不再计时</b>——倒计时被压回"满冷却"（0），
     * 只有真的花掉一点之后才从 0 重新数。旧实现在满魔力时也一直数（第 103 项故意这么做的），
     * 于是"刚花掉的那一刻"可能立刻就回一点；用户要的是"花掉之后老老实实等满一个间隔"。</p>
     */
    public void tickRegen() {
        manaOrDefault();
        int interval = regenIntervalTicks();
        if (mana >= maxMana()) {
            // 满了：倒计时归零（= 剩余时间恒为满间隔），并且不再往上加
            if (regenTicks != 0) {
                regenTicks = 0;
                sync();
            }
            return;
        }
        if (++regenTicks < interval) {
            // 倒计时按秒同步（每 20 刻一次）：HUD 上的秒数够准，又不会每刻发一个包
            if (regenTicks % 20 == 0) {
                sync();
            }
            return;
        }
        regenTicks = 0;
        mana++;
        sync();
    }

    public void reset() {
        mana = startMana();
        regenTicks = 0;
        sync();
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("mana", manaOrDefault());
        tag.putInt("regenTicks", regenTicks);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        mana = tag.contains("mana") ? tag.getInt("mana") : UNINITIALIZED;
        regenTicks = tag.contains("regenTicks") ? tag.getInt("regenTicks") : 0;
    }
}
