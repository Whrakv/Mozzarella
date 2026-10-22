package com.mozzarella.skill;

import com.mozzarella.config.MozzarellaConfig;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;

import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * 让职业技能的冷却时长走 {@link MozzarellaConfig} 配置、并且<b>即时生效</b>的通用助手。
 *
 * <p>约定：本模组以后所有角色的技能冷却都应做成可配。做法是给 {@link MozzarellaConfig}
 * 加一个"冷却秒数"字段，然后在注册技能时：</p>
 * <pre>{@code
 * int cd = MozzarellaConfig.get().someCooldownSeconds;
 * RoleSkill.register(role, RoleSkill.skill(id, key, handler)
 *         .cooldownSeconds(cd)                                   // 注册时读一次：仅决定 HUD 进度条分母
 *         .customAnnounce(SkillCooldowns.live(c -> c.someCooldownSeconds)) // 用后实时覆盖冷却门槛
 *         .showOnHud(true)
 *         .build());
 * }</pre>
 *
 * <p>原理：{@code RoleSkill.useUnified} 里，announce 回调在 {@code markSkillUsed}
 * （它按注册时的固定冷却写入 {@code state.cooldown}）<b>之后</b>执行，因此在回调里再次
 * {@code setSkillCooldown} 就能用配置里的实时值覆盖冷却门槛与倒计时文本——两者都读
 * {@code state.cooldown}。仅 HUD 进度条分母仍取注册时的固定值，故会话中途改冷却时进度条
 * 比例会略有偏差，重进世界即对齐。</p>
 */
public final class SkillCooldowns {

    private SkillCooldowns() {
    }

    /**
     * 生成一个 announce 回调：技能成功释放后，把冷却设为配置里的实时秒数。
     *
     * @param secondsGetter 从 {@link MozzarellaConfig} 取该技能冷却秒数
     */
    public static Consumer<RoleSkill.AnnounceInfo.AnnounceContext> live(ToIntFunction<MozzarellaConfig> secondsGetter) {
        return ctx -> {
            int ticks = Math.max(0, secondsGetter.applyAsInt(MozzarellaConfig.get())) * 20;
            SREAbilityPlayerComponent.KEY.get(ctx.player()).setSkillCooldown(ctx.definition().id(), ticks);
        };
    }
}
