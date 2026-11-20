package com.mozzarella.role.sherii;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.SheriiModePayload;
import com.mozzarella.role.TachibanaSheriiRole;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 橘雪莉【怪力】的全部服务端逻辑。
 *
 * <h3>三种力度（切换键改力度，技能键出招）</h3>
 * <ul>
 *   <li><b>轻轻一拳</b>：技能键无反应；空手左键攻击玩家 → 小幅击退，然后共享冷却
 *       {@code sheriiLightCooldownSeconds}（默认 3 秒）。</li>
 *   <li><b>重拳出击</b>：半径 {@code sheriiRange} 格内、需要视线的一名玩家 → 沿准星击飞
 *       {@code sheriiHeavyKnockbackBlocks} 格，并定身（禁移动/禁跳/禁用物品）
 *       {@code sheriiStunSeconds} 秒；冷却 {@code sheriiSharedCooldownSeconds}。</li>
 *   <li><b>全力投掷</b>：同一目标条件 → 把人"抱到头顶" {@code sheriiThrowChargeSeconds} 秒
 *       （倒计时 3/2/1/！！），然后沿她面朝方向抛出 {@code sheriiThrowDistanceBlocks} 格；
 *       抱起瞬间头顶有方块 → 直接失败并进 {@code sheriiNarrowCooldownSeconds} 秒短冷却。</li>
 * </ul>
 *
 * <p>三条力度共用同一条冷却（记在 {@link #SKILL_FORCE} 上），切换力度不动冷却。
 * 被投掷/击飞后的 5 秒内若因<b>掉出世界</b>而死，改按"橘雪莉击杀"结算（走宿主 killPlayer，
 * 因此小脑惩罚/奖励按目标阵营照常判定）。</p>
 */
public final class SheriiRuntime {

    public static final ResourceLocation SKILL_ADJUST =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sherii_adjust");
    public static final ResourceLocation SKILL_FORCE =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sherii_force");

    /** 被扔出车外死亡时的死因。 */
    public static final ResourceLocation THROWN_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sherii_thrown");

    private static final int MODE_LIGHT = 0;
    private static final int MODE_HEAVY = 1;
    private static final int MODE_THROW = 2;

    /** 抱在头上的保持状态。 */
    private record Carry(UUID victim, long throwAt, int lastCountdown) {
    }

    private static final Map<UUID, Integer> MODE = new HashMap<>();
    private static final Map<UUID, Carry> CARRY = new HashMap<>();
    /** 被扔出去的人 → 归因截止刻。 */
    private static final Map<UUID, Long> THROWN_UNTIL = new HashMap<>();
    private static final Map<UUID, UUID> THROWN_BY = new HashMap<>();

    private SheriiRuntime() {
    }

    public static void register(SRERole role) {
        // 顺序很重要：宿主默认选中第 0 条，所以【怪力】必须排在前面，
        // 否则按技能键会打到后面的【力度调整】上。切换键直连 modeSwitch 那条。
        RoleSkill.register(role,
                RoleSkill.skill(SKILL_FORCE, "skill.mozzarella.sherii.force", SheriiRuntime::onForce)
                        .showOnHud(true)
                        .cooldownTicks(0)
                        .build(),
                RoleSkill.skill(SKILL_ADJUST, "skill.mozzarella.sherii.adjust", SheriiRuntime::onAdjust)
                        .modeSwitch(true)
                        .showOnHud(true)
                        .noAnnouncement()
                        .build());

        ServerTickEvents.END_SERVER_TICK.register(SheriiRuntime::tick);

        // 轻拳：空手左键
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (world.isClientSide() || !(player instanceof ServerPlayer attacker)) {
                return InteractionResult.PASS;
            }
            if (!(entity instanceof ServerPlayer victim) || !TachibanaSheriiRole.isSherii(attacker)) {
                return InteractionResult.PASS;
            }
            if (modeOf(attacker) != MODE_LIGHT) {
                return InteractionResult.PASS;
            }
            if (!attacker.getMainHandItem().isEmpty()) {
                return InteractionResult.PASS;
            }
            if (isOnCooldown(attacker) || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                return InteractionResult.PASS;
            }
            MozzarellaConfig cfg = MozzarellaConfig.get();
            // 原版 knockback 内部是"减去给定方向"，所以这里要传"从目标指向雪莉"，
            // 传反了会把人拉到雪莉身边（2.8.17 的 bug）。
            Vec3 away = new Vec3(attacker.getX() - victim.getX(), 0.0, attacker.getZ() - victim.getZ());
            if (away.lengthSqr() < 1.0E-6) {
                away = attacker.getLookAngle().reverse();
            }
            away = away.normalize();
            double strength = Math.max(0.0, cfg.sheriiLightKnockbackBlocks) * 0.45;
            victim.knockback(strength, away.x, away.z);
            victim.hurtMarked = true;
            setCooldown(attacker, cfg.sheriiLightCooldownSeconds * 20);
            playSwingSound(victim);
            recordThrown(attacker, victim);
            return InteractionResult.SUCCESS;
        });

        // 掉出世界：5 秒窗口内改按"橘雪莉击杀"结算
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer victim)) {
                return true;
            }
            Long until = THROWN_UNTIL.get(victim.getUUID());
            if (until == null) {
                return true;
            }
            long now = victim.serverLevel().getGameTime();
            if (now > until) {
                forgetThrown(victim.getUUID());
                return true;
            }
            if (!source.is(net.minecraft.world.damagesource.DamageTypes.FELL_OUT_OF_WORLD)
                    || amount < victim.getHealth()) {
                return true;
            }
            UUID attackerId = THROWN_BY.get(victim.getUUID());
            forgetThrown(victim.getUUID());
            ServerPlayer attacker = attackerId == null || victim.getServer() == null ? null
                    : victim.getServer().getPlayerList().getPlayer(attackerId);
            GameUtils.killPlayer(victim, true, attacker, THROWN_REASON);
            return false;
        });

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset());
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> reset());
    }

    // ==================== 技能 ====================

    /** 切换键：循环力度。 */
    private static boolean onAdjust(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer player = ctx.player();
        if (player == null || ctx.phase() != RoleSkill.Phase.PRESS) {
            return false;
        }
        int next = (modeOf(player) + 1) % 3;
        MODE.put(player.getUUID(), next);
        ServerPlayNetworking.send(player, new SheriiModePayload(next));
        String key = switch (next) {
            case MODE_HEAVY -> "message.mozzarella.sherii.mode_heavy";
            case MODE_THROW -> "message.mozzarella.sherii.mode_throw";
            default -> "message.mozzarella.sherii.mode_light";
        };
        player.displayClientMessage(Component.translatable(key), true);
        return false;
    }

    /** 技能键：按当前力度出招。 */
    private static boolean onForce(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer player = ctx.player();
        if (player == null || ctx.phase() != RoleSkill.Phase.PRESS) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int mode = modeOf(player);
        if (mode == MODE_LIGHT) {
            player.displayClientMessage(Component.translatable("message.mozzarella.sherii.punch_hint"), true);
            return false;
        }
        if (isOnCooldown(player)) {
            return false;
        }
        ServerPlayer target = rayTarget(player, Math.max(1, cfg.sheriiRange));
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.mozzarella.sherii.no_target"), true);
            return false;
        }
        if (mode == MODE_HEAVY) {
            heavyPunch(player, target, cfg);
            return true;
        }
        startThrow(player, target, cfg);
        return true;
    }

    private static void heavyPunch(ServerPlayer player, ServerPlayer target, MozzarellaConfig cfg) {
        Vec3 look = player.getLookAngle();
        double power = Math.max(0.0, cfg.sheriiHeavyKnockbackBlocks) * 0.28;
        target.setDeltaMovement(look.x * power, 0.42, look.z * power);
        target.hurtMarked = true;
        int stun = Math.max(0, cfg.sheriiStunSeconds) * 20;
        if (stun > 0) {
            target.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, stun, 0, false, false, false));
            target.addEffect(new MobEffectInstance(ModEffects.USED_BANED, stun, 0, false, false, false));
            // 禁跳：用宿主自带的跳跃削减效果（原版 JUMP_BOOST 在 1.21.1 没有可直接用的负值档）
            target.addEffect(new MobEffectInstance(ModEffects.JUMP_DECREASE, stun, 3, false, false, false));
        }
        setCooldown(player, Math.max(0, cfg.sheriiSharedCooldownSeconds) * 20);
        playSwingSound(target);
        recordThrown(player, target);
        player.displayClientMessage(Component.translatable("message.mozzarella.sherii.hit",
                target.getGameProfile().getName()), true);
        target.displayClientMessage(Component.translatable("message.mozzarella.sherii.hit_victim"), true);
    }

    /** 抱起：先判头顶空间，再进入 3 秒倒计时。 */
    private static void startThrow(ServerPlayer player, ServerPlayer target, MozzarellaConfig cfg) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos base = player.blockPosition();
        if (!level.isEmptyBlock(base.above(2))) {
            setCooldown(player, Math.max(1, cfg.sheriiNarrowCooldownSeconds) * 20);
            player.displayClientMessage(Component.translatable("message.mozzarella.sherii.narrow"), true);
            return;
        }
        long now = level.getGameTime();
        long throwAt = now + Math.max(1, cfg.sheriiThrowChargeSeconds) * 20L;
        CARRY.put(player.getUUID(), new Carry(target.getUUID(), throwAt, -1));
        player.displayClientMessage(Component.translatable("message.mozzarella.sherii.grab",
                target.getGameProfile().getName()), true);
    }

    // ==================== 每 tick ====================

    private static void tick(MinecraftServer server) {
        if (CARRY.isEmpty()) {
            return;
        }
        long now = server.overworld() == null ? 0L : server.overworld().getGameTime();
        for (UUID carrierId : new ArrayList<>(CARRY.keySet())) {
            Carry carry = CARRY.get(carrierId);
            ServerPlayer carrier = server.getPlayerList().getPlayer(carrierId);
            ServerPlayer victim = server.getPlayerList().getPlayer(carry.victim());

            if (carrier == null || victim == null
                    || !GameUtils.isPlayerAliveAndSurvival(carrier)
                    || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                CARRY.remove(carrierId);
                continue;
            }
            // 被抱者被传送/被别的机制拉走 → 直接结束投掷（用户口径）
            if (victim.distanceTo(carrier) > 6.0) {
                CARRY.remove(carrierId);
                carrier.displayClientMessage(Component.translatable("message.mozzarella.sherii.grab_lost"), true);
                continue;
            }
            // 固定在头顶，只禁移动（不禁攻击/用物品/说话）
            victim.teleportTo(carrier.getX(), carrier.getY() + 1.9, carrier.getZ());
            victim.setDeltaMovement(Vec3.ZERO);
            victim.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, 10, 0, false, false, false));

            long leftTicks = carry.throwAt() - now;
            int leftSeconds = (int) Math.ceil(leftTicks / 20.0);
            if (leftSeconds != carry.lastCountdown() && leftSeconds >= 0) {
                CARRY.put(carrierId, new Carry(carry.victim(), carry.throwAt(), leftSeconds));
                String key = switch (leftSeconds) {
                    case 3 -> "message.mozzarella.sherii.count_3";
                    case 2 -> "message.mozzarella.sherii.count_2";
                    case 1 -> "message.mozzarella.sherii.count_1";
                    case 0 -> "message.mozzarella.sherii.count_now";
                    default -> null;
                };
                if (key != null) {
                    carrier.displayClientMessage(Component.translatable(key), true);
                }
            }
            if (now >= carry.throwAt()) {
                releaseThrow(carrier, victim, MozzarellaConfig.get());
                CARRY.remove(carrierId);
            }
        }
    }

    /** 沿她面朝方向抛出（不取俯仰，避免把人扔上天）。 */
    private static void releaseThrow(ServerPlayer carrier, ServerPlayer victim, MozzarellaConfig cfg) {
        double yaw = Math.toRadians(carrier.getYRot());
        double dx = -Math.sin(yaw);
        double dz = Math.cos(yaw);
        double power = Math.max(0.0, cfg.sheriiThrowDistanceBlocks) * 0.28;
        victim.setDeltaMovement(dx * power, 0.35, dz * power);
        victim.hurtMarked = true;
        setCooldown(carrier, Math.max(0, cfg.sheriiSharedCooldownSeconds) * 20);
        playSwingSound(victim);
        recordThrown(carrier, victim);
        carrier.displayClientMessage(Component.translatable("message.mozzarella.sherii.thrown",
                victim.getGameProfile().getName()), true);
        victim.displayClientMessage(Component.translatable("message.mozzarella.sherii.thrown_victim"), true);
    }

    // ==================== 工具 ====================

    private static int modeOf(ServerPlayer player) {
        return MODE.getOrDefault(player.getUUID(), MODE_LIGHT);
    }

    private static boolean isOnCooldown(ServerPlayer player) {
        SREAbilityPlayerComponent comp = SREAbilityPlayerComponent.KEY.get(player);
        if (comp == null) {
            return false;
        }
        var state = comp.getSkillState(SKILL_FORCE);
        return state != null && state.cooldown > 0;
    }

    private static void setCooldown(ServerPlayer player, int ticks) {
        SREAbilityPlayerComponent comp = SREAbilityPlayerComponent.KEY.get(player);
        if (comp != null && ticks > 0) {
            comp.setSkillCooldown(SKILL_FORCE, ticks);
        }
    }

    /** 准星射线：最多 {@code range} 格，要求视线可达。 */
    private static ServerPlayer rayTarget(ServerPlayer from, int range) {
        if (!(from.level() instanceof ServerLevel level)) {
            return null;
        }
        Vec3 eye = from.getEyePosition();
        Vec3 dir = from.getViewVector(1.0F).normalize();
        for (double d = 0.5; d <= range; d += 0.25) {
            Vec3 point = eye.add(dir.scale(d));
            for (ServerPlayer p : level.players()) {
                if (p == from || !GameUtils.isPlayerAliveAndSurvival(p) || p.isSpectator()) {
                    continue;
                }
                if (p.getBoundingBox().inflate(0.35).contains(point) && from.hasLineOfSight(p)) {
                    return p;
                }
            }
        }
        return null;
    }

    private static void playSwingSound(Entity at) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(),
                SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void recordThrown(ServerPlayer attacker, ServerPlayer victim) {
        long now = victim.serverLevel().getGameTime();
        THROWN_UNTIL.put(victim.getUUID(), now + 100L); // 5 秒
        THROWN_BY.put(victim.getUUID(), attacker.getUUID());
    }

    private static void forgetThrown(UUID victim) {
        THROWN_UNTIL.remove(victim);
        THROWN_BY.remove(victim);
    }

    public static void reset() {
        MODE.clear();
        CARRY.clear();
        THROWN_UNTIL.clear();
        THROWN_BY.clear();
    }

    /** 调试/查询：当前力度（0/1/2）。 */
    public static int modeOf(UUID id) {
        return MODE.getOrDefault(id, MODE_LIGHT);
    }
}
