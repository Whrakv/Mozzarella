package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 【魔女爪】——魔女化后的可可左键攻击。指甲变长，命中击退，同一目标累计
 * {@code cocoClawHitsToKill} 下（默认 3）即致死。
 *
 * <p>照宿主警棍 {@code BatonHandler} 的范式走 {@link AttackEntityCallback}——那是宿主自己认可的
 * "可靠攻击钩子"，不依赖攻击力度判定，不会漏触发。累计与致死在 {@link CocoLogic#onClawHit} 里。</p>
 *
 * <p>不要求手持特定物品：魔女化后她的手本身就是武器，空手即可。</p>
 */
public final class CocoClawHandler {

    private CocoClawHandler() {
    }

    public static void register() {
        AttackEntityCallback.EVENT.register(CocoClawHandler::onAttack);
    }

    private static InteractionResult onAttack(Player attacker, Level level, InteractionHand hand,
            Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(attacker instanceof ServerPlayer coco) || !(entity instanceof ServerPlayer victim)) {
            return InteractionResult.PASS;
        }
        if (!CocoLogic.isWitchActive(coco)) {
            return InteractionResult.PASS;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(coco) || !GameUtils.isPlayerAliveAndSurvival(victim)) {
            return InteractionResult.PASS;
        }

        int level2 = Math.max(0, MozzarellaConfig.get().cocoClawKnockback);
        if (level2 > 0) {
            // 与原版击退附魔同量级：每级约 0.5 的水平冲量。
            victim.knockback(0.5F * level2, coco.getX() - victim.getX(), coco.getZ() - victim.getZ());
            // <b>这一行不能省</b>：knockback() 只改服务端自己那份速度，客户端根本不知道。
            // 速度包是 ServerEntity.sendChanges 里靠 hurtMarked 发的（knockback 只置 hasImpulse），
            // 而玩家的移动是客户端说了算——不置位就等于什么也没发生，下一个位置包直接把它抹平。
            // 宿主的警棍看着也没置位，那是因为它先 hurt() 了一下，markHurt() 顺手把 hurtMarked 打开了；
            // 我们这把刀不扣血，就得自己来（宿主双节棍、猎人武器、逃脱抓钩全是自己置的）。
            victim.hurtMarked = true;
        }
        CocoLogic.onClawHit(coco, victim);
        // 吃掉这次攻击：伤害与致死都由我们接管，不走原版扣血。
        return InteractionResult.FAIL;
    }
}
