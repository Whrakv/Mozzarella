package com.mozzarella.poll;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.mozzarella.MozzarellaMod;

/**
 * 本轮开放投票的候选名单。
 *
 * <p>和 {@link PollRoles} 分开放是有意的：{@code PollRoles} 是由表格<b>生成</b>的全表，
 * 重新导出会整份覆盖；这份名单是人手挑的，放在生成文件里迟早会被冲掉。</p>
 *
 * <p>缩小名单<b>不会删票</b>：老票仍留在 {@code mozzarella_role_poll.json} 里，只是不参与
 * 计票也不回显（见 {@link RolePollManager}）。所以之后把名单放开，没重投过的人票还在。</p>
 */
public final class PollBallot {

    /**
     * 本轮候选，按这里写的顺序在界面上排。
     *
     * <p>留空 = 全表开放。键必须是 {@link PollRoles} 里的键。</p>
     *
     * <p><b>绑定投稿占一项</b>：蘑菇大师与牧羊人是一份绑定投稿，合并成<b>一个键</b>
     * （{@code mushroom_shepherd}）参与投票——所以它只能被投一次、两张皮的票天然合计为一项选择，
     * 不存在"两项都被投中"的情形。</p>
     *
     * <p><b>换名单不会删票</b>：上一轮（球星、千面者、貂蝉、佐伯米莉亚、磁极、疯狂科学家、外卖员）
     * 以及更早那些名单的票仍留在 {@code mozzarella_role_poll.json} 里，只是不参与计票也不回显；
     * 哪天把那些键写回来，没重投过的人票还在。</p>
     */
    private static final List<String> ACTIVE = List.of(
            "axle",                 // 艾克赛尔（平民）
            "genshin_player",       // 玩原神的（杀手）
            "embalmer",             // 入殓师（平民）
            "paintingstar",         // 名画师（平民）
            "houshou_margo",        // 宝生玛格（平民）
            "tono_hanna",           // 远野汉娜（平民）
            "nikaido_hiro",         // 二阶堂希罗（平民）
            "valentina",            // 蜘蛛巢-拇指父辈（警长）
            "granute",              // 砂糖人（杀手）
            "eyeghost",             // 魂灵（警长）
            "mushroom_shepherd",    // 蘑菇大师＆牧羊人（绑定投稿，合并为一项）
            "epopopo"               // 抡尸人（警长）
    );

    private static final List<PollRole> CANDIDATES = new ArrayList<>();
    private static final Set<String> KEYS = new LinkedHashSet<>();

    static {
        if (ACTIVE.isEmpty()) {
            CANDIDATES.addAll(PollRoles.all());
        } else {
            for (String key : ACTIVE) {
                PollRole role = PollRoles.byKey(key);
                if (role == null) {
                    // 名单写错键不该让投票整个瘫掉，记一条日志跳过就行
                    MozzarellaMod.LOGGER.warn("Poll ballot references unknown role key: {}", key);
                    continue;
                }
                CANDIDATES.add(role);
            }
        }
        for (PollRole role : CANDIDATES) {
            KEYS.add(role.key());
        }
    }

    private PollBallot() {
    }

    /** 本轮候选，按名单顺序。 */
    public static List<PollRole> candidates() {
        return Collections.unmodifiableList(CANDIDATES);
    }

    public static boolean isCandidate(String key) {
        return KEYS.contains(key);
    }

    public static int count() {
        return CANDIDATES.size();
    }
}
