package com.mozzarella.role.meruru;

/**
 * 【被动·魔女体质】——<b>尚未实现</b>（下一步）。
 *
 * <p>计划（已核过宿主接口）：</p>
 * <ol>
 *   <li>她在存活状态下被击杀时<b>照常死一次</b>（这样杀手照常拿 100 金币、对局照常加时、
 *       宿主照常生成真尸体），在 {@code OnPlayerDeathWithKiller} 里把那一具尸体的
 *       {@code PlayerBodyEntityComponent} 就地改造成<b>假尸体</b>
 *       （{@code isFakeBody=true}、{@code nonInteractable=true}、{@code vultured=true}、
 *       {@code deathReason=mozzarella:hikami_meruru_alive}）。</li>
 *   <li>每 tick 盯着她：{@code meruruFakeParticleSeconds} 后在尸体位置冒少量绿色粒子；
 *       {@code meruruReviveSeconds} 后用 {@code GameUtils.revivePlayer(sp, x, y, z)} 原地复活，
 *       并清掉假尸体。</li>
 *   <li>假死期间再被打到 → 真死：清掉假尸体、宿主正常生成真尸体、不给击杀者金币
 *       （{@code ShouldGiveKillerBalance} 返回 false）。</li>
 *   <li>结算：{@code AllowGameEnd.EVENT_END} 在她假死时把 {@code KILLERS} 打成 {@code NONE}
 *       （独立获胜中立的判定不挂这里，按用户口径它们照常能赢）。</li>
 *   <li>假死期间的"不能说话"用宿主的 {@code VOICE_SILENCE} + 聊天拦截；"不能移动"靠每 tick
 *       把她钉回尸体位置（旁观者无法用原版手段锁住）。</li>
 * </ol>
 */
public final class MeruruFakeDeath {

    private MeruruFakeDeath() {
    }

    /** 目前是空实现：功能片 S3 落地前不挂任何事件。 */
    public static void register() {
        // TODO(S3): 死亡拦截 / 假尸体改造 / 复活计时 / 结算拦截 / 直觉抑制
    }
}
