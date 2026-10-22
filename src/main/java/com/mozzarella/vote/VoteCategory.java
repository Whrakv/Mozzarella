package com.mozzarella.vote;

import io.wifi.starrailexpress.api.SRERole;

/**
 * 投票窗口的四个栏目及各自可选数量上限（1.6.21.0 起提交不要求选满）。分类判定基于
 * {@link SRERole} 的阵营标志，顺序很重要：先判杀手、再判警（警本身也是 innocent）、
 * 再中立，剩下的 innocent 才算平民。
 */
public enum VoteCategory {

    KILLER(1),
    POLICE(1),
    NEUTRAL(1),
    CIVILIAN(3);

    /** 该栏最多可选的角色数量（上限，非必选数）。 */
    public final int required;

    VoteCategory(int required) {
        this.required = required;
    }

    /**
     * 把一个角色归入某栏。分类是<b>全覆盖</b>的（对齐宿主 LightningDraftState 的四池划分）：
     * 正牌杀手→狼；警长阵营→警；其余所有非乘客（含杀手方中立、带击杀能力的中立、以及
     * {@code isInnocent=false} 但没显式标 {@code isNeutrals} 的职业——宿主中立池的
     * {@code (!canUseKiller && !isInnocent) || isNeutrals} 同款兜底）→中立；剩下的乘客→平民。
     * 此前最后一类返回 {@code null} 会把这类职业整个丢出投票列表。
     */
    public static VoteCategory classify(SRERole role) {
        if (role.isKiller()) {
            return KILLER;
        }
        if (role.isVigilanteTeam()) {
            return POLICE;
        }
        if (!role.isInnocent() || role.isNeutrals()) {
            return NEUTRAL;
        }
        return CIVILIAN;
    }

    public static VoteCategory byOrdinal(int ordinal) {
        VoteCategory[] values = values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : null;
    }
}
