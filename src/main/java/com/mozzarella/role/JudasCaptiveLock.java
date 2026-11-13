package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;

import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;

/**
 * 2.4.0：被噬影（禁锢）期间<b>不能说话、不能使用物品</b>。
 *
 * <p>分两半实现，各用最合适的机制：</p>
 * <ul>
 *   <li><b>说话</b>：语音那半边交给宿主的 {@code ModEffects.VOICE_SILENCE}
 *       （宿主语音插件认它，沉默者职业在用）；文字聊天在这个类里用
 *       {@code ServerMessageEvents.ALLOW_CHAT_MESSAGE} 直接拦掉。</li>
 *   <li><b>使用物品</b>：宿主的 {@code ModEffects.USED_BANED}（宿主 60 多个职业数据在用的
 *       "禁止使用物品"）由 {@link JudasShadow} 每刻续期；这里再补一层 Fabric 事件兜底，
 *       把右键物品、右键方块与左键攻击一并按掉——效果那层只拦"使用"，不拦"攻击"。</li>
 * </ul>
 *
 * <p>只认<b>被噬影者</b>（{@link JudasShadow#isCaptive}），绝不会拦到噬影者本人身上；
 * 判定是服务端的权威表，客户端那份不存在也不影响（服务端拒绝即可）。</p>
 */
public final class JudasCaptiveLock {

    private JudasCaptiveLock() {
    }

    public static void register() {
        // 右键物品
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (isLocked(player) && MozzarellaConfig.get().judasCaptiveBlockItems) {
                return InteractionResultHolder.fail(stack);
            }
            return InteractionResultHolder.pass(stack);
        });

        // 右键方块（开门 / 按钮 / 工作台之类）
        UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
            if (isLocked(player) && MozzarellaConfig.get().judasCaptiveBlockItems) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 左键攻击：效果层不管这个，被禁锢还能捅人就说不通了
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (isLocked(player) && MozzarellaConfig.get().judasCaptiveBlockItems) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // 文字聊天
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, params) ->
                !(isLocked(sender) && MozzarellaConfig.get().judasCaptiveBlockChat));
    }

    /** 这名玩家此刻是否被"禁言/禁物品"锁着（只在服务端有权威判定）。 */
    private static boolean isLocked(net.minecraft.world.entity.player.Player player) {
        if (!(player instanceof ServerPlayer sp)) {
            return false;
        }
        if (!player.isAlive()) {
            return false;
        }
        return JudasShadow.isCaptive(sp);
    }
}
