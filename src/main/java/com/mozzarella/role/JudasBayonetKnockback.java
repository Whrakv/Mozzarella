package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 暗仪刺刀左键击退——照宿主警棍 {@code BatonHandler} 的范式走 {@link AttackEntityCallback}，
 * 那是宿主自己认可的可靠攻击钩子，不依赖攻击力度判定、不会漏触发。
 *
 * <p>只击退、不致死：这把刀的杀伤走的是遁影期间的暗影标记，左键纯粹是把人推开——
 * 配一声原版的击退音（{@code entity.player.attack.knockback}），让两边都知道这一下打着了。</p>
 */
public final class JudasBayonetKnockback {

    private JudasBayonetKnockback() {
    }

    public static void register() {
        AttackEntityCallback.EVENT.register(JudasBayonetKnockback::onAttack);
    }

    private static InteractionResult onAttack(Player attacker, Level level, InteractionHand hand,
            Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(attacker instanceof ServerPlayer judas) || !(entity instanceof ServerPlayer victim)) {
            return InteractionResult.PASS;
        }
        if (!judas.getItemInHand(hand).is(ModItems.SHADOW_BAYONET)) {
            return InteractionResult.PASS;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(judas) || !GameUtils.isPlayerAliveAndSurvival(victim)) {
            return InteractionResult.PASS;
        }

        int level2 = Math.max(0, MozzarellaConfig.get().judasBayonetKnockback);
        if (level2 > 0) {
            // 与原版击退附魔同量级：每级约 0.5 的水平冲量。
            victim.knockback(0.5F * level2, judas.getX() - victim.getX(), judas.getZ() - victim.getZ());
            // <b>这一行不能省</b>：knockback() 只改服务端自己那份速度，客户端根本不知道。
            // 速度包是 ServerEntity.sendChanges 里靠 hurtMarked 发的（knockback 只置 hasImpulse），
            // 而玩家的移动是客户端说了算——不置位就等于什么也没发生，下一个位置包直接把它抹平。
            // 宿主的警棍看着也没置位，那是因为它先 hurt() 了一下，markHurt() 顺手把 hurtMarked 打开了；
            // 我们这把刀不扣血，就得自己来（宿主双节棍、猎人武器、逃脱抓钩全是自己置的）。
            victim.hurtMarked = true;
        }
        // 原版的<b>击退</b>声（entity.player.attack.knockback），照 Player#attack 里冲刺攻击那句
        // 原样来：在<b>攻击者</b>脚下、用他的 SoundSource、1.0 / 1.0。两人本来就贴着，
        // 挨打的那位一样听得见。
        //
        // 放在击退等级判断<b>之外</b>：管理员把击退调成 0 时这一刀仍然"打中了"
        // （它照样吃掉了这次攻击），不该变成一记无声的空挥。
        level.playSound(null, judas.getX(), judas.getY(), judas.getZ(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, judas.getSoundSource(), 1.0f, 1.0f);

        // 吃掉这次攻击：不走原版扣血，这把刀的杀伤只来自暗影标记。
        return InteractionResult.FAIL;
    }
}
