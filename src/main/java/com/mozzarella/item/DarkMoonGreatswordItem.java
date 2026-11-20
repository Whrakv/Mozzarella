package com.mozzarella.item;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.DarkMoon;
import com.mozzarella.role.component.SansiPlayerComponent;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * 黑月大剑：小骑士三四商店里买的「大剑」替换品，其余属性与大剑完全相同。
 *
 * <p>区别只在【附着黑夜气息】（技能键，见 {@link DarkMoon}）：附着后下一次攻击蓄力更快，
 * 那一下若蓄满，还会把黑夜气息化作剑气向前发射，击杀碰到的第一名玩家。</p>
 */
public class DarkMoonGreatswordItem extends GreatswordItem {

    public DarkMoonGreatswordItem(Properties properties) {
        super(properties);
    }

    /** 附着了黑夜气息就按配置加快：蓄满刻数 = 原刻数 ÷ (1 + 加快百分比)。 */
    @Override
    public int chargeTicksFor(LivingEntity holder) {
        int base = maxChargeTicks();
        if (holder instanceof Player player && isInfused(player)) {
            int pct = Math.max(0, MozzarellaConfig.get().sansiDarkMoonChargeSpeedPct);
            return Math.max(2, Math.round(base * 100f / (100f + pct)));
        }
        // 2.8.0.21：方块躲猫猫的追踪者蓄力速度 +300%（时间缩到 1/4）
        if (holder instanceof net.minecraft.server.level.ServerPlayer sp
                && com.mozzarella.role.WylderRole.isWylder(sp)) {
            return Math.max(2, Math.round(base / 4.0F));
        }
        return base;
    }

    private static boolean isInfused(Player player) {
        SansiPlayerComponent comp = SansiPlayerComponent.KEY.getNullable(player);
        return comp != null && comp.nightInfused;
    }

    @Override
    protected void afterStrike(Player player, boolean lethal, boolean fullCharge) {
        if (!lethal || !(player instanceof ServerPlayer serverPlayer) || !isInfused(player)) {
            return;
        }
        // 黑夜气息只管"下一次攻击"：蓄力够杀人的一下就算用掉了，蓄满才放剑气
        DarkMoon.consumeInfusion(serverPlayer);
        if (fullCharge) {
            DarkMoon.launchWave(serverPlayer);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.dark_moon_greatsword.desc",
                MozzarellaConfig.get().sansiDarkMoonChargeSpeedPct,
                MozzarellaConfig.get().sansiDarkMoonInfuseCooldownSeconds);
    }
}
