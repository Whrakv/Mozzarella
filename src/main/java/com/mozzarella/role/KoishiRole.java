package com.mozzarella.role;

import java.awt.Color;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.ExposureSyncPayload;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.init.ModEffects;
import org.jetbrains.annotations.NotNull;

/**
 * 古明地恋（koishi）——杀手阵营。原始设计来自 Koishi 附属模组（作者：Forgotten_Koishi），
 * 本次整合进 Mozzarella，<b>职业效果保持不变</b>，仅做代码优化（配置并入
 * {@link MozzarellaConfig}、冷却组件直取、去反射、去冗余的每 tick 配置广播）。
 *
 * <p>核心能力：</p>
 * <ul>
 *   <li><b>隐身 / 暴露</b>：无法被 4 格以外的玩家看见；被 4 格内看见后能力对该玩家失效（暴露），
 *       暴露者持续 {@link MozzarellaConfig#koishiExposureTimeout} 秒没看见则恢复隐身。杀手阵营 /
 *       亡命徒可直接看见。安全时间内无失效范围。渲染由客户端 mixin 实现。</li>
 *   <li><b>无聊</b>：{@link MozzarellaConfig#koishiBoredomTimeout} 秒内自己没有用刀命中目标则"睡去"
 *       （死亡；他人死亡不重置计时，1.6.2.0 起）；仅剩自己与纵火犯时计时上限压缩到
 *       {@link MozzarellaConfig#koishiArsonBoredomTimeout} 秒（0 = 立即睡去）。0 = 禁用。</li>
 *   <li><b>刀冷却</b>：每用刀命中 1 名目标（无须真正击杀），刀冷却按配置百分比缩减，
 *       见 {@link KoishiKnifeTracker}。</li>
 * </ul>
 */
public class KoishiRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "koishi");

    /** 古明地恋系（普通恋恋 + 恋跳·古明地恋）判定，客户端隐身/着色/直觉共用。 */
    public static boolean isKoishiLike(SRERole role) {
        return role != null && (ID.equals(role.identifier()) || LooseKoishiRole.ID.equals(role.identifier()));
    }

    /** 因无聊而"睡去"的死亡原因（对应 lang 键 {@code death_reason.mozzarella.boredom}）。 */
    public static final ResourceLocation BOREDOM_DEATH =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "boredom");

    public static int exposureTimeoutTicks() {
        return MozzarellaConfig.get().koishiExposureTimeout * 20;
    }

    /** 暴露恢复阈值（实例化供恋跳恋覆盖：持续可见时间 30 秒）。 */
    protected int exposureTicks() {
        return exposureTimeoutTicks();
    }

    /** 是否有无聊机制（Bug 修复 54：恋跳·古明地恋没有）。 */
    protected boolean hasBoredom() {
        return true;
    }

    public static double passiveRadius() {
        return MozzarellaConfig.get().koishiPassiveRadius;
    }

    private static int boredomTimeoutTicks() {
        return MozzarellaConfig.get().koishiBoredomTimeout * 20;
    }

    private int deathTimer = boredomTimeoutTicks();
    private int prevBoredomTimeout = -1;   // 检测配置变更以重置计时器
    private long lastBoredomTick = -1;      // 用游戏时间差代替 per-tick 减法，免疫双重调用

    /** 刀命中后待消费的无聊计时重置（由 {@code KoishiKnifeCooldownMixin} 在服务端网络线程写入）。 */
    private static final Set<UUID> PENDING_BOREDOM_RESET = ConcurrentHashMap.newKeySet();

    /** 刀命中上报：重置该 Koishi 的无聊计时（serverTick 中消费）。 */
    public static void notifyKnifeHit(UUID koishiUuid) {
        PENDING_BOREDOM_RESET.add(koishiUuid);
    }

    /** 同局切职业时保留的暴露数据（跨局在 {@code ModdedRoleRemoved} 中丢弃）。 */
    public static final Map<UUID, Map<UUID, Long>> SAVED_EXPOSURES = new HashMap<>();

    /**
     * 玩家 UUID → 该玩家作为恋恋时的暴露表（观察者 UUID → 最近一次看见的游戏刻）。
     *
     * <p><b>按玩家存而不是挂在单例上</b>：普通模式至多一名古明地恋，单例字段够用；
     * 但恋跳·古明地恋（1.13 亡命模式）<b>全员都是恋跳恋</b>，挂在单例上必然串台——
     * A 被谁看见的记录会被 B 的 serverTick 读到。此表开局/切职业时逐玩家清空。</p>
     */
    private static final Map<UUID, Map<UUID, Long>> EXPOSED = new HashMap<>();

    /** 该玩家当前作为恋恋的暴露表（只读视图；不存在返回空表，不创建）。 */
    public static Map<UUID, Long> exposedOf(UUID playerUuid) {
        return EXPOSED.getOrDefault(playerUuid, java.util.Collections.emptyMap());
    }

    /** 可写的暴露表（创建）。 */
    private static Map<UUID, Long> exposedMap(UUID playerUuid) {
        return EXPOSED.computeIfAbsent(playerUuid, k -> new HashMap<>());
    }

    public KoishiRole() {
        this(ID);
    }

    /** 供恋跳·古明地恋（{@link LooseKoishiRole}）传自己的职业 ID。 */
    protected KoishiRole(ResourceLocation id) {
        super(
                id,
                new Color(205, 255, 205).getRGB(), // 浅绿
                false,                 // 杀手阵营
                true,                  // 拥有杀手能力
                MoodType.FAKE,         // 假心情 → 左上杀手图标
                -1,                    // 无限体力
                true                   // 隐藏计分板（与杀手一致）
        );
        this.setCanSeeCoin(true);
        this.setAbleToPickUpRevolver(false);
        this.setCanUseInstinct(true);
        // Bug 修复 127：恋恋数量默认 1（宿主无"多名同现"先例，用户定稿按 1）。
        // 1.14.0.0-alpha.5：1 只是**默认值**，不再豁免 config json —— 需要时可以像别的职业一样
        // 用 /tmm:config spawn_info role mozzarella:koishi set max_count <n>（或直接改
        // starrailexpress-spawninfo.json）覆盖；每局开局宿主会把磁盘值写回 spawnInfo。
        this.setDefaultMax(1);
        // Bug 修复 76：去除"占用 1 个池位"的限制（可多名恋恋，暴露表按玩家存储互不串台）
    }

    @Override
    public void onInit(MinecraftServer server, ServerPlayer player) {
        SREAbilityPlayerComponent comp = SREAbilityPlayerComponent.KEY.get(player);
        comp.status = -1;
        comp.sync();
        deathTimer = boredomTimeoutTicks();
        lastBoredomTick = -1;
        PENDING_BOREDOM_RESET.remove(player.getUUID());
        // 恢复同局切职业时保存的暴露数据（跨局已在 ModdedRoleRemoved 中丢弃）
        Map<UUID, Long> exposed = exposedMap(player.getUUID());
        Map<UUID, Long> saved = SAVED_EXPOSURES.remove(player.getUUID());
        long gameTime = player.level().getGameTime();
        if (saved != null) {
            exposed.putAll(saved);
            for (Map.Entry<UUID, Long> entry : saved.entrySet()) {
                if (gameTime - entry.getValue() < exposureTicks()) {
                    ServerPlayNetworking.send(player,
                            new ExposureSyncPayload(player.getUUID(), entry.getKey(), true));
                }
            }
        } else {
            exposed.clear();
        }
        player.getInventory().add(new ItemStack(TMMItems.KNIFE));
        KoishiKnifeTracker.resetKills(player.getUUID());
        SREPlayerShopComponent.KEY.get(player).setBalance(0);
    }

    /**
     * 开局给场上所有古明地恋的刀施加初始冷却 = max(普通刀冷却 × 配置倍率, 安全时间冷却)。
     *
     * <p>倍率基准是<b>普通刀的冷却时间</b>（{@code SREConfig.knifeCooldown}），不是安全时间——
     * 配置 {@code koishiInitialKnifeCooldownPct} 默认 200 = 刀的 2 倍。当前版本里刀冷却与安全时间
     * 恰好等长，所以默认值同时等于"安全时间的 2 倍"；但安全时间只是<b>下限</b>：宿主 gameStarted 的
     * {@code addItemCooldowns} 会先行给刀加上安全时间冷却，若这里覆盖成更短就等于削弱了它。</p>
     *
     * <p><b>必须在 {@code OnGameStarted} 事件里调用</b>，不能放 {@link #onInit}：宿主开局顺序是
     * {@code initializeGame}（分配角色 → 触发 onInit）→ {@code gameStarted}
     * （{@code GameUtils.addItemCooldowns} 给刀等物品统一加"安全时间"冷却）→ {@code OnGameStarted}。
     * 在 onInit 里加会被 addItemCooldowns 直接覆盖回安全时间时长。</p>
     */
    public static void applyInitialKnifeCooldown(ServerLevel level) {
        int pct = MozzarellaConfig.get().koishiInitialKnifeCooldownPct;
        int knifeBaseTicks = SREConfig.instance().knifeCooldown * 20; // 普通刀的冷却时间（倍率基准）
        int safeTimeTicks = SREConfig.instance().safeTimeCooldown * 20;
        int cooldown = Math.max(knifeBaseTicks * pct / 100, safeTimeTicks);
        if (cooldown <= 0) {
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        for (ServerPlayer player : level.players()) {
            SRERole role = game.getRole(player);
            if (role == null || !isKoishiLike(role)) {
                continue;
            }
            // 恋跳·古明地恋（1.13）：刀没有击杀冷却——开局也不上初始冷却
            if (LooseKoishiRole.ID.equals(role.identifier())) {
                continue;
            }
            player.getCooldowns().addCooldown(TMMItems.KNIFE, cooldown);
        }
    }

    /** 本局"轮选类开局"的补施加是否已经做过（见 {@link #applyInitialKnifeCooldownIfDraftStart}）。 */
    private static boolean knifeCooldownAppliedAfterDraft;

    /**
     * 轮选类模式的补施加（用户 2026/9/30 的检查：原来只认闪电轮抽）。
     *
     * <p>宿主的闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者四种模式都在 {@code initializeGame}
     * 先给全员塞占位角色 {@code CUSTOM_PENDING}、轮选或选择结束才发真职业；{@code OnGameStarted}
     * 触发时场上还没有"古明地恋"，初始冷却上一把空刀（{@link #applyInitialKnifeCooldown} 里
     * 按角色查人，谁都不匹配）。这四种模式发完真职业后会手动触发一次 {@code OnGameTrueStarted}，
     * 所以补在这里；普通模式的同名事件是"安全时间结束"，那时再施加会把已经跑掉一段的刀冷却
     * 重新压回安全时间时长——用 {@code GamePhase.draftLikeStart()} 与"本局只做一次"两个口子挡住，
     * 而且宿主这个事件每局可能触发两次（轮选结束时一次、安全时间结束时再一次），必须这样去重。</p>
     */
    public static void applyInitialKnifeCooldownIfDraftStart(ServerLevel level) {
        if (level == null || !com.mozzarella.util.GamePhase.draftLikeStart()
                || knifeCooldownAppliedAfterDraft) {
            return;
        }
        knifeCooldownAppliedAfterDraft = true;
        applyInitialKnifeCooldown(level);
    }

    /** 每局开局清掉"补施加过"的标志（挂在 {@code OnGameStarted} 上）。 */
    public static void resetDraftApplyFlag() {
        knifeCooldownAppliedAfterDraft = false;
    }

    /**
     * 身份转移（命运少女【命运的指引】互换）：把恋恋的<b>全部状态原样交给接手者</b>，
     * 而不是重置——互换的语义是"接手她的身份连同处境"，谁看见过恋恋就继续对新恋恋保持暴露。
     *
     * <p>互换走的是 {@code addRole(player, role, false)}，它只把角色映射 {@code put} 进去，
     * <b>既不触发 {@link #onInit}，也不触发 {@code ModdedRoleRemoved}</b>。而 role 实例是全局单例
     * （{@code TMMRoles.registerRole(new KoishiRole())}），{@link #exposedAt}、{@code deathTimer}、
     * {@code lastBoredomTick} 这些实例字段挂在单例上，<b>本来就天然跟着身份走，无需搬运</b>。
     * 真正会错乱的是那些<b>按玩家存放</b>的部分：</p>
     * <ul>
     *   <li><b>客户端暴露视图</b>：新恋恋此前是命运少女，从没收过 {@code ExposureSyncPayload}，
     *       她的 {@code KoishiExposureTracker} 是空的——服务端认定已暴露的人，她看不到蓝紫着色，
     *       且服务端一直走"已暴露"分支（跳过距离预筛、不再发首次暴露包），状态自己补不回来。
     *       故需向新恋恋<b>补发全部暴露名单</b>，并清掉旧恋恋那份已无用的残留。
     *       <b>观察者一侧不动</b>：他们对"恋恋"的暴露状态原样保留，继续能看见接手身份的新恋恋。</li>
     *   <li><b>刀命中数</b>（{@link KoishiKnifeTracker}，按 UUID 存）与 HUD 状态：随身份转移。</li>
     * </ul>
     *
     * @param oldKoishi 交出恋恋身份的玩家（互换后成为命运少女）
     * @param newKoishi 接手恋恋身份的玩家
     */
    public void transferIdentity(ServerPlayer oldKoishi, ServerPlayer newKoishi) {
        long now = newKoishi.level().getGameTime();
        // 1) 暴露表按玩家搬家（多恋跳恋同局互不串台）：旧表 → 新表；观察者不发包——其"已暴露"状态
        //    原样延续。同时刷新时间戳为当前游戏刻，避免 serverTick 超时清理立即将正向标记覆盖掉。
        Map<UUID, Long> oldExposed = EXPOSED.remove(oldKoishi.getUUID());
        Map<UUID, Long> newExposed = exposedMap(newKoishi.getUUID());
        newExposed.clear();
        if (oldExposed != null) {
            for (Map.Entry<UUID, Long> entry : oldExposed.entrySet()) {
                newExposed.put(entry.getKey(), now);
                ServerPlayNetworking.send(newKoishi,
                        new ExposureSyncPayload(newKoishi.getUUID(), entry.getKey(), true));
                ServerPlayNetworking.send(oldKoishi,
                        new ExposureSyncPayload(oldKoishi.getUUID(), entry.getKey(), false));
            }
        }

        // 2) 刀命中数随身份转移（新恋恋继承已吃到的刀冷却缩减）
        KoishiKnifeTracker.transfer(oldKoishi.getUUID(), newKoishi.getUUID());
        if (PENDING_BOREDOM_RESET.remove(oldKoishi.getUUID())) {
            PENDING_BOREDOM_RESET.add(newKoishi.getUUID()); // 尚未消费的命中重置一并转交
        }

        // 3) 无聊倒计时的数值在单例上不变，只把 HUD 显示切到新恋恋身上
        SREAbilityPlayerComponent newComp = SREAbilityPlayerComponent.KEY.get(newKoishi);
        newComp.status = MozzarellaConfig.get().koishiBoredomTimeout > 0 ? deathTimer / 20 : -1;
        newComp.sync();
        SREAbilityPlayerComponent oldComp = SREAbilityPlayerComponent.KEY.get(oldKoishi);
        oldComp.status = -1;
        oldComp.sync();
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        return List.of(
                new ShopEntry(TMMItems.KNIFE.getDefaultInstance(), 130, ShopEntry.Type.WEAPON),
                new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), 100, ShopEntry.Type.TOOL),
                new ShopEntry(TMMItems.FIRECRACKER.getDefaultInstance(), 25, ShopEntry.Type.TOOL),
                new ShopEntry(new ItemStack(TMMItems.NOTE, 4), 25, ShopEntry.Type.TOOL),
                new ShopEntry(net.minecraft.world.item.Items.STONE.getDefaultInstance(), 51400, ShopEntry.Type.TOOL));
    }

    @Override
    public void serverTick(@NotNull ServerPlayer player) {
        SREAbilityPlayerComponent comp = SREAbilityPlayerComponent.KEY.get(player);
        if (player.isCreative()) {
            return;
        }
        SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
        if (!gameWorld.isRunning()) {
            return;
        }

        long gameTime = player.level().getGameTime();

        // === 暴露超时清理（无论 Koishi 死活都必须执行，否则红光会永久残留） ===
        Map<UUID, Long> exposed = exposedMap(player.getUUID());
        var it = exposed.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            if (gameTime - entry.getValue() >= exposureTicks()) {
                var payload = new ExposureSyncPayload(player.getUUID(), entry.getKey(), false);
                ServerPlayNetworking.send(player, payload);
                for (var p : player.serverLevel().players()) {
                    if (p.getUUID().equals(entry.getKey())) {
                        ServerPlayNetworking.send(p, payload);
                        break;
                    }
                }
                it.remove();
            }
        }

        if (!GameUtils.isPlayerAliveAndSurvival(player) || player.isSpectator()) {
            deathTimer = boredomTimeoutTicks();
            lastBoredomTick = -1;
            comp.status = -1;
            comp.sync();
            return;
        }

        boolean safeTime = player.hasEffect(ModEffects.SAFE_TIME);

        // === 无聊检测（boredomTimeout = 0 时禁用；恋跳恋没有无聊机制） ===
        int cfgTimeout = hasBoredom() ? MozzarellaConfig.get().koishiBoredomTimeout : 0;
        if (cfgTimeout != prevBoredomTimeout) {
            prevBoredomTimeout = cfgTimeout;
            if (cfgTimeout == 0) {
                comp.status = -1;
                comp.sync(); // 禁用：隐藏 HUD
            } else {
                deathTimer = cfgTimeout * 20;
                lastBoredomTick = -1;
                comp.status = cfgTimeout;
                comp.sync(); // 启用 / 变更：立刻显示 HUD
            }
        }
        if (cfgTimeout > 0) {
            if (lastBoredomTick < 0) {
                lastBoredomTick = gameTime;
            }
            int elapsed = (int) (gameTime - lastBoredomTick);
            if (elapsed > 2) {
                elapsed = 1;
                comp.status = deathTimer / 20;
                comp.sync();
            } // 复活首 tick
            lastBoredomTick = gameTime;

            // 刀命中 → 重置无聊计时（他人死亡不再重置，只认自己的刀命中）
            if (PENDING_BOREDOM_RESET.remove(player.getUUID())) {
                deathTimer = boredomTimeoutTicks();
                comp.status = deathTimer / 20;
                comp.sync();
            }

            int aliveCount = 0;
            ServerPlayer lastAlive = null;
            for (var p : player.serverLevel().players()) {
                if (GameUtils.isPlayerAliveAndSurvival(p)) {
                    aliveCount++;
                    if (p != player) {
                        lastAlive = p;
                    }
                }
            }
            // 若场上仅剩 Koishi + 纵火犯 → 无意识想主动出击：无聊计时上限压缩（配置 0 = 立即睡去）
            if (aliveCount == 2 && lastAlive != null) {
                SRERole otherRole = gameWorld.getRole(lastAlive);
                if (otherRole != null && otherRole.identifier().equals(
                        ResourceLocation.fromNamespaceAndPath("stupid_express", "arsonist"))) {
                    int arsonCap = MozzarellaConfig.get().koishiArsonBoredomTimeout * 20;
                    if (arsonCap <= 0) {
                        deathTimer = boredomTimeoutTicks();
                        lastBoredomTick = -1;
                        KoishiKnifeTracker.resetKills(player.getUUID());
                        GameUtils.killPlayer(player, true, null, BOREDOM_DEATH);
                        return;
                    }
                    if (deathTimer > arsonCap) {
                        deathTimer = arsonCap;
                        comp.status = deathTimer / 20;
                        comp.sync();
                    }
                }
            }
            if (elapsed > 0) {
                deathTimer -= elapsed; // 游戏时间差，天然免疫双重调用
            }
            if (deathTimer % 20 == 0) {
                comp.status = deathTimer / 20;
                comp.sync();
            }
            if (deathTimer <= 0) {
                deathTimer = boredomTimeoutTicks();
                lastBoredomTick = -1;
                KoishiKnifeTracker.resetKills(player.getUUID());
                GameUtils.killPlayer(player, true, null, BOREDOM_DEATH);
                return;
            }
        } // end cfgTimeout > 0

        if (safeTime) {
            return;
        }

        // === 被动暴露标记（通过 ExposureSyncPayload 同步） ===
        for (var other : player.serverLevel().players()) {
            if (other == player || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            boolean alreadyExposed = exposed.containsKey(other.getUUID());
            // 未暴露者只可能在 passiveRadius 内首次暴露 → 先按水平距离预筛，跳过对全场玩家的射线检测。
            // （射线开销随距离线性增长，此前是先 raycast 再判距离，远距离玩家的检测全是白做。）
            if (!alreadyExposed && !KoishiVision.withinHorizontalRange(player, other, passiveRadius())) {
                continue;
            }
            // 1.13.0.4 优化：已暴露者的"持续看见刷新"降采样到每 2 tick 一次（按恋恋 UUID 错开相位）——
            // 暴露窗口（普通恋恋 60s / 恋跳恋 5s）远大于采样间隔，漏检一两 tick 不会让倒计时提前过期；
            // 首暴露路径保持逐 tick。全员恋跳恋的对局把"已暴露对"的射线成本减半。
            if (alreadyExposed && ((gameTime & 1) != (player.getUUID().hashCode() & 1))) {
                continue;
            }
            if (!KoishiVision.canSee(other, player)) {
                continue;
            }

            if (alreadyExposed) {
                // 已暴露者：任意距离再次看见 Koishi → 刷新倒计时
                exposed.put(other.getUUID(), gameTime);
            } else {
                exposed.put(other.getUUID(), gameTime);
                var payload = new ExposureSyncPayload(player.getUUID(), other.getUUID(), true);
                ServerPlayNetworking.send(player, payload); // → Koishi 客户端（红光）
                ServerPlayNetworking.send(other, payload);   // → 观察者客户端（可视）
            }
        }
    }

    /** 安全时间内禁止出刀。 */
    @Override
    public boolean onUseKnifeHit(Player attacker, Player target) {
        if (attacker.hasEffect(ModEffects.SAFE_TIME)) {
            return false;
        }
        return super.onUseKnifeHit(attacker, target);
    }
}
