package com.mozzarella.entity;

import java.util.EnumSet;
import java.util.List;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/**
 * 假玩家的【举刀冲锋】：附近有人时举起刀朝最近的那个人直冲过去。
 *
 * <p><b>只有手持物选到「冲刺蓄力刀」（{@link FakerDummyEntity#HELD_RUSH_KNIFE}）那一档才会跑。</b>
 * 它和「蓄力状态刀」外观完全一样——都是举刀待捅的姿势——区别只在会不会动。
 * 伪造家用 Shift+技能键循环到哪一档，放出来的就是哪一种，两者的取舍留给他自己：
 * 站着的那具更容易被当成蹲点的人，冲过来的这具更吓人但也更容易暴露"这不是人"。</p>
 *
 * <p>这是假人身上唯一一段"主动"的行为，也是它最像人的一段——随机游荡怎么看都像个
 * 发呆的 NPC，而一个举着刀朝你跑过来的人，谁也不会先停下来想它是真是假。
 * 冲到跟前就停下，站在那儿举着刀看着你，等间隔过去再来一次。</p>
 *
 * <p>它<b>什么也做不了</b>：假人从头到尾没有攻击判定（{@code ATTACK_DAMAGE} 是 0，
 * 也没有任何攻击 goal），冲到脸上也只是站着。整套动作纯粹是吓人用的——
 * 而被吓到的人只要动手，就正好踩进【嗤笑面具 + 锁视线】那套惩罚，还给
 * {@code fakerDummyFearKillHits} 那条恐惧致死记上一笔。</p>
 *
 * <p>目标不含伪造家自己：假人扭头冲向主人，等于当众指认了主人是谁。</p>
 */
public class FakerDummyChargeGoal extends Goal {

    /** 冲到这么近就算到了，停下来站着。 */
    private static final double REACH = 2.0;

    /**
     * 单次冲锋的时间上限（刻）。不做成配置项——它不是玩法参数，只是一道保险：
     * 目标要是绕着柱子跑，别让假人把整条命都耗在追人上。
     */
    private static final int MAX_CHARGE_TICKS = 10 * 20;

    private final FakerDummyEntity dummy;

    private Player target;

    /**
     * 这两个都是<b>时刻点</b>而不是倒计时，因为本 goal 的回调不是每刻都跑：
     * {@code Mob#serverAiStep} 只在偶数刻走完整的 {@code goalSelector.tick()}
     * （也就是重问 {@code canUse}/{@code canContinueToUse} 的那一趟），奇数刻只
     * 招呼一声正在跑的 goal。拿计数器自减，走出来的时长会正好是配置值的两倍。
     */
    private int chargeDeadline;
    private int nextChargeTick;

    public FakerDummyChargeGoal(FakerDummyEntity dummy) {
        this.dummy = dummy;
        // 抢下 MOVE 和 LOOK 两把锁，随机游荡与随机张望才会让位（它们的优先级排在本 goal 之后）
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (dummy.getHeld() != FakerDummyEntity.HELD_RUSH_KNIFE || dummy.isDying()) {
            return false;
        }
        if (dummy.tickCount < nextChargeTick) {
            return false;
        }
        target = nearest(Math.max(1, cfg.fakerDummyChargeRadius));
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (target == null || dummy.isDying()
                || dummy.getHeld() != FakerDummyEntity.HELD_RUSH_KNIFE) {
            return false;
        }
        if (!isEligible(target) || dummy.tickCount >= chargeDeadline) {
            return false;
        }
        // 追出触发半径的一倍半就放弃：既让它敢追一段，又不至于跨半张图咬着人不放
        double giveUp = MozzarellaConfig.get().fakerDummyChargeRadius * 1.5;
        double distanceSqr = dummy.distanceToSqr(target);
        return distanceSqr > REACH * REACH && distanceSqr < giveUp * giveUp;
    }

    @Override
    public void start() {
        chargeDeadline = dummy.tickCount + MAX_CHARGE_TICKS;
        repath();
    }

    /**
     * 要求每刻都调 {@code tick()}：默认只在偶数刻调，转头会变成一顿一顿的，
     * 而“朝你直冲过来”这个动作全靠转头跟得上人才吓人。
     */
    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (target == null) {
            return;
        }
        dummy.getLookControl().setLookAt(target, 30.0F, 30.0F);
        // 每 4 刻重算一次路径就够了：目标是人，走位没那么碎，天天重算只是白烧寻路预算
        if (dummy.tickCount % 4 == 0) {
            repath();
        }
    }

    @Override
    public void stop() {
        dummy.getNavigation().stop();
        nextChargeTick = dummy.tickCount
                + Math.max(0, MozzarellaConfig.get().fakerDummyChargeIntervalSeconds) * 20;
        target = null;
    }

    private void repath() {
        double speed = Math.max(10, MozzarellaConfig.get().fakerDummyChargeSpeedPercent) / 100.0;
        dummy.getNavigation().moveTo(target, speed);
    }

    /** 半径内最近的一个合格目标。 */
    private Player nearest(double radius) {
        List<Player> nearby = dummy.level().getEntitiesOfClass(Player.class,
                dummy.getBoundingBox().inflate(radius), this::isEligible);
        Player best = null;
        double bestSqr = radius * radius;
        for (Player candidate : nearby) {
            double distanceSqr = dummy.distanceToSqr(candidate);
            if (distanceSqr <= bestSqr) {
                bestSqr = distanceSqr;
                best = candidate;
            }
        }
        return best;
    }

    /**
     * 能不能冲他：局内活人、不是伪造家自己、且看得见。
     *
     * <p>要求视线通畅是为了别隔着墙冲——假人自己撞在墙上原地蹬腿，比不动还假。</p>
     */
    private boolean isEligible(Player candidate) {
        return candidate != null
                && candidate.isAlive()
                && !candidate.getUUID().equals(dummy.getOwnerUuid())
                && GameUtils.isPlayerAliveAndSurvival(candidate)
                && dummy.getSensing().hasLineOfSight(candidate);
    }
}
