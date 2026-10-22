package com.mozzarella.role;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.SREConfig;

/**
 * 古明地恋的刀冷却追踪：每用刀<b>命中</b> 1 名目标（1.6.2.0 起不再要求真正击杀，隔盾命中也算；
 * 左键普攻不走刀的捅刺流程，天然不计入），刀冷却在基础值上按「已命中次数 × 配置百分比」
 * <b>线性递减</b>（20% 时：30s→24→18→12→6→0），绝境信徒（Desperate Faith）激活时结果再减半。
 *
 * <p>1.6.7.1 修复：此前是「当前值 × (100-pct)%」的<b>乘法</b>递减——第 2 刀起每次减少的绝对量
 * 越来越小（第 2 刀只少基础值的 16%，第 5 刀只剩 8%），且永远减不到 0，与"每次减少 pct%"的
 * 直觉和投稿原设（每杀固定减 10 秒、可减到 0）都不符，玩家感知为"设置 20% 但减少很小"。
 * 现改为按命中次数从基础值线性扣减；绝境信徒改为在应用时对结果减半（此前是把 ÷2 叠进存量、
 * 每刀重复翻倍生效）。基础冷却直接读宿主 {@link SREConfig#knifeCooldown}。</p>
 */
public final class KoishiKnifeTracker {

    /** 玩家 UUID → 本局刀命中次数。 */
    private static final Map<UUID, Integer> HITS = new ConcurrentHashMap<>();

    private KoishiKnifeTracker() {
    }

    /** 古明地恋刀冷却基础值（tick）= 正常刀冷却 × 配置倍率。 */
    private static int baseCooldownTicks() {
        int pct = MozzarellaConfig.get().koishiInitialKnifeCooldownPct;
        return SREConfig.instance().knifeCooldown * 20 * pct / 100;
    }

    /** 记一次刀命中。 */
    public static void onHit(UUID uuid) {
        HITS.merge(uuid, 1, Integer::sum);
    }

    /**
     * 当前应施加的刀冷却（tick）：{@code 基础 × max(0, 100 - 命中数 × pct) / 100}，
     * 绝境信徒激活时结果再减半。
     */
    public static int computeCooldown(UUID uuid, boolean desperateFaith) {
        int pct = MozzarellaConfig.get().koishiKnifeCooldownReductionPct;
        long remainPct = Math.max(0L, 100L - (long) pct * HITS.getOrDefault(uuid, 0));
        int cooldown = (int) (baseCooldownTicks() * remainPct / 100L);
        if (desperateFaith) {
            cooldown /= 2;
        }
        return cooldown;
    }

    public static void resetKills(UUID uuid) {
        HITS.remove(uuid);
    }

    /**
     * 身份转移（命运少女【命运的指引】互换）：把已命中次数从旧持有者原样搬到新持有者，
     * 使接手恋恋身份的人继承已经吃到的刀冷却缩减。旧持有者若无记录，新持有者一并清零。
     */
    public static void transfer(UUID from, UUID to) {
        Integer hits = HITS.remove(from);
        if (hits != null) {
            HITS.put(to, hits);
        } else {
            HITS.remove(to);
        }
    }
}
