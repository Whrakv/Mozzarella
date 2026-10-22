package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.HaiqingTraumaSyncPayload;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 命运少女【命运创伤】（1.13 计划，取代旧"刀锁"）。
 *
 * <p>规则：</p>
 * <ul>
 *   <li>命运少女<b>存在击杀能力队友（≥1）</b>时，她的刀命中不击杀，改为对目标施加【命运创伤】：
 *       禁言（{@code CHAT_BAN}）+ 禁发消息（{@code VOICE_SILENCE}，与宿主静语者同套效果；
 *       用户要求这两个效果的<b>图标在屏幕右侧可见、粒子不可见</b>）、
 *       全部物品立刻进入冷却（时长 = 各物品自己的冷却，宿主 {@code GameConstants.ITEM_COOLDOWNS} 表）、
 *       在所有杀手的杀手直觉中以深蓝色高亮（客户端钩子）。</li>
 *   <li>创伤持续到解除或死亡，无法自行摆脱；场上<b>没有命运少女</b>时全部解除（她死亡/换职业）。</li>
 *   <li>获得创伤 {@code haiqingTraumaNotifySeconds}（默认 15）秒后，创伤者收到一条 actionbar
 *       提示（{@code message.mozzarella.haiqing.trauma_notice}）——创伤唯一的显式通知。</li>
 *   <li><b>激活</b>：场上<b>不存在命运少女以外的杀手</b>时，创伤者的理智被<b>持续压到</b>
 *       {@code haiqingTraumaSanityPercent}（默认 10）%——不是"扣一次"，是每 tick 拉回目标值；
 *       她重新有杀手队友、或命运少女离场、或创伤者死亡，压制立刻停止（<b>不强行回满</b>，
 *       回多少交给宿主自己的恢复逻辑）。</li>
 *   <li>旧的"创伤累计 {@code haiqingTraumaDeathSeconds} 秒后处死"<b>保留但默认关闭</b>，
 *       只有 {@code haiqingTraumaExecuteEnabled} 打开时才计时与执行；关闭时那条计时完全不累加。
 *       打开后仍然是有队友期间暂停并重置，处死击杀者记为<b>当前命运少女</b>，死因 {@code mozzarella:destiny_trauma}。</li>
 *   <li>命运少女互换（{@link HaiqingSwap}）不影响创伤者：创伤独立挂受害者，处死条件只看
 *       <b>当前持有命运少女职业的人</b>有没有队友。</li>
 * </ul>
 *
 * <p>创伤者列表（外加"已提示"名单与激活态）通过 {@link HaiqingTraumaSyncPayload} 全服广播
 * （杀手的直觉高亮在客户端判定）；
 * 开局 / 结算清空并广播空列表，避免跨局残留（对照堕化犹大标记轮廓的教训）。</p>
 */
public final class HaiqingTrauma {

    /** 创伤处死的死因。 */
    public static final ResourceLocation TRAUMA_DEATH =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "destiny_trauma");

    /** 处于创伤中的玩家。 */
    private static final Set<UUID> TRAUMATIZED = new HashSet<>();

    /** 创伤者 → 从获得创伤起的累计 tick（只增不减，专门用来数"提示延迟"）。 */
    private static final Map<UUID, Integer> TRAUMA_TICKS = new HashMap<>();

    /**
     * 已经播过提示的创伤者。提示只播一次，所以"已提示"得是一份名单
     * （跟着创伤一起清：死亡 / 离线 / 解除），而不是播完就丢的一次性开关。
     *
     * <p>它同时是同步包 {@link HaiqingTraumaSyncPayload} 里 {@code notified} 的那一份内容：
     * 原先挂在屏幕上方常驻横幅上，横幅已按用户要求撤掉，名单<b>保留</b>（同步包结构与客户端快照
     * 不动，也不再有多余的界面元素引用它）。</p>
     */
    private static final Set<UUID> NOTIFIED = new HashSet<>();

    /** 创伤者 → 命运少女"无击杀能力队友"的累计 tick（有队友时清零并暂停；仅处死开关打开时累加）。 */
    private static final Map<UUID, Integer> NO_TEAMMATE_TICKS = new HashMap<>();

    /**
     * 创伤者 → 本次<b>激发</b>的到期游戏刻。<b>-1 = 永久</b>（无队友那档，持续到创伤解除）。
     * 没有记录 = 只是"被打了标记"、尚未激发（第 135 项：施加创伤本身不再即时生效）。
     */
    private static final Map<UUID, Long> EXCITED_UNTIL = new HashMap<>();

    /** 已经走<b>无队友自动激发</b>那一档的创伤者（永久档，不因买【创伤激发】而降级）。 */
    private static final Set<UUID> AUTO_EXCITED = new HashSet<>();

    /**
     * 创伤是否<b>激活</b>：场上有创伤者，且场上没有命运少女以外的杀手。
     * 激活期间无队友的创伤会自动进入永久激发档；激活只是"处境最差"的意思，<b>不是</b>创伤解除——
     * 解除只认"场上没有命运少女"这一条。
     */
    private static boolean active;

    private HaiqingTrauma() {
    }

    // ==================== 查询 ====================

    public static boolean isTraumatized(UUID uuid) {
        return TRAUMATIZED.contains(uuid);
    }

    public static Set<UUID> all() {
        return TRAUMATIZED;
    }

    /** 创伤是否激活（场上没有命运少女以外的杀手 → 创伤者理智被锁定）。 */
    public static boolean isActive() {
        return active;
    }

    // ==================== 施加 ====================

    /** 刀命中目标时施加创伤（仅服务端，{@code HaiqingRole#onUseKnifeHit} 调用）。已在创伤中则忽略。 */
    public static void apply(ServerPlayer victim) {
        if (!TRAUMATIZED.add(victim.getUUID())) {
            return;
        }
        TRAUMA_TICKS.put(victim.getUUID(), 0);
        NO_TEAMMATE_TICKS.put(victim.getUUID(), 0);
        // 第 135 项：施加创伤本身<b>不再</b>立刻禁言、也不再让物品进冷却——
        // 那两件事现在由"激发"负责：买【创伤激发】，或者场上没有她的杀手队友时自动激发。
        sync(victim.getServer());
    }

    // ==================== 激发（第 135 项） ====================

    /**
     * 激发全部现存创伤（命运少女买下【创伤激发】时调用）。
     *
     * @return 场上有没有可激发的创伤者——一个都没有则购买不成立（钱不扣）
     */
    public static boolean exciteAll(MinecraftServer server) {
        if (server == null) {
            return false;
        }
        boolean any = false;
        for (UUID id : new ArrayList<>(TRAUMATIZED)) {
            ServerPlayer victim = server.getPlayerList().getPlayer(id);
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue;
            }
            any |= excite(victim, false);
        }
        return any;
    }

    /**
     * 激发一个人的命运创伤。
     *
     * @param auto true = <b>无杀手队友</b>那档（自动、物品冷却 30 秒、禁言与理智锁永久）；
     *             false = 买【创伤激发】那档（物品冷却 10 秒、禁言与理智锁 25% 持续 20 秒）
     * @return 这一下是否真的改变了什么（已经是永久档的人不再降级）
     */
    private static boolean excite(ServerPlayer victim, boolean auto) {
        UUID id = victim.getUUID();
        if (!TRAUMATIZED.contains(id) || AUTO_EXCITED.contains(id)) {
            return false;
        }
        if (EXCITED_UNTIL.containsKey(id) && !auto) {
            return false; // 已经在限时激发档里，再买一次不叠加
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int itemSeconds = auto ? cfg.haiqingTraumaAutoItemCooldownSeconds
                : cfg.haiqingTraumaExciteItemCooldownSeconds;
        lockAllItems(victim, Math.max(0, itemSeconds) * 20);
        if (auto) {
            AUTO_EXCITED.add(id);
            EXCITED_UNTIL.put(id, -1L);
            // 第 164 项（用户 9/30 实测口径）：效果时长按"这次激发的实际时长"给，
            // 而不是固定 60 刻（旧写法让图标永远显示 3 秒、禁言还会多拖 3 秒才结束）。
            // 无队友那档是永久的，用 -1（无限）。
            mute(victim, -1);
            // 用户 2026/10/3：局内聊天栏玩家看不见，这类提示一律走<b>快捷栏标题（actionbar）</b>，
            // 并且不要"物品冷却 / 理智锁定"这些细节——只留一句话。
            victim.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.trauma_auto_excited")
                            .withStyle(ChatFormatting.DARK_RED),
                    true);
        } else {
            int seconds = Math.max(1, cfg.haiqingTraumaExciteSeconds);
            EXCITED_UNTIL.put(id, now(victim) + seconds * 20L);
            mute(victim, seconds * 20);
            victim.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.trauma_excited")
                            .withStyle(ChatFormatting.RED),
                    true);
        }
        sync(victim.getServer());
        // 第 203 项（用户 10/1）：激发时给被激发的玩家来一声；在他自己的位置放，附近的人也听得到。
        // 第 219 项（用户 10/1 复查）：原来挑的"监守者心跳"用得太多（既视感、雾影也在用），换成宿主的低鸣。
        // 第 254 项（用户 10/2 复查）：宿主的 AMBIENT_PSYCHO_DRONE 其实是**狂暴模式**的音效、辨识度极强，
        // 不能挪作他用。
        // 第 254 项（用户 10/2 定稿）：最终指定用原版**凋灵环境音**（WITHER_AMBIENT）、音高 0.85——
        // 低沉的"厄运感"正合【命运创伤】被强行激发的语义，压低音高后也不至于像凋灵本体出现那么吓人。
        playExciteSound(victim, auto);
        return true;
    }

    /** 激发音效：原版凋灵环境音、音高 0.85（近处满音量、随时间衰减的常规播放即可）。 */
    private static void playExciteSound(ServerPlayer victim, boolean auto) {
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, auto ? 1.0F : 0.8F, 0.85F);
    }

    /**
     * 禁言 + 禁发消息（用户要求：图标可见、不冒粒子，与静语者同套效果）。
     *
     * @param ticks 效果时长（刻）；{@code -1} = 无限（无队友那档永久激发用）
     */
    private static void mute(ServerPlayer victim, int ticks) {
        victim.addEffect(new MobEffectInstance(ModEffects.CHAT_BAN, ticks, 0, true, false, true));
        victim.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, ticks, 0, true, false, true));
    }

    /**
     * 把背包里每件东西压上 {@code ticks} 刻冷却。
     *
     * <p>第 135 项起改成"<b>指定的一个时长</b>"（买【创伤激发】10 秒 / 无队友自动 30 秒），
     * 而不是旧版那种"按每件物品自己的标准冷却"。</p>
     */
    private static void lockAllItems(ServerPlayer victim, int ticks) {
        if (ticks <= 0) {
            return;
        }
        for (int i = 0; i < victim.getInventory().getContainerSize(); i++) {
            ItemStack stack = victim.getInventory().getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            victim.getCooldowns().addCooldown(stack.getItem(), ticks);
        }
    }

    private static boolean isExcited(UUID id, long gameTime) {
        Long until = EXCITED_UNTIL.get(id);
        if (until == null) {
            return false;
        }
        return until < 0 || until > gameTime;
    }

    private static long now(ServerPlayer player) {
        return player.level().getGameTime();
    }

    // ==================== 每 tick：续效果 / 提示 / 理智锁定 / 处死计时 / 无命运少女解除 ====================

    public static void serverTick(MinecraftServer server) {
        if (TRAUMATIZED.isEmpty()) {
            // 名单空了（最后一名创伤者死亡 / 离线兜底）：激活态自然结束。
            // 只在"上一份快照还说着激活"时补发一次，平时不空转发包。
            if (active) {
                active = false;
                sync(server);
            }
            return;
        }
        ServerPlayer maiden = findMaiden(server);
        if (maiden == null) {
            // 场上没有命运少女（死亡 / 换职业 / 互换离开）：解除全部创伤（激发、理智压制随之停止）
            clearAll(server);
            return;
        }
        // 激活判定：countKillCapableTeammates 数的正是"除她自己以外、有击杀能力且存活"的玩家数，
        // 所以它 > 0 就表示场上还有她以外的杀手 → 创伤不激活。
        boolean hasOtherKiller = HaiqingKnifeLock.countKillCapableTeammates(maiden) > 0;
        boolean wasActive = active;
        active = !hasOtherKiller;
        // 第 135 项：没有杀手队友 = 队友全死那一刻 → 现存创伤<b>立刻自动激发</b>（永久档，不用买）
        if (active) {
            for (UUID id : new ArrayList<>(TRAUMATIZED)) {
                ServerPlayer victim = server.getPlayerList().getPlayer(id);
                if (victim != null && GameUtils.isPlayerAliveAndSurvival(victim)) {
                    excite(victim, true);
                }
            }
        }

        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 提示延迟：0 秒是合法值（下一 tick 立刻弹），所以只夹下界
        int noticeTicks = Math.max(0, cfg.haiqingTraumaNotifySeconds) * 20;
        // 旧的"累计处死"默认关闭；关掉时那条计时<b>完全不累加</b>（阈值算出来也没人用）
        boolean executeEnabled = cfg.haiqingTraumaExecuteEnabled;
        int deathTicks = Math.max(1, cfg.haiqingTraumaDeathSeconds) * 20;
        // 理智目标两份：无队友自动激发（默认 10，永久）与买【创伤激发】（默认 25，限时）
        float autoSanityTarget = Math.max(0, Math.min(100, cfg.haiqingTraumaSanityPercent)) / 100.0F;
        float exciteSanityTarget = Math.max(0, Math.min(100, cfg.haiqingTraumaExciteSanityPercent)) / 100.0F;

        ServerPlayer toKill = null;
        // 这一 tick 里"客户端该知道的事"变了没有：提示到点、离线兜底清人都会改动快照内容。
        // 激活态翻转单独比（wasActive != active），两者都不是每 tick 推的东西。
        boolean rosterChanged = false;
        Iterator<UUID> it = TRAUMATIZED.iterator();
        while (it.hasNext()) {
            UUID id = it.next();
            ServerPlayer victim = server.getPlayerList().getPlayer(id);
            if (victim == null) {
                // 已离线：状态兜底清掉
                it.remove();
                TRAUMA_TICKS.remove(id);
                NOTIFIED.remove(id);
                NO_TEAMMATE_TICKS.remove(id);
                EXCITED_UNTIL.remove(id);
                AUTO_EXCITED.remove(id);
                rosterChanged = true;
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue; // 死者由 onPlayerDeath 清理
            }
            long gameTime = victim.level().getGameTime();
            boolean autoExcited = AUTO_EXCITED.contains(id);
            boolean excited = isExcited(id, gameTime);
            if (!excited && EXCITED_UNTIL.containsKey(id)) {
                // 限时激发到期：禁言与理智锁定结束，创伤本身<b>还在</b>（可以再买一次激发）
                EXCITED_UNTIL.remove(id);
                sync(server);
            }
            if (excited) {
                // 第 164 项：禁言不再每 tick 用固定 60 刻续期（那会让图标永远显示 3 秒、禁言还多拖 3 秒）。
                // 激发时已经按"这次的实际时长"挂好了，这里只在效果意外掉了时补一份"剩余时长"。
                if (!victim.hasEffect(ModEffects.CHAT_BAN) || !victim.hasEffect(ModEffects.VOICE_SILENCE)) {
                    Long until = EXCITED_UNTIL.get(id);
                    int left = until == null || until < 0 ? -1 : (int) Math.max(1, until - gameTime);
                    mute(victim, left);
                }
                // 激发期间把理智压在目标值上。激发结束/解除后不再压制，也<b>不强行回满</b>——
                // 宿主自己的恢复/衰减逻辑接着管就行。
                pinSanity(victim, autoExcited ? autoSanityTarget : exciteSanityTarget);
            }

            // 提示延迟到点：发一次提示（actionbar，与其它提示一致；原来走屏幕中央主标题），
            // 并把他记进"已提示"名单——这里必须补一份快照出去（客户端不知道服务端数到第几 tick 了）。
            int elapsed = TRAUMA_TICKS.merge(id, 1, Integer::sum);
            if (!NOTIFIED.contains(id) && elapsed >= noticeTicks) {
                NOTIFIED.add(id);
                // 用户 2026/10/3：这条走 actionbar（继续），颜色用<b>创伤蓝</b>——
                // 即配置「命运创伤：直觉高亮色」那个值（默认 SteelBlue #4682B4），
                // 于是提示色与直觉高亮色永远一致，改配置两边一起变。
                victim.displayClientMessage(
                        Component.translatable("message.mozzarella.haiqing.trauma_notice")
                                .withStyle(Style.EMPTY.withColor(
                                        TextColor.fromRgb(cfg.haiqingTraumaColor & 0xFFFFFF))),
                        true);
                rosterChanged = true;
            }

            if (executeEnabled) {
                if (hasOtherKiller) {
                    NO_TEAMMATE_TICKS.put(id, 0); // 有队友：暂停并重置
                } else {
                    int accumulated = NO_TEAMMATE_TICKS.merge(id, 1, Integer::sum);
                    if (accumulated >= deathTicks) {
                        toKill = victim;
                        break;
                    }
                }
            }
        }
        // 这一轮把最后一名创伤者清掉了（离线兜底）：激活态跟着结束，
        // 免得快照里带出一个"有激活、没受害者"的假状态
        if (TRAUMATIZED.isEmpty()) {
            active = false;
        }
        if (toKill != null) {
            TRAUMATIZED.remove(toKill.getUUID());
            TRAUMA_TICKS.remove(toKill.getUUID());
            NOTIFIED.remove(toKill.getUUID());
            NO_TEAMMATE_TICKS.remove(toKill.getUUID());
            EXCITED_UNTIL.remove(toKill.getUUID());
            AUTO_EXCITED.remove(toKill.getUUID());
            if (TRAUMATIZED.isEmpty()) {
                active = false;
            }
            // 处死：击杀者 = 当前命运少女（确认 6），死因 destiny_trauma
            GameUtils.killPlayer(toKill, true, maiden, TRAUMA_DEATH);
            sync(server);
            return;
        }
        // 激活态翻转 / "已提示"名单变动，都是客户端需要知道、但不会每 tick 推的事：
        // 只在变的那一刻补一份快照，免得白刷网络。
        if (rosterChanged || wasActive != active) {
            sync(server);
        }
    }

    /**
     * 把创伤者的理智持续压向目标百分比（宿主心情满值 = 1f）。
     *
     * <p>用 {@code addMood(增量)} 而不是 {@code setMood(getMood() - x)}：{@code getMood()} 对
     * {@code MoodType.FAKE} 的职业恒返回 1，拿它当基数做减法会得出一个假差值
     * （先例与注释见 {@code FakeFoodItem}）。这里算的是<b>当前值 → 目标值</b>的差，
     * 交给 {@code addMood} 走进 {@code setMood(this.mood + 增量)}，对 REAL 心情的角色才是真的落值。</p>
     *
     * <p>死区取 0.005：宿主 {@code setMood} 在单次变化不足 0.01 时连同步包都不发，
     * 卡在目标值上的那点残差没必要每 tick 反复算。</p>
     */
    private static void pinSanity(ServerPlayer victim, float target) {
        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(victim);
        if (mood == null) {
            return;
        }
        float delta = target - mood.getMood();
        if (Math.abs(delta) < 0.005F) {
            return;
        }
        mood.addMood(delta);
    }

    /** 当前持有命运少女职业的玩家；不存在（死亡/换职业）返回 null。 */
    private static ServerPlayer findMaiden(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
            if (game == null) {
                continue;
            }
            // 死亡后宿主仍保留职业字段（玩家处于旁观态），因此必须显式判定存活，
            // 否则命运少女阵亡后创伤永远不会解除。
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            io.wifi.starrailexpress.api.SRERole role = game.getRole(p);
            if (role != null && HaiqingRole.ID.equals(role.identifier())) {
                return p;
            }
        }
        return null;
    }

    /**
     * Bug 修复 101：命运少女<b>失去最后一名击杀能力队友</b>的瞬间（刀从创伤模式恢复直接击杀），
     * 快捷栏标题提示她本人与所有处于【命运创伤】中的玩家（文本不同），音效仅各自自己可闻。
     * 由 {@link HaiqingKnifeLock#serverTick} 在状态翻转（true→false）时调用。
     */
    public static void notifyTeammatesGone(ServerPlayer maiden) {
        int deathSec = Math.max(1, MozzarellaConfig.get().haiqingTraumaDeathSeconds);
        maiden.displayClientMessage(
                Component.translatable("message.mozzarella.haiqing.teammates_gone_maiden", deathSec), true);
        maiden.playNotifySound(SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.4F);
        for (UUID id : TRAUMATIZED) {
            ServerPlayer victim = maiden.server.getPlayerList().getPlayer(id);
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue;
            }
            victim.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.teammates_gone_victim", deathSec), true);
            victim.playNotifySound(SoundEvents.ENDER_DRAGON_GROWL, SoundSource.MASTER, 0.8F, 1.0F);
        }
    }

    // ==================== 清理 ====================

    /** 创伤者死亡（任何原因，含处死）：移除状态并广播。 */
    public static void onPlayerDeath(ServerPlayer victim) {
        if (TRAUMATIZED.remove(victim.getUUID())) {
            TRAUMA_TICKS.remove(victim.getUUID());
            NOTIFIED.remove(victim.getUUID());
            NO_TEAMMATE_TICKS.remove(victim.getUUID());
            EXCITED_UNTIL.remove(victim.getUUID());
            AUTO_EXCITED.remove(victim.getUUID());
            // 最后一名创伤者死了：激活态跟着结束，免得快照里留一个没有受害者的"激活"
            if (TRAUMATIZED.isEmpty()) {
                active = false;
            }
            sync(victim.getServer());
        }
    }

    /** 清空全部创伤（无命运少女 / 开局 / 结算）。 */
    public static void clearAll(MinecraftServer server) {
        TRAUMATIZED.clear();
        TRAUMA_TICKS.clear();
        NOTIFIED.clear();
        NO_TEAMMATE_TICKS.clear();
        EXCITED_UNTIL.clear();
        AUTO_EXCITED.clear();
        // 激活态必须跟着清：它是"自动激发"的唯一依据，跨局残留会让下一局的开局就被误激发
        active = false;
        sync(server);
    }

    /** 开局重置（广播空列表，客户端同步清空，防跨局残留）。 */
    public static void reset(MinecraftServer server) {
        clearAll(server);
    }

    // ==================== 广播 ====================

    private static void sync(MinecraftServer server) {
        if (server == null) {
            return;
        }
        HaiqingTraumaSyncPayload payload = new HaiqingTraumaSyncPayload(
                new ArrayList<>(TRAUMATIZED), new ArrayList<>(NOTIFIED), active);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }
}
