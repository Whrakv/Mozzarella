package com.mozzarella.role;

import java.util.Set;

import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;

/**
 * 【命运的指引】互换两人的<b>阵营互斥矩阵</b>（2.4.6 起【命运的指引】可以给任意两名存活玩家互换身份）。
 *
 * <p>用户口径（逐字）：</p>
 * <ul>
 *   <li>杀手阵营、杀手中立阵营：<b>不能</b>与 平民阵营、警长阵营、偏好中立阵营、事件中立阵营、
 *       特殊中立阵营、独立胜利阵营 互换。</li>
 *   <li>事件中立阵营、特殊中立阵营、独立胜利阵营：<b>不能与任何人</b>互换。</li>
 *   <li>⇒ 合法的组合只有两组内部：{@code {杀手阵营, 杀手中立阵营}}（下文 A 组）与
 *       {@code {平民阵营, 警长阵营, 偏好中立阵营}}（下文 B 组）。</li>
 * </ul>
 *
 * <h3>判据来源（全部是宿主 {@link SRERole} 上的现成公开 getter）</h3>
 * <p>宿主把阵营拆成了几个<b>互相独立的布尔标志</b>（不是单一枚举），所以七档可以一一对上：</p>
 * <table border="1">
 *   <tr><th>用户口径的阵营</th><th>宿主判据</th></tr>
 *   <tr><td>杀手中立</td><td>{@link SRERole#isNeutralForKiller()}</td></tr>
 *   <tr><td>杀手阵营</td><td>{@link SRERole#isKillerTeam()} 且非中立</td></tr>
 *   <tr><td>事件中立</td><td>{@link SRERole#isEventNeutral()}</td></tr>
 *   <tr><td>特殊中立</td><td>{@link SRERole#isSpecialNeutral()}</td></tr>
 *   <tr><td>偏好中立</td><td>{@link SRERole#isNeutralForInnocent()}（"中立偏好人方"）</td></tr>
 *   <tr><td>独立胜利</td><td>{@link SRERole#isNeutrals()} 且不属于以上任何中立细分</td></tr>
 *   <tr><td>平民阵营</td><td>{@link SRERole#isInnocent()}</td></tr>
 *   <tr><td>警长阵营</td><td>{@link SRERole#isVigilanteTeam()}</td></tr>
 * </table>
 *
 * <p><b>另加一份显式名单</b> {@link #EXPLICIT_OTHER_NEUTRAL}：少数职业的旗帜组合会骗过上面这套判据
 * ——本模组的维蕾塔是 {@code 独立胜利} 却建在 {@code isInnocent=true} 上（宿主会把她当乘客），
 * 所以按 id 显式拦掉。以后新增同类"独立胜利但标志像好人"的职业，往这个集合里加 id 即可。</p>
 */
public final class HaiqingFactions {

    private HaiqingFactions() {
    }

    /** 对局内的阵营分组（只用于"能不能互换"这一件事，不是宿主的阵营类型）。 */
    public enum Faction {
        /** 杀手阵营。 */
        KILLER,
        /** 杀手中立阵营。 */
        KILLER_NEUTRAL,
        /** 平民阵营。 */
        CIVILIAN,
        /** 警长 / 义警阵营。 */
        SHERIFF,
        /** 偏好中立阵营（中立偏好人）。 */
        PREFERENCE_NEUTRAL,
        /** 事件中立 / 特殊中立 / 独立胜利 / 无法识别：一律不可互换。 */
        OTHER_NEUTRAL
    }

    /**
     * 本模组已知的"独立胜利"职业：旗帜组合会让宿主判据把它们算成好人（维蕾塔 {@code isInnocent=true}），
     * 但用户口径要求"独立胜利阵营不能与任何人互换"，所以这里显式拦掉。
     */
    private static final Set<ResourceLocation> EXPLICIT_OTHER_NEUTRAL = Set.of(
            ViletaRole.ID);

    /** 互换组合分组：A = 杀手侧，B = 好人侧，{@code null} = 不参与互换。 */
    private enum Group {
        A, B
    }

    /**
     * 把职业归入六个分类。判据顺序刻意是"先中立细分、后主阵营"：
     * 中立的几个标志与 {@code isInnocent} 可能同时为真（例如"中立偏好人"），
     * 所以必须先把中立档判掉，否则会被误判成平民。
     */
    public static Faction classify(SRERole role) {
        if (role == null) {
            return Faction.OTHER_NEUTRAL;
        }
        if (EXPLICIT_OTHER_NEUTRAL.contains(role.getIdentifier())) {
            return Faction.OTHER_NEUTRAL;
        }
        // —— 杀手侧 ——
        if (role.isNeutralForKiller()) {
            return Faction.KILLER_NEUTRAL;
        }
        // —— 不可互换的三档中立 ——
        if (role.isEventNeutral() || role.isSpecialNeutral()) {
            return Faction.OTHER_NEUTRAL;
        }
        if (role.isNeutralForInnocent()) {
            return Faction.PREFERENCE_NEUTRAL;
        }
        if (role.isNeutrals()) {
            // 到这里的中立既不是杀手侧、也不是事件/特殊/偏好 ⇒ 独立胜利
            return Faction.OTHER_NEUTRAL;
        }
        // —— 主阵营 ——
        if (role.isKillerTeam()) {
            return Faction.KILLER;
        }
        if (role.isInnocent()) {
            return Faction.CIVILIAN;
        }
        if (role.isVigilanteTeam()) {
            return Faction.SHERIFF;
        }
        return Faction.OTHER_NEUTRAL;
    }

    private static Group groupOf(Faction faction) {
        return switch (faction) {
            case KILLER, KILLER_NEUTRAL -> Group.A;
            case CIVILIAN, SHERIFF, PREFERENCE_NEUTRAL -> Group.B;
            case OTHER_NEUTRAL -> null;
        };
    }

    /**
     * 这两名玩家的身份能否互换（阵营互斥矩阵）。任一方是 {@link Faction#OTHER_NEUTRAL}
     * 或两者分属不同组 → 不可互换。
     */
    public static boolean canSwap(SRERole first, SRERole second) {
        Group a = groupOf(classify(first));
        Group b = groupOf(classify(second));
        return a != null && a == b;
    }

    /** 给提示文案用：某职业属于哪一组（A/B），不可互换返回 null。 */
    public static String debugGroup(SRERole role) {
        Group g = groupOf(classify(role));
        return g == null ? "none" : g.name();
    }
}
