package com.mozzarella.skill;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.FannyChoicePayload;
import com.mozzarella.network.OpenFannyChoicePayload;
import com.mozzarella.role.FannyDonation;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import org.agmas.noellesroles.utils.RoleUtils;
import io.wifi.starrailexpress.game.ServerTaskInfoClasses;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.agmas.noellesroles.component.PlayerVolumeComponent;
import org.agmas.noellesroles.content.effects.TimeStopEffect;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.packet.CanMoveInTimeStopS2CPacket;
import org.agmas.noellesroles.packet.ProblemScreenOpenC2SPacket;

/**
 * 古怪神探主动技能【麻烦制造者】的技能池与分发实现。
 *
 * <p>设计参考宿主自带的
 * {@code org.agmas.noellesroles.game.roles.killer.imitator.ImitatorSkillRegistry}
 * ——宿主在实现"模仿者复制别的角色技能"这一相同需求时，选择的做法是
 * <b>为每个可借用的技能单独写一份自包含的独立实现</b>，而不是直接调用原角色的
 * PlayerComponent（那样会因原组件带有 {@code isRole(player, XXX)} 身份校验而失效）。
 * 本类沿用同一思路。</p>
 *
 * <p>大多数效果只依赖原版 Minecraft 与公开的 {@code io.wifi.starrailexpress} API。
 * 少数效果（时停 / 沉默 / 降音量 / 强制做题）在原版里无法等价还原，遂委托宿主
 * 对应的稳定静态入口；设陷者的陷阱实体会逐 tick 校验 owner 必须是设陷者本人，
 * 无法借用，故以一个自包含的"绊索"近似实现替代。各条策略见每个方法上的注释。</p>
 */
public final class MischiefMakerSkills {

    /** 古怪神探职业色 RGB(255,255,153)，所有 actionbar 提示统一使用此色。 */
    private static final int FANNY_COLOR = 0xFFFF99;

    private MischiefMakerSkills() {
    }

    /**
     * 技能池条目：显示名 + 效果执行器 + 从配置读取的抽取权重。
     *
     * <p>显示名用的是<b>事件名</b>（震耳欲聋、耀眼夺目……）而不是被借用的那个角色名
     * （大嗓门、莲见蕾雅……）——觉醒后的二选一窗口和"发动：X"的提示都读这里，
     * 玩家要看的是"这一下会发生什么"，不是"这招是谁的"。</p>
     */
    private enum PoolSkill {
        NOISEMAKER("skill.mozzarella.fanny.pool.noisemaker", MischiefMakerSkills::executeNoiseMaker,
                c -> c.fannyWeightNoisemaker),
        STAR("skill.mozzarella.fanny.pool.star", MischiefMakerSkills::executeStar,
                c -> c.fannyWeightStar),
        GHOST("skill.mozzarella.fanny.pool.ghost", MischiefMakerSkills::executeGhost,
                c -> c.fannyWeightGhost),
        HOAN_MEIRIN("skill.mozzarella.fanny.pool.hoan_meirin", MischiefMakerSkills::executeLevitation,
                c -> c.fannyWeightHoanMeirin),
        ATHLETE("skill.mozzarella.fanny.pool.athlete", MischiefMakerSkills::executeAthlete,
                c -> c.fannyWeightAthlete),
        CLOCKMAKER("skill.mozzarella.fanny.pool.clockmaker", MischiefMakerSkills::executeClockmaker,
                c -> c.fannyWeightClockmaker),
        MAID_SAKUYA("skill.mozzarella.fanny.pool.maid_sakuya", MischiefMakerSkills::executeTimeStop,
                c -> c.fannyWeightMaidSakuya),
        SPELLBREAKER("skill.mozzarella.fanny.pool.spellbreaker", MischiefMakerSkills::executeSilence,
                c -> c.fannyWeightSpellbreaker),
        TRAPPER("skill.mozzarella.fanny.pool.trapper", MischiefMakerSkills::executeSnare,
                c -> c.fannyWeightTrapper),
        WIND_YAOSE("skill.mozzarella.fanny.pool.wind_yaose", MischiefMakerSkills::executeWindVolume,
                c -> c.fannyWeightWindYaose),
        EXAMPLER("skill.mozzarella.fanny.pool.exampler", MischiefMakerSkills::executeProblem,
                c -> c.fannyWeightExampler),
        LIGHTNING("skill.mozzarella.fanny.pool.lightning", MischiefMakerSkills::executeLightningSelf,
                c -> c.fannyWeightLightning),
        HEAVENLY_GIFT("skill.mozzarella.fanny.pool.heavenly_gift", MischiefMakerSkills::executeHeavenlyGift,
                c -> c.fannyWeightHeavenlyGift);

        final String nameKey;
        final java.util.function.Consumer<ServerPlayer> effect;
        final java.util.function.ToIntFunction<MozzarellaConfig> weight;

        PoolSkill(String nameKey, java.util.function.Consumer<ServerPlayer> effect,
                java.util.function.ToIntFunction<MozzarellaConfig> weight) {
            this.nameKey = nameKey;
            this.effect = effect;
            this.weight = weight;
        }
    }

    private static final PoolSkill[] POOL = PoolSkill.values();

    /**
     * 按配置权重随机抽取一个池内技能。任一权重为 0 表示禁用该项；
     * 若全部权重为 0（用户把所有项都关了）则退回等概率，避免技能变成哑火。
     */
    private static PoolSkill roll(RandomSource random) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int total = 0;
        for (PoolSkill skill : POOL) {
            total += Math.max(0, skill.weight.applyAsInt(config));
        }
        if (total <= 0) {
            return POOL[random.nextInt(POOL.length)];
        }
        int r = random.nextInt(total);
        for (PoolSkill skill : POOL) {
            r -= Math.max(0, skill.weight.applyAsInt(config));
            if (r < 0) {
                return skill;
            }
        }
        return POOL[POOL.length - 1]; // 理论不可达
    }

    /** 在 {@code onInitialize} 中调用，为古怪神探注册【麻烦制造者】统一技能。 */
    public static void register(SRERole fanny) {
        // 冷却走配置：注册时读一次决定 HUD 进度条分母，announce 回调再按实时配置覆盖冷却门槛
        int cooldownSeconds = MozzarellaConfig.get().fannyMischiefCooldownSeconds;
        RoleSkill.register(fanny, RoleSkill.skill(
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "mischief_maker"),
                "skill.mozzarella.fanny.mischief_maker",
                MischiefMakerSkills::onUse)
                .cooldownSeconds(cooldownSeconds)
                .customAnnounce(SkillCooldowns.live(c -> c.fannyMischiefCooldownSeconds))
                .showOnHud(true)
                .build());

        // 觉醒后的二选一：服务端发两个候选 → 客户端弹窗 → 点完回传 → 服务端执行。
        PayloadTypeRegistry.playS2C().register(OpenFannyChoicePayload.TYPE, OpenFannyChoicePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(FannyChoicePayload.TYPE, FannyChoicePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FannyChoicePayload.TYPE,
                (payload, context) -> pick(context.player(), payload.index()));
        ServerTickEvents.END_SERVER_TICK.register(MischiefMakerSkills::serverTick);
    }

    /** 觉醒后按下技能键、还没做出选择的人：到点服务端替他挑，免得技能卡在半空中。 */
    private static final java.util.Map<java.util.UUID, Pending> PENDING = new java.util.HashMap<>();

    private static final class Pending {
        final PoolSkill a;
        final PoolSkill b;
        int ticksLeft;

        Pending(PoolSkill a, PoolSkill b, int ticksLeft) {
            this.a = a;
            this.b = b;
            this.ticksLeft = ticksLeft;
        }
    }

    /** 一局打完把没选完的清掉。 */
    public static void clearPending() {
        PENDING.clear();
    }

    private static void serverTick(MinecraftServer server) {
        if (PENDING.isEmpty()) {
            return;
        }
        java.util.Iterator<java.util.Map.Entry<java.util.UUID, Pending>> it = PENDING.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<java.util.UUID, Pending> entry = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            Pending pending = entry.getValue();
            if (--pending.ticksLeft > 0) {
                continue;
            }
            // 超时：冷却已经烧掉了，不能让这次发动打水漂——替他掷一个。
            it.remove();
            fire(player, player.level().getRandom().nextBoolean() ? pending.a : pending.b);
        }
    }

    /** 收到玩家的二选一结果。 */
    private static void pick(ServerPlayer player, int index) {
        Pending pending = PENDING.remove(player.getUUID());
        if (pending == null) {
            return;
        }
        fire(player, index == 0 ? pending.a : pending.b);
    }

    /** 真正放技能：提示 + 音效 + 效果。 */
    private static void fire(ServerPlayer player, PoolSkill skill) {
        player.level().playSound(null, player.blockPosition(),
                SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
        player.displayClientMessage(Component.translatable("message.mozzarella.fanny.rolled",
                Component.translatable(skill.nameKey)).withStyle(st -> st.withColor(FANNY_COLOR)), true);
        skill.effect.accept(player);
    }

    /**
     * 按下技能键。两条岔路：
     *
     * <ul>
     *   <li><b>没觉醒</b>：和原来一模一样——按权重随机抽一个直接放；</li>
     *   <li><b>觉醒了</b>：抽两个不重样的推给客户端，让他自己挑。</li>
     * </ul>
     */
    private static boolean onUse(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        MozzarellaConfig config = MozzarellaConfig.get();
        RandomSource random = player.level().getRandom();
        boolean awakened = FannyDonation.isAwakened(player);

        PoolSkill first = roll(random);
        if (!awakened) {
            fire(player, first);
            return true;
        }

        PoolSkill second = rollOther(random, first);
        if (second == null) {
            // 池子里能抽的只剩一项了，没得挑，直接放。
            fire(player, first);
            return true;
        }

        int seconds = Math.max(1, config.fannyChoiceTimeoutSeconds);
        PENDING.put(player.getUUID(), new Pending(first, second, seconds * 20));
        ServerPlayNetworking.send(player, new OpenFannyChoicePayload(first.nameKey, second.nameKey, seconds));
        return true;
    }

    /**
     * 再按权重抽一个、且不能和 {@code exclude} 重样。
     * 返回 {@code null} 表示"除它之外没有别的可抽了"（只开了一项权重，或池子本身只有一项）。
     */
    private static PoolSkill rollOther(RandomSource random, PoolSkill exclude) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int totalAll = 0;
        int totalRest = 0;
        for (PoolSkill skill : POOL) {
            int weight = Math.max(0, skill.weight.applyAsInt(config));
            totalAll += weight;
            if (skill != exclude) {
                totalRest += weight;
            }
        }
        if (totalAll > 0 && totalRest <= 0) {
            return null; // 只有 exclude 一项开着
        }
        if (totalAll <= 0) {
            // 用户把所有权重都关了：roll() 退回等概率，这里也照做。
            java.util.List<PoolSkill> rest = new java.util.ArrayList<>();
            for (PoolSkill skill : POOL) {
                if (skill != exclude) {
                    rest.add(skill);
                }
            }
            return rest.isEmpty() ? null : rest.get(random.nextInt(rest.size()));
        }
        int r = random.nextInt(totalRest);
        for (PoolSkill skill : POOL) {
            if (skill == exclude) {
                continue;
            }
            r -= Math.max(0, skill.weight.applyAsInt(config));
            if (r < 0) {
                return skill;
            }
        }
        return null; // 理论不可达
    }

    // ==================== 各效果的自包含实现 ====================

    /**
     * 大嗓门：非全局模式下仅施法者声音变化+击退前方4格扇形内玩家；
     * 全局模式下所有玩家声音变化+每人击退自身前方4格扇形内玩家。
     */
    private static void executeNoiseMaker(ServerPlayer player) {
        final double knockRange = 4.0;
        MozzarellaConfig config = MozzarellaConfig.get();
        boolean global = config.fannyGlobalNoisemaker;
        int voiceBoostTicks = 6 * 20;
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM,
                SoundSource.PLAYERS, 1.5F, 1.0F);

        Component heard = Component.translatable("message.mozzarella.fanny.noise_heard")
                .withStyle(s -> s.withColor(FANNY_COLOR));

        // 声音效果：全局=全员；非全局=仅施法者自己
        if (global) {
            for (Player target : level.players()) {
                if (target == player || !GameUtils.isPlayerAliveAndSurvival(target)) continue;
                target.addEffect(new MobEffectInstance(ModEffects.VOICE_RANGE_BOOST, voiceBoostTicks, 0, false, false, false));
                target.removeEffect(ModEffects.HEAVY_METAL_VOICE);
                target.removeEffect(ModEffects.VOICE_ECHO);
                target.removeEffect(ModEffects.VOICE_SILENCE);
            }
        } else {
            player.addEffect(new MobEffectInstance(ModEffects.VOICE_RANGE_BOOST, voiceBoostTicks, 0, false, false, false));
            player.removeEffect(ModEffects.HEAVY_METAL_VOICE);
            player.removeEffect(ModEffects.VOICE_ECHO);
            player.removeEffect(ModEffects.VOICE_SILENCE);
        }

        // 击退源列表：全局=全员施法；非全局=仅施法者
        java.util.List<Player> knockers = new java.util.ArrayList<>();
        if (global) {
            for (Player p : level.players()) {
                if (GameUtils.isPlayerAliveAndSurvival(p)) knockers.add(p);
            }
        } else {
            knockers.add(player);
        }

        for (Player source : knockers) {
            Vec3 lookFlat = new Vec3(source.getLookAngle().x, 0, source.getLookAngle().z);
            boolean hasFacing = lookFlat.lengthSqr() > 1.0e-4;
            if (!hasFacing) continue;
            lookFlat = lookFlat.normalize();

            for (Player target : level.players()) {
                if (target == source || !GameUtils.isPlayerAliveAndSurvival(target)) continue;
                Vec3 toTarget = new Vec3(target.getX() - source.getX(), 0, target.getZ() - source.getZ());
                double dist = toTarget.length();
                if (dist < 1.0e-4 || dist > knockRange) continue;
                if (lookFlat.dot(toTarget.scale(1.0 / dist)) < 0.3D) continue;
                target.push(toTarget.x / dist * 0.9, 0.42D, toTarget.z / dist * 0.9);
                target.hurtMarked = true;
                if (target instanceof ServerPlayer stp) {
                    stp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(stp));
                    stp.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 60, 0, false, false, true));
                }
            }
        }

        // 全员 actionbar 提示
        for (Player p : level.players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(heard, true);
            }
        }
    }

    /**
     * 明星：所有玩家看向自身 10 格内距离最近的其他玩家（非施法者），每吸引一人施法者 +10 金币。
     */
    private static void executeStar(ServerPlayer player) {
        final double range = 10.0;
        ServerLevel level = player.serverLevel();
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);

        for (Player target : level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(target)) {
                continue;
            }
            // 找到距离 target 最近的其他存活玩家
            Player nearest = null;
            double nearestDist = Double.MAX_VALUE;
            for (Player other : level.players()) {
                if (other == target || !GameUtils.isPlayerAliveAndSurvival(other)) {
                    continue;
                }
                double distSq = target.distanceToSqr(other);
                if (distSq <= range * range && distSq < nearestDist) {
                    nearestDist = distSq;
                    nearest = other;
                }
            }
            if (nearest == null) {
                continue;
            }
            if (target instanceof ServerPlayer st) {
                double dx = nearest.getX() - target.getX();
                double dy = (nearest.getY() + nearest.getEyeHeight(nearest.getPose()))
                        - (target.getY() + target.getEyeHeight(target.getPose()));
                double dz = nearest.getZ() - target.getZ();
                double hDist = Math.sqrt(dx * dx + dz * dz);
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
                float pitch = (float) -Math.toDegrees(Math.atan2(dy, hDist));
                st.connection.teleport(target.getX(), target.getY(), target.getZ(), yaw, pitch);
                if (target != player) {
                    shop.addToBalance(10);
                }
            }
        }
        shop.sync();
        Component starMsg = Component.translatable("message.mozzarella.fanny.star_attracted")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (Player p : level.players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(starMsg, true);
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    /** 小透明：隐身（时长可配；全局开关开启时全场存活玩家一起隐身）。 */
    private static void executeGhost(ServerPlayer player) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int duration = config.fannyGhostDurationSeconds * 20;
        Component msg = Component.translatable("message.mozzarella.fanny.ghost_triggered")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (ServerPlayer target : targetsOf(player, config.fannyGlobalGhost)) {
            target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, duration, 0, true, false, true));
        }
        for (Player p : player.serverLevel().players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(msg, true);
            }
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE,
                SoundSource.PLAYERS, 0.6F, 1.0F);
    }

    /** 气功（红美铃）：漂浮 I 级（时长可配，默认 1 秒）。 */
    private static void executeLevitation(ServerPlayer player) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int duration = config.fannyHoanMeirinDurationTicks;
        Component msg = Component.translatable("message.mozzarella.fanny.levitation_triggered")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (ServerPlayer target : targetsOf(player, config.fannyGlobalHoanMeirin)) {
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, duration, 0, true, false, true));
        }
        for (Player p : player.serverLevel().players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(msg, true);
            }
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.PHANTOM_FLAP,
                SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** 运动员：速度 V（时长可配；全局开关开启时全场存活玩家一起加速）。 */
    private static void executeAthlete(ServerPlayer player) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int duration = config.fannyAthleteDurationSeconds * 20;
        Component msg = Component.translatable("message.mozzarella.fanny.athlete_sprint")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (ServerPlayer target : targetsOf(player, config.fannyGlobalAthlete)) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, duration, 4, true, false, false));
        }
        for (Player p : player.serverLevel().players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(msg, true);
            }
        }
    }

    /** 全局开关关闭 → 只有施法者自己；开启 → 全场存活玩家（含施法者）。 */
    private static java.util.List<ServerPlayer> targetsOf(ServerPlayer player, boolean global) {
        if (!global) {
            return java.util.List.of(player);
        }
        java.util.List<ServerPlayer> targets = new java.util.ArrayList<>();
        for (ServerPlayer target : player.serverLevel().players()) {
            if (GameUtils.isPlayerAliveAndSurvival(target)) {
                targets.add(target);
            }
        }
        return targets;
    }

    /**
     * 钟表匠：削减局内时间 45 秒（最低保留 90 秒）。
     * 使用公开的 {@link SREGameTimeComponent}（参考 ImitatorSkillRegistry#executeClockmaker）。
     */
    private static void executeClockmaker(ServerPlayer player) {
        final int minTime = 1800; // 90 秒
        final int reduction = 900; // 45 秒
        SREGameTimeComponent gameTime = SREGameTimeComponent.KEY.get(player.level());
        long currentTime = gameTime.getTime();
        if (currentTime <= minTime) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.fanny.clock_min").withStyle(s -> s.withColor(FANNY_COLOR)),
                    true);
            return;
        }
        long newTime = Math.max(minTime, currentTime - reduction);
        gameTime.setTime((int) newTime);
        if (player.level() instanceof ServerLevel serverLevel) {
            serverLevel.setDayTime(serverLevel.getDayTime() + 2000);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(),
                SoundSource.PLAYERS, 1.0F, 1.5F);
        player.displayClientMessage(
                Component.translatable("message.mozzarella.fanny.clock_done").withStyle(s -> s.withColor(FANNY_COLOR)), true);
    }

    /**
     * 十六夜咲夜：全场时间停止 5 秒（含施法者——古怪神探也会被停住）。
     * SRE 默认排除施法者；此处手动移除后重发全员客户端同步包。
     */
    private static void executeTimeStop(ServerPlayer player) {
        int time = 20 * 5;
        Component title = Component.translatable("message.mozzarella.fanny.timestop_title")
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        if (!TimeStopEffect.tryTriggerStart(player, time, title)) {
            return;
        }
        // SRE 默认把施法者加入 canMovePlayers 豁免列表，这里移除令古怪神探也被冻结
        TimeStopEffect.canMovePlayers.remove(player.getUUID());
        for (ServerPlayer sp : player.serverLevel().players()) {
            ServerPlayNetworking.send(sp, new CanMoveInTimeStopS2CPacket(TimeStopEffect.canMovePlayers, time));
        }
    }

    /**
     * 破法者：所有玩家沉默（禁用技能 + 锁背包），时长可配，默认 30 秒。
     * 沉默依赖宿主自定义状态效果 {@link ModEffects#SKILL_BANED} / {@link ModEffects#INVENTORY_BANED}。
     */
    private static void executeSilence(ServerPlayer player) {
        int duration = MozzarellaConfig.get().fannySilenceDurationSeconds * 20;
        ServerLevel level = player.serverLevel();

        for (Player target : level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(target)) {
                continue;
            }
            target.addEffect(new MobEffectInstance(ModEffects.SKILL_BANED, duration, 0, false, false, true));
            target.addEffect(new MobEffectInstance(ModEffects.INVENTORY_BANED, duration, 0, false, false, true));
            target.displayClientMessage(
                    Component.translatable("message.mozzarella.fanny.silenced").withStyle(s -> s.withColor(FANNY_COLOR)),
                    true);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS,
                1.0F, 0.7F);
    }

    /**
     * 设陷者：所有玩家在原地放置地雷陷阱，延迟后激活；激活后持续监测 60 秒，
     * 踩到的玩家被禁锢（陷阱消耗）。全局开关关闭时仅施法者放置陷阱。
     */
    private static void executeSnare(ServerPlayer player) {
        MozzarellaConfig config = MozzarellaConfig.get();
        int delay = config.fannySnareDelayTicks;
        int snareDuration = config.fannySnareDurationTicks;
        final int activeTicks = config.fannySnareActiveSeconds * 20;
        final int checkInterval = 5;
        ServerLevel level = player.serverLevel();
        java.util.List<ServerPlayer> placers = config.fannyGlobalTrapper
                ? targetsOf(player, true) : java.util.List.of(player);

        for (ServerPlayer placer : placers) {
            var pos = placer.blockPosition().immutable();
            level.sendParticles(ParticleTypes.ANGRY_VILLAGER,
                    pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
                    5, 0.2, 0.1, 0.2, 0);

            // 延迟期间每 1 秒在陷阱位置散发紫色女巫粒子作为警告
            for (int tick = 20; tick < delay; tick += 20) {
                GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(tick, () -> {
                    ServerLevel lvl = player.server.getLevel(level.dimension());
                    if (lvl == null) return;
                    lvl.sendParticles(ParticleTypes.WITCH,
                            pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
                            4, 0.15, 0.1, 0.15, 0.02);
                }));
            }

            // 延迟到期后启动持续监测
            GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(delay, () ->
                    monitorTrap(pos, activeTicks, checkInterval, snareDuration, level)));
        }
        level.playSound(null, player.blockPosition(), SoundEvents.TRIPWIRE_CLICK_ON, SoundSource.HOSTILE, 1.2F, 0.8F);
        Component snareZoneMsg = Component.translatable("message.mozzarella.fanny.snare_zone")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (Player p : level.players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(snareZoneMsg, true);
            }
        }
    }

    /** 持续监测陷阱：每隔 interval tick 检查是否有玩家踩中，激活后 60 秒消失。 */
    private static void monitorTrap(net.minecraft.core.BlockPos pos, int remaining,
            int interval, int snareDuration, ServerLevel level) {
        if (remaining <= 0) return;
        GameUtils.serverAsynTaskLists.add(new ServerTaskInfoClasses.SchedulerTask(interval, () -> {
            ServerLevel lvl = level.getServer().getLevel(level.dimension());
            if (lvl == null) return;
            for (ServerPlayer victim : lvl.players()) {
                if (victim.blockPosition().equals(pos)
                        && GameUtils.isPlayerAliveAndSurvival(victim)) {
                    applySnare(victim, snareDuration);
                    lvl.playSound(null, pos, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 2.0F, 0.5F);
                    lvl.sendParticles(ParticleTypes.EXPLOSION,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            1, 0, 0, 0, 0);
                    return;
                }
            }
            lvl.sendParticles(ParticleTypes.SCULK_SOUL,
                    pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5,
                    3, 0.2, 0.1, 0.2, 0.02);
            monitorTrap(pos, remaining - interval, interval, snareDuration, lvl);
        }));
    }

    /** 囚禁效果本体：极限缓慢 + 无法起跳 + 挖掘迟缓 + 反胃，并把受害者从坐骑上拽下来。 */
    private static void applySnare(ServerPlayer victim, int prison) {
        victim.stopRiding();
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, prison, 255, false, false, false));
        victim.addEffect(new MobEffectInstance(MobEffects.JUMP, prison, 128, false, false, false)); // 负面跳跃 = 无法起跳
        victim.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, prison, 255, false, false, false));
        victim.addEffect(new MobEffectInstance(MobEffects.CONFUSION, prison + 40, 0, false, false, true));
        victim.displayClientMessage(
                Component.translatable("message.mozzarella.fanny.snared").withStyle(s -> s.withColor(FANNY_COLOR)), true);
    }

    /**
     * 风精灵：所有存活玩家语音音量降低至 5%，持续 30 秒。
     * 依赖宿主语音组件 {@link PlayerVolumeComponent}。
     */
    private static void executeWindVolume(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Component msg = Component.translatable("message.mozzarella.fanny.wind_used").withStyle(s -> s.withColor(FANNY_COLOR));
        for (Player target : level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(target)) {
                continue;
            }
            PlayerVolumeComponent.KEY.get(target).setVolume(600, 0.05f);
            target.displayClientMessage(msg, true);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.PHANTOM_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    /**
     * 小镇做题家：强制所有存活玩家弹出做题界面。
     * 复用宿主做题界面网络包 {@link ProblemScreenOpenC2SPacket}（宿主已注册其 S2C 接收器）。
     */
    private static void executeProblem(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Component msg = Component.translatable("message.mozzarella.fanny.problem_triggered")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (ServerPlayer sp : level.getServer().getPlayerList().getPlayers()) {
            if (GameUtils.isPlayerAliveAndSurvival(sp)) {
                ServerPlayNetworking.send(sp, new ProblemScreenOpenC2SPacket(true, 3));
                sp.displayClientMessage(msg, true);
            }
        }
        level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 0.8F);

        AreaEffectCloud cloud = new AreaEffectCloud(level, player.getX(), player.getY(), player.getZ());
        cloud.setRadius(0.1F);
        cloud.setDuration(20);
        cloud.setParticle(ParticleTypes.ENCHANT);
        level.addFreshEntity(cloud);
    }

    /**
     * 晴天霹雳：所有玩家遭雷劈（纯视觉）+ 着火 5 秒，无伤害。
     */
    private static void executeLightningSelf(ServerPlayer player) {
        final int fireTicks = 5 * 20;
        for (ServerPlayer target : targetsOf(player, MozzarellaConfig.get().fannyGlobalLightning)) {
            strikeVisualLightning(target);
            // 着火只做特效不造成伤害：点燃产生火焰渲染，同时叠一层防火（略长于着火时长）抵消全部火焰伤害。
            target.setRemainingFireTicks(fireTicks);
            target.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, fireTicks + 20, 0, false, false, false));
        }
        Component lightningMsg = Component.translatable("message.mozzarella.fanny.lightning_struck")
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (Player p : player.serverLevel().players()) {
            if (GameUtils.isPlayerAliveAndSurvival(p)) {
                p.displayClientMessage(lightningMsg, true);
            }
        }
    }

    /**
     * 天降之物：全场每人 {@code fannyHeavenlyGiftMoney} 金币 + 一个汉堡。
     *
     * <p>这一条<b>没有"仅自己生效"的开关</b>——它本来就是全场福利，砍成一个人就没意义了。
     * 背包塞不下就掉在脚边，谁也别落下。</p>
     */
    private static void executeHeavenlyGift(ServerPlayer player) {
        int money = Math.max(0, MozzarellaConfig.get().fannyHeavenlyGiftMoney);
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.8F, 1.6F);

        Component note = Component.translatable("message.mozzarella.fanny.gift", money)
                .withStyle(s -> s.withColor(FANNY_COLOR));
        for (Player target : level.players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(target)) {
                continue;
            }
            if (money > 0) {
                SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(target);
                if (shop != null) {
                    shop.addToBalance(money);
                }
            }
            ItemStack burger = new ItemStack(ModItems.HAMBURGER);
            if (!RoleUtils.insertStackInFreeSlot(target, burger)) {
                target.drop(burger, false); // 背包满了就掉脚边
            }
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    target.getX(), target.getY() + 1.6, target.getZ(), 12, 0.4, 0.4, 0.4, 0.02);
            target.displayClientMessage(note, true);
        }
    }

    /** 在目标头上落一道纯视觉闪电 + 电火花/焦烟。 */
    private static void strikeVisualLightning(ServerPlayer target) {
        ServerLevel level = target.serverLevel();
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(target.position());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                target.getX(), target.getY() + 1.0, target.getZ(), 40, 0.5, 0.8, 0.5, 0.15);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
                target.getX(), target.getY() + 0.2, target.getZ(), 12, 0.3, 0.2, 0.3, 0.02);
    }
}
