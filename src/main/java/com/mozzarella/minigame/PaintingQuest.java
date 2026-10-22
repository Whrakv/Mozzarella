package com.mozzarella.minigame;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.PaintingEaselPayload;
import com.mozzarella.network.PaintingOpenPayload;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import io.wifi.starrailexpress.event.OnGameStarted;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * 第 171 项的**绘画任务**（用户 2026/10/1 改口径：做成"平民任务"）。
 *
 * <h3>它现在是宿主那套平民任务里的一条</h3>
 * <p>宿主有<b>两套</b>任务：小游戏任务（{@code SREPlayerMinigameTaskComponent}，按地图扫描出的
 * "小游戏种类"派发）与平民任务（{@code SREPlayerTaskComponent}，就是"喝饮料 / 吃零食"那一套）。
 * 用户要的是后者：与喝水食用并列在同一个 HUD 里，而且<b>杀手 / 中立阵营自动获得伪装说辞</b>——
 * 那句"你可以假装去…"是宿主 HUD 自己按 {@code SREClient.isKiller()} 加的（{@code task.fake}），
 * 不需要我们做任何事。</p>
 *
 * <p>宿主那张任务是 Java <b>枚举</b>（{@code Task}），附属无法新增常量；但它留了一个
 * {@code Task.CUSTOM} 槽 + {@code CustomTask(String name, String id)}，而且 {@code tasks} /
 * {@code timesGotten} / {@code moodWhenTaskAssigned} / {@code taskStreak} / {@code sync()}
 * 全是 public——所以"接一条绘画任务"就是往那个槽里放一个 {@code CustomTask}，<b>无需 mixin</b>。</p>
 *
 * <h3>谁来接、什么时候算完成</h3>
 * <ul>
 *   <li><b>接任务（第 248 项，用户 10/1 两次改口径后的最终版）</b>：绘画任务就是<b>宿主任务池里的普通一员</b>——
 *       我们只在本局"该发"时，把 {@code Task.CUSTOM} 追加进宿主那次抽签的候选池
 *       （{@link #taskPoolWithPainting}），<b>频率、权重、{@code timesGotten} 递减、地图禁用名单、
 *       职业能否刷新，全部交给宿主那套逻辑</b>；我们不再自己掷骰，也不加"不连着给同一个人"之类的额外规则。
 *       "该不该发"是<b>硬开关</b>：地图想关就在自己的禁用任务名单里写 {@link #DISABLE_FLAG}
 *       （默认会发，与 {@code DRINK}/{@code EAT} 那些任务一个待遇），再加上"本局扫到画板"这条兜底。
 *       玩家<b>不能</b>自己接：右键画板只开画，不再顺手接一条。</li>
 *   <li><b>完成</b>：16×16 的格子里<b>涂到 50%（128 格）</b>就算完成（用户 2026/10/3 口径：
 *       "不需要画满，50% 即可"；画面照旧不保存）——客户端回报坐标，这里复核
 *       "人还在画板旁、方块还是画板、他手上确实是这条任务"，复核通过就把这条任务置成"已完成"，
 *       <b>剩下全部交给宿主自己那圈 {@code SREPlayerTaskComponent#serverTick}</b>：心情、完成音效、
 *       金币、职业任务进度、连击、附近联动、并列任务清场——与吃喝睡厕所走的是同一条路
 *       （用户 2026/10/3："特性一致，不要有差异"）。</li>
 *   <li>调试：{@code /mzrl:task mozzarella:painting [&lt;玩家&gt;]} 走的就是 {@link #grantTask}。</li>
 * </ul>
 *
 * <h3>任务点透视（第 210 项）</h3>
 * <p>画板是别人家的普通方块（没有方块实体、不实现宿主的任务点接口），宿主那套扫描永远不会把它
 * 记为任务点。所以坐标由我们自己扫、自己下发（{@link PaintingEaselPayload}），客户端再挂一个
 * 自己的"任务点类型"，复用宿主 public 的线框渲染器穿墙画出来——
 * 只在"玩家开着任务透视 + 手上有绘画任务"时显示（见 {@code PaintingHighlightRenderer}）。</p>
 */
public final class PaintingQuest {

    /** 自定义任务的 id（宿主那边就是一串自由文本，我们带上命名空间免得撞）。 */
    public static final String ID = "mozzarella:painting";

    /**
     * {@code CustomTask} 的显示名。
     *
     * <p>宿主 HUD 对 CUSTOM 用的是 {@code Component.literal(present.getName())}（不走翻译键），
     * 服务端又只会给出服务端语言的文本，所以这里放一个 ASCII 名字（翻译键的键名本身），
     * 客户端 mixin（{@code PaintingTaskNameMixin}）再把它换成 {@code task.mozzarella.painting}。</p>
     *
     * <p>第 248 项改口径：自动发放走的是宿主那条任务派发，宿主会给这次派发<b>报幕字幕</b>
     * （{@code Component.translatable("task." + task.getName())}）——所以这个名字取成
     * {@code mozzarella.painting}，报幕正好落在我们已有的 {@code task.mozzarella.painting} 上，
     * 不用再为报幕另加一个键。</p>
     */
    public static final String NAME_FALLBACK = "mozzarella.painting";

    private static final ResourceLocation EASEL_ID =
            ResourceLocation.fromNamespaceAndPath("yuushya", "easel");
    private static final ResourceLocation EASEL_CANVAS_ID =
            ResourceLocation.fromNamespaceAndPath("yuushya", "easel_with_canvas");

    /** 完成时与画板的最大距离（格）²：跑远了再回包不算数。 */
    private static final double REACH_SQR = 36.0D;

    /** 地图区域大到离谱时不扫（避免开局卡顿）：4 百万格。 */
    private static final long SCAN_LIMIT = 4_000_000L;

    /** 任务点透视里画板线框的颜色（橙，与其它任务点的蓝绿区分得开；客户端也是这个值）。 */
    public static final int HIGHLIGHT_COLOR = 0xFFA53C;

    /**
     * 第 248 项（用户 10/1 收尾）：<b>这张地图要不要发绘画任务的"硬开关"</b>——
     * 写在宿主地图自己的禁用任务名单（{@code AreasWorldComponent#disabledTasks}）里的条目名。
     *
     * <p>用户口径："我觉得使用硬开关更合适……毕竟我很难保证会不会有地图是，有画板作为装饰，
     * 但是不希望画板是任务方块。" 所以判据不再靠"扫到画板就发"，而是<b>和别的任务完全一样</b>：
     * 默认会发，不想要的地图在自己的禁用名单里写上 {@code PAINTING}（大小写不敏感，
     * 也接受 {@code mozzarella:painting} 这种带命名空间的写法）。</p>
     *
     * <p>名单入口与宿主判定同源：宿主 {@code SREPlayerTaskComponent#generateTaskInternal()} 里那句
     * {@code if (disabledTasks.contains(task.name())) continue;}，其 {@code disabledTasks} 就是
     * {@code AreasWorldComponent#getDisabledTasks()}。我们读的是同一份，只是关的是我们自己这条。</p>
     */
    public static final String DISABLE_FLAG = "PAINTING";

    /** 同一个开关的带命名空间写法（顺手接受，免得有人照抄我们的任务 id 写进去）。 */
    private static final String DISABLE_FLAG_NAMESPACED = "mozzarella:painting";

    private static Block easel;
    private static Block easelWithCanvas;
    private static boolean easelResolved;

    /** 本局扫到的画板坐标（第 210 项：下发给客户端做任务点透视）。 */
    private static List<BlockPos> easels = List.of();

    /** 本局是否已经扫过（含"扫到 0 个"的结果，免得没画板的地图每 20 tick 白扫一次）。 */
    private static boolean scannedThisRound;

    /** 本局"到底发不发"的判定结果（{@code null} = 还没算过；开局清空，日志只打一次）。 */
    private static Boolean paintingEnabledThisRound;

    private static ServerLevel roundLevel;

    private PaintingQuest() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register(PaintingQuest::onUseBlock);
        OnGameStarted.EVENT.register(PaintingQuest::onGameStart);
        ServerTickEvents.END_SERVER_TICK.register(PaintingQuest::tick);
    }

    // ==================== 右键画板 ====================

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand,
            BlockHitResult hit) {
        // 客户端返回 PASS：让原版的"用方块"包照常发上去，服务端这一侧再接手
        if (level.isClientSide() || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        if (!resolveEaselBlocks()) {
            return InteractionResult.PASS;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (!state.is(easel) && !state.is(easelWithCanvas)) {
            return InteractionResult.PASS;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverLevel);
        // 对局之外（大厅 / 创造服）不给画：画板本身是装饰方块，别把别处的交互抢了。
        // 创造模式放行——不然"想测一下画板"就只能等开一局。
        boolean creative = serverPlayer.isCreative();
        if (game == null || (!game.isRunning() && !creative) || serverPlayer.isSpectator()) {
            return InteractionResult.PASS;
        }
        // 第 248 项（用户 10/1）：右键画板**只开画**，不再顺手接一条任务——
        // 绘画任务作为普通一员参与宿主自己的任务抽签（见 taskPoolWithPainting）。
        ServerPlayNetworking.send(serverPlayer, new PaintingOpenPayload(pos));
        return InteractionResult.SUCCESS;
    }

    // ==================== 参与宿主的任务抽签（第 248 项，最终口径） ====================

    /**
     * 宿主抽签用的候选池：<b>本局地图上有画板时，把 {@code Task.CUSTOM} 也加进去</b>。
     *
     * <p>用户口径（2026/10/1 两次改口径后的最终版）："绘画任务自动发放不用做成概率，
     * 让 SRE 自己接好，表现起来和其他任务一样就行。" 所以这里不掷骰、不替换宿主抽到的结果，
     * 只是让 {@code Task.CUSTOM} 成为候选之一——接下来宿主自己的那套逻辑全部照常生效：</p>
     * <ul>
     *   <li>权重 {@code 1 / timesGotten}（我们的任务每被派一次就越难再抽到，和其它任务一样）；</li>
     *   <li>情绪加权的 {@code applyMoodWeight}（{@code CUSTOM} 的类别是 {@code NON_REFRESHABLE}，
     *       三个情绪档位都不加减，权重保持原样）；</li>
     *   <li>地图禁用名单（按 {@code task.name()}，我们那条就是 {@code CUSTOM}）与职业的
     *       {@code canRefreshTask}（宿主/附属都可以像禁其它任务一样禁掉它）；</li>
     *   <li>"手上已经有这条任务就不再抽它"（宿主 {@code tasks.containsKey(task)} 那一句）。</li>
     * </ul>
     *
     * <p><b>本局发不发由两条判据决定（见 {@link #paintingEnabled()}）</b>：
     * ① 这张地图的禁用任务名单里没有 {@link #DISABLE_FLAG}（硬开关，和宿主禁别的任务同一份名单）；
     * ② 本局确实扫到 ≥1 个画板（兜底——名单没禁、可地图上没画板时，发了也是做不完的任务）。
     * 另外这里是"先扫后发"的补扫点（宿主第一次刷任务可能比我们那趟 20 tick 的扫描还早）。</p>
     *
     * <p>为什么由 mixin 只改<b>抽签那一处</b>的入参，而不是去改 {@code Task#getAvailableTasksList()} 本身：
     * 那份列表还有第二个消费者（宿主 {@code EntityInteractionBlockEntity#generateRandomTask}，
     * 它用 {@code task.setFunction.apply(...)} 造实例）——全局改掉会让那个方块也把 {@code CUSTOM}
     * 当成可选项、造出一条空名字的自定义任务。只改抽签这一处，影响面就限死在"任务刷新"上。</p>
     *
     * @param base 宿主原本的候选池（{@code Task.getAvailableTasksList()}）
     * @return 有画板时多带一个 {@code Task.CUSTOM} 的新列表；否则原样返回
     */
    public static List<SREPlayerTaskComponent.Task> taskPoolWithPainting(
            List<SREPlayerTaskComponent.Task> base) {
        if (base == null || base.contains(SREPlayerTaskComponent.Task.CUSTOM)) {
            return base;
        }
        ensureScanned(roundLevel == null ? null : roundLevel.getServer());
        if (!paintingEnabled()) {
            return base;
        }
        List<SREPlayerTaskComponent.Task> pool = new ArrayList<>(base);
        pool.add(SREPlayerTaskComponent.Task.CUSTOM);
        return pool;
    }

    /**
     * 第 248 项收尾：本局到底发不发绘画任务（判一次就记住，日志只打一次）。
     *
     * <p>两条判据，缺一不发：</p>
     * <ol>
     *   <li><b>硬开关</b>：这张地图的禁用任务名单里<b>没有</b> {@link #DISABLE_FLAG} ——读的是宿主
     *       {@code AreasWorldComponent#getDisabledTasks()}，和它禁 {@code DRINK}/{@code EAT} 用的是同一份名单；</li>
     *   <li><b>画板兜底</b>：本局确实扫到 ≥1 个画板 ——名单没禁、可地图上一个画板都没有时，
     *       发了也是一条做不完的任务，所以干脆不发。</li>
     * </ol>
     */
    private static boolean paintingEnabled() {
        if (paintingEnabledThisRound != null) {
            return paintingEnabledThisRound;
        }
        boolean disabledByMap = disabledByMapFlag();
        boolean hasEasels = !easels.isEmpty();
        boolean enabled = !disabledByMap && hasEasels;
        paintingEnabledThisRound = enabled;
        // 一行把两条判据都摊开，方便用户自查（每局只打一次）
        MozzarellaMod.LOGGER.info(
                "Painting quest this round: map disables '{}' = {}, easels found = {} -> {}",
                DISABLE_FLAG, disabledByMap, easels.size(),
                enabled ? "added to the task pool" : "not offered");
        return enabled;
    }

    /** 地图的禁用任务名单里有没有 {@link #DISABLE_FLAG}（大小写不敏感，也认带命名空间的写法）。 */
    private static boolean disabledByMapFlag() {
        if (roundLevel == null) {
            return false; // 还没开局：读不到地图设置，交给"扫到几个画板"那一条把关
        }
        io.wifi.starrailexpress.cca.AreasWorldComponent areas =
                io.wifi.starrailexpress.cca.AreasWorldComponent.KEY.get(roundLevel);
        if (areas == null) {
            return false;
        }
        // 4.4.5（宿主 API 变动）：地图设定整体挪进了 AreasSettings，AreasWorldComponent#getDisabledTasks()
        // 已经不存在，现在直接读公开字段 areasSettings.disabledTasks（宿主的 SREPlayerTaskComponent 也是这么读的）。
        java.util.Set<String> disabled =
                areas.areasSettings == null ? null : areas.areasSettings.disabledTasks;
        if (disabled == null) {
            return false;
        }
        for (String entry : disabled) {
            if (entry == null) {
                continue;
            }
            String name = entry.trim();
            if (name.equalsIgnoreCase(DISABLE_FLAG) || name.equalsIgnoreCase(DISABLE_FLAG_NAMESPACED)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 宿主这次抽中了 {@code CUSTOM}，交给我们生产"绘画任务"实例。
     *
     * <p>为什么需要这一步：宿主 {@code generateTaskInternal()} 抽到类型后走的是它自己的
     * {@code createTaskInstance(Task)}（一个 switch 表达式），而 {@code CUSTOM} 在那里落到
     * {@code default -> null}——<b>它并不使用枚举里的 {@code setFunction} 工厂</b>
     * （那一条只有 {@code EntityInteractionBlockEntity} 那条路在用）。所以"抽中 CUSTOM"如果不接住，
     * 结果就是"这一次什么都没发"。{@code PaintingTaskAssignMixin} 在 {@code createTaskInstance}
     * 的 HEAD 上接住它并换成我们的 {@link SREPlayerTaskComponent.CustomTask}。</p>
     */
    public static SREPlayerTaskComponent.TrainTask paintingTaskFor(ServerPlayer player) {
        if (player != null) {
            MozzarellaMod.LOGGER.info("Painting quest assigned to {} by the host task roll",
                    player.getGameProfile().getName());
            // 任务现在才到手，他可能错过了开局那次画板坐标广播（与 grantTask 同一条补发）。
            sendEaselsTo(player);
        }
        return new SREPlayerTaskComponent.CustomTask(NAME_FALLBACK, ID);
    }

    /**
     * 给这名玩家接一条绘画任务。
     *
     * @return true = 他手上现在有这条任务（含"本来就有"）；false = 槽被别的自定义任务占着 / 拿不到组件
     */
    public static boolean grantTask(ServerPlayer player) {
        SREPlayerTaskComponent comp = SREPlayerTaskComponent.KEY.get(player);
        if (comp == null) {
            return false;
        }
        SREPlayerTaskComponent.TrainTask existing =
                comp.tasks.get(SREPlayerTaskComponent.Task.CUSTOM);
        if (existing != null) {
            return isOurs(existing); // 已经是我们这条了 → 成功；别人的自定义任务 → 不抢
        }
        comp.tasks.put(SREPlayerTaskComponent.Task.CUSTOM,
                new SREPlayerTaskComponent.CustomTask(NAME_FALLBACK, ID));
        comp.timesGotten.merge(SREPlayerTaskComponent.Task.CUSTOM, 1, Integer::sum);
        SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(player);
        comp.moodWhenTaskAssigned = mood == null ? 1f : mood.getMood();
        comp.sync();
        // 第 247 项（用户 10/1）：接任务不再有任何提示文本（原先这里会 actionbar 一句"接下了…"）。
        // 任务是中途发的，他可能错过了开局那次画板坐标广播，所以这里补发一次。
        sendEaselsTo(player);
        return true;
    }

    /** 这条任务是不是我们发的。 */
    public static boolean isOurs(SREPlayerTaskComponent.TrainTask task) {
        return task != null && ID.equals(task.getCustomTaskId());
    }

    /**
     * 客户端报"填满了"（用户 2026/10/3：涂到 50% 就算完成，见 {@code PaintingScreen}）。
     *
     * <p>三道复核：他还站在画板旁、那块方块还是画板、而且他手上确实是我们这条任务。</p>
     *
     * <p><b>复核通过后不再自己结算</b>——把任务标记成"已完成"，交给宿主自己那圈
     * {@code SREPlayerTaskComponent#serverTick} 去收尾。这样绘画任务与吃喝睡厕所走的是
     * <b>同一条路</b>（用户 2026/10/3 口径："调整为与其余吃喝睡觉上厕所等任务的特性一致，
     * 不要有差异"），宿主那圈会一并办掉：</p>
     * <ul>
     *   <li>加心情（{@code GameConstants.MOOD_GAIN}，并列任务另有加成）；</li>
     *   <li>给客户端发 {@code TaskCompletePayload}（就是其它任务完成时那声提示，我们自己不再另配音效）；</li>
     *   <li>{@code RoleMethodDispatcher#callOnFinishQuest}——<b>金币奖励</b>（平民/中立完成任务本人得钱、
     *       并喂养场上杀手）与<b>{@code ProgressionDataManager#onRoundQuestFinished}</b>
     *       （职业任务进度/解锁）；</li>
     *   <li>{@code taskStreak++}（连击）、{@code notifyNearbyTaskComplete}（狂躁症/渡鸦的附近联动）；</li>
     *   <li>并列任务存在时把它一起清掉，并在任务表清空时复位并列追踪；</li>
     *   <li>{@code sync()}。</li>
     * </ul>
     *
     * <p>为什么用 {@code CustomTask#setFulfilled}：宿主对"吃什么/喝什么"这类任务本来就是
     * 这个套路（见 {@code SREPlayerTaskComponent#eatFood} 把 {@code EatTask.fulfilled} 置真），
     * 只是轮到下一 tick 由它自己那圈收尾。旧实现自己 {@code tasks.remove} + 加心情，
     * 结果就是"完成不给钱、不计职业任务进度、并列任务不清、连击与联动都没有"。</p>
     */
    public static void onCompleted(ServerPlayer player, BlockPos pos) {
        if (player == null || pos == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!resolveEaselBlocks()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!state.is(easel) && !state.is(easelWithCanvas)) {
            return; // 画到一半被拆了/换掉了
        }
        if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > REACH_SQR) {
            return;
        }
        SREPlayerTaskComponent comp = SREPlayerTaskComponent.KEY.get(player);
        if (comp == null) {
            return;
        }
        SREPlayerTaskComponent.TrainTask task = comp.tasks.get(SREPlayerTaskComponent.Task.CUSTOM);
        if (!isOurs(task)) {
            // 没有绘画任务也允许画（画板是装饰方块），只是不给结算；第 247 项：不再有任何提示
            return;
        }
        if (!(task instanceof SREPlayerTaskComponent.CustomTask custom)) {
            return; // 理论上不会是别的实现；真出现就当没有这条任务
        }
        // 只置"已完成"，剩下全交给宿主（下一 tick 它那圈 serverTick 就会收尾并 sync）
        custom.setFulfilled(true);
    }

    // ==================== 地图上的画板（第 210 项的下发） ====================

    private static void onGameStart(ServerLevel level) {
        roundLevel = level;
        easels = List.of();
        scannedThisRound = false;
        paintingEnabledThisRound = null; // 第 248 项收尾：每局重新判一次"发不发"（并重新打一行日志）
    }

    private static void tick(MinecraftServer server) {
        if (roundLevel == null || server.getTickCount() % 20 != 0 || scannedThisRound) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(roundLevel);
        if (game == null || !game.isRunning()) {
            return;
        }
        ensureScanned(server);
    }

    /**
     * 开局扫一次画板坐标（每局只扫一次），扫到就发给所有人做任务点透视。
     *
     * <p>第 248 项：自动发放要"先扫后发"，所以这个方法既被上面那条每 20 tick 的兜底调用，
     * 也会在宿主抽签那一刻（{@code taskPoolWithPainting}）被就地调用一次——
     * 两处都走同一个幂等入口，不会重复扫。</p>
     */
    private static void ensureScanned(MinecraftServer server) {
        if (scannedThisRound || roundLevel == null) {
            return;
        }
        scannedThisRound = true;
        easels = findEasels(roundLevel);
        MozzarellaMod.LOGGER.info("Painting quest: {} easel(s) on this map", easels.size());
        if (!easels.isEmpty() && server != null) {
            sendEasels(server);
        }
    }

    /** 把画板坐标发给某人（接任务时也补发一次，防止他错过开局那一趟）。 */
    public static void sendEaselsTo(ServerPlayer player) {
        if (!easels.isEmpty()) {
            ServerPlayNetworking.send(player, new PaintingEaselPayload(easels));
        }
    }

    private static void sendEasels(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendEaselsTo(player);
        }
    }

    /** 在地图的粘贴区域里找出所有画板（与宿主扫描器同一块区域）。 */
    private static List<BlockPos> findEasels(ServerLevel level) {
        List<BlockPos> found = new ArrayList<>();
        if (!resolveEaselBlocks()) {
            return found;
        }
        io.wifi.starrailexpress.cca.AreasWorldComponent areas =
                io.wifi.starrailexpress.cca.AreasWorldComponent.KEY.get(level);
        if (areas == null) {
            return found;
        }
        BlockPos min = BlockPos.containing(areas.getResetPasteArea().getMinPosition());
        BlockPos max = BlockPos.containing(areas.getResetPasteArea().getMaxPosition());
        long volume = (long) (max.getX() - min.getX() + 1) * (max.getY() - min.getY() + 1)
                * (max.getZ() - min.getZ() + 1);
        if (volume <= 0 || volume > SCAN_LIMIT) {
            MozzarellaMod.LOGGER.warn("Painting quest: map area {} blocks looks off, skip the easel scan",
                    volume);
            return found;
        }
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(pos);
            if (state.is(easel) || state.is(easelWithCanvas)) {
                found.add(pos.immutable());
            }
        }
        return found;
    }

    /** 解析方块小镇那两个方块（没装 / 方块 id 变了都返回 false，之后不再重复查表）。 */
    private static boolean resolveEaselBlocks() {
        if (easelResolved) {
            return easel != null && easelWithCanvas != null;
        }
        easelResolved = true;
        if (!FabricLoader.getInstance().isModLoaded("yuushya")) {
            return false;
        }
        easel = BuiltInRegistries.BLOCK.get(EASEL_ID);
        easelWithCanvas = BuiltInRegistries.BLOCK.get(EASEL_CANVAS_ID);
        // 找不到的 id 在默认注册表里会退化成 AIR（也可能是 null，两种都当没找到）
        if (easel == null || easel == net.minecraft.world.level.block.Blocks.AIR
                || easelWithCanvas == null
                || easelWithCanvas == net.minecraft.world.level.block.Blocks.AIR) {
            MozzarellaMod.LOGGER.warn("Painting quest: yuushya easel blocks not found ({} / {})",
                    EASEL_ID, EASEL_CANVAS_ID);
            easel = null;
            easelWithCanvas = null;
            return false;
        }
        return true;
    }
}
