package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.FogShadow2StarePayload;
import com.mozzarella.network.FogShadow2StatePayload;

import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 雾影·改与雾影残像的服务端状态机与全部被动。
 *
 * <p>与旧雾影（{@link FogShadowLogic}）<b>完全分开</b>的一套，两个职业可以同场并存。</p>
 *
 * <h3>三条主线</h3>
 * <ol>
 *   <li><b>显形</b>：雾影选中一个人，那几秒里只有他看得见本相；他被钉住、转不动头、
 *       用不了东西，理智以数十倍速率下坠。雾影自己也定在原地。</li>
 *   <li><b>散形</b>：显形那一刻起一段时间内雾影带一层限时护盾；护盾一碎（{@code OnShieldBroken}）
 *       显形立刻中止，雾影隐身遁走，并把常态皮肤换成打他那个人的。</li>
 *   <li><b>蔓延</b>：把凉透的尸体捞回来变成残像。残像只有雾影一伙看得见，
 *       身边一圈人理智掉得飞快，还能在雾影死后接班。</li>
 * </ol>
 *
 * <h3>理智怎么扣</h3>
 * <p>宿主的自然衰减是 {@code GameConstants.MOOD_DRAIN}（满理智 6 分钟掉完）。我们按倍率往上叠：
 * 被显形盯着 ×{@code fog2ManifestDrainMultiplier}，每个 5 格内的残像再 +
 * {@code fog2AfterimageDrainMultiplier}。两个都是 <b>double</b>（可填小数），
 * 默认 2 + 2 + 2 = 6 倍 → 雾影 + 双残像约一分钟清空一个满理智的人。</p>

 * <p>上限 {@value #MAX_DRAIN_MULTIPLIER} 由 {@link #drainRate} 钳出来，<b>不靠配置界面</b>：
 * AutoConfig 对浮点字段只给纯输入框，{@code @ConfigEntry.BoundedDiscrete} 只认整数类型。</p>
 */
public final class FogShadow2Logic {

    /** 理智倍率的上限。配置界面拦不住浮点字段，只能读的时候钳。 */
    private static final double MAX_DRAIN_MULTIPLIER = 20.0;

    /** 雾影 UUID → 下一次能用【蔓延】的游戏刻。技能挪走之后冷却得自己记。 */
    private static final Map<UUID, Long> spreadReadyAt = new HashMap<>();

    /** 雾影 UUID → 状态。 */
    private static final Map<UUID, State> states = new HashMap<>();

    /**
     * 已经咽气、还等着残像来接班的雾影：UUID → 他生前那份状态。
     *
     * <p>{@link #serverTick} 的收摊循环会把死掉的雾影从 {@link #states} 里摘掉，
     * 而 {@link #succeed} 又要靠"这具尸体的主人在不在表里"来认门。两边一撞，接班永远成不了，
     * 所以摘下来的状态先寄存在这儿，恐惧值也好原样交接。</p>
     */
    private static final Map<UUID, State> fallen = new HashMap<>();

    /** 这一批被我们扣过理智、还没同步给客户端的人（见 {@link #applyDrain}）。 */
    private static final Set<UUID> moodDirty = new HashSet<>();

    /** 场上没有雾影之后，残像还能撑几刻（到点全散）。 */
    private static int noShadowTicks = 0;

    /** 获胜所需恐惧值，开局按人数算。 */
    private static int winThreshold = 1;

    private static boolean revealed = false;
    private static boolean won = false;

    private static final class State {
        int fear;
        /** 已经给过恐惧值的人，同一个人只算一次。 */
        final Set<UUID> contributors = new HashSet<>();
        /** 当前显形的目标；null = 没在显形。 */
        UUID target;
        int manifestTicks;
        /** 【蔓延】已用次数。 */
        int spreadUses;
        /** 接班上来的雾影用不了【蔓延】。 */
        boolean canSpread = true;
        /**
         * 上一个伤到自己的人——【替换】要用。
         *
         * <p>这个游戏<b>没有"部分伤害"</b>（只有击杀或无事发生），所以能"伤到"雾影的
         * 只有【散形】那层护盾被打碎的那一下——{@link #onShieldBroken} 里记。</p>
         */
        UUID lastAttacker;
        /** 【替换】的回位：到这一刻再对调一次。 */
        long swapBackAt;
        UUID swapPartner;
    }

    private FogShadow2Logic() {
    }

    // ==================== 生命周期 ====================

    public static void onGameStart(ServerLevel level) {
        states.clear();
        fallen.clear();
        moodDirty.clear();
        spreadReadyAt.clear();
        noShadowTicks = 0;
        won = false;
        revealed = true;
        // 新一局：清掉"上次发过什么"，第一份快照必须发出去。
        clearBroadcastCache();
        // Bug 102：结算时关掉了残像名单收集，新局重新打开。
        FogShadow2State.setCollectAfterimages(true);
        MinecraftServer server = level.getServer();
        int players = server == null ? 1 : (int) server.getPlayerList().getPlayers().stream()
                .filter(GameUtils::isPlayerAliveAndSurvival).count();
        int per = Math.max(1, MozzarellaConfig.get().fog2PlayersPerFear);
        winThreshold = Math.max(1, players / per);
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (FogShadow2Role.isFogShadow2(p)) {
                    state(p);
                    p.displayClientMessage(Component.translatable("message.mozzarella.fog2.intro",
                            winThreshold).withStyle(ChatFormatting.DARK_GRAY), false);
                }
            }
        }
    }

    /**
     * 一局结束时收摊。
     *
     * <p><b>顺序要紧</b>：外观账本（{@link FogShadow2State}）必须<b>先清空、再广播</b>。
     * 原来是反着来的——广播的是还带着"谁顶着谁的皮"的旧账本，紧接着才把账本清掉，
     * 而这一刻 {@code revealed} 已经是 false，{@link #serverTick} 不会再发第二份包，
     * 于是客户端手里永远停在最后那张脸：结算画面里雾影还顶着别人的皮。</p>
     */
    public static void clearAll(MinecraftServer server) {
        if (server != null) {
            for (UUID id : new ArrayList<>(states.keySet())) {
                ServerPlayer holder = server.getPlayerList().getPlayer(id);
                if (holder != null) {
                    endManifest(holder, states.get(id), true);
                }
            }
        }
        states.clear();
        fallen.clear();
        moodDirty.clear();
        spreadReadyAt.clear();
        revealed = false;
        won = false;
        noShadowTicks = 0;
        // 结算这份空快照必须真的发出去（客户端据此撤销残像隐形）：先清缓存再广播。
        clearBroadcastCache();
        FogShadow2State.clear();
        // Bug 102：结算后职业尚未更换，快照若仍实时收集会把残像一直列为隐形对象。
        // 关掉收集再广播——这份空名单让客户端立刻撤销所有残像的隐形。
        FogShadow2State.setCollectAfterimages(false);
        if (server != null) {
            broadcastAll(server);
        }
    }

    private static State state(ServerPlayer player) {
        return states.computeIfAbsent(player.getUUID(), id -> new State());
    }

    public static int winThreshold() {
        return winThreshold;
    }

    public static int fearOf(ServerPlayer player) {
        State st = states.get(player.getUUID());
        return st == null ? 0 : st.fear;
    }

    public static boolean canSpread(ServerPlayer player) {
        State st = states.get(player.getUUID());
        return st != null && st.canSpread
                && st.spreadUses < Math.max(0, MozzarellaConfig.get().fog2SpreadMaxUses);
    }

    public static boolean isManifesting(ServerPlayer player) {
        State st = states.get(player.getUUID());
        return st != null && st.manifestTicks > 0;
    }

    // ==================== 每 tick ====================

    /**
     * 每 tick 复用的缓冲（1.13.2.24）：原来每 tick 都 new 三份 ArrayList——场上一个雾影都没有
     * 也要分配。这里只清空复用，语义与原实现一致（tickAfterimages 只读这两份名单）。
     */
    private static final List<ServerPlayer> SHADOW_SCRATCH = new ArrayList<>();
    private static final List<ServerPlayer> AFTERIMAGE_SCRATCH = new ArrayList<>();
    private static final List<UUID> STATE_KEY_SCRATCH = new ArrayList<>();

    public static void serverTick(MinecraftServer server) {
        if (!revealed) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ServerPlayer> shadows = SHADOW_SCRATCH;
        List<ServerPlayer> afterimages = AFTERIMAGE_SCRATCH;
        shadows.clear();
        afterimages.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (FogShadow2Role.isFogShadow2(p)) {
                shadows.add(p);
            } else if (FogShadowAfterimageRole.isAfterimage(p)) {
                afterimages.add(p);
            }
        }

        // 掉线 / 被转走 / 死了的雾影，状态收摊
        STATE_KEY_SCRATCH.clear();
        STATE_KEY_SCRATCH.addAll(states.keySet());
        for (UUID id : STATE_KEY_SCRATCH) {
            ServerPlayer holder = server.getPlayerList().getPlayer(id);
            boolean stillShadow = holder == null || FogShadow2Role.isFogShadow2(holder);
            if (holder == null || !stillShadow || !GameUtils.isPlayerAliveAndSurvival(holder)) {
                State st = states.remove(id);
                if (holder != null && st != null) {
                    endManifest(holder, st, true);
                }
                // 还是雾影、只是不在场上了 = 死了：状态寄存着等残像接班（转成别的职业则不留）。
                if (st != null && stillShadow) {
                    fallen.put(id, st);
                }
            }
        }

        boolean anyManifesting = false;
        for (ServerPlayer shadow : shadows) {
            State st = state(shadow);
            tickShadow(server, shadow, st, cfg);
            if (st.manifestTicks > 0) {
                anyManifesting = true;
            }
        }

        // 残像：光环 + 接班 / 消散
        tickAfterimages(server, shadows, afterimages, cfg);

        // 「雾影对一名玩家显露本相时，你也会显形」——显形期间残像对全场现身
        FogShadow2State.setAfterimagesVisible(anyManifesting);

        flushMood(server);

        if (server.getTickCount() % 20 == 0) {
            broadcastAll(server);
        }
    }

    private static void tickShadow(MinecraftServer server, ServerPlayer shadow, State st,
            MozzarellaConfig cfg) {
        // 【替换】的回位
        if (st.swapPartner != null && shadow.level().getGameTime() >= st.swapBackAt) {
            ServerPlayer partner = server.getPlayerList().getPlayer(st.swapPartner);
            st.swapPartner = null;
            if (partner != null && GameUtils.isPlayerAliveAndSurvival(partner)) {
                swapPositions(shadow, partner);
                shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.swapped_back")
                        .withStyle(ChatFormatting.DARK_GRAY), true);
            }
        }

        if (st.manifestTicks <= 0) {
            showHud(shadow, st);
            return;
        }

        ServerPlayer target = st.target == null ? null : server.getPlayerList().getPlayer(st.target);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            endManifest(shadow, st, true);
            showHud(shadow, st);
            return;
        }

        st.manifestTicks--;

        // Bug 修复 161：显形中的剩余秒数走<b>快捷栏标题</b>（雾影本人每 tick 刷一次），
        // 右下角 HUD 不再占显形那一行。
        int remain = (st.manifestTicks + 19) / 20;
        shadow.displayClientMessage(
                Component.translatable("hud.mozzarella.fog2.manifest_actionbar", remain), true);

        // 目标：钉住、转不动头、用不了东西
        int hold = 20;
        target.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, hold, 0, true, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.TURN_BANED, hold, 0, true, false, false));
        target.addEffect(new MobEffectInstance(ModEffects.USED_BANED, hold, 0, true, false, false));
        // 视线钉在雾影身上（转不动头是宿主管的，这一条负责"先把脸转过去"）
        ServerPlayNetworking.send(target, new FogShadow2StarePayload(shadow.getId(), st.manifestTicks));

        // 雾影自己也动不了
        shadow.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, hold, 0, true, false, false));

        // 理智：显形倍率 + 每个贴身残像的倍率
        drainMood(shadow, target, st, cfg);

        manifestVisuals(shadow.serverLevel(), shadow, target);

        if (st.manifestTicks <= 0) {
            endManifest(shadow, st, false);
        }
        showHud(shadow, st);
    }

    /** 把目标的理智往下按，见到底就记一笔恐惧值。 */
    private static void drainMood(ServerPlayer shadow, ServerPlayer target, State st,
            MozzarellaConfig cfg) {
        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(target);
        if (mood == null) {
            return;
        }
        applyDrain(target, mood, drainRate(cfg.fog2ManifestDrainMultiplier)
                + drainRate(cfg.fog2AfterimageDrainMultiplier) * countedAfterimages(target, cfg));
        if (mood.getMood() <= 0f && st.contributors.add(target.getUUID())) {
            st.fear++;
            shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.fear_gained",
                    st.fear, winThreshold).withStyle(ChatFormatting.DARK_PURPLE), true);
            checkWin(shadow, st);
        }
    }

    /**
     * 扣一份理智，并记下"这个人的理智条要重发一次"。
     *
     * <p><b>同步必须自己补</b>。宿主的 {@code SREPlayerMoodComponent.setMood} 只在单次变化
     * 超过 {@code 0.01} 时才发包，而我们每 tick 扣的是 {@code MOOD_DRAIN × 倍率}——
     * 20 倍也不过 {@code 20/7200 ≈ 0.0028}，永远够不着那个阈值。与此同时客户端自己那份
     * {@code clientTick} 照旧按"任务数 × 自然速率"往下算，于是玩家看到的理智条要么按常速
     * 慢慢掉、每 5 秒被服务端的定期同步猛拽一下，要么（身上一个任务都没有时）压根不动
     * ——因为那条定期同步也长在"有任务"的分支里。</p>
     */
    private static void applyDrain(ServerPlayer victim, SREPlayerMoodComponent mood, double multiplier) {
        if (multiplier <= 0.0 || mood.getMood() <= 0f) {
            return;
        }
        mood.setMood(mood.getMood() - GameConstants.MOOD_DRAIN * (float) multiplier);
        moodDirty.add(victim.getUUID());
    }

    /** 把配置里填的倍率钳进 [0, {@value #MAX_DRAIN_MULTIPLIER}]。 */
    private static double drainRate(double configured) {
        if (Double.isNaN(configured)) {
            return 0.0;
        }
        return Math.min(MAX_DRAIN_MULTIPLIER, Math.max(0.0, configured));
    }

    /**
     * 把这批人的理智同步给客户端，<b>每 tick 一次</b>。
     *
     * <p>1.11.5.1 起初是每 2 tick 一次（想省包），实测理智条仍与实际对不上，所以改成逐 tick。
     * 被我们扣理智的人至多也就几个，一个 float 的包，代价可以忽略；
     * 而客户端那份 {@code clientTick} 一直在按自己的节奏减，晚一 tick 就差一 tick。</p>
     */
    private static void flushMood(MinecraftServer server) {
        if (moodDirty.isEmpty()) {
            return;
        }
        for (UUID id : moodDirty) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null) {
                continue;
            }
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
            if (mood != null) {
                mood.sync();
            }
        }
        moodDirty.clear();
    }

    /**
     * 身边的残像<b>按几个算</b>：{@code fog2AfterimageDrainStacks} 开着就是实际人数，
     * 关着（默认）则封顶 1——站在三个残像中间也只扣一份。
     */
    private static int countedAfterimages(ServerPlayer victim, MozzarellaConfig cfg) {
        int found = nearbyAfterimages(victim, cfg);
        return cfg.fog2AfterimageDrainStacks ? found : Math.min(found, 1);
    }

    /** 目标身边有几个残像（含正在显形那一位自己带的）。 */
    private static int nearbyAfterimages(ServerPlayer target, MozzarellaConfig cfg) {
        double range = Math.max(0, cfg.fog2AfterimageAuraRange);
        if (range <= 0) {
            return 0;
        }
        double sqr = range * range;
        int n = 0;
        for (ServerPlayer p : target.serverLevel().players()) {
            if (p != target && FogShadowAfterimageRole.isAfterimage(p)
                    && GameUtils.isPlayerAliveAndSurvival(p)
                    && p.position().distanceToSqr(target.position()) <= sqr) {
                n++;
            }
        }
        return n;
    }

    // ==================== 显形 ====================

    /** 【显形】发动。调用方已经付过钱、查过冷却。 */
    public static boolean beginManifest(ServerPlayer shadow, ServerPlayer target) {
        State st = state(shadow);
        if (st.manifestTicks > 0) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        st.target = target.getUUID();
        st.manifestTicks = Math.max(1, cfg.fog2ManifestSeconds) * 20;

        // 只有这一个人看得见本相
        FogShadow2State.setManifest(shadow.getUUID(), target.getUUID());

        // 【散形】：这段时间里带一层限时护盾
        int shieldTicks = Math.max(0, cfg.fog2ShieldSeconds) * 20;
        if (shieldTicks > 0) {
            SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(shadow);
            if (armor != null) {
                armor.setTimedArmor(1, shieldTicks);
            }
        }

        // 音效只放给目标听：本相本来就只有他看得见，一声全场都听得见的怪响
        // 等于当场替他把雾影指出来。
        playToOne(target, shadow, SoundEvents.ENDERMAN_STARE, 1.4f, 0.75f);
        target.displayClientMessage(Component.translatable("message.mozzarella.fog2.seen")
                .withStyle(ChatFormatting.DARK_RED), true);
        return true;
    }

    /** 显形收尾：解除定身、把"用不了东西"再拖几秒、撤掉本相。 */
    private static void endManifest(ServerPlayer shadow, State st, boolean interrupted) {
        st.manifestTicks = 0;
        UUID targetId = st.target;
        st.target = null;
        FogShadow2State.setManifest(shadow.getUUID(), null);
        shadow.removeEffect(ModEffects.MOVE_BANED);

        MinecraftServer server = shadow.getServer();
        if (server != null && targetId != null) {
            ServerPlayer target = server.getPlayerList().getPlayer(targetId);
            if (target != null) {
                ServerPlayNetworking.send(target, new FogShadow2StarePayload(shadow.getId(), 0));
                target.removeEffect(ModEffects.MOVE_BANED);
                target.removeEffect(ModEffects.TURN_BANED);
                // 【恐惧】：技能结束后这几秒依然用不了东西
                int after = Math.max(0, MozzarellaConfig.get().fog2ItemBanAfterSeconds) * 20;
                if (after > 0) {
                    target.addEffect(new MobEffectInstance(ModEffects.USED_BANED, after, 0,
                            true, false, true));
                } else {
                    target.removeEffect(ModEffects.USED_BANED);
                }
            }
        }
        if (interrupted) {
            shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.interrupted")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * 【散形】：显形期间护盾被打碎。
     *
     * <p>挂在宿主的 {@code OnShieldBroken} 上——那条事件在任何人的护盾被击破时都会响，
     * 这里只认"正在显形的雾影自己的盾"。</p>
     */
    public static void onShieldBroken(Player victim, Player attacker) {
        if (!(victim instanceof ServerPlayer shadow) || !FogShadow2Role.isFogShadow2(shadow)) {
            return;
        }
        State st = states.get(shadow.getUUID());
        if (st == null || st.manifestTicks <= 0) {
            return;
        }
        endManifest(shadow, st, true);
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int invis = Math.max(0, cfg.fog2ScatterInvisibleSeconds) * 20;
        if (invis > 0) {
            shadow.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, invis, 0, true, false, true));
        }
        // 常态皮肤换成伤害源
        if (attacker != null) {
            FogShadow2State.setDisguise(shadow.getUUID(), attacker.getUUID());
            shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.scattered",
                    attacker.getDisplayName()).withStyle(ChatFormatting.DARK_GRAY), true);
        }
        st.lastAttacker = attacker == null ? st.lastAttacker : attacker.getUUID();
    }

    // ==================== 蔓延 ====================

    /** 【蔓延】：把凉透的尸体捞回来变成残像。调用方已经付过钱。 */
    public static boolean spread(ServerPlayer shadow, PlayerBodyEntity body) {
        State st = state(shadow);
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!canSpread(shadow)) {
            return false;
        }
        if (body.tickCount < Math.max(0, cfg.fog2SpreadCorpseAgeSeconds) * 20) {
            deny(shadow, "message.mozzarella.fog2.corpse_too_fresh");
            return false;
        }
        MinecraftServer server = shadow.getServer();
        if (server == null) {
            return false;
        }
        ServerPlayer dead = server.getPlayerList().getPlayer(body.getPlayerUuid());
        if (dead == null) {
            deny(shadow, "message.mozzarella.fog2.corpse_owner_gone");
            return false;
        }

        ServerLevel level = shadow.serverLevel();
        Vec3 at = body.position();
        body.discard();
        level.sendParticles(ParticleTypes.SQUID_INK, at.x, at.y + 1.0, at.z, 60, 0.6, 0.9, 0.6, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 40, 0.5, 0.8, 0.5, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS,
                1.2f, 0.6f);

        GameUtils.revivePlayer(dead, at.x, at.y, at.z);
        RoleUtils.changeRole(dead, com.mozzarella.MozzarellaMod.afterimageRole());
        RoleUtils.sendWelcomeAnnouncement(dead, com.mozzarella.MozzarellaMod.afterimageRole());

        st.spreadUses++;
        shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.spread_done",
                dead.getDisplayName(), st.spreadUses,
                Math.max(0, cfg.fog2SpreadMaxUses)).withStyle(ChatFormatting.DARK_PURPLE), true);
        return true;
    }

    // ==================== 替换 ====================

    /** 【替换】：与上一个伤到自己的人换位置，过几秒再对调一次。 */
    public static boolean swapWithAttacker(ServerPlayer shadow) {
        State st = state(shadow);
        MinecraftServer server = shadow.getServer();
        if (server == null || st.lastAttacker == null) {
            deny(shadow, "message.mozzarella.fog2.no_attacker");
            return false;
        }
        ServerPlayer partner = server.getPlayerList().getPlayer(st.lastAttacker);
        if (partner == null || !GameUtils.isPlayerAliveAndSurvival(partner)) {
            deny(shadow, "message.mozzarella.fog2.no_attacker");
            return false;
        }
        swapPositions(shadow, partner);
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int min = Math.max(1, cfg.fog2SwapBackMinSeconds);
        int max = Math.max(min, cfg.fog2SwapBackMaxSeconds);
        int delay = min + shadow.getRandom().nextInt(max - min + 1);
        st.swapPartner = partner.getUUID();
        st.swapBackAt = shadow.level().getGameTime() + delay * 20L;
        shadow.displayClientMessage(Component.translatable("message.mozzarella.fog2.swapped",
                partner.getDisplayName(), delay).withStyle(ChatFormatting.DARK_GRAY), true);
        return true;
    }

    private static void swapPositions(ServerPlayer a, ServerPlayer b) {
        Vec3 pa = a.position();
        Vec3 pb = b.position();
        a.teleportTo(pb.x, pb.y, pb.z);
        b.teleportTo(pa.x, pa.y, pa.z);
        a.level().playSound(null, pa.x, pa.y, pa.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 1.0f, 0.8f);
        b.level().playSound(null, pb.x, pb.y, pb.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 1.0f, 0.8f);
    }

    // ==================== 残像 ====================

    private static void tickAfterimages(MinecraftServer server, List<ServerPlayer> shadows,
            List<ServerPlayer> afterimages, MozzarellaConfig cfg) {
        // 残像已经死过一次了，活人不该再听见他说话——用宿主静语者那个 VOICE_SILENCE。
        // 每秒续一次（时长给到 5 秒）：逐 tick 重上会把效果包刷爆。
        if (server.getTickCount() % 20 == 0) {
            for (ServerPlayer a : afterimages) {
                a.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, 100, 0, true, false, false));
            }
        }

        // 残像身边一圈人的理智（不含正在被显形的那一位——那一份在 drainMood 里一起算了）。
        //
        // <b>按人遍历、一次扣完</b>，不是"对每个残像各扣一遍"：不叠加时后者会给挨着两个残像的人
        // 扣两次，与配置说的正相反。
        double mult = drainRate(cfg.fog2AfterimageDrainMultiplier);
        if (!afterimages.isEmpty() && mult > 0.0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                    continue;
                }
                if (FogShadowAfterimageRole.isAfterimage(p) || FogShadow2Role.isFogShadow2(p)) {
                    continue;
                }
                if (isManifestTargetOfAnyone(p)) {
                    continue; // 已经在 drainMood 里连残像那份一起扣过了，别扣两遍
                }
                int count = countedAfterimages(p, cfg);
                if (count <= 0) {
                    continue;
                }
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
                if (mood != null) {
                    applyDrain(p, mood, mult * count);
                }
            }
        }

        // 场上还有没有雾影
        if (!shadows.isEmpty()) {
            noShadowTicks = 0;
            return;
        }
        if (afterimages.isEmpty()) {
            noShadowTicks = 0;
            return;
        }
        noShadowTicks++;
        int grace = Math.max(1, cfg.fog2SuccessionSeconds) * 20;
        if (noShadowTicks % 20 == 0) {
            int left = Math.max(0, (grace - noShadowTicks) / 20);
            for (ServerPlayer a : afterimages) {
                a.displayClientMessage(Component.translatable("message.mozzarella.fog2.no_shadow", left)
                        .withStyle(ChatFormatting.RED), true);
            }
        }
        if (noShadowTicks >= grace) {
            noShadowTicks = 0;
            for (ServerPlayer a : afterimages) {
                GameUtils.killPlayer(a, true, null, AFTERIMAGE_FADE);
            }
        }
    }

    private static boolean isManifestTargetOfAnyone(ServerPlayer player) {
        for (State st : states.values()) {
            if (st.manifestTicks > 0 && player.getUUID().equals(st.target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 有人右键了一具尸体。挂在 {@code UseEntityCallback} 上，这一伙人两件事都走它：
     *
     * <ul>
     *   <li><b>残像</b>：摸雾影的尸体<b>接班</b>（{@link #succeed}）。</li>
     *   <li><b>雾影</b>：对凉透的尸体发动<b>【蔓延】</b>（{@link #trySpread}）。
     *       1.11.16.0 起从技能挪到这儿——本来就得对着尸体用，走实体交互比"Shift 切技能再按"直接。</li>
     * </ul>
     *
     * <p>Fabric 的 {@code UseEntityCallback} 跑在宿主 {@code PlayerBodyEntity.interactAt}
     *（开尸体背包）<b>之前</b>，返回 {@code SUCCESS} 就能把这一次右键吃掉；
     * 返回 {@code PASS} 则照常开背包——所以蔓延用不成的时候他还是能正常翻尸体。</p>
     */
    public static InteractionResult onUseBody(Player player, Level level, InteractionHand hand,
            Entity entity, EntityHitResult hitResult) {
        if (level.isClientSide || hand != InteractionHand.MAIN_HAND
                || !(player instanceof ServerPlayer sp) || !(entity instanceof PlayerBodyEntity body)) {
            return InteractionResult.PASS;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(sp)) {
            return InteractionResult.PASS;
        }
        if (FogShadowAfterimageRole.isAfterimage(sp)) {
            return succeed(sp, body) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        if (FogShadow2Role.isFogShadow2(sp)) {
            return trySpread(sp, body) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        return InteractionResult.PASS;
    }

    /**
     * 右键尸体发动【蔓延】：查次数 → 查冷却 → 查钱 → 真的捞人 → 扣钱、进冷却。
     *
     * <p><b>先办事再扣钱</b>，所以不需要像技能版那样"扣了再退"：
     * {@link #spread} 里任何一步不满足都还没动过他的余额。</p>
     *
     * <p>次数用完时<b>不吭声</b>：他这会儿多半只是想翻尸体的包，HUD 上本来就写着还剩几次，
     * 每翻一具尸体骂一句没必要。</p>
     */
    private static boolean trySpread(ServerPlayer shadow, PlayerBodyEntity body) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (!canSpread(shadow)) {
            return false;
        }
        long now = shadow.level().getGameTime();
        Long readyAt = spreadReadyAt.get(shadow.getUUID());
        if (readyAt != null && now < readyAt) {
            deny(shadow, "message.mozzarella.fog2.spread_cooldown",
                    (int) Math.ceil((readyAt - now) / 20.0));
            return false;
        }
        int cost = Math.max(0, cfg.fog2SpreadCost);
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(shadow);
        if (cost > 0 && (shop == null || shop.balance < cost)) {
            deny(shadow, "message.mozzarella.fog2.too_poor", cost);
            return false;
        }
        if (!spread(shadow, body)) {
            return false; // spread 自己会说明原因（尸体没凉透 / 那个人不在了）
        }
        if (cost > 0 && shop != null) {
            shop.addToBalance(-cost);
            shop.sync();
        }
        spreadReadyAt.put(shadow.getUUID(),
                now + Math.max(0, cfg.fog2SpreadCooldownSeconds) * 20L);
        return true;
    }

    /** 残像摸到雾影的尸体：接班。这么来的雾影用不了【蔓延】。 */
    public static boolean succeed(ServerPlayer afterimage, PlayerBodyEntity body) {
        MinecraftServer server = afterimage.getServer();
        if (server == null || !FogShadowAfterimageRole.isAfterimage(afterimage)) {
            return false;
        }
        // 只认雾影自己的尸体。他咽气那一刻状态被挪进 fallen（见 serverTick 的收摊循环），
        // 早先这里查的是 states，而 states 里那一份刚好在同一刻被删掉了——接班从来没成过。
        UUID owner = body.getPlayerUuid();
        State old = owner == null ? null : fallen.get(owner);
        if (old == null) {
            return false; // 不是雾影的尸体，让宿主照常开背包
        }
        if (noShadowTicks <= 0
                || noShadowTicks > Math.max(1, MozzarellaConfig.get().fog2SuccessionSeconds) * 20) {
            deny(afterimage, "message.mozzarella.fog2.too_late");
            return false;
        }
        body.discard();
        RoleUtils.changeRole(afterimage, com.mozzarella.MozzarellaMod.fogShadow2Role());
        RoleUtils.sendWelcomeAnnouncement(afterimage, com.mozzarella.MozzarellaMod.fogShadow2Role());
        State st = state(afterimage);
        st.fear = old.fear;
        st.contributors.addAll(old.contributors);
        st.canSpread = false; // 接班的用不了蔓延
        fallen.remove(owner);
        states.remove(owner);
        noShadowTicks = 0;
        afterimage.removeEffect(ModEffects.VOICE_SILENCE); // 接班之后又能说话了
        afterimage.displayClientMessage(Component.translatable("message.mozzarella.fog2.succeeded")
                .withStyle(ChatFormatting.DARK_PURPLE), false);
        return true;
    }

    // ==================== 死亡 / 胜利 ====================

    /** 死亡原因：场上没有雾影了，残像跟着散。 */
    public static final ResourceLocation AFTERIMAGE_FADE = ResourceLocation.fromNamespaceAndPath(
            com.mozzarella.MozzarellaMod.MOD_ID, "afterimage_fade");

    /**
     * 「你受困于这片区域，无法因离开游戏区域而死」——跳车不死，只把人送回出生房间。
     *
     * @return false 表示拦下这次死亡
     */
    public static boolean allowDeath(Player player, ResourceLocation reason) {
        if (!GameConstants.DeathReasons.FELL_OUT_OF_TRAIN.equals(reason)) {
            return true;
        }
        if (!(player instanceof ServerPlayer sp)) {
            return true;
        }
        if (!FogShadow2Role.isFogShadow2(sp) && !FogShadowAfterimageRole.isAfterimage(sp)) {
            return true;
        }
        GameUtils.teleportBackToRoom(sp);
        sp.displayClientMessage(Component.translatable("message.mozzarella.fog2.caught_here")
                .withStyle(ChatFormatting.DARK_GRAY), true);
        return false;
    }

    private static void checkWin(ServerPlayer shadow, State st) {
        if (won || st.fear < winThreshold) {
            return;
        }
        won = true;
        // 照秉烛人的路子：不重写 checkWin，条件达成时自己宣布，不阻挡其它阵营结算。
        //
        // <b>这里必须传"路径"而不是 toString()</b>：宿主 RoundTextRenderer 拼的是
        // "announcement.star.win." + CustomWinnerID 与 "game.win.star." + CustomWinnerID，
        // 而 lang 键建的是 ...win.fog_shadow_v2。传 "mozzarella:fog_shadow_v2" 查不到任何键，
        // 结算画面上就一个字都没有——旧雾影一直传的是 getPath()，所以它有文本。
        // 颜色也照旧雾影传裸色：那边 .withColor(int) 收的是 RGB，或上 0xFF000000 会超出 24 位。
        RoleUtils.customWinnerWin(shadow.serverLevel(), GameUtils.WinStatus.CUSTOM,
                FogShadow2Role.ID.getPath(), OptionalInt.of(FogShadow2Role.COLOR));
    }

    // ==================== 杂项 ====================

    /**
     * 显形时缠在雾影身上的黑烟。
     *
     * <p><b>只发给被显形的那一个人</b>：本相本来就只有他看得见，
     * 烟要是全场都看得见，等于替他把雾影指出来了。用的是
     * {@code sendParticles} 的单人重载（第一个参数传 {@link ServerPlayer} = 只发给他），
     * 而不是广播那一版。</p>
     */
    private static void manifestVisuals(ServerLevel level, ServerPlayer shadow, ServerPlayer target) {
        if (shadow.tickCount % 4 != 0 || target == null) {
            return;
        }
        level.sendParticles(target, ParticleTypes.LARGE_SMOKE, false,
                shadow.getX(), shadow.getY() + 1.0, shadow.getZ(), 2, 0.35, 0.6, 0.35, 0.01);
    }

    /**
     * 只放给一个人听的音效。
     *
     * <p>{@code ServerLevel.playSound(null, ...)} 那一版是<b>广播</b>——附近所有人都听得见。
     * 要点对点就得自己发 {@link ClientboundSoundPacket}，坐标照给，方位感不丢。</p>
     */
    private static void playToOne(ServerPlayer listener, Entity at, SoundEvent sound,
            float volume, float pitch) {
        if (listener.connection == null) {
            return;
        }
        listener.connection.send(new ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS,
                at.getX(), at.getEyeY(), at.getZ(), volume, pitch, listener.getRandom().nextLong()));
    }

    /**
     * Bug 修复 146 + 161：恐惧累计与蔓延次数改走<b>客户端右下角两行 HUD</b>（不再占 actionbar
     * 顶部，与技能键提示错开）。服务端仍权威推送：把数字打包成 {@link FogShadow2HudPayload}
     * 单发给本人；显形中的剩余秒数由 {@code tickShadow} 走快捷栏标题提示（161）。
     */
    private static void showHud(ServerPlayer shadow, State st) {
        if (shadow.tickCount % 10 != 0) {
            return;
        }
        int spreadLeft = Math.max(0, MozzarellaConfig.get().fog2SpreadMaxUses) - st.spreadUses;
        com.mozzarella.network.FogShadow2HudPayload payload =
                new com.mozzarella.network.FogShadow2HudPayload(
                        st.fear, winThreshold, spreadLeft, st.manifestTicks > 0);
        // 1.13.2.24：数值没变就不发（payload 是 record，equals 免费）。原来是恒定 2 包/秒，
        // 而恐惧累计/蔓延次数往往几十秒才动一次。
        if (payload.equals(LAST_HUD.put(shadow.getUUID(), payload))) {
            return;
        }
        ServerPlayNetworking.send(shadow, payload);
    }

    private static void deny(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    /** 上一次广播出去的外观快照 + 收件人名单（1.13.2.24）。 */
    private static FogShadow2StatePayload LAST_BROADCAST;
    private static final Set<UUID> LAST_BROADCAST_TARGETS = new HashSet<>();
    /** 每个雾影上一次收到的 HUD 数值（内容没变不发，见 {@link #showHud}）。 */
    private static final Map<UUID, com.mozzarella.network.FogShadow2HudPayload> LAST_HUD =
            new HashMap<>();

    /** 把"谁是残像 / 谁在对谁显形 / 谁顶着谁的皮"广播给所有客户端。 */
    private static void broadcastAll(MinecraftServer server) {
        FogShadow2StatePayload payload = FogShadow2State.snapshot(server);
        // 1.13.2.24：内容与收件人都没变就不发。这份快照每 20 tick 发一次，五张表（显形对象/
        // 残像/伪装）在绝大多数秒里一个字都没变——原来等于恒定 20 包/秒的编码与解码开销。
        // 收件人名单一起比：中途进来的玩家没收到过上一份，必须补发（名单不同就照发）。
        Set<UUID> targets = new HashSet<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            targets.add(p.getUUID());
        }
        if (payload.equals(LAST_BROADCAST) && targets.equals(LAST_BROADCAST_TARGETS)) {
            return;
        }
        LAST_BROADCAST = payload;
        LAST_BROADCAST_TARGETS.clear();
        LAST_BROADCAST_TARGETS.addAll(targets);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    /** 开局 / 结算清掉"上次发过什么"的记录，免得新一局的第一份包被当成重复而被省掉。 */
    private static void clearBroadcastCache() {
        LAST_BROADCAST = null;
        LAST_BROADCAST_TARGETS.clear();
        LAST_HUD.clear();
    }
}
