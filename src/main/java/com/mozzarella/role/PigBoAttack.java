package com.mozzarella.role;

import com.mozzarella.item.ModItems;
import com.mozzarella.item.EarthWhipItem;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.vote.VoteCategory;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import io.wifi.starrailexpress.SRE;
import io.wifi.starrailexpress.api.replay.GameReplayManager;
import io.wifi.starrailexpress.api.replay.GameReplayUtils;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SREPlayerPsychoComponent;
import io.wifi.starrailexpress.cca.SREWeakArmorPlayerComponent;
import io.wifi.starrailexpress.event.OnShieldBroken;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.BreakArmorPayload;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import org.agmas.noellesroles.init.ModEffects;

/** 大地之鞭：左键仅处决被转化者，右键刀式蓄力转化/处决。 */
public final class PigBoAttack {
    public static final ResourceLocation WHIP_DEATH =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "earth_whip");
    private static final ResourceLocation WHIP_CRACK_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "earth_whip_crack");
    public static final SoundEvent WHIP_CRACK = SoundEvent.createVariableRangeEvent(WHIP_CRACK_ID);
    private static final ResourceLocation WHIP_WINDUP_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "earth_whip_windup");
    public static final SoundEvent WHIP_WINDUP = SoundEvent.createVariableRangeEvent(WHIP_WINDUP_ID);

    private PigBoAttack() {}

    public static void register() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, WHIP_CRACK_ID, WHIP_CRACK);
        Registry.register(BuiltInRegistries.SOUND_EVENT, WHIP_WINDUP_ID, WHIP_WINDUP);
        AttackEntityCallback.EVENT.register(PigBoAttack::leftClick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(PigBoAttack::tickCooldownReturns);
    }

    private static InteractionResult leftClick(net.minecraft.world.entity.player.Player player, Level level,
            InteractionHand hand, Entity entity, EntityHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().is(ModItems.EARTH_WHIP))
            return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer attacker) || !(entity instanceof ServerPlayer target))
            return InteractionResult.FAIL;
        attackLeft(attacker, target);
        return InteractionResult.FAIL;
    }

    /** 普通左键回调与扩展距离的请求共用同一套服务端校验和效果。 */
    public static void attackLeft(ServerPlayer attacker, ServerPlayer target) {
        if (!attacker.getMainHandItem().is(ModItems.EARTH_WHIP)
                || !PigBoRole.isPigBo(attacker) || !GameUtils.isPlayerAliveAndSurvival(attacker)
                || !GameUtils.isPlayerAliveAndSurvival(target) || attacker.hasEffect(ModEffects.SAFE_TIME)
                // 【辘轳首·伸长】且道具从视角处发出时，距离与视线都从镜头那里算
                || PigBoNeck.reach(attacker, target) > Math.max(1, MozzarellaConfig.get().pigBoWhipLeftRange)
                || !PigBoNeck.canSee(attacker, target)) return;
        Level level = attacker.level();
        if (PigBoConversion.isConverted(target)) {
            playWhipSound(level, target);
            GameUtils.killPlayer(target, true, attacker, WHIP_DEATH);
        }
    }

    public static void rightClick(ServerPlayer attacker, ServerPlayer target) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(attacker.level());
        if (game == null || !game.isRunning() || game.getRole(attacker) == null
                || !GameUtils.isPlayerAliveAndSurvival(attacker)
                || !GameUtils.isPlayerAliveAndSurvival(target)
                || PigBoNeck.reach(attacker, target) > Math.max(1, MozzarellaConfig.get().pigBoWhipRightRange)
                || attacker.hasEffect(ModEffects.SAFE_TIME)
                || attacker.hasEffect(ModEffects.USED_BANED)
                || org.agmas.noellesroles.content.effects.StatusAilmentHandler.isIntellectLocked(attacker)
                || attacker.getCooldowns().isOnCooldown(ModItems.EARTH_WHIP)) return;
        boolean pigBo = PigBoRole.ID.equals(game.getRole(attacker).identifier());
        if (pigBo && killerOrNeutral(target)) {
            SRERole victimRole = game.getRole(target);
            boolean independentNeutral = victimRole != null
                    && VoteCategory.classify(victimRole) == VoteCategory.NEUTRAL
                    && !victimRole.isNeutralForKiller()
                    && !PigBoConversion.isConverted(target);
            com.mozzarella.util.KillSettlement.request(target, true, attacker, WHIP_DEATH, false, outcome -> {
                if (independentNeutral && outcome.confirmed()) {
                    SREPlayerShopComponent.KEY.get(attacker).addToBalance(100);
                    attacker.displayClientMessage(Component.translatable("message.mozzarella.pig_bo.neutral_kill_reward")
                            .withStyle(ChatFormatting.LIGHT_PURPLE), true);
                }
            });
        } else {
            if (!consumeConversionShield(attacker, target)
                    && !consumeSansiSixthSense(attacker, target, game)
                    && PigBoConversion.convert(attacker, target, pigBo)) {
                recordConversion(attacker, target);
                ItemStack whip = attacker.getMainHandItem();
                EarthWhipItem.prepareDurability(whip);
                EarthWhipItem.consumeUse(whip, attacker);
            }
        }
        attacker.swing(InteractionHand.MAIN_HAND);
        int cooldownTicks = Math.max(0, MozzarellaConfig.get().pigBoWhipCooldownSeconds) * 20;
        if (cooldownTicks > 0) attacker.getCooldowns().addCooldown(ModItems.EARTH_WHIP, cooldownTicks);
    }

    private static boolean killerOrNeutral(ServerPlayer target) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(target.level());
        SRERole role = game == null ? null : game.getRole(target);
        if (role == null) return false;
        VoteCategory category = VoteCategory.classify(role);
        return category == VoteCategory.KILLER || category == VoteCategory.NEUTRAL;
    }

    /** 转化绕过宿主死亡入口，故在破盾后补走小骑士原有的一次性免死判定。 */
    private static boolean consumeSansiSixthSense(ServerPlayer attacker, ServerPlayer target,
            SREGameWorldComponent game) {
        if (PigBoConversion.isConverted(target)) return false;
        SRERole role = game.getRole(target);
        return role instanceof SansiRole sansi && !sansi.allowDeath(target, attacker, WHIP_DEATH, true);
    }

    /** 与宿主刀相同，一次命中只消耗一层护盾；护盾挡住本次转化。 */
    private static boolean consumeConversionShield(ServerPlayer attacker, ServerPlayer target) {
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(target);
        if (armor != null && armor.hasArmor()) {
            // 不走死亡入口：持鞭的好人也能破盾，附近有“那个”时的击杀限制不会误挡转化。
            armor.consumeArmor();
            reportShieldBreak(attacker, target, "message.bartender.armor_broke_self");
            return true;
        }

        SREWeakArmorPlayerComponent weakArmor = SREWeakArmorPlayerComponent.KEY.get(target);
        if (weakArmor != null && weakArmor.getWeakArmor() > 0) {
            weakArmor.consumeWeakArmor();
            reportShieldBreak(attacker, target, "message.bartender.weak_armor_broke_self");
            return true;
        }

        SREPlayerPsychoComponent psycho = SREPlayerPsychoComponent.KEY.get(target);
        if (psycho != null && psycho.getPsychoTicks() > 0 && psycho.getArmour() > 0) {
            psycho.setArmour(psycho.getArmour() - 1);
            reportShieldBreak(attacker, target, "message.bartender.armor_broke_self");
            return true;
        }
        return false;
    }

    /** 弱护盾与疯狂护甲也必须挡住转化；补齐宿主破盾反馈。 */
    private static void reportShieldBreak(ServerPlayer attacker, ServerPlayer target, String messageKey) {
        target.displayClientMessage(Component.translatable(messageKey).withStyle(ChatFormatting.YELLOW), true);
        target.playNotifySound(TMMSounds.ITEM_PSYCHO_ARMOUR, SoundSource.PLAYERS, 5f, 1f);
        if (SRE.REPLAY_MANAGER != null) {
            SRE.REPLAY_MANAGER.breakArmor(target.getUUID());
            SRE.REPLAY_MANAGER.recordPlayerNotKilled(attacker, target, WHIP_DEATH);
        }
        ServerPlayNetworking.send(attacker, new BreakArmorPayload(target.getX(), target.getY(), target.getZ()));
        OnShieldBroken.EVENT.invoker().onShieldBroken(target, attacker);
        GameUtils.recordPlayerKill(attacker, target, WHIP_DEATH, false);
    }

    private static void recordConversion(ServerPlayer attacker, ServerPlayer target) {
        if (SRE.REPLAY_MANAGER != null) {
            SRE.REPLAY_MANAGER.recordCustomEvent(Component.translatable("replay.mozzarella.pig_bo.converted",
                    GameReplayUtils.getReplayPlayerDisplayText(attacker, true),
                    GameReplayManager.getTargetEntityText(attacker.serverLevel(), target)));
        }
    }

    private static void playWhipSound(Level level, ServerPlayer target) {
        level.playSound(null, target.getX(), target.getY(), target.getZ(), WHIP_CRACK,
                SoundSource.PLAYERS, 1f, 1f);
    }

    // ==================== 击杀「那个」后的冷却返还（照三四【第六感】那套） ====================

    /** 待返还：攻击者 UUID →（武器, 可执行游戏刻）。 */
    private static final java.util.Map<java.util.UUID, PendingReturn> PENDING_RETURN = new java.util.HashMap<>();

    private record PendingReturn(net.minecraft.world.item.Item item, long dueGameTime) {
    }

    /**
     * 把"返还武器冷却"排进延迟队列。
     *
     * <p>触发点是 {@link PigBoConversion#register()} 里挂的死亡事件：<b>只有不是大地之鞭的击杀才返还</b>
     * （鞭子自己处决「那个」时照常吃冷却），返还的也就是击杀者当时手上那件武器。</p>
     *
     * <p>不能当场返：宿主 {@code killPlayer} 是在击杀判定之后才给武器上冷却的，此刻读到的剩余冷却
     * 恒为 0（右键那条我们自己也在这之后才给鞭子上冷却）。延迟 2 tick，等冷却就位再按剩余比例返还。
     * 配置为 0（默认）时什么都不做。</p>
     */
    public static void queueCooldownReturn(ServerPlayer attacker) {
        if (MozzarellaConfig.get().pigBoConvertedKillCooldownReturnPct <= 0) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }
        PENDING_RETURN.put(attacker.getUUID(),
                new PendingReturn(weapon.getItem(), attacker.serverLevel().getGameTime() + 2));
    }

    /** 每 tick 消费到期项：把武器剩余冷却按配置百分比还回去（100% = 直接清掉）。 */
    public static void tickCooldownReturns(net.minecraft.server.MinecraftServer server) {
        if (PENDING_RETURN.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        var it = PENDING_RETURN.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            PendingReturn pending = entry.getValue();
            if (now < pending.dueGameTime()) {
                continue;
            }
            it.remove();
            ServerPlayer attacker = server.getPlayerList().getPlayer(entry.getKey());
            if (attacker == null || !(attacker.getCooldowns() instanceof CooldownQueryDuck duck)) {
                continue;
            }
            int remaining = duck.mozzarella$remainingTicks(pending.item());
            if (remaining <= 0) {
                continue;
            }
            int pct = Math.max(0, Math.min(100, MozzarellaConfig.get().pigBoConvertedKillCooldownReturnPct));
            int back = Math.max(1, remaining * pct / 100);
            attacker.getCooldowns().addCooldown(pending.item(), Math.max(1, remaining - back));
        }
    }

}
