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
import com.mozzarella.network.FogShadowStatePayload;
import com.mozzarella.network.FogShadowStarePayload;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 雾影的服务端状态机与全部被动。
 *
 * <p>只有两个形态外加一个"可显形窗口"：</p>
 *
 * <pre>
 *          完成任务
 *   隐匿 ──────────► 隐匿（窗口开启，默认 5 秒）
 *    ▲                    │ 按技能键 / 买【无处可逃】
 *    │                    ▼
 *    └───────────────  显形（默认 5 秒）
 *       时间到 / 显形中挨打
 * </pre>
 *
 * <p><b>本相从开局那一刻就在</b>（含安全时间内，与宿主风精灵一致）：隐匿态下他不可见、
 * 不可命中、没有碰撞体积、脚步无声；只有显形的那几秒能被打到，而挨打也不会死，
 * 只是被打断（见 {@link #onManifestHit}）。</p>
 *
 * <p><b>胜利</b>按秉烛人的路子走：不重写 {@code checkWin}（那会压住别人的结算），
 * 恐惧值达标时自己去调 {@code RoleUtils.customWinnerWin}。见 {@link FogShadowRole} 的类注释。</p>
 */
public final class FogShadowLogic {

    /**
     * 皮肤编号，与客户端 {@code FogShadowClientState} 约定一致。
     *
     * <p>本相有<b>两张</b>，每次显形五五开随机一张；另有一张<b>彩蛋</b>，
     * 保底累进抽取（见 {@link #rollSkin}），抽中时整套吓人观感全部让位：没有粒子、没有心跳，
     * 只有那段专属音效。</p>
     */
    public static final int SKIN_SHADOW_A = 0;
    public static final int SKIN_SHADOW_B = 1;
    public static final int SKIN_EGG = 2;

    /** 脸上那两点亮红"眼睛"。别调大：一大就糊成一团红斑，看不出是眼睛。 */
    private static final DustParticleOptions RED_EYE =
            new DustParticleOptions(new org.joml.Vector3f(1.0f, 0.05f, 0.05f), 0.6f);

    /** 显形起手那一下的音效；结束时要按名字把它掐掉，所以单独存一份。 */
    private static final net.minecraft.sounds.SoundEvent MANIFEST_SOUND = SoundEvents.ENDERMAN_STARE;

    /** 显形期间每秒一记的心跳。同样要能掐掉。 */
    private static final net.minecraft.sounds.SoundEvent HEARTBEAT_SOUND = SoundEvents.WARDEN_HEARTBEAT;

    /**
     * 即便挨了打也照样致死的死因白名单。
     *
     * <p>裁定 1：雾影只免疫"来自其他玩家的伤害"。投票处决、指令处决这类流程虽然也带着击杀者，
     * 但不是武器伤害，必须放行——否则雾影会变成真·无敌，连投票都投不掉。
     * 至于掉出列车 / 毒 / AFK 判死那类<b>没有击杀者</b>的死法，走的是另一个事件
     * （{@code AllowPlayerDeath}），我们压根不注册，天然照常生效。</p>
     */
    private static final Set<ResourceLocation> ALWAYS_LETHAL = Set.of(
            GameConstants.DeathReasons.VOTED_OUT,
            GameConstants.DeathReasons.EXECUTE,
            GameConstants.DeathReasons.GOD_COMMAND,
            GameConstants.DeathReasons.REPAIR_TRIAL_EXECUTION);

    /** 雾影 UUID → 状态。一局至多一位，但按 UUID 存着更省心。 */
    private static final Map<UUID, State> states = new HashMap<>();

    /** 获胜所需恐惧值，开局按人数算出来。 */
    private static int winThreshold = 0;

    /** 本相是否已显现（= 是否在对局中）。 */
    private static boolean revealed = false;

    /** 本局是否已经宣布过雾影获胜，避免重复触发结算。 */
    private static boolean won = false;

    /** 下一 tick 要还给攻击方的耐久快照，见 {@link #scheduleRestore}。 */
    private static final List<PendingRestore> pendingRestores = new ArrayList<>();

    private static final class State {
        double fear;
        /** 剩余的"可发动显形"窗口（刻）。 */
        int windowTicks;
        /** 剩余显形时长（刻）。 */
        int manifestTicks;
        /** 上一 tick 的注视人数——挨打时要扣「注视人数 + 1」点恐惧。 */
        int lastGazers;
        /** 本次显形抽到的皮肤。 */
        int skinVariant = SKIN_SHADOW_A;
        /** 连续几次没抽中彩蛋了——保底累进用，抽中即清零。 */
        int eggMisses;
        /** 本次显形已经锁过视角的人，避免每 tick 重复发包。 */
        final Set<UUID> stared = new HashSet<>();
        /** 本次显形被按在 0 上的人 → 显形结束时该还给他的理智值。 */
        final Map<UUID, Float> parkedMood = new HashMap<>();
    }

    /** 攻击方的手持物快照：下一 tick 原样塞回去，等于"把这一刀的耐久损耗补回来"。 */
    private record PendingRestore(UUID attacker, int slot, ItemStack snapshot) {
    }

    private FogShadowLogic() {
    }

    // ==================== 生命周期 ====================

    /**
     * 开局：清空上一局残留，按人数算出获胜线，本相<b>当场</b>显现。
     *
     * <p>本相原设计是"安全时间结束后开始"，实测改成了<b>开局即隐匿</b>（含安全时间内）——
     * 与宿主风精灵一致（那位是靠角色自带的 {@code MobEffects.INVISIBILITY} 从头隐到尾的）。
     * 顺带也就不再依赖 {@code OnGameTrueStarted} 了，那个事件只在模式确实有安全时间时才触发。</p>
     *
     * <p>宿主在 {@code GameUtils.initializeGame} 里是<b>先分配角色、后触发本事件</b>，
     * 所以这里能直接点到人。中途被转化过来的（命运少女之类）由 {@link #serverTick} 补建状态。</p>
     */
    public static void onGameStart(ServerLevel level) {
        clearAll(level.getServer());
        won = false;
        int players = 0;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (!p.isSpectator()) {
                players++;
            }
        }
        winThreshold = Math.max(1, players) * Math.max(1, MozzarellaConfig.get().fogShadowWinFearPerPlayer);
        revealed = true;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (FogShadowRole.isFogShadow(p)) {
                onBecomeFogShadow(p);
            }
        }
    }

    /** 建好状态、广播形态、告诉本人。开局与中途转化共用。 */
    private static void onBecomeFogShadow(ServerPlayer player) {
        state(player);
        broadcast(player.getServer(), player, true, false, SKIN_SHADOW_A);
        applyHiddenEffects(player, MozzarellaConfig.get(), true);
        player.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.revealed")
                .withStyle(ChatFormatting.DARK_GRAY), false);
    }

    /** 结算 / 换局：把广播撤干净，别让隐形状态留到下一局。 */
    public static void clearAll(MinecraftServer server) {
        for (UUID id : new ArrayList<>(states.keySet())) {
            dropState(server, id);
        }
        states.clear();
        pendingRestores.clear();
        revealed = false;
        LAST_HUD_TEXT.clear(); // 换局：别拿上一局的文本当"重复"把新局第一条 HUD 省掉
        LAST_HUD_TICK.clear();
    }

    /** 撤掉某人的隐匿：摘效果、撤广播、删状态。掉线 / 被转化 / 结算都走这里。 */
    private static void dropState(MinecraftServer server, UUID id) {
        State st = states.remove(id);
        if (st != null) {
            // 雾影中途没了（掉线 / 换职业 / 结算），被他按住理智的人得放回去，
            // 否则那几个人这一局就永远顶着 0 理智跑了。
            restoreParkedMood(server, st);
        }
        if (server == null) {
            return;
        }
        ServerPlayer holder = server.getPlayerList().getPlayer(id);
        if (holder != null) {
            holder.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
            holder.removeEffect(org.agmas.noellesroles.init.ModEffects.FOOTSTEP_VANISH);
            holder.removeEffect(org.agmas.noellesroles.init.ModEffects.VOICE_SILENCE);
            holder.removeEffect(org.agmas.noellesroles.init.ModEffects.CHAT_BAN);
        }
        broadcastRaw(server, new FogShadowStatePayload(id, false, false, SKIN_SHADOW_A));
    }

    /** 雾影自己死了（掉车 / 投票 / AFK 之类）：状态收摊。 */
    public static void onDeath(ServerPlayer player) {
        if (states.containsKey(player.getUUID())) {
            dropState(player.getServer(), player.getUUID());
        }
    }

    // ==================== 每 tick ====================

    /** 每 tick 复用的"要撤掉的状态"缓冲（1.13.2.24）：原来每 tick 都拷一份 keySet。 */
    private static final List<UUID> STATE_KEY_SCRATCH = new ArrayList<>();
    /** 每个雾影上一次收到的 HUD 文本（内容没变不重发，见 {@link #showHud}）。 */
    private static final Map<UUID, Component> LAST_HUD_TEXT = new HashMap<>();
    /** 上一次真正发出该 HUD 的 tickCount（actionbar 会淡出，最长 30 tick 必须重发一次）。 */
    private static final Map<UUID, Integer> LAST_HUD_TICK = new HashMap<>();

    public static void serverTick(MinecraftServer server) {
        // 先把上一 tick 排的耐久还了——宿主是"先杀人后扣耐久"，同 tick 还会被覆盖掉。
        flushRestores(server);

        if (!revealed) {
            return;
        }

        // 掉线 / 被转化成别的职业的人要及时撤广播，否则客户端会把他永远当成隐形的。
        STATE_KEY_SCRATCH.clear();
        STATE_KEY_SCRATCH.addAll(states.keySet());
        for (UUID id : STATE_KEY_SCRATCH) {
            ServerPlayer holder = server.getPlayerList().getPlayer(id);
            if (holder == null || !FogShadowRole.isFogShadow(holder)) {
                dropState(server, id);
            }
        }

        MozzarellaConfig cfg = MozzarellaConfig.get();
        // getPlayers() 本身就是一份快照列表，循环体只改 states / 广播，不再需要拷贝一份。
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!FogShadowRole.isFogShadow(player)) {
                continue;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (game == null || !game.isRunning()) {
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                onDeath(player);
                continue;
            }
            if (!states.containsKey(player.getUUID())) {
                // 开局时还不是雾影、中途被转化过来的：现在补建。
                onBecomeFogShadow(player);
            }
            tickOne(player, state(player), cfg);
        }
    }

    private static void tickOne(ServerPlayer player, State st, MozzarellaConfig cfg) {
        if (st.windowTicks > 0) {
            st.windowTicks--;
        }

        if (st.manifestTicks > 0) {
            st.manifestTicks--;
            tickManifest(player, st, cfg);
            if (st.manifestTicks <= 0) {
                endManifest(player, st, false);
            }
        } else {
            applyHiddenEffects(player, cfg, false);
            st.lastGazers = 0;
            st.fear += cfg.fogShadowIdleFearPerSecond / 20.0;
        }

        // 隐匿态的状态包每秒补一次，接住中途进服的人（客户端表是纯本地的）。
        if (player.tickCount % 20 == 0) {
            broadcast(player.getServer(), player, true, st.manifestTicks > 0, st.skinVariant);
        }

        checkWin(player, st);
        showHud(player, st, cfg);
    }

    /** 显形中的每 tick：黑烟、注视扫描、恐惧累加、理智衰落、强制转头。 */
    private static void tickManifest(ServerPlayer player, State st, MozzarellaConfig cfg) {
        ServerLevel level = player.serverLevel();
        manifestVisuals(player, level, st);

        double range = cfg.fogShadowGazeRange;

        // 「雾影在看谁」这份名单强制转头与理智归零都要，扫一遍就够。
        List<ServerPlayer> inView =
                cfg.fogShadowForceStareSeconds > 0 || cfg.fogShadowManifestSanZero
                        ? FogShadowGaze.playersInView(player, range)
                        : List.of();

        // 被显形的雾影看见 = 理智当场见底。第一次撞上时把原值收进兜里，
        // 之后每 tick 按着 0 不放（吃东西之类的回复也压得住），显形结束再还。
        if (cfg.fogShadowManifestSanZero) {
            for (ServerPlayer target : inView) {
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(target);
                if (mood == null) {
                    continue;
                }
                st.parkedMood.putIfAbsent(target.getUUID(), mood.getMood());
                mood.setMood(0f);
            }
        }

        List<ServerPlayer> gazers = FogShadowGaze.gazers(player, range);
        st.lastGazers = gazers.size();

        double fearPerTick = cfg.fogShadowFearPerPlayerPerSecond / 20.0;
        float drain = GameConstants.MOOD_DRAIN * cfg.fogShadowSanDrainMultiplier;
        for (ServerPlayer gazer : gazers) {
            st.fear += fearPerTick;
            if (drain <= 0f) {
                continue;
            }
            // 已经被按在 0 上的人：这几秒的衰减记在"待归还的那份"里扣。
            // 扣活的那份没意义（本来就是 0），显形一结束把原值还回去等于这一场白掉。
            Float parked = st.parkedMood.get(gazer.getUUID());
            if (parked != null) {
                st.parkedMood.put(gazer.getUUID(), Math.max(0f, parked - drain));
                continue;
            }
            // 裁定 5：不看目标手上有没有任务，直接扣。宿主的自然衰减只在有任务时才走，
            // 照它的口径做倍率的话"手上没任务的人就完全不怕鬼"，不合理。
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(gazer);
            if (mood != null) {
                mood.setMood(mood.getMood() - drain);
            }
        }

        // 强制转头：范围内还没锁过的人，补发一条锁到显形结束。
        if (cfg.fogShadowForceStareSeconds > 0) {
            int remaining = Math.min(st.manifestTicks, cfg.fogShadowForceStareSeconds * 20);
            if (remaining > 0) {
                for (ServerPlayer target : inView) {
                    if (st.stared.add(target.getUUID())) {
                        ServerPlayNetworking.send(target, new FogShadowStarePayload(player.getId(), remaining));
                    }
                }
            }
        }
    }

    /** 按 {@code fogShadowSmokeDensityPercent} 缩放黑烟数量；100% 就是这里写死的基准值。 */
    private static int scaled(int base) {
        return Math.max(0, base * Math.max(0, MozzarellaConfig.get().fogShadowSmokeDensityPercent) / 100);
    }

    /**
     * 显形每 tick 的观感：<b>两点红色"眼睛"</b>，脚下一缕烟，外加每秒一记心跳。
     *
     * <p>眼睛是拿视线方向与右手方向在头前面算出来的两个点，各放<b>一颗</b>红色 {@code DUST}——
     * 玩家皮肤是纯黑的，红点落在脸的位置上就成了一双发光的眼。转头会跟着转。</p>
     *
     * <p><b>数量必须抠着给</b>：1.9.1.0 每 tick 撒了二十几颗，一秒近五百颗，整个人糊成一团
     * 看不出形状，"头部红光"也乱成红斑。现在每 tick 只有 2 颗眼睛 + 1 缕烟，
     * 光晕改成每 5 tick 一颗、贴着头放。</p>
     */
    private static void manifestVisuals(ServerPlayer player, ServerLevel level, State st) {
        if (st.skinVariant == SKIN_EGG) {
            return; // 彩蛋那一场不要任何粒子与心跳，全场只剩那段音效
        }
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();

        // 缠身的黑烟。1.9.1.1 砍到"隔 tick 一颗"是砍过头了，现在裹住整个人；
        // 但红眼睛那两颗一颗都不加——上一轮"很乱"的正是红光，不能跟着涨。
        int body = scaled(3);
        if (body > 0) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.9, z, body, 0.32, 0.55, 0.32, 0.005);
        }
        int feet = scaled(2);
        if (feet > 0) {
            level.sendParticles(ParticleTypes.SMOKE, x, y + 0.15, z, feet, 0.3, 0.05, 0.3, 0.01);
        }

        // 一双眼睛：视线方向前 0.30 格、左右各偏 0.11 格，零散布，一边一颗。
        Vec3 look = player.getLookAngle().normalize();
        Vec3 right = new Vec3(-look.z, 0.0, look.x).normalize();
        Vec3 eyeCenter = new Vec3(x, player.getEyeY() + 0.03, z).add(look.scale(0.30));
        for (int side = -1; side <= 1; side += 2) {
            Vec3 eye = eyeCenter.add(right.scale(0.11 * side));
            level.sendParticles(RED_EYE, eye.x, eye.y, eye.z, 1, 0.0, 0.0, 0.0, 0.0);
        }

        // 头部的红光：贴着头顶极小范围来一颗，够出"头在发红光"的意思，不至于乱。
        if (st.manifestTicks % 5 == 0) {
            level.sendParticles(RED_EYE, x, player.getEyeY() + 0.22, z, 1, 0.10, 0.06, 0.10, 0.0);
        }

        // 每秒一记心跳。最后一秒不再起新的，免得人都没了声还在响。
        if (st.manifestTicks % 20 == 0 && st.manifestTicks >= 20) {
            level.playSound(null, x, y, z, HEARTBEAT_SOUND, SoundSource.PLAYERS, 1.6f, 0.6f);
        }
    }

    /**
     * 隐匿态每秒续一次的两个效果：<b>原版隐身</b>与<b>脚步消失</b>。
     * 原版效果会自然过期，续着比一次性给无限时长好收拾（掉线 / 结算都不用记得摘）。
     *
     * <p><b>为什么要挂原版 {@code MobEffects.INVISIBILITY}</b>：不挂的话服务端并不知道他"隐形"，
     * 于是宿主 {@code CollisionRules} 里那两条 {@code hasEffect(INVISIBILITY)} 的规则不生效——
     * 人是看不见了，<b>碰撞体积还在</b>，撞上去就露馅。风精灵走的正是这条路
     * （{@code ModRoles.WIND_YAOSE} 是个自带隐身效果的 {@code ExtraEffectRole}）。</p>
     *
     * <p>代价是原版隐身连他<b>自己</b>都看不见自己——由客户端的 {@code FogShadowInvisibleMixin}
     * 反向修正回来（对本人与旁观者强制返回 false）。</p>
     */
    private static void applyHiddenEffects(ServerPlayer player, MozzarellaConfig cfg, boolean force) {
        if (!force && player.tickCount % 20 != 0) {
            return;
        }
        player.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY,
                60, 0, true, false, false));
        if (cfg.fogShadowFootstepVanish) {
            player.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.FOOTSTEP_VANISH,
                    60, 0, true, false, false));
        }
        // 隐匿时说不出话（投稿原文是反过来写的：显形期间"你的声音可以被他人听见"）。
        // 两个效果都照宿主静语者用：VOICE_SILENCE 掐语音、CHAT_BAN 掐打字。
        if (cfg.fogShadowMuteWhileHidden) {
            player.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.VOICE_SILENCE,
                    60, 0, true, false, false));
            player.addEffect(new MobEffectInstance(org.agmas.noellesroles.init.ModEffects.CHAT_BAN,
                    60, 0, true, false, false));
        }
    }

    private static void showHud(ServerPlayer player, State st, MozzarellaConfig cfg) {
        if (player.tickCount % 10 != 0) {
            return;
        }
        Component text;
        if (st.manifestTicks > 0) {
            text = Component.translatable("hud.mozzarella.fog_shadow.manifest",
                    String.format("%.1f", st.manifestTicks / 20.0),
                    (int) st.fear, winThreshold, st.lastGazers);
        } else if (st.windowTicks > 0) {
            text = Component.translatable("hud.mozzarella.fog_shadow.window",
                    String.format("%.1f", st.windowTicks / 20.0), (int) st.fear, winThreshold);
        } else {
            text = Component.translatable("hud.mozzarella.fog_shadow.idle", (int) st.fear, winThreshold);
        }
        // 1.13.2.24：文本与上次逐字相同就<b>少发几次</b>（Component 的 equals 比较翻译键与参数）。
        // ⚠️ 不能"没变就完全不发"：这条 HUD 走 actionbar（displayClientMessage(msg, true)），
        // 原版 60 tick 后会自动淡出，必须周期性重发才能常驻。所以给 30 tick（1.5 秒）的刷新上限——
        // 隐匿时窗口/显形秒数都是 0、文本常常几十秒不变，包量从 2/秒 降到 0.67/秒，显示不受影响。
        Component prev = LAST_HUD_TEXT.put(player.getUUID(), text);
        Integer lastTick = LAST_HUD_TICK.get(player.getUUID());
        if (text.equals(prev) && lastTick != null && player.tickCount - lastTick < 30) {
            return;
        }
        LAST_HUD_TICK.put(player.getUUID(), player.tickCount);
        player.displayClientMessage(text.copy().withStyle(ChatFormatting.DARK_GRAY), true);
    }

    // ==================== 显形 ====================

    /** 完成任务：开启显形窗口。 */
    public static void openWindow(ServerPlayer player) {
        if (!revealed || !FogShadowRole.isFogShadow(player)) {
            return;
        }
        State st = state(player);
        st.windowTicks = Math.max(1, MozzarellaConfig.get().fogShadowManifestWindowSeconds) * 20;
        player.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.window_open")
                .withStyle(ChatFormatting.DARK_GRAY), true);
    }

    /**
     * 技能键【显形】。
     *
     * @return {@code false} 表示这次没打出去（不进冷却）
     */
    public static boolean tryManifest(ServerPlayer player) {
        if (!revealed) {
            deny(player, "message.mozzarella.fog_shadow.not_revealed");
            return false;
        }
        State st = state(player);
        if (st.manifestTicks > 0) {
            deny(player, "message.mozzarella.fog_shadow.already_manifest");
            return false;
        }
        if (st.windowTicks <= 0) {
            deny(player, "message.mozzarella.fog_shadow.no_window");
            return false;
        }
        st.windowTicks = 0;
        startManifest(player, st);
        return true;
    }

    /** 商店【无处可逃】：绕过窗口限制，买下即刻显形。 */
    public static boolean forceManifest(ServerPlayer player) {
        if (!revealed || !FogShadowRole.isFogShadow(player)) {
            deny(player, "message.mozzarella.fog_shadow.not_revealed");
            return false;
        }
        State st = state(player);
        if (st.manifestTicks > 0) {
            deny(player, "message.mozzarella.fog_shadow.already_manifest");
            return false;
        }
        startManifest(player, st);
        return true;
    }

    private static void startManifest(ServerPlayer player, State st) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        st.manifestTicks = Math.max(1, cfg.fogShadowManifestSeconds) * 20;
        st.stared.clear();
        st.skinVariant = rollSkin(player, st, cfg);
        broadcast(player.getServer(), player, true, true, st.skinVariant);
        // 现了形就别再隐身、也别再消音了——隐匿态每秒续的那两份还剩几秒，得手动摘掉。
        player.removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY);
        player.removeEffect(org.agmas.noellesroles.init.ModEffects.FOOTSTEP_VANISH);
        player.removeEffect(org.agmas.noellesroles.init.ModEffects.VOICE_SILENCE);
        player.removeEffect(org.agmas.noellesroles.init.ModEffects.CHAT_BAN);

        ServerLevel level = player.serverLevel();
        if (st.skinVariant == SKIN_EGG) {
            // 彩蛋：整套吓人观感全部让位——没有粒子、没有心跳，只有那段专属音效从头放到尾。
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    com.mozzarella.ModSounds.FOG_SHADOW_EGG, SoundSource.PLAYERS, 2.0f, 1.0f);
        } else {
            // 只留末影人凝视那一声"WOOP"——够吓人，而且短。
            // 监守者咆哮（3 秒以上）与尖啸体嘶鸣都比 5 秒的显形还拖沓，会在人消失之后继续响，已去掉。
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    MANIFEST_SOUND, SoundSource.PLAYERS, 1.8f, 0.8f);
            // 一团炸开的墨与烟。
            level.sendParticles(ParticleTypes.SQUID_INK,
                    player.getX(), player.getY() + 1.0, player.getZ(), scaled(40), 0.5, 0.9, 0.5, 0.02);
            level.sendParticles(ParticleTypes.LARGE_SMOKE,
                    player.getX(), player.getY() + 1.0, player.getZ(), scaled(28), 0.45, 0.8, 0.45, 0.02);
        }

        // 【精神错乱】：以雾影为观察者，视野内的人物品栏被打乱。
        int chaosRange = cfg.fogShadowChaosRange;
        if (chaosRange > 0) {
            for (ServerPlayer target : FogShadowGaze.playersInView(player, chaosRange)) {
                shuffleInventory(target);
            }
        }
    }

    /** 显形结束。{@code interrupted} 为 true 表示是挨打打断的。 */
    private static void endManifest(ServerPlayer player, State st, boolean interrupted) {
        st.manifestTicks = 0;
        st.lastGazers = 0;
        st.skinVariant = SKIN_SHADOW_A;
        broadcast(player.getServer(), player, true, false, SKIN_SHADOW_A);
        // 立刻隐回去。等下一次每秒续期的话，中间会有最多 1 秒的"看得见摸得着"。
        applyHiddenEffects(player, MozzarellaConfig.get(), true);
        // 人一消失，声音也得跟着停——不然还能听见半截心跳 / 半截嘶吼，位置全暴露了。
        stopManifestSounds(player);
        // 提前解锁所有被强制转头的人。
        if (player.getServer() != null) {
            for (UUID id : st.stared) {
                ServerPlayer target = player.getServer().getPlayerList().getPlayer(id);
                if (target != null) {
                    ServerPlayNetworking.send(target, new FogShadowStarePayload(player.getId(), 0));
                }
            }
        }
        st.stared.clear();
        restoreParkedMood(player.getServer(), st);
        if (interrupted) {
            player.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.interrupted")
                    .withStyle(ChatFormatting.RED), true);
        }
    }

    /**
     * 把【显形】期间按在 0 上的理智还回去。
     *
     * <p>还的是"撞见那一刻的值，减去这期间因注视掉的那部分"——见 {@link #tickManifest} 里
     * 对 {@code parkedMood} 的扣减。人下线了就算了，重进本来也是重新发牌。</p>
     */
    private static void restoreParkedMood(MinecraftServer server, State st) {
        if (st.parkedMood.isEmpty()) {
            return;
        }
        if (server != null) {
            for (Map.Entry<UUID, Float> entry : st.parkedMood.entrySet()) {
                ServerPlayer target = server.getPlayerList().getPlayer(entry.getKey());
                if (target == null) {
                    continue;
                }
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(target);
                if (mood != null) {
                    mood.setMood(entry.getValue());
                }
            }
        }
        st.parkedMood.clear();
    }

    /**
     * 掐掉显形期间放出去的两个音效。
     *
     * <p>{@code playSound} 一旦发出去就由客户端自己播到底，服务端管不着；要提前停只能补一条
     * {@code ClientboundStopSoundPacket}（按音效 id + 分类停）。范围取 48 格——比这两个音效
     * 本身的可听距离宽一点，免得漏掉边上的人。</p>
     */
    private static void stopManifestSounds(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        Vec3 center = player.position();
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            if (target.level() != player.level() || target.position().distanceToSqr(center) > 48 * 48) {
                continue;
            }
            target.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                    MANIFEST_SOUND.getLocation(), SoundSource.PLAYERS));
            target.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                    HEARTBEAT_SOUND.getLocation(), SoundSource.PLAYERS));
            target.connection.send(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                    com.mozzarella.ModSounds.FOG_SHADOW_EGG_ID, SoundSource.PLAYERS));
        }
    }

    /**
     * 抽这次显形的脸。
     *
     * <p>彩蛋是<b>保底累进</b>的：基础 5%，没抽中就给下一次 +5%，抽中后清零。
     * 于是最坏情况第 20 次必出，而不会出现"一整局都没见过"或"连着三次都是它"。
     * 计数存在 {@link State} 里，<b>每局重置</b>。</p>
     *
     * <p>没抽中彩蛋时，本相两张五五开。每次显形重抽，所以同一局里前后两次可能不是同一张脸——
     * 本来就该这样。</p>
     */
    private static int rollSkin(ServerPlayer player, State st, MozzarellaConfig cfg) {
        int chance = Math.max(0, cfg.fogShadowEggChance)
                + Math.max(0, cfg.fogShadowEggPityStep) * st.eggMisses;
        if (chance > 0 && player.getRandom().nextInt(100) < chance) {
            st.eggMisses = 0;
            return SKIN_EGG;
        }
        st.eggMisses++;
        return player.getRandom().nextBoolean() ? SKIN_SHADOW_A : SKIN_SHADOW_B;
    }

    // ==================== 显形中挨打 ====================

    /**
     * 死亡事件的入口。返回 {@code true} 表示这次死亡照常生效，{@code false} 表示被免疫。
     *
     * <p>雾影永远不会被玩家打死：隐匿时连打都打不到（客户端射线已经把他剔除，这里是防改包的兜底），
     * 显形时挨打则走"打断 + 补偿"这条支线。</p>
     */
    public static boolean allowDeath(Player victim, Player killer, ResourceLocation reason) {
        if (!(victim instanceof ServerPlayer sp) || !FogShadowRole.isFogShadow(sp) || !revealed) {
            return true;
        }
        if (reason != null && ALWAYS_LETHAL.contains(reason)) {
            return true;
        }
        State st = state(sp);
        if (st.manifestTicks > 0) {
            onManifestHit(sp, st, killer, reason);
        } else {
            onHiddenHit(sp);
        }
        return false;
    }

    /**
     * <b>隐匿状态下</b>挨了一下：命还是不会掉，但自己被缓慢 IV 拖住半分钟（可配）。
     *
     * <p>隐匿态本来是"连打都打不到"，能挨上说明他正巧站在别人的挥空路线上——
     * 这一下等于被人摸黑撞了个正着，罚他跑不动是合理的代价，也让"贴脸围观"有了风险。</p>
     */
    private static void onHiddenHit(ServerPlayer victim) {
        int seconds = MozzarellaConfig.get().fogShadowHiddenHitSlownessSeconds;
        if (seconds <= 0) {
            return;
        }
        victim.addEffect(new MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,
                seconds * 20, 3, true, false, true));
        victim.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.hidden_hit")
                .withStyle(ChatFormatting.RED), true);
    }

    /**
     * 显形期间受到致命伤害：不死，改为打断显形 + 扣「注视人数 + 1」点恐惧 +
     * 攻击方回半管理智 + 按武器补偿 + 周围一圈物品冷却。
     */
    private static void onManifestHit(ServerPlayer victim, State st, Player killer, ResourceLocation reason) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        st.fear = Math.max(0, st.fear - (st.lastGazers + 1));
        endManifest(victim, st, true);

        ServerLevel level = victim.serverLevel();
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 1.4f, 1.2f);

        if (killer instanceof ServerPlayer attacker) {
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(attacker);
            if (mood != null) {
                mood.setMood(mood.getMood() + 0.5f);
            }
            compensate(attacker, reason);
            attacker.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.attacker")
                    .withStyle(ChatFormatting.DARK_PURPLE), true);
        }

        applyNearbyCooldowns(level, victim.position(),
                cfg.fogShadowHitCooldownRange, cfg.fogShadowHitCooldownSeconds * 20);
    }

    /** 按攻击手段补偿攻击方（裁定 12 的对照表）。 */
    private static void compensate(ServerPlayer attacker, ResourceLocation reason) {
        if (reason == null) {
            return;
        }
        if (reason.equals(GameConstants.DeathReasons.DERRINGER)) {
            RoleUtils.insertStackInFreeSlot(attacker, TMMItems.DERRINGER.getDefaultInstance());
            return;
        }
        // 4.3.6 起 noellesroles 那条 arrow 死亡原因（原 NOELLES_ARROW）已并入宿主的 ARROW，
        // 常量被删掉了，这里只留一条。
        if (reason.equals(GameConstants.DeathReasons.ARROW)) {
            ItemStack arrow = Items.TIPPED_ARROW.getDefaultInstance();
            arrow.set(DataComponents.ITEM_NAME, Component.translatable("item.poison_arrow.name"));
            arrow.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.POISON));
            arrow.set(DataComponents.MAX_STACK_SIZE, 1);
            RoleUtils.insertStackInFreeSlot(attacker, arrow);
            return;
        }
        if (reason.equals(GameConstants.DeathReasons.KNIFE)
                || reason.equals(GameConstants.DeathReasons.BATON_KILL)
                || reason.equals(GameConstants.DeathReasons.FIRE_AXE)) {
            scheduleRestore(attacker);
        }
        // 双节棍 / 空手：无事发生（投稿原文）。
    }

    /**
     * 记下攻击方此刻的手持物，<b>下一 tick</b> 原样塞回去并清掉冷却。
     *
     * <p>不能同 tick 做：宿主的收包处理是<b>先</b>调 {@code killPlayer}（也就是我们所在的这个事件）、
     * <b>后</b>扣耐久与加冷却的，现在改了会被随后覆盖掉。裁定 11 也据此把"恢复到击中之前"
     * 落地成"把这一刀的损耗补回来"，效果一致而不用抢时序。</p>
     */
    private static void scheduleRestore(ServerPlayer attacker) {
        int slot = attacker.getInventory().selected;
        ItemStack held = attacker.getInventory().getItem(slot);
        if (held.isEmpty()) {
            return;
        }
        pendingRestores.add(new PendingRestore(attacker.getUUID(), slot, held.copy()));
    }

    private static void flushRestores(MinecraftServer server) {
        if (pendingRestores.isEmpty()) {
            return;
        }
        for (PendingRestore restore : new ArrayList<>(pendingRestores)) {
            ServerPlayer attacker = server.getPlayerList().getPlayer(restore.attacker());
            if (attacker == null) {
                continue;
            }
            ItemStack now = attacker.getInventory().getItem(restore.slot());
            if (!now.isEmpty() && now.is(restore.snapshot().getItem())) {
                attacker.getInventory().setItem(restore.slot(), restore.snapshot());
                attacker.getCooldowns().removeCooldown(restore.snapshot().getItem());
            }
        }
        pendingRestores.clear();
    }

    /**
     * 半径内所有玩家身上的物品进入冷却。
     *
     * <p>宿主的 {@code GameUtils.addItemCooldowns} 是全场版本，还会顺手挂上 {@code SAFE_TIME} /
     * {@code SKILL_BANED}，不适合这里；改成只对<b>范围内玩家背包里实际有的</b>对局物品下冷却，
     * 更省也更准。</p>
     */
    private static void applyNearbyCooldowns(ServerLevel level, Vec3 center, double range, int ticks) {
        if (ticks <= 0 || range <= 0) {
            return;
        }
        double rangeSqr = range * range;
        for (ServerPlayer player : level.players()) {
            if (player.position().distanceToSqr(center) > rangeSqr
                    || !GameUtils.isPlayerAliveAndSurvival(player)) {
                continue;
            }
            Set<Item> seen = new HashSet<>();
            for (ItemStack stack : player.getInventory().items) {
                if (stack.isEmpty() || !seen.add(stack.getItem())) {
                    continue;
                }
                if (isGameItem(stack.getItem())) {
                    player.getCooldowns().addCooldown(stack.getItem(), ticks);
                }
            }
        }
    }

    /** 只给"对局物品"下冷却：宿主与各附属的物品，外加原版的弓 / 三叉戟 / 钟。 */
    private static boolean isGameItem(Item item) {
        if (item == Items.BOW || item == Items.CROSSBOW || item == Items.TRIDENT || item == Items.CLOCK) {
            return true;
        }
        String namespace = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return !"minecraft".equals(namespace);
    }

    // ==================== 精神错乱 ====================

    /**
     * 打乱主物品栏（0–35）里的<b>非空</b>槽位顺序。空格不参与，盔甲与副手不动
     * （投稿原文："仅物品与物品交换，空格不受影响"）。
     */
    private static void shuffleInventory(ServerPlayer player) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (!player.getInventory().items.get(i).isEmpty()) {
                slots.add(i);
            }
        }
        if (slots.size() < 2) {
            return;
        }
        List<ItemStack> stacks = new ArrayList<>(slots.size());
        for (int slot : slots) {
            stacks.add(player.getInventory().items.get(slot));
        }
        java.util.Collections.shuffle(stacks, new java.util.Random(player.getRandom().nextLong()));
        for (int i = 0; i < slots.size(); i++) {
            player.getInventory().items.set(slots.get(i), stacks.get(i));
        }
        player.containerMenu.broadcastChanges();
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(Component.translatable("message.mozzarella.fog_shadow.chaos")
                .withStyle(ChatFormatting.DARK_PURPLE), true);
    }

    // ==================== 胜利 ====================

    private static void checkWin(ServerPlayer player, State st) {
        if (won || winThreshold <= 0 || st.fear < winThreshold) {
            return;
        }
        won = true;
        RoleUtils.customWinnerWin(player.serverLevel(), GameUtils.WinStatus.CUSTOM,
                FogShadowRole.ID.getPath(), OptionalInt.of(FogShadowRole.COLOR));
    }

    // ==================== 杂项 ====================

    /** 该玩家此刻是否处于<b>隐匿</b>态（本相已显现且没在显形）。 */
    public static boolean isHidden(Player player) {
        if (!revealed) {
            return false;
        }
        State st = states.get(player.getUUID());
        return st != null && st.manifestTicks <= 0;
    }

    private static State state(ServerPlayer player) {
        return states.computeIfAbsent(player.getUUID(), id -> new State());
    }

    private static void deny(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    private static void broadcast(MinecraftServer server, ServerPlayer player,
            boolean active, boolean manifest, int skinVariant) {
        if (server == null) {
            return;
        }
        broadcastRaw(server, new FogShadowStatePayload(player.getUUID(), active, manifest, skinVariant));
    }

    private static void broadcastRaw(MinecraftServer server, FogShadowStatePayload payload) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }
}
