package com.mozzarella.mixin;

import com.mozzarella.athlete.AthleteTracker;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import org.agmas.noellesroles.commands.BroadcastCommand;
import org.agmas.noellesroles.role_data.innocence.AthleteRoleData;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.role.ModRoles;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 运动员改造（整合自 Koishi 附属模组，效果不变）：在运动员组件 tick 上叠加四套机制——
 * <ul>
 *   <li><b>雪人四项</b>：睡觉 + 累计冲刺 1000 米 + 喝雪碧 + 吃巧乐兹，四项集齐全场播报，可重复完成；</li>
 *   <li><b>冲刺里程碑</b>：每累计冲刺 1000 米 +50 金币；进度写入 {@link SREAbilityPlayerComponent} 供 HUD 显示；</li>
 *   <li><b>心跳加快</b>：持续奔跑 50s，或饮食不健康（雪碧+巧乐兹 10s 内组合）30s 后，施加
 *       {@link com.mozzarella.ModEffects#HEART_RACING}（FOV 脉冲 + 附近心跳声）；</li>
 *   <li><b>心情冻结</b>：触发心跳的同时无条件施加 {@link ModEffects#MOOD_DRAIN_IMMUNITY} 30s。</li>
 * </ul>
 *
 * <p>版本适配（一）：原代码用已移除的 {@code SRERole.getCooldownComponent(p)} 写冲刺进度，改为
 * {@code SREAbilityPlayerComponent.KEY.get(p)}（同一组件）。</p>
 *
 * <p>版本适配（二，SRE 4.3.6 / <code>967214b9</code>）：宿主把各职业的每人状态从 CCA 组件
 * （{@code game.roles.*.XxxPlayerComponent}）迁到了新的 <b>RoleData</b> 体系
 * （{@code role_data.*.XxxRoleData extends SimpleRoleData}），运动员是已迁走的那一批，
 * {@code AthletePlayerComponent} <b>整个类没了</b>。所幸 {@code SimpleRoleData} 同样有
 * {@code init()} / {@code serverTick()} / {@code getPlayer()}，本 mixin 换个挂载目标即可，逻辑一行没动。</p>
 *
 * <p>这次迁移是<b>进行中</b>的：{@code game/roles/killer/} 下从 34 个目录缩到 13 个，
 * 剩下的迟早也会搬。凡是挂在 {@code XxxPlayerComponent} 上的 mixin 每次同步宿主都要复查一遍。</p>
 */
@Mixin(AthleteRoleData.class)
public class AthleteSprintMixin {

    private static final int BUFF_DURATION = 30 * 20;
    private static final int SPRINT_NEEDED = 50 * 20;
    private static final int SPRINT_COOLDOWN = 10 * 20;
    private static final int COMBO_WINDOW = 10 * 20;
    private static final long SENTINEL = -999999;

    @Unique private double sprintDist, prevX, prevZ;
    @Unique private boolean posInit;
    @Unique private long spriteTick = SENTINEL, qiaoleziTick = SENTINEL;
    @Unique private int sprintTimer, sprintGrace, sprintCd, heartRacingTimer, foodRacingDelay;
    @Unique private boolean flagSleep, flagSprint, flagSprite, flagQiaolezi, heartRacingPending;
    @Unique private boolean heartRacingFromSprint, wasSleeping, hadHeartRacing;

    @Inject(method = "init", at = @At("TAIL"))
    private void mozzarella$reset(CallbackInfo ci) {
        sprintDist = 0; posInit = false; spriteTick = qiaoleziTick = SENTINEL;
        sprintTimer = sprintGrace = sprintCd = heartRacingTimer = foodRacingDelay = 0;
        flagSleep = flagSprint = flagSprite = flagQiaolezi = heartRacingPending = false;
        wasSleeping = hadHeartRacing = false;
        Player p = ((AthleteRoleData) (Object) this).getPlayer();
        // 清除上局残留的饮食事件（防止跨局污染）
        AthleteTracker.pendingSprite.remove(p.getUUID());
        AthleteTracker.pendingQiaolezi.remove(p.getUUID());
        SREAbilityPlayerComponent c = SREAbilityPlayerComponent.KEY.get(p);
        c.charges = 0; c.maxCharges = 1000;
    }

    @Inject(method = "serverTick", at = @At("HEAD"))
    private void mozzarella$tick(CallbackInfo ci) {
        Player player = ((AthleteRoleData) (Object) this).getPlayer();
        if (!(player instanceof ServerPlayer sp)) return;
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(player.level());
        if (gw == null || !gw.isRunning() || !gw.isRole(player, ModRoles.ATHLETE)) return;
        if (!GameUtils.isPlayerAliveAndSurvival(player)) return;

        // === 睡眠完成检测（玩家从入睡→醒来即记录） ===
        boolean sleeping = player.isSleeping();
        if (wasSleeping && !sleeping) {
            flagSleep = true;
        }
        wasSleeping = sleeping;

        // === 饮食检测 ===
        if (AthleteTracker.pendingSprite.remove(sp.getUUID())) {
            flagSprite = true; spriteTick = player.level().getGameTime(); tryCombo(sp);
        }
        if (AthleteTracker.pendingQiaolezi.remove(sp.getUUID())) {
            flagQiaolezi = true; qiaoleziTick = player.level().getGameTime(); tryCombo(sp);
        }

        // === 连跑（撞墙短暂停顿不重置，2s 宽容期） ===
        if (sprintCd > 0) sprintCd--;
        else if (player.isSprinting()) {
            sprintTimer++; sprintGrace = 40;
            if (sprintTimer >= SPRINT_NEEDED) {
                applyHeartRacing(sp, true); sprintTimer = 0; sprintCd = SPRINT_COOLDOWN;
            }
        } else if (sprintGrace > 0) {
            sprintGrace--; // 撞墙/转向短暂停顿不会重置
        } else {
            sprintTimer = 0;
        }

        // === 心跳加快 (HEART_RACING 标记 + FOV + 心跳音) ===
        if (heartRacingTimer > 0) {
            hadHeartRacing = true;
            if (!player.hasEffect(com.mozzarella.ModEffects.HEART_RACING))
                player.addEffect(new MobEffectInstance(com.mozzarella.ModEffects.HEART_RACING,
                    heartRacingTimer + 20, 0, true, false, false));
            if (heartRacingTimer % 40 == 0) {
                var soundHolder = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                        .wrapAsHolder(SoundEvents.WARDEN_HEARTBEAT);
                for (var p : sp.serverLevel().players()) {
                    double dist = p.distanceTo(sp);
                    if (dist <= 3.0 && p.connection != null) {
                        float vol = 0.8f * (1.0f - (float) (dist / 3.0));
                        p.connection.send(new ClientboundSoundPacket(
                            soundHolder, SoundSource.PLAYERS, sp.getX(), sp.getY(), sp.getZ(),
                            vol, 1f, sp.getRandom().nextLong()));
                    }
                }
            }
            heartRacingTimer--;
        } else if (hadHeartRacing) {
            player.removeEffect(com.mozzarella.ModEffects.HEART_RACING);
            hadHeartRacing = false;
        }
        // 饮食触发：30s 延迟后启动心跳（结束时检测是否已有心跳）
        if (heartRacingPending) {
            foodRacingDelay--;
            if (foodRacingDelay <= 0) {
                heartRacingPending = false;
                if (heartRacingTimer <= 0) {
                    heartRacingTimer = BUFF_DURATION;
                    player.displayClientMessage(Component.translatable("hud.mozzarella.heart_racing_food")
                        .withStyle(net.minecraft.ChatFormatting.RED), true);
                }
            }
        }

        // === 雪人四项 (可重复完成) ===
        if (flagSleep && flagSprint && flagSprite && flagQiaolezi) {
            flagSleep = flagSprint = flagSprite = flagQiaolezi = false;
            var msg = Component.translatable("message.mozzarella.athlete_all_four")
                .withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x4169E1).withBold(true));
            sp.server.getPlayerList().getPlayers()
                .forEach(p -> BroadcastCommand.BroadcastMessage(p, msg));
            var soundHolder = net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                    .wrapAsHolder(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
            sp.server.getPlayerList().getPlayers().forEach(p -> {
                if (p.connection != null) p.connection.send(new ClientboundSoundPacket(
                    soundHolder, SoundSource.MASTER, p.getX(), p.getY(), p.getZ(), 1f, 1.5f, p.getRandom().nextLong()));
            });
        }

        // === 冲刺追踪 ===
        if (!posInit) { prevX = player.getX(); prevZ = player.getZ(); posInit = true; return; }
        if (!player.isSprinting()) { prevX = player.getX(); prevZ = player.getZ(); return; }
        double moved = Math.sqrt(Math.pow(player.getX() - prevX, 2) + Math.pow(player.getZ() - prevZ, 2));
        // 正常情况下冲刺每 tick ~0.28 格，上限 2 格防止传送误计
        sprintDist += Math.min(moved, 2.0);
        if (sprintDist >= 1000) {
            sprintDist -= 1000; flagSprint = true;
            SREPlayerShopComponent.KEY.get(player).addToBalance(50);
            player.displayClientMessage(Component.translatable("hud.mozzarella.athlete_milestone")
                .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            if (sp.connection != null) sp.connection.send(new ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(TMMSounds.UI_SHOP_BUY),
                SoundSource.PLAYERS, sp.getX(), sp.getY(), sp.getZ(), 1f, 1f, sp.getRandom().nextLong()));
        }
        prevX = player.getX(); prevZ = player.getZ();
        SREAbilityPlayerComponent c = SREAbilityPlayerComponent.KEY.get(sp);
        if (player.tickCount % 5 == 0) { c.charges = (int) sprintDist; c.maxCharges = 1000; c.sync(); }
    }

    @Unique
    private void tryCombo(ServerPlayer sp) {
        if (spriteTick <= 0 || qiaoleziTick <= 0) return;
        if (!flagSprite || !flagQiaolezi) return;
        if (Math.abs(spriteTick - qiaoleziTick) <= COMBO_WINDOW) {
            applyHeartRacing(sp, false); spriteTick = qiaoleziTick = SENTINEL;
        }
    }

    @Unique
    private void applyHeartRacing(Player p, boolean fromSprint) {
        // 心情冻结：无条件施加，与心跳状态无关
        p.addEffect(new MobEffectInstance(ModEffects.MOOD_DRAIN_IMMUNITY, BUFF_DURATION, 0, true, false, false));
        p.displayClientMessage(Component.translatable("hud.mozzarella.mood_freeze")
            .withStyle(net.minecraft.ChatFormatting.BLUE), true);
        if (fromSprint) {
            // 冲刺：无心跳时立即开始
            if (heartRacingTimer <= 0) {
                heartRacingPending = false;
                heartRacingTimer = BUFF_DURATION;
                p.displayClientMessage(Component.translatable("hud.mozzarella.heart_racing_sprint")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
            }
        } else {
            // 饮食：30s 后触发（结束时才检测是否已有心跳）
            heartRacingPending = true;
            foodRacingDelay = BUFF_DURATION;
        }
        heartRacingFromSprint = fromSprint;
    }
}
