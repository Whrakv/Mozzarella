package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.component.SoyokokodaPlayerComponent;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.SREItemUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * soyokokoda：警方阵营的狙击手。开局携带狙击枪/倍镜/马格南子弹，举枪时会连带失明/黑暗/缓慢（二级），
 * 技能花钱换 5 秒三效免疫（见 {@link SoyokokodaRoleLogic}）。整合自 Whrakv's Extra Roles，效果不变。
 */
public class SoyokokodaRole extends NormalRole {

    /** 举枪 debuff 每次刷新的持续时间，要盖过下一次 serverTick 的间隔。 */
    private static final int HELD_EFFECT_REFRESH_TICKS = 30;

    /** 颜色渐变的 5 个色标：暗灰 -> 暗蓝 -> 暗紫 -> 暗绿 -> 黑，循环流动。 */
    private static final int[] COLOR_STOPS = {
            0x4A4A4A, // 暗灰
            0x1B2A4A, // 暗蓝
            0x3B1B4A, // 暗紫
            0x1B4A2A, // 暗绿
            0x000000, // 黑
    };
    private static final float CYCLE_MS = 6000f;

    public SoyokokodaRole(ResourceLocation identifier, int color, MoodType moodType, int maxSprintTime) {
        super(identifier, color, true, false, moodType, maxSprintTime, false);
    }

    @Override
    public int color() {
        return cycleColor();
    }

    @Override
    public int getColor() {
        return cycleColor();
    }

    private static int cycleColor() {
        int stops = COLOR_STOPS.length;
        float t = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS * stops;
        int i0 = (int) t;
        int i1 = (i0 + 1) % stops;
        float frac = t - i0;
        return lerpColor(COLOR_STOPS[i0], COLOR_STOPS[i1], frac);
    }

    private static int lerpColor(int from, int to, float frac) {
        int r = (int) (((from >> 16) & 0xFF) + frac * (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)));
        int g = (int) (((from >> 8) & 0xFF) + frac * (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)));
        int b = (int) ((from & 0xFF) + frac * ((to & 0xFF) - (from & 0xFF)));
        return (r << 16) | (g << 8) | b;
    }

    @Override
    public List<ItemStack> getDefaultItems() {
        List<ItemStack> items = new ArrayList<>();
        items.add(TMMItems.SNIPER_RIFLE.getDefaultInstance());
        items.add(TMMItems.SCOPE.getDefaultInstance());
        // 子弹总数可配（见 MozzarellaConfig#soyokokodaBulletCount）；超过单组上限时拆成多组
        int remaining = Math.max(0, MozzarellaConfig.get().soyokokodaBulletCount);
        int perStack = TMMItems.MAGNUM_BULLET.getDefaultInstance().getMaxStackSize();
        while (remaining > 0) {
            int n = Math.min(remaining, perStack);
            items.add(new ItemStack(TMMItems.MAGNUM_BULLET, n));
            remaining -= n;
        }
        return items;
    }

    @Override
    public void onDeathWithBody(Player victim, boolean spawnBody, Player killer, ResourceLocation deathReason,
            PlayerBodyEntity playerBodyEntity) {
        super.onDeathWithBody(victim, spawnBody, killer, deathReason, playerBodyEntity);
        // onDeathWithBody 发生在宿主"按 shouldDropOnDeath 掉落"循环之前：先把狙击枪/倍镜/子弹清空，
        // 后面那个循环就没东西可掉——效果上等于"主武器损坏消失"，而不是掉在地上。
        SREItemUtils.clearItem(victim,
                stack -> stack.is(TMMItems.SNIPER_RIFLE) || stack.is(TMMItems.SCOPE) || stack.is(TMMItems.MAGNUM_BULLET));
        // 活着时物品栏没有左轮，只在死亡时掉一把——和其他警一样
        PoliceCorpseUtils.dropRevolverAtDeath(victim);
    }

    @Override
    public void serverTick(ServerPlayer player) {
        super.serverTick(player);
        ItemStack mainHand = player.getItemInHand(InteractionHand.MAIN_HAND);
        boolean holding = mainHand.is(TMMItems.SNIPER_RIFLE);
        SoyokokodaPlayerComponent comp = SoyokokodaPlayerComponent.KEY.get(player);
        boolean immune = comp.isImmune(player.level().getGameTime());

        if (!holding || immune) {
            // Bug 修复 131 + 159：放下枪（或【专注】免疫中）→ 按配置决定是否清除「持枪惩罚」。
            // 惩罚是<b>专属效果</b>（自带缓慢/失明/黑暗观感，见 SoyokokodaPenaltyEffect），
            // 玩家身上从始至终没有原版三效果 → 这里只 removeEffect 它自己，不存在误清他人
            // 效果的问题（159）。默认关掉延迟消失：惩罚随举枪而存在、随放下而消失；
            // 免疫中清除顺带修掉"开了【专注】却仍被上一段惩罚蒙着"的旧残留。
            if (!MozzarellaConfig.get().soyokokodaPenaltyLinger) {
                player.removeEffect(com.mozzarella.ModEffects.SOYOKOKODA_PENALTY);
            }
            return;
        }

        // 效果等级可配：配置里填的是游戏内显示等级（从 1 起算），amplifier = 等级 - 1。
        // 缓慢随 amplifier 自动缩放（-0.15 × (amp+1)，与"缓慢 N 级"一致，见效果类）；
        // 失明/黑暗观感由客户端按本效果存在与否绘制（SoyokokodaPenaltyOverlayMixin）。
        int amplifier = Math.max(0, MozzarellaConfig.get().soyokokodaHeldDebuffLevel - 1);
        player.addEffect(new MobEffectInstance(com.mozzarella.ModEffects.SOYOKOKODA_PENALTY,
                HELD_EFFECT_REFRESH_TICKS, amplifier, false, false, false));
    }
}
