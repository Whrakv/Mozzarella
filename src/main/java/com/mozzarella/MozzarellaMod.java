package com.mozzarella;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowShootRevolverDrop;
import io.wifi.starrailexpress.rules.DropRules;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.config.MozzarellaConfigSync;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.ExposureSyncPayload;
import com.mozzarella.role.ClusterRole;
import com.mozzarella.role.ClusterSkill;
import com.mozzarella.role.FannyRole;
import com.mozzarella.role.HaiqingLuckyPoints;
import com.mozzarella.role.HaiqingRole;
import com.mozzarella.role.KoishiKnifeTracker;
import com.mozzarella.role.KoishiRole;
import com.mozzarella.role.SansiRole;
import com.mozzarella.role.SoyokokodaRole;
import com.mozzarella.role.SoyokokodaRoleLogic;
import com.mozzarella.role.component.SansiPlayerComponent;
import com.mozzarella.role.component.SoyokokodaPlayerComponent;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.modifier.ModModifiers;
import com.mozzarella.skill.DestinyEchoSkill;
import com.mozzarella.skill.MischiefMakerSkills;
import io.wifi.starrailexpress.game.GameConstants;
import java.awt.Color;

public class MozzarellaMod implements ModInitializer {
    public static final String MOD_ID = "mozzarella";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        MozzarellaConfig.init();
        MozzarellaConfigSync.register();
        com.mozzarella.util.KillSettlement.register();

        // 第 233 项：/mzrl:id 的颜色参数要收 `#RRGGBB`，而 brigadier 的 word() 不含 '#'，
        // 所以自定义一个参数类型。自定义类型必须注册（照宿主 SRECommandRegister 的写法），
        // 否则命令树同步给客户端时会炸——注册要在建命令树之前，故放在这里。
        net.fabricmc.fabric.api.command.v2.ArgumentTypeRegistry.registerArgumentType(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        MozzarellaMod.MOD_ID, "hex_color"),
                com.mozzarella.command.HexColorArgument.class,
                net.minecraft.commands.synchronization.SingletonArgumentInfo.contextFree(
                        com.mozzarella.command.HexColorArgument::hexColor));

        // 用户 2026/9/30 的检查：先把"本局开局时职业发了没有"的记账挂上——
        // 轮选类模式（闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者）在 initializeGame 先给全员塞
        // 占位角色 CUSTOM_PENDING，OnGameStarted 触发时场上还没有真职业，
        // 所有"开局按职业做一次"的逻辑都要靠它决定是先跳过、还是等 OnGameTrueStarted 补做。
        com.mozzarella.util.GamePhase.register();

        // 第 239 项（用户 10/1）：局内隐藏右侧记分板、等待期恢复显示（只切显示状态，
        // 不动"当前显示的是哪一块"objective）。时机与理由见 SidebarControl 的类注释。
        com.mozzarella.util.SidebarControl.register();

        // 2026/10/1 的崩溃排查结论：同时开两个实例会互相覆盖共享缓存（那次是 CustomSkinLoader 的
        // Core jar 被第二个实例重写、第一个实例正读到一半 → EOFException 崩栈）。
        // 这里在开局握一把锁，握不到就在日志里明确点出来，免得下次再从别人的崩栈里查半天。
        com.mozzarella.util.InstanceGuard.checkOnce();

        // 进服对一次版本：客户端与服务端装的不是同一版就提醒（见 VersionCheck 的类注释）
        VersionCheck.register();
        ModItems.init();
        com.mozzarella.item.ModDataComponents.init();
        com.mozzarella.ModEffects.init();
        ModSounds.register();
        com.mozzarella.role.rien.RienLogic.register();

        registerAthleteAndItems();

        // 第 237 项（用户 10/1）：小脑惩罚次数的记分类型（criteria 注册）。
        // 构造那个 criteria 实例时会自动进原版 ObjectiveCriteria.CUSTOM_CRITERIA，
        // 于是 /scoreboard objectives add <名字> mozzarella:xiaonao_penalty 就能用。
        com.mozzarella.scoreboard.XiaonaoPenalty.install();
        // 第 238 项（用户 10/1）：每月小脑榜（/mzrl:xiaonao）+ 榜一的「最🐷之人」前缀、
        // 死亡猪叫、等待期猪头锁定、跨月清零。
        com.mozzarella.scoreboard.PigLeaderboard.register();

        // 古怪神探：平民阵营，主动技能【麻烦制造者】从技能池触发一个角色技能。
        // 另有【慷慨解囊】：事先在背包里挑好收款人，每做完一个任务自动转 5 块钱给他，
        // 累计 50 块让技能觉醒成二选一。
        SRERole fanny = TMMRoles.registerRole(new FannyRole());
        fannyRole = fanny;
        MischiefMakerSkills.register(fanny);
        com.mozzarella.role.FannyDonation.register();
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(w -> {
            com.mozzarella.role.FannyDonation.clear();
            com.mozzarella.role.HaiqingInvite.clear(); // 命运的指引：新一局邀请关系从零开始
            MischiefMakerSkills.clearPending();
            // 背包界面的头像高亮全看服务端这份回执，开局先推一遍（清空态）。
            for (net.minecraft.server.level.ServerPlayer p : w.getServer().getPlayerList().getPlayers()) {
                if (com.mozzarella.role.FannyRole.isFanny(p)) {
                    com.mozzarella.role.FannyDonation.syncState(p);
                }
                if (com.mozzarella.role.FakerRole.isFaker(p)) {
                    com.mozzarella.role.FakerDummyManager.syncSkinChoice(p);
                }
            }
        });
        // 轮选类模式下上面那一轮推送是空转（开局时职业还是占位的，isFanny/isFaker 都查不到人），
        // 等宿主把真职业发完（OnGameTrueStarted）再补推一次；普通模式那一路直接 return，不会重推。
        io.wifi.starrailexpress.event.OnGameTrueStarted.EVENT.register(w -> {
            if (!com.mozzarella.util.GamePhase.draftLikeStart()) {
                return;
            }
            for (net.minecraft.server.level.ServerPlayer p : w.getServer().getPlayerList().getPlayers()) {
                if (com.mozzarella.role.FannyRole.isFanny(p)) {
                    com.mozzarella.role.FannyDonation.syncState(p);
                }
                if (com.mozzarella.role.FakerRole.isFaker(p)) {
                    com.mozzarella.role.FakerDummyManager.syncSkinChoice(p);
                }
            }
        });
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) -> {
            com.mozzarella.role.FannyDonation.clear();
            com.mozzarella.role.HaiqingInvite.clear();
            MischiefMakerSkills.clearPending();
        });

        // 命运少女：杀手阵营，核心道具【命运的指引】+被动【你有我有】/【幸运点】+主动【宿命回响】
        SRERole haiqing = TMMRoles.registerRole(new HaiqingRole());
        haiqingRole = haiqing;
        DestinyEchoSkill.register(haiqing);
        HaiqingLuckyPoints.register(haiqing);
        // 【命运的指引】的"邀请函"流程（1.13.2 第二批）：注册选择窗口的收发包
        com.mozzarella.role.HaiqingInvite.register();
        // 【你有我有】（1.13.2）：背包里挑转账对象，每完成一个任务自动转 10 金币，
        // 累计 5 次补发一张【命运的指引】（商店已不再出售该道具）
        com.mozzarella.role.HaiqingTransfer.register();
        // 刀锁同步包（S2C）：只发给命运少女本人，锁着时她手里的刀染红
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.HaiqingKnifeLockPayload.TYPE,
                com.mozzarella.network.HaiqingKnifeLockPayload.CODEC);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.HaiqingKnifeLock::serverTick);
        io.wifi.starrailexpress.event.OnGameStarted.EVENT
                .register(w -> com.mozzarella.role.HaiqingKnifeLock.reset());
        // 标记同步包（S2C）：命运少女直觉视野里被标记者的 #A0CBF5 特殊光辉
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.HaiqingMarkPayload.TYPE,
                com.mozzarella.network.HaiqingMarkPayload.CODEC);

        // 【命运创伤】（1.13 计划，取代旧刀锁）：tick 状态机 / 死亡清理 / 开局结算清理 / 全服广播
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.HaiqingTraumaSyncPayload.TYPE,
                com.mozzarella.network.HaiqingTraumaSyncPayload.CODEC);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.HaiqingTrauma::serverTick);
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.HaiqingTrauma.onPlayerDeath(sp);
            }
        });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT
                .register(w -> com.mozzarella.role.HaiqingTrauma.reset(w.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT
                .register((level, cca) -> com.mozzarella.role.HaiqingTrauma.reset(level.getServer()));

        // 古明地恋：杀手阵营，隐身/暴露 + 无聊 + 动态刀冷却（整合自 Koishi 附属模组，效果不变）
        registerKoishi();

        // soyokokoda / 三四（小骑士）/ 倒吊人修饰符（整合自 Whrakv's Extra Roles，效果不变）
        ModEntities.init();
        ModModifiers.init();
        // 电梯间 + 电梯绑定工具（1.13 第八/九节）：方块/物品/方块实体注册 + 绑定与传送逻辑。
        com.mozzarella.block.ModBlocks.init();
        com.mozzarella.role.ElevatorLogic.register();
        // Bug 修复 132：站在电梯间上起跳 → 客户端发包（起跳意图只有客户端知道，服务端
        // deltaMovement 抓不到那帧），服务端收到后校验并传上层。C2S 注册 + receiver。
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.ElevatorJumpPayload.TYPE,
                com.mozzarella.network.ElevatorJumpPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.ElevatorJumpPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                        com.mozzarella.role.ElevatorLogic.onJumpRequest(sp);
                    }
                }));
        registerWhrakvContent();

        // 集群：杀手团队职业。开局杀手 ≥ 门槛时全体杀手覆盖为集群（共享生命/物品冷却/集结技能）
        registerCluster();
        registerVoiceChannels();
        registerDesperateFaithGrant();

        // 角色投票系统：OP 发起，全体投票微调角色出现权重（收发包/接收器/超时 tick）
        com.mozzarella.vote.RoleVoteManager.registerServer();
        // 局外职业投票（纯统计，不影响对局）
        com.mozzarella.poll.RolePollManager.registerServer();

        // 玩家 ID 外观：加入时把样式同步给他（并清掉旧版专属队伍），开局再广播一次。
        // 注意：JOIN 发生在"把玩家放进世界"之前，这里抛异常会把整个进服流程打断
        // （2026-09-27 的崩溃就是这条链），所以清理部分一律兜住异常、只记日志。
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> {
                    try {
                        com.mozzarella.id.PlayerIdAppearance.cleanupLegacyTeams(server, handler.player);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("ID cleanup failed for {}", handler.player.getGameProfile().getName(), ex);
                    }
                    // 第 251 项（用户 2026/10/2）：把玩家名记到他的 ID 样式上，
                    // 记分板那类"按名字取样式"的地方才能在他离线后照样显示。
                    try {
                        com.mozzarella.id.PlayerIdAppearance.rememberName(handler.player);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("ID name sync failed for {}",
                                handler.player.getGameProfile().getName(), ex);
                    }
                    // 记名字之后整份广播（别人能收到；**但他自己不在收件人里**，见下面第 273 项）
                    com.mozzarella.id.PlayerIdAppearance.broadcast(server);
                    // 第 273 项（用户 2026/10/2 实测"没开局域网的单机世界里 ID 样式全丢"）：
                    // 这里原来只有上面那次广播，而 JOIN 触发得比"玩家进玩家列表"还早——
                    // Fabric 把 JOIN 挂在 PlayerList#placeNewPlayer 里 ClientboundPlayerAbilitiesPacket
                    // 构造之前，而原版 players.add 在那之后（1.21.1 字节码偏移 431 vs 664）。
                    // 于是单机只有他一个人时，那次广播的收件人是空列表＝**一个包都没发**，
                    // 客户端的 PlayerIdClientCache 就一直是空的（Tab / 记分板 / 名牌 / 准星四处全没样式）。
                    // 补两手：① 立刻单独发给他一份；② 排一次 40 刻后的延迟重发（躲开进服那一瞬）。
                    try {
                        com.mozzarella.id.PlayerIdAppearance.sendTo(handler.player);
                        com.mozzarella.id.PlayerIdAppearance.scheduleResync(handler.player);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("ID join sync failed for {}",
                                handler.player.getGameProfile().getName(), ex);
                    }
                    // 第 241 项善后（用户 10/2 崩服）：清掉旧版本写进存档的"坏名字"猪头（一存盘就崩）
                    try {
                        com.mozzarella.scoreboard.PigLeaderboard.sanitizeLoadedHeads(handler.player);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("Pig head sanitize failed for {}",
                                handler.player.getGameProfile().getName(), ex);
                    }
                    // 第 221 项（用户 10/1）：局中加入 / 重连的人也要拿到本局画板坐标，
                    // 否则他开任务透视时看不到画板（开局那次广播他不在场）。
                    try {
                        com.mozzarella.minigame.PaintingQuest.sendEaselsTo(handler.player);
                    } catch (RuntimeException ex) {
                        LOGGER.warn("Painting easel sync failed for {}",
                                handler.player.getGameProfile().getName(), ex);
                    }
                });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                level -> com.mozzarella.id.PlayerIdAppearance.broadcast(level.getServer()));
        // 第 273 项：进服后延迟补发 ID 样式的倒计时（写法照 VersionCheck 的 pending map 那套）。
        // 为什么要补：进服那一瞬的广播漏掉刚进来的玩家（根因见 PlayerIdAppearance#scheduleResync），
        // 单机时那意味着"永远没人收到过样式"。这里 2 秒后带着他补一次全量广播。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.id.PlayerIdAppearance::serverTick);

        // “镜头”小车：遥控收发包 + 会话管理（实体/物品已随 ModEntities/ModItems 注册）
        com.mozzarella.rccar.RcCarControlManager.registerServer();

        // 【蛆】修饰符：死亡即化蛆，死者操控这只顶着自己脑袋的虫子。见 docs/modifiers/蛆.md
        com.mozzarella.modifier.WormControlManager.register();
        // 【列车的酒】修饰符：连喝两杯酒水 → 对周围放 bgm、自己变果冻上下弹。见 docs/modifiers/列车的酒.md
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.TrainWinePayload.TYPE,
                com.mozzarella.network.TrainWinePayload.CODEC);
        com.mozzarella.modifier.TrainWineManager.register();
        // /mzrl:mappool：随机地图池（勾选界面 + 宿主随机换图的过滤）
        com.mozzarella.map.RandomMapPool.register();

        // 稀音（平民摄影师，围绕摄影车）：角色 + 回收技能 + 特质/被动 tick。见 docs/roles/稀音.md
        registerScene();

        // 夏目安安（平民，骨架对齐作家 + 专属【洗脑】技能）。
        registerNatsume();

        // 泽渡可可（中立实况博主）：角色 + 被动/魔女化 tick + 魔女爪。
        registerCoco();

        // 堕化犹大（杀手，噬影背叛者）：角色 + 暗仪刺刀遁影 tick。
        registerJudas();

        // 伪造家（杀手，赝品匠人）：角色 + 假玩家 + 三件伪造品。见 docs/roles/伪造家.md
        registerFaker();

        // 超级无敌牛福波奇大帝：转化状态、全服皮肤同步、击杀限制与大地之鞭。见 docs/roles/波奇.md
        SRERole pigBo = TMMRoles.registerRole(new com.mozzarella.role.PigBoRole());
        // 【辘轳首·伸长】：按住技能键头往前伸、视角跟着最前端，松开收回
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.PigBoNeckPayload.TYPE,
                com.mozzarella.network.PigBoNeckPayload.CODEC);
        com.mozzarella.role.PigBoNeck.register(pigBo);
        // 开局初始金币（100）：不写在角色的 initialCoinCount 上，改挂分配事件，避免中途换职被重置
        com.mozzarella.role.PigBoRole.register();
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.PigBoConvertedPayload.TYPE,
                com.mozzarella.network.PigBoConvertedPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.PigBoBlockedKillPayload.TYPE,
                com.mozzarella.network.PigBoBlockedKillPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.PigBoWhipLeftPayload.TYPE,
                com.mozzarella.network.PigBoWhipLeftPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.PigBoWhipLeftPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    if (context.player().serverLevel().getEntity(payload.targetId())
                            instanceof net.minecraft.server.level.ServerPlayer target) {
                        com.mozzarella.role.PigBoAttack.attackLeft(context.player(), target);
                    }
                }));
        com.mozzarella.role.PigBoConversion.register();
        com.mozzarella.role.PigBoAttack.register();

        // 雾影（中立，恐吓者）：本相隐匿 + 显形 + 恐惧值独立胜利。见 docs/roles/雾影.md
        registerFogShadow();
        registerBadSoyokokoda();
        registerFogShadow2();

        // 佐伯米莉亚（平民，交换身份）：按住技能键与人互换四样东西。见 docs/roles/佐伯米莉亚.md
        registerSaekiMiria();

        // 外卖员（中立，Mozzarella外卖骑手）：订单机/托盘取货/交付/超时/摩托。见 docs/roles/外卖员.md
        registerMeituan();

        // 亡命徒模式 3 职业化（1.13）：亡命凑so / 恋跳·古明地恋两个亡命模式 + 随机启动总命令。
        registerLooseModes();

        // 富士犯（中立，纵火犯的换皮版）：喂红富士 → 激发饱腹感。见 docs/roles/富士犯.md
        registerOilCanApples();

        // 维蕾塔（平民，迷魇之主）：厄运缭绕 / 迷魇水晶 / 沉沦迷魇 / 靡咒失地 / 迷魇缚茧 / 晦夜囚魇。
        // 见 docs/roles/维蕾塔.md
        registerVileta();

        // 远野汉娜（平民，飘浮）：关掉自己的重力贴地平移。见 docs/roles/远野汉娜.md
        registerTonoHanna();

        // 宝生玛格（平民，模仿/欺骗）：伪声、痕迹、虚假物品，由魔力卡节奏。见 docs/roles/宝生玛格.md
        registerHoushouMargo();

        // 二阶堂希罗（平民，死亡回溯）：希罗的手机（上周目情报）+ 既视感警告。见 docs/roles/二阶堂希罗.md
        registerNikaidoHiro();

        // 新职业实装后一周内权重限时 ×3（1.14.0.0 第 4 项）。
        // 挂点与集群闸门共用"建池读取点"（见 mixin.ClusterPoolGateMixin）；日期表在类里。
        com.mozzarella.role.NewRoleBoost.register();

        // 绘画任务（1.14.0.0 第 171 项）：右键方块小镇的画板开绘画界面，16×16 填满即完成。
        registerPaintingQuest();

        // 去除队伍系统（1.14.0.0）：服务器启动时清扫老存档里遗留的 mozz_id_* 队伍——
        // 队伍颜色会影响轮廓（发光）颜色，一直不上线的玩家所属队伍靠登录清理是扫不到的。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED
                .register(com.mozzarella.id.PlayerIdAppearance::purgeLegacyTeams);

        LOGGER.info("Mozzarella Cheese Mod 初始化完成");
    }

    /**
     * 1.13 计划第七节：亡命徒模式 3 职业化。
     *
     * <p>新增两个亡命徒模式（{@code mozzarella:loose_soyokokoda} / {@code mozzarella:loose_koishi}，
     * 与宿主 {@code starrailexpress:loose_ends} 合计三种），各自可经 {@code /tmm:start} 启动
     * （需地图支持与官方验证）；另有总命令 {@code /mzrl:setmode random_loose} 三选一随机启动。</p>
     */
    /**
     * 维蕾塔（vileta）：平民阵营的新职业，颜色 0x7633CD。
     *
     * <p>六套机制（【迷魇之主】/ {@code <厄运缭绕>} /「迷魇水晶」/【沉沦迷魇】/【靡咒失地】/
     * 【迷魇缚茧】/【晦夜囚魇】）全部落在 {@link com.mozzarella.role.vileta.ViletaLogic}；
     * 职业限制（不可被其他职业变换、不获得三种修饰符）在
     * {@link com.mozzarella.role.ViletaRole} 与 {@code HaiqingConversionImmuneMixin}。</p>
     */
    private void registerVileta() {
        // 用户 2026/10/16：维蕾塔还没测试完，默认**不开放使用**（配置项 viletaEnabled，默认 false）。
        // 关着的时候角色压根不注册——随机分配 / 轮选 / 志愿者 / 自定义职业四条路都拿不到她；
        // payload 与「迷魇水晶」物品照旧登记（客户端接收器与资源包是无条件挂的，两边注册表得一致）。
        // 要测试：把配置里的「开放维蕾塔」打开并**重启游戏**。
        if (!MozzarellaConfig.get().viletaEnabled) {
            com.mozzarella.role.vileta.ViletaLogic.register(null);
            LOGGER.info("Vileta role is DISABLED (viletaEnabled=false, 默认值)：测试完成后把这一项打开再重启即可开放");
            return;
        }
        SRERole vileta = TMMRoles.registerRole(new com.mozzarella.role.ViletaRole());
        com.mozzarella.role.vileta.ViletaLogic.register(vileta);
        LOGGER.info("Vileta role registered (vileta)");
    }

    private void registerLooseModes() {
        // Bug 修复 138：亡命凑so 无限体力（照命运少女 Integer.MAX_VALUE 跳体力限制）
        int sprint = Integer.MAX_VALUE;
        com.mozzarella.role.LooseSoyokokodaGameMode.role = TMMRoles.registerRole(
                new com.mozzarella.role.LooseSoyokokodaRole(sprint));
        // 主动技能【隐匿行踪】与凑so同款（技能名/HUD 复用凑so的 lang 键），
        // 亡命模式下的行为差异（不被直觉透视 Bug 172、射击后急行窗口 Bug 187）
        // 在技能类里按角色分流。
        com.mozzarella.role.BadSoyokokodaSkill.register(com.mozzarella.role.LooseSoyokokodaGameMode.role);
        // Bug 172：亡命凑so【隐匿行踪】的"不被直觉透视"状态广播（S2C，全场收）。
        // 直觉高亮跑在观察者客户端上，状态不广播过去免疫就不生效。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.InstinctImmunityPayload.TYPE,
                com.mozzarella.network.InstinctImmunityPayload.CODEC);
        // Bug 187：亡命凑so 射击后的【隐匿行踪·急行】窗口（S2C，只发本人）——
        // 只影响本人技能栏名字换键（客户端 mixin），无需广播全场。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.LooseHasteWindowPayload.TYPE,
                com.mozzarella.network.LooseHasteWindowPayload.CODEC);
        // 第 134 项：凑so【隐匿行踪·代偿】是否就绪（S2C，只发本人）——同样只影响技能栏名字换键。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.SoyokokodaCompensationPayload.TYPE,
                com.mozzarella.network.SoyokokodaCompensationPayload.CODEC);
        // 第 136 项：【接单机】窗口的内容（S2C，只发外卖员本人）
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.MeituanOrderBoardPayload.TYPE,
                com.mozzarella.network.MeituanOrderBoardPayload.CODEC);
        com.mozzarella.role.LooseKoishiGameMode.role = TMMRoles.registerRole(
                new com.mozzarella.role.LooseKoishiRole());
        com.mozzarella.role.LooseSoyokokodaGameMode.instance = (com.mozzarella.role.LooseSoyokokodaGameMode)
                io.wifi.starrailexpress.api.SREGameModes.registerGameMode(
                        new com.mozzarella.role.LooseSoyokokodaGameMode());
        com.mozzarella.role.LooseKoishiGameMode.instance = (com.mozzarella.role.LooseKoishiGameMode)
                io.wifi.starrailexpress.api.SREGameModes.registerGameMode(
                        new com.mozzarella.role.LooseKoishiGameMode());
        // 1.13.0.2：安全时间内亡命凑so/恋跳恋保持速度 III（便于开局分散），其余时间不干预
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.LooseSafeTimeSpeed::serverTick);
        // 1.13.0.5：亡命模式开局回收通用发放的钥匙/信件（原版亡命模式靠清背包阻止，见 LooseKeyLetterGuard）
        com.mozzarella.role.LooseKeyLetterGuard.register();
    }

    /**
     * soyokokoda（警方狙击手）+ 三四（警方·小骑士）两个角色，以及倒吊人（倒立）修饰符
     * （整合自 Whrakv's Extra Roles，效果不变）。GrapplePullComponent 是所有玩家通用组件，
     * 通过 fabric.mod.json 的 cardinal-components entrypoint 注册，不走 addRoleComponents。
     */
    private void registerWhrakvContent() {
        int sprint = GameConstants.getInTicks(0, 10); // 冲刺时间和平民一样

        // soyokokoda：警方阵营狙击手（举狙致盲/黑暗/缓慢，花钱换 5 秒免疫）
        SRERole soyokokoda = TMMRoles.registerRole(
                new SoyokokodaRole(
                        ResourceLocation.fromNamespaceAndPath(MOD_ID, "soyokokoda"),
                        new Color(74, 74, 74).getRGB(),
                        SRERole.MoodType.REAL,
                        sprint)
                        .setComponentKey(SoyokokodaPlayerComponent.KEY)
                        .setVigilanteTeam(true)
                        .setCanSeeCoin(true)
                        .setCanPickUpRevolver(false))
                .setDefaultMax(1);
        SoyokokodaRoleLogic.register(soyokokoda);
        TMMRoles.addRoleComponents(SoyokokodaPlayerComponent.KEY);

        // 三四（小骑士）：警方阵营，钩锁 + 大剑，被动第六感（一局一次免死+击退+转身）
        SRERole sansiRole = TMMRoles.registerRole(
                new SansiRole(
                        SansiRole.ID,
                        new Color(34, 68, 255).getRGB(),
                        SRERole.MoodType.REAL,
                        sprint)
                        .setComponentKey(SansiPlayerComponent.KEY)
                        .setVigilanteTeam(true)
                        .setCanSeeCoin(true)
                        .setCanPickUpRevolver(false))
                .setDefaultMax(1);
        TMMRoles.addRoleComponents(SansiPlayerComponent.KEY);
        // 黑月大剑：商店替换大剑 + 技能【附着黑夜气息】+ 剑气 + 「不得其名」彩蛋
        com.mozzarella.particle.ModParticles.init();
        com.mozzarella.role.DarkMoon.register(sansiRole);
        // Bug 修复 31：第六感返还冷却的延迟队列（宿主加完冷却后再返）
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.SansiRole::tickReturns);
    }

    /**
     * 集群（cluster）——杀手团队职业。
     *
     * <p>1.6.27.0 曾改成"跟随宿主原生分配 + 与所有杀手双向互斥"，但实测证明那条路做不到
     * "集群出现时所有杀手都是集群"（互斥是"剔除 + 深度受限补抽"，补抽会把普通杀手塞回来，
     * 把 {@code maxSpawn} 调到 128 也一样）。1.14.0.0-alpha.6 起恢复<b>自定义闸门</b>：
     * 每局在池子建成之前按"自身概率 × 池内权重占比"掷骰，通过就把集群权重拉到极大、占满全部杀手名额，
     * 不通过就把它的 {@code ROLE_MAX} 压成 0，分发结束后立刻恢复配置值。
     * 实现在 {@link com.mozzarella.role.ClusterSpawnControl}，机制详见 {@code docs/roles/集群.md}。</p>
     */
    private void registerCluster() {
        // 无限体力（提交表填 0 = 无限；宿主里 0 反而是不能疾跑，MAX_VALUE 才跳过体力限制）
        SRERole cluster = TMMRoles.registerRole(new ClusterRole(Integer.MAX_VALUE));
        ClusterSkill.register(cluster);
        new com.mozzarella.role.ClusterRoster(cluster).register();
        // 本局是否出现集群：自定义闸门（掷骰 + 临时改写权重/ROLE_MAX，分发后恢复）
        com.mozzarella.role.ClusterSpawnControl.register(cluster);

        // 与所有杀手双向互斥：保留作为兜底。闸门本身已经能保证"杀手名额全是集群"，
        // 而集群的互斥对象里不含它自己（下面的循环跳过了 role == cluster），所以正常情况这条永不触发；
        // 一旦极小概率漏进一个普通杀手，互斥会把它剔掉并从池里补抽（补回来仍是权重极大的集群）。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            int linked = 0;
            for (SRERole role : TMMRoles.ROLES.values()) {
                if (role == null || role == cluster || !role.isKiller()) {
                    continue;
                }
                cluster.addTwoWayOpposingRole(role);
                linked++;
            }
            LOGGER.info("Cluster: linked mutual exclusion with {} killer role(s)", linked);
        });
    }

    /**
     * 夏目安安（natsume_anan）：平民，骨架对齐作家（平民 + 卖可写书的专属商店 + 可看金币），
     * 但用 {@link io.wifi.starrailexpress.api.NormalRole} 走正常概率（非彩蛋），体力=普通平民 60%。
     * 专属【洗脑】技能在后续阶段接入。
     */
    private void registerNatsume() {
        // 体力 = 普通平民疾跑时长的 60%（CIVILIAN 基准 200 tick / 10s → 120 tick / 6s）。
        int sprint = Math.max(1, (int) Math.round(TMMRoles.CIVILIAN_MAX_SPRINT_TICKS * 0.6));
        SRERole natsume = TMMRoles.registerRole(new com.mozzarella.role.NatsumeRole(sprint));
        // 专属【洗脑】三态技能（使用物品/切换物品/瞄准 + Shift 切换作用）。
        com.mozzarella.role.NatsumeBrainwash.register(natsume);
        // 【魔法失控】状态机每 tick 推进（音频/清理智/随机切栏用物品/换肤/恢复）。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.NatsumeMagicOutOfControl::serverTick);
        // 小脑归因的待死队列（失控跑完才倒下）每 tick 推进。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.NatsumeMindControl::serverTick);
        // 开局清掉上一局残留的操控标记、待死队列与失控状态（都按 gametime 判定，跨局可能误命中）。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(w -> {
            com.mozzarella.role.NatsumeMindControl.reset();
            com.mozzarella.role.NatsumeMagicOutOfControl.reset();
        });
    }

    /**
     * 泽渡可可（coco）：中立阵营实况博主，独立胜利条件走宿主
     * {@link io.wifi.starrailexpress.api.CustomWinnerRole}。见 {@link com.mozzarella.role.CocoRole}。
     */
    private void registerCoco() {
        SRERole coco = TMMRoles.registerRole(new com.mozzarella.role.CocoRole());
        // 主动技能【直播】（技能键）与【千里眼·凝视】（Shift+技能键）。
        com.mozzarella.role.CocoLivestream.register(coco);
        // 嘴臭 / 捉迷藏创伤综合征 / 魔女化倒计时与碎盾恢复 / 被动收入。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.CocoLogic::serverTick);
        // 魔女爪（左键击退 + 三下致死）。
        com.mozzarella.role.CocoClawHandler.register();
        // 魔女化时徒手右键门 = 撬棍效果。
        com.mozzarella.role.CocoWitchDoor.register();
        // 魔女化期间她自己倒下 → 时间回溯，全场拨回魔女化之前。
        com.mozzarella.role.CocoRewind.register();
        // 开局重置跨局状态（含清掉上一局遗留的直播设备）。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(w -> {
            com.mozzarella.role.CocoLogic.onGameStart(w);
            com.mozzarella.role.CocoLivestream.reset();
        });
        // 初始金币在角色真正分配时发（轮抽模式下 OnGameStarted 早于分配，见 CocoLogic#onRoleAssigned）。
        org.agmas.harpymodloader.events.ModdedRoleAssigned.EVENT
                .register(com.mozzarella.role.CocoLogic::onRoleAssigned);
    }

    /**
     * 噬影者（role id 仍是 tainted_judas，2026/11 改名）：杀手阵营，
     * 核心是【暗仪刺刀】的遁影形态。
     * 见 {@link com.mozzarella.role.JudasRole} 与 {@link com.mozzarella.role.JudasShadow}。
     */
    private void registerJudas() {
        SRERole judas = TMMRoles.registerRole(new com.mozzarella.role.JudasRole());
        // 【遁影】技能键开关（1.13 新增入口，右键蓄力保留）：手持刺刀按技能键进/出遁影。
        com.mozzarella.role.JudasShadowSkill.register(judas);
        // 遁影期间的接触判定、禁锢、噬影 debuff 计时。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.JudasShadow::serverTick);
        // 2.4.0：被禁锢者不能说话 / 不能使用物品（宿主效果 + Fabric 事件双管）。
        com.mozzarella.role.JudasCaptiveLock.register();
        // 暗仪刺刀左键击退。
        com.mozzarella.role.JudasBayonetKnockback.register();
        // 遁影状态广播（隐形判定跑在别人客户端上，原版效果不会同步过去）。
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.JudasShadowStatePayload.TYPE,
                com.mozzarella.network.JudasShadowStatePayload.CODEC);
        // 噬影层数（发给噬影者本人做直觉预警，也发给被噬影者本人算体力上限）。
        net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.JudasMarkSyncPayload.TYPE,
                com.mozzarella.network.JudasMarkSyncPayload.CODEC);
        // 被标记者被别的杀手做掉 → 噬影者分赃（判定见 JudasShadow#onPlayerDeath）。
        io.wifi.starrailexpress.event.OnPlayerDeathWithKiller.EVENT
                .register(com.mozzarella.role.JudasShadow::onPlayerDeath);
        io.wifi.starrailexpress.event.OnGameStarted.EVENT
                .register(com.mozzarella.role.JudasShadow::reset);
        // 2.4.0：对局结束后也把噬影留下的缓慢摘干净（结算界面里还看得到人）。
        io.wifi.starrailexpress.event.OnGameEnd.EVENT
                .register((level, cca) -> com.mozzarella.role.JudasMarkDebuff.clearAll(level));
    }

    /**
     * 伪造家（faker）：杀手阵营。两段式【伪造】技能放出顶着别人皮肤的假玩家，
     * 外加伪造枪 / 伪造食物 / 欺诈三件赝品。见 {@link com.mozzarella.role.FakerRole}。
     */
    private void registerFaker() {
        SRERole faker = TMMRoles.registerRole(new com.mozzarella.role.FakerRole());
        fakerRole = faker;
        // 【伪造】（技能键，两段式）与【切换伪装】（Shift+技能键）。
        com.mozzarella.role.FakerSkills.register(faker);

        // 伪造枪可被丢弃（默认武器不可丢），但只有伪造家捡得起（见 FakeGunPickupMixin）。
        DropRules.canDropItem.add(BuiltInRegistries.ITEM.getKey(ModItems.FAKE_GUN).toString());
        // 伪造枪不能真开枪，双保险：用它"射击"不产生任何掉落。
        AllowShootRevolverDrop.EVENT.register((shooter, target) -> {
            if (shooter.getMainHandItem().is(ModItems.FAKE_GUN)) {
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });

        // 标记粒子（只发给伪造家自己）与两套伪装的到期检查。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            com.mozzarella.role.FakerDummyManager.serverTick(server);
            com.mozzarella.role.FakerDisguise.serverTick(server);
        });

        // 三条只改渲染的状态都要广播：手持物与皮肤都是在“观察者”的客户端上取的。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerStarePayload.TYPE,
                com.mozzarella.network.FakerStarePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerGunDisguisePayload.TYPE,
                com.mozzarella.network.FakerGunDisguisePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerSkinSwapPayload.TYPE,
                com.mozzarella.network.FakerSkinSwapPayload.CODEC);

        // 假人顶谁的脸：事先在背包界面里挑（客户端提议 → 服务端回执）。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerSkinStatePayload.TYPE,
                com.mozzarella.network.FakerSkinStatePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.FakerSkinSelectPayload.TYPE,
                com.mozzarella.network.FakerSkinSelectPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.FakerSkinSelectPayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> com.mozzarella.role.FakerDummyManager.onSkinPreference(
                                context.player(), payload.target())));

        // 客户端认出"这一下打在假人身上"时会自己报一条：宿主每把武器的攻击包都不一样，
        // 与其一把一条 mixin 去钩，不如统一在这里收（见 FakerDummyHitPayload 的类注释）。
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.FakerDummyHitPayload.TYPE,
                com.mozzarella.network.FakerDummyHitPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.FakerDummyHitPayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> com.mozzarella.role.FakerDummyManager.onReportedHit(
                                context.player(), payload.dummyId())));

        // 伪造家一死，他的假人和身上的伪装一起收摊（裁定 7 / 11）。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.FakerDisguise.clear(sp.getServer(), sp.getUUID());
                com.mozzarella.role.FakerDummyManager.clearPending(sp.getUUID());
                var dummy = com.mozzarella.role.FakerDummyManager.findDummy(sp);
                if (dummy != null) {
                    dummy.disappear();
                }
            }
        });

        // Bug 修复 87：免费【伪造枪】/【伪造食物】次数广播给伪造家本人（右下角 HUD 常驻显示）。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerFreeChargesPayload.TYPE,
                com.mozzarella.network.FakerFreeChargesPayload.CODEC);

        // Bug 修复 143：假人在场 → 本人技能名改显「暂无法使用」（假人生成 / 消失各发一次）。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FakerDummyActivePayload.TYPE,
                com.mozzarella.network.FakerDummyActivePayload.CODEC);

        // 开局 / 结算：清掉上一局残留的标记、假人与伪装；伪造家次数归零并同步宿主价格快照表
        // （Bug 141：reset 带 server，把上一局免费 0 元的快照刷回原价，避免下局显示错价）。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(w -> {
            com.mozzarella.role.FakerDummyManager.reset(w);
            com.mozzarella.role.FakerDisguise.reset(w.getServer());
            com.mozzarella.role.FakerKillState.reset(w.getServer());
        });
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) -> {
            com.mozzarella.role.FakerDummyManager.clearAllDummies(serverLevel);
            com.mozzarella.role.FakerDisguise.reset(serverLevel.getServer());
            com.mozzarella.role.FakerKillState.reset(serverLevel.getServer());
        });

        // 1.13（伪造家调整 1）：伪造家击杀其他玩家 → 商店里【伪造枪】免费 1 次（Bug 修复 44：次数制）。
        io.wifi.starrailexpress.event.OnPlayerDeathWithKiller.EVENT
                .register((victim, killer, deathReason) -> {
                    if (killer instanceof net.minecraft.server.level.ServerPlayer kp
                            && com.mozzarella.role.FakerRole.isFaker(kp)) {
                        com.mozzarella.role.FakerKillState.onKillerKill(
                                kp.serverLevel().getServer(), kp.getUUID());
                    }
                });
    }

    /**
     * 雾影（fog_shadow）：中立阵营。开局即隐去本相（不可见、无碰撞），只有"刚做完任务"的那几秒能显形，
     * 靠被人注视攒恐惧值独立获胜。见 {@link com.mozzarella.role.FogShadowRole}。
     */
    private void registerFogShadow() {
        SRERole fogShadow = TMMRoles.registerRole(new com.mozzarella.role.FogShadowRole());
        // 主动技能【显形】（技能键）。
        com.mozzarella.role.FogShadowSkill.register(fogShadow);

        // 形态广播：隐形判定与刀枪射线都跑在观察者自己的客户端上，状态必须自己发过去。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FogShadowStatePayload.TYPE,
                com.mozzarella.network.FogShadowStatePayload.CODEC);
        // 显形时的强制转头。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FogShadowStarePayload.TYPE,
                com.mozzarella.network.FogShadowStarePayload.CODEC);

        // 状态机 / 注视扫描 / 恐惧累加 / 胜利判定。
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.FogShadowLogic::serverTick);

        // 开局按人数算出获胜线、清掉上一局残留，并让本相当场显现（含安全时间内）。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT
                .register(com.mozzarella.role.FogShadowLogic::onGameStart);

        // 隐匿时没有碰撞体积。挂着的原版隐身效果其实已经命中宿主自带的两条规则了，
        // 这里再按角色状态补一条，免得哪次效果被别的机制摘掉就露馅。
        io.wifi.starrailexpress.rules.CollisionRules.cantCollide
                .add(com.mozzarella.role.FogShadowLogic::isHidden);
        io.wifi.starrailexpress.rules.CollisionRules.cantPushableBy
                .add(entity -> entity instanceof net.minecraft.world.entity.player.Player p
                        && com.mozzarella.role.FogShadowLogic.isHidden(p));

        // 结算：把隐形广播撤干净，别留到下一局。
        io.wifi.starrailexpress.event.OnGameEnd.EVENT
                .register((serverLevel, gameCCA) -> com.mozzarella.role.FogShadowLogic
                        .clearAll(serverLevel.getServer()));

        // 免疫玩家伤害；显形中挨打则改走"打断 + 补偿"支线（裁定 1 / 12）。
        // 只注册"有击杀者"这一支：掉出列车 / 毒 / AFK 那类没有击杀者的死法走另一个事件，
        // 不注册就天然照常生效。
        io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller.EVENT
                .register(com.mozzarella.role.FogShadowLogic::allowDeath);
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.FogShadowLogic.onDeath(sp);
            }
        });
    }

    /**
     * 凑so（bad_soyokokoda）：杀手阵营的狙击手。只有一把狙击枪 + 三种马格南，
     * 每开一枪都全图有声、自身高亮。见 {@link com.mozzarella.role.BadSoyokokodaRole}。
     */
    private void registerBadSoyokokoda() {
        int sprint = GameConstants.getInTicks(0,
                Math.max(1, com.mozzarella.config.MozzarellaConfig.get().badSoyokokodaSprintSeconds));
        SRERole badSoyokokoda = TMMRoles.registerRole(
                new com.mozzarella.role.BadSoyokokodaRole(sprint));
        com.mozzarella.role.BadSoyokokodaSkill.register(badSoyokokoda);

        io.wifi.starrailexpress.event.OnPlayerDeathWithKiller.FINAL_EVENT
                .register(com.mozzarella.role.BadSoyokokodaLogic::onConfirmedKill);

        // 高亮记账是纯内存的，开局与结算各清一次，别把上一局的状态带过来。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                serverLevel -> com.mozzarella.role.BadSoyokokodaLogic.clearAll(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register(
                (serverLevel, gameCCA) -> com.mozzarella.role.BadSoyokokodaLogic
                        .clearAll(serverLevel.getServer()));
    }

    /** 注册好的雾影·改与雾影残像，{@code RoleUtils.changeRole} 要用。 */
    private static SRERole fogShadow2Role;
    private static SRERole afterimageRole;

    private static SRERole fakerRole;

    /** 伪造家。客户端注册背包界面扩展要用（{@code FakerRoleScreenExtension}）。 */
    public static SRERole fakerRole() {
        return fakerRole;
    }

    private static SRERole fannyRole;

    /** 古怪神探。客户端注册背包界面扩展要用（{@code FannyRoleScreenExtension}）。 */
    public static SRERole fannyRole() {
        return fannyRole;
    }

    private static SRERole haiqingRole;

    /** 命运少女。客户端注册背包界面扩展要用（{@code HaiqingTransferScreenExtension}）。 */
    public static SRERole haiqingRole() {
        return haiqingRole;
    }

    public static SRERole fogShadow2Role() {
        return fogShadow2Role;
    }

    public static SRERole afterimageRole() {
        return afterimageRole;
    }

    /**
     * 雾影·改（fog_shadow_v2）与雾影残像（fog_shadow_afterimage）：投稿「雾影（修改方案A+B）」。
     * 与旧雾影（fog_shadow）<b>并存</b>，按用户裁定做成两个独立职业，便于对照着玩。
     * 见 {@link com.mozzarella.role.FogShadow2Role}。
     */
    private void registerFogShadow2() {
        fogShadow2Role = TMMRoles.registerRole(new com.mozzarella.role.FogShadow2Role());
        afterimageRole = TMMRoles.registerRole(new com.mozzarella.role.FogShadowAfterimageRole());
        // 残像只能由【蔓延】变出来，永远不进随机分配池。
        // 注册时设一次，SERVER_STARTED 再强制一次：宿主的职业配置（数量上限）在服务端启动时才加载，
        // 可能把注册时设的 0 覆盖回去（Bug 84：残像仍会被分配）。
        org.agmas.harpymodloader.Harpymodloader.setRoleMaximum(
                com.mozzarella.role.FogShadowAfterimageRole.ID, 0);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server ->
                org.agmas.harpymodloader.Harpymodloader.setRoleMaximum(
                        com.mozzarella.role.FogShadowAfterimageRole.ID, 0));

        com.mozzarella.role.FogShadow2Skills.register(fogShadow2Role);

        // 外观账本（谁在对谁显本相 / 谁是残像 / 谁顶着谁的皮）必须广播：
        // 隐形与换皮都跑在观察者自己的客户端上。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FogShadow2StatePayload.TYPE,
                com.mozzarella.network.FogShadow2StatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FogShadow2StarePayload.TYPE,
                com.mozzarella.network.FogShadow2StarePayload.CODEC);
        // Bug 修复 146：雾影·改 本人右下角 HUD（恐惧累计 / 蔓延次数）数据推送
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.FogShadow2HudPayload.TYPE,
                com.mozzarella.network.FogShadow2HudPayload.CODEC);

        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.FogShadow2Logic::serverTick);

        io.wifi.starrailexpress.event.OnGameStarted.EVENT
                .register(com.mozzarella.role.FogShadow2Logic::onGameStart);
        // clearAll 里已经"先清账本再广播"，这儿不能再补一次 clear——那样清的是广播之后的账本，
        // 客户端还是停在旧的一份（结算画面里雾影顶着别人的皮就是这么来的）。
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) ->
                com.mozzarella.role.FogShadow2Logic.clearAll(serverLevel.getServer()));

        // 残像右键雾影的尸体 = 接班。残像没有技能栏，只能走实体交互。
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT
                .register(com.mozzarella.role.FogShadow2Logic::onUseBody);

        // 【散形】：显形期间护盾被击破 → 中止显形、隐身遁走、顶上伤害源的皮。
        io.wifi.starrailexpress.event.OnShieldBroken.EVENT
                .register(com.mozzarella.role.FogShadow2Logic::onShieldBroken);

        // 「受困于这片区域」：跳车不死，只送回出生房间。
        io.wifi.starrailexpress.event.AllowPlayerDeath.EVENT
                .register(com.mozzarella.role.FogShadow2Logic::allowDeath);
    }

    /**
     * 阵营业语音频道（第 137 项后半 + 第 140 项）：雾影阵营与集群各一条 SVC 分组，
     * 组内无视距离。每秒同步一次成员（存活者进、死者 / 退场者出），
     * 开局 / 结算整段清空。没有装 SVC 时 {@code VoiceChannels} 自己会静默跳过。
     */
    private void registerVoiceChannels() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0) {
                com.mozzarella.voice.VoiceChannels.tick(server);
            }
        });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                serverLevel -> com.mozzarella.voice.VoiceChannels.clearAll(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register(
                (serverLevel, gameCCA) -> com.mozzarella.voice.VoiceChannels.clearAll(serverLevel.getServer()));
    }

    /**
     * 绝境信徒的主动发放（第 170 项）：好人方人数够、剩余时间不多、杀手只剩最后一人时，
     * 给那位杀手发一个【绝境信徒】修饰符（效果沿用宿主那一套）。
     *
     * <p>第 228 项（用户 10/1）：除每秒轮询外，另挂玩家死亡后的立即判定——杀手常在同一秒成批死亡，
     * 轮询几乎抓不到"只剩最后一人"的那一刻。</p>
     */
    private void registerDesperateFaithGrant() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.DesperateFaithGrant::serverTick);
        // 第 265 项顺带发现（用户 10/2）：宿主那条死亡路（GameMode#killPlayer）**不杀实体**，
        // 只把受害者切成旁观者 + 发宿主自己的两个死亡事件，所以 Fabric 的 AFTER_DEATH
        // 在正常对局里一次都不会触发——"死亡后立刻结算"这条一直没生效（靠每秒轮询兜着）。
        // 现在同时挂宿主的 OnPlayerDeath；AFTER_DEATH 保留作兜底（调试指令那类不走宿主流程的死亡）。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.DesperateFaithGrant.onHostDeath(sp);
            }
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH
                .register(com.mozzarella.role.DesperateFaithGrant::afterPlayerDeath);
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                serverLevel -> com.mozzarella.role.DesperateFaithGrant.reset(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register(
                (serverLevel, gameCCA) -> com.mozzarella.role.DesperateFaithGrant.reset(serverLevel.getServer()));
    }

    /**
     * 佐伯米莉亚（saeki_miria）：平民，唯一的技能是与人互换职业 / 修饰符 / 皮肤 / 位置。
     * 见 {@link com.mozzarella.role.SaekiMiriaRole}。
     */
    private void registerSaekiMiria() {
        SRERole miria = TMMRoles.registerRole(new com.mozzarella.role.SaekiMiriaRole());
        com.mozzarella.role.SaekiMiriaSkill.register(miria);

        // 换皮判定跑在观察者自己的客户端上，所以"谁顶着谁的脸"必须整份广播。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.SaekiMiriaSkinPayload.TYPE,
                com.mozzarella.network.SaekiMiriaSkinPayload.CODEC);
        // Bug 修复 143：互换进行中发起方技能被锁 → 技能名改显「暂无法使用」（成立 / 收尾各发一次）。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.SaekiMiriaLockPayload.TYPE,
                com.mozzarella.network.SaekiMiriaLockPayload.CODEC);

        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.SaekiMiriaSwap::serverTick);

        // 互换期间死了人 → 不再换回，活着的那位永久顶着现在这副身份。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.SaekiMiriaSwap.onPlayerDeath(sp);
            }
        });

        // 【互换·未完成的心愿】（第 132/133 项）：本局累计死亡人数（被复活过的人再死也算），
        // 以及"身份屏蔽"闸门的每刻刷新——米莉亚在场且没用过心愿时，旁观者看不到存活玩家身份。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.SaekiMiriaWish.onDeath(sp);
            }
        });
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.SaekiMiriaWish::serverTick);

        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                serverLevel -> com.mozzarella.role.SaekiMiriaSwap.clearAll(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                serverLevel -> com.mozzarella.role.SaekiMiriaWish.reset(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) ->
                com.mozzarella.role.SaekiMiriaSwap.clearAll(serverLevel.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) ->
                com.mozzarella.role.SaekiMiriaWish.reset(serverLevel.getServer()));
    }

    /**
     * 远野汉娜（tono_hanna）：平民阵营，主动技能【飘浮】——关掉自己的重力贴地平移，
     * 体力按手上的扫帚加速消耗，飘浮期间对所有直觉隐形；持魔法扫帚可再把身边一名玩家一起抬起来。
     * 商店卖【扫帚】100 与【为扫帚附魔】250（价格可配）。见 {@code docs/roles/远野汉娜.md}。
     */
    private void registerTonoHanna() {
        // 第 78 项：体力时长不再是配置项，直接用普通平民的标准值（10 秒）
        int stamina = TMMRoles.CIVILIAN_MAX_SPRINT_TICKS;
        SRERole hanna = TMMRoles.registerRole(new com.mozzarella.role.TonoHannaRole(stamina));
        com.mozzarella.role.TonoHannaFloat.register(hanna);

        // 第 65/77 项：汉娜的商店内容跟着背包走，买完（延迟几刻）让本人客户端重建一次商品格子
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.TonoHannaShopRefreshPayload.TYPE,
                com.mozzarella.network.TonoHannaShopRefreshPayload.CODEC);

        // 每刻：兜底高度、扣体力、续直觉免疫、连带抬人（并顺手清理掉线/死亡的状态）
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.TonoHannaFloat::serverTick);
        // 每刻：把到期的"商店刷新"包发出去（第 77 项：延迟到背包同步之后）
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK
                .register(com.mozzarella.role.TonoHannaRole::tickShopRefresh);

        // 死亡 → 立刻收工（尸体重力要还回去，否则复活后还飘着）
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof net.minecraft.server.level.ServerPlayer sp) {
                com.mozzarella.role.TonoHannaFloat.onPlayerDeath(sp);
            }
        });

        // 开局 / 结算：全场清干净
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> {
            com.mozzarella.role.TonoHannaFloat.reset(level.getServer());
            com.mozzarella.role.TonoHannaRole.clearShopRefreshQueue();
        });
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, gameCCA) -> {
            com.mozzarella.role.TonoHannaFloat.reset(level.getServer());
            com.mozzarella.role.TonoHannaRole.clearShopRefreshQueue();
        });
    }

    /**
     * 富士犯（oil_can_apples）：中立阵营，玩法与宿主<b>纵火犯</b>（{@code stupid_express:arsonist}）
     * 完全一致——物品本体就是汽油桶与打火机，只是材质换成苹果与古典鸡尾酒、名字换成红富士与古典鸡尾酒
     * （纯客户端渲染 + 服务端写名字，见 {@code client.mixin.OilCanApplesItemSkinMixin} 与
     * {@code OilCanApplesLogic#disguised}）。见 {@code docs/roles/富士犯.md}。
     */
    private void registerOilCanApples() {
        io.wifi.starrailexpress.api.SRERole oilCanApples =
                TMMRoles.registerRole(new com.mozzarella.role.OilCanApplesRole());
        com.mozzarella.role.OilCanApplesLogic.register(oilCanApples);

        // 与纵火犯互斥 + 每局清掉延迟处死队列（都放在所有职业注册完之后）
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            com.mozzarella.role.OilCanApplesLogic.linkMutualExclusion(oilCanApples);
            LOGGER.info("Oil-can-apples: linked mutual exclusion with the arsonist");
        });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(
                level -> com.mozzarella.role.OilCanApplesLogic.reset());
    }

    /**
     * 宝生玛格（houshou_margo）：<b>平民阵营</b>。三块内容——【模仿·伪声】（按技能键放一段别人的音效、
     * 切换键换音效）、【模仿·痕迹】（商店买，原地留下一具只有自己看得见、直觉能透视边框的假玩家）、
     * 【欺骗】（商店卖用不了、10 秒后消失的假消防斧/望远镜/存折），中间由【魔力】卡着节奏。
     * 见 {@code HoushouMargoLogic} 与 {@code docs/roles/宝生玛格.md}。
     */
    private void registerHoushouMargo() {
        io.wifi.starrailexpress.api.SRERole margo =
                TMMRoles.registerRole(new com.mozzarella.role.HoushouMargoRole());
        com.mozzarella.role.HoushouMargoLogic.register(margo);
    }

    /**
     * 二阶堂希罗（nikaido_hiro）：<b>平民阵营</b>。开局发一部「希罗的手机」——里面记着
     * <b>上周目</b>所有人的名字、修饰符与住宿房间号（右键点选头像查看）；开局前 4 分钟，
     * 半径 12 格内至多 2 名其他玩家时会触发【死亡回溯·既视感】，5 格内隔着墙还有人则进一步增强。
     * 见 {@link com.mozzarella.role.NikaidoHiroLogic}、{@link com.mozzarella.role.HiroIntel}。
     */
    private void registerNikaidoHiro() {
        // ⚠️ 顺序很重要：所有 payload 类型必须在**挂接收器之前**注册（Fabric 的
        // registerGlobalReceiver 会校验类型已注册，顺序反了会在模组初始化时直接抛异常、服务端起不来）。
        // 2.4.1 的 2.4.2 修复：这里原先是"先 NikaidoHiroLogic.register（内含 C2S 接收器）再注册类型"，正好踩中。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.HiroPhonePayload.TYPE,
                com.mozzarella.network.HiroPhonePayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.HiroSightPayload.TYPE,
                com.mozzarella.network.HiroSightPayload.CODEC);

        io.wifi.starrailexpress.api.SRERole hiro =
                TMMRoles.registerRole(new com.mozzarella.role.NikaidoHiroRole());
        com.mozzarella.role.NikaidoHiroLogic.register(hiro);
    }

    /**
     * 外卖员（meituan）：中立阵营。订单账本在 {@link com.mozzarella.role.MeituanOrders}，
     * 事件接线（免伤/交付/托盘/订单机/胜利）在 {@link com.mozzarella.role.MeituanDelivery}。
     * 见 {@code docs/roles/外卖员.md}。
     */
    private void registerMeituan() {
        TMMRoles.registerRole(new com.mozzarella.role.MeituanRole());
        com.mozzarella.role.MeituanDelivery.register();

        // 订单机报价（S2C）与订单快照（S2C，只发外卖员）
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.OrderMachineEntriesPayload.TYPE,
                com.mozzarella.network.OrderMachineEntriesPayload.CODEC);
        // Bug 修复 119：UI 开着时职业变化的静默刷新（S2C 只刷新不弹窗 + C2S 请求）
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.OrderMachineRefreshPayload.TYPE,
                com.mozzarella.network.OrderMachineRefreshPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.OrderMachineRefreshRequestPayload.TYPE,
                com.mozzarella.network.OrderMachineRefreshRequestPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.OrderMachineRefreshRequestPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    net.minecraft.server.level.ServerPlayer sp = context.player();
                    // Bug 修复 119：客户端只在订单机 UI 正开着且职业变化时发此请求，
                    // 服务端现算报价回推（pushEntriesSilent 走"只刷新不弹窗"那份 payload）。
                    // 非顾客态（外卖员本人/旁观死亡）没有可下单报价，不发。
                    if (sp != null && !sp.isRemoved() && sp.connection != null
                            && !com.mozzarella.role.MeituanRole.isMeituan(sp)
                            && io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(sp)
                            && com.mozzarella.role.MeituanOrders.findMeituan(context.server()) != null) {
                        com.mozzarella.item.OrderMachineItem.pushEntriesSilent(sp);
                    }
                }));
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.MeituanOrdersSyncPayload.TYPE,
                com.mozzarella.network.MeituanOrdersSyncPayload.CODEC);
        PayloadTypeRegistry.playS2C().register( // Bug 修复 153：最佳顾客 HUD 推送
                com.mozzarella.network.MeituanTopCustomerPayload.TYPE,
                com.mozzarella.network.MeituanTopCustomerPayload.CODEC);
        // 下单（C2S）
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.SubmitOrderPayload.TYPE,
                com.mozzarella.network.SubmitOrderPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.SubmitOrderPayload.TYPE,
                (payload, context) -> context.server().execute(() ->
                        com.mozzarella.role.MeituanOrders.placeOrder(context.player(), payload.index())));
        // 需求 5（补接单界面）：待外卖员表态的订单 → 接单界面（S2C 弹窗）+ 界面上的接/拒表态（C2S）。
        // 回包带的是<b>界面显示那笔的顾客 UUID</b>（请求的唯一标识），服务端按标识找出 PENDING 里
        // 对应的请求再处理——不再按"当前最新那笔"认账（给同一外卖员重推旧请求时会接错单）。
        // 这里仍只做"是不是外卖员"的兜底，语义与校验都在 MeituanOrders.acceptPending /
        // rejectPending 里（那里会再查一次请求是否还在、顾客是否还在场）。
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.MeituanOrderRequestPayload.TYPE,
                com.mozzarella.network.MeituanOrderRequestPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.MeituanOrderDecisionPayload.TYPE,
                com.mozzarella.network.MeituanOrderDecisionPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.MeituanOrderDecisionPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    net.minecraft.server.level.ServerPlayer sp = context.player();
                    if (sp == null || sp.isRemoved() || !com.mozzarella.role.MeituanRole.isMeituan(sp)) {
                        return; // 包可能被伪造：非外卖员直接丢弃
                    }
                    // 按顾客 UUID 定位请求：界面显示哪笔就接/拒哪笔（连带校验该请求是否属于他）。
                    com.mozzarella.role.MeituanOrders.PendingRequest p =
                            com.mozzarella.role.MeituanOrders.pendingRequestOf(sp.getUUID(), payload.customer());
                    if (p == null) {
                        // 该请求已失效（被别的途径接了/拒了，或对局结束作废）：忽略这次表态。
                        // 界面不能就这么停着——他还挂着别的请求就把那笔重推上去，一笔都没有才关窗。
                        com.mozzarella.role.MeituanOrders.refreshOrderRequest(sp);
                        return;
                    }
                    if (payload.accept()) {
                        com.mozzarella.role.MeituanOrders.acceptPending(sp, p);
                    } else {
                        com.mozzarella.role.MeituanOrders.rejectPending(sp, p);
                    }
                }));
        // 外卖摩托骑乘输入（Bug 修复 13：客户端采集 → 服务端写入实体）
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.MotorcycleControlPayload.TYPE,
                com.mozzarella.network.MotorcycleControlPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.MotorcycleControlPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    var level = context.player().serverLevel();
                    // Bug 修复 135：校验放宽为 hasPassenger（照 RcCarControlManager#handleInput）。
                    // 旧条件 getControllingPassenger() == player 要求"乘客列表首位=该玩家"，
                    // 骑乘稳态下虽应相等，但 receiver 经 execute 延后执行、反复上下车/断线重连
                    // 造成的状态窗口里可能短暂不等 → 包被静默丢弃，摩托再也不动且无回退。
                    if (level.getEntity(payload.bikeId()) instanceof com.mozzarella.entity.MotorcycleEntity bike
                            && !bike.isRemoved()
                            && bike.hasPassenger(context.player())) {
                        bike.setRiderInput(
                                (payload.bits() & com.mozzarella.network.MotorcycleControlPayload.BIT_FORWARD) != 0,
                                (payload.bits() & com.mozzarella.network.MotorcycleControlPayload.BIT_BACK) != 0,
                                (payload.bits() & com.mozzarella.network.MotorcycleControlPayload.BIT_LEFT) != 0,
                                (payload.bits() & com.mozzarella.network.MotorcycleControlPayload.BIT_RIGHT) != 0);
                    }
                }));
    }

    /** 稀音（scene）：平民摄影师，特质奔跑耐久更低（默认 5 秒可配，注册期读取）。 */
    private void registerScene() {
        int sprint = GameConstants.getInTicks(0,
                Math.max(1, com.mozzarella.config.MozzarellaConfig.get().sceneSprintSeconds));
        SRERole scene = TMMRoles.registerRole(new com.mozzarella.role.SceneRole(sprint));
        com.mozzarella.role.SceneLogic.register(scene);

        // 对局结束：清空场上残留的摄影车 + 清掉遥控会话，避免小车留到下一局/结算画面里。
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) -> {
            com.mozzarella.rccar.RcCarControlManager.clearAll();
            int cleared = 0;
            for (ServerLevel lvl : serverLevel.getServer().getAllLevels()) {
                var cars = lvl.getEntities(com.mozzarella.entity.ModEntities.RC_CAR, car -> true);
                for (var car : cars) {
                    car.discard();
                    cleared++;
                }
            }
            if (cleared > 0) {
                LOGGER.info("Game end: cleared {} rc_car entity(ies)", cleared);
            }
        });
    }

    /**
     * 运动员改造 + 伪装左轮/雪碧/巧乐兹的非角色部分（整合自 Koishi 附属模组，效果不变）：
     * 雪人四项 / 冲刺 / 心跳 / 睡眠提速由各 Athlete*Mixin 承担；这里负责伪装左轮的掉落规则与创造物品栏。
     */
    private void registerAthleteAndItems() {
        // 伪装左轮可被丢弃（默认武器不可丢）。
        DropRules.canDropItem.add(BuiltInRegistries.ITEM.getKey(ModItems.FAKE_REVOLVER).toString());

        // 用伪装左轮"射击"不产生任何掉落（它本就不能开枪，双保险）。
        AllowShootRevolverDrop.EVENT.register((shooter, target) -> {
            if (shooter.getMainHandItem().is(ModItems.FAKE_REVOLVER)) {
                return TrueFalseResult.FALSE;
            }
            return TrueFalseResult.PASS;
        });

        // 创造模式物品栏（便于测试；正常获取走各自商店）。
        // 第 230 项（用户 10/1）：
        //   · 分类显示名统一为专名 Mozzarella（中英 lang 都改成 Mozzarella）；
        //   · 图标从【伪装左轮手枪】换成原版烤马铃薯；
        //   · 本模组新增的<b>全部</b>物品都收进这一个分类，并按"职业特色 → 机制/通用 → 装饰"排序；
        //     电梯间/绑定工具/禁止镶板原先挂在原版【管理员用品】，已按"只在 Mozzarella 分类里"
        //     的要求从那边摘掉（见 ModBlocks）；宿主物品一件都不搬进来。
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB,
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "main"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.mozzarella.main"))
                        .icon(() -> new ItemStack(Items.BAKED_POTATO))
                        .displayItems((params, output) -> {
                            // ========== ① 职业特色物品：按职业分组，平民 → 中立 → 杀手 ==========

                            // —— 平民阵营 ——
                            // 远野汉娜
                            output.accept(ModItems.BROOM);
                            output.accept(ModItems.MAGIC_BROOM);
                            // 稀音（“镜头”小车一套）
                            output.accept(ModItems.RC_CAR);
                            output.accept(ModItems.RC_REMOTE);
                            // 三四（小骑士）
                            output.accept(ModItems.GRAPPLE_HOOK);
                            output.accept(ModItems.GREATSWORD);
                            output.accept(ModItems.DARK_MOON_GREATSWORD);
                            // 二阶堂希罗
                            output.accept(ModItems.HIRO_PHONE);
                            // 运动员（雪碧 / 巧乐兹是它的商店货，兼"喝点东西 / 吃点东西"任务）
                            output.accept(ModItems.SPRITE);
                            output.accept(ModItems.QIAOLEZI);

                            // —— 中立阵营 ——
                            // 泽渡可可
                            output.accept(ModItems.COCO_PHOTO);
                            // 外卖员
                            output.accept(ModItems.ORDER_MACHINE);
                            output.accept(ModItems.ORDER_ACCEPTOR);
                            output.accept(ModItems.MOTORCYCLE);
                            output.accept(ModItems.MEITUAN_GOODS);

                            // —— 杀手阵营 ——
                            // 波奇（大地之鞭）
                            output.accept(ModItems.EARTH_WHIP);
                            // 命运少女
                            output.accept(ModItems.FATE_GUIDANCE);
                            output.accept(ModItems.FATE_GUIDANCE_INVITE);
                            // 堕化犹大
                            output.accept(ModItems.SHADOW_BAYONET);
                            output.accept(ModItems.BIRTHRIGHT);
                            // 伪造家
                            output.accept(ModItems.FAKE_GUN);
                            output.accept(ModItems.FAKE_FOOD);
                            output.accept(ModItems.DECEPTION);
                            // 仇杀客（宿主职业；我们的伪装左轮插在它的商店里）
                            output.accept(ModItems.FAKE_REVOLVER);
                            // 凑so / 亡命凑so 的高级马格南（第 271 项新增爆破马格南）
                            output.accept(ModItems.SILENCED_MAGNUM);
                            output.accept(ModItems.PIERCING_MAGNUM);
                            output.accept(ModItems.PENETRATING_MAGNUM);
                            output.accept(ModItems.EXPLOSIVE_MAGNUM);
                            output.accept(ModItems.DESPERADO_MAGNUM);
                            // 里恩（神谕终端七形态）
                            output.accept(com.mozzarella.item.RienWeaponItem.STAFF);
                            for (com.mozzarella.item.RienWeaponItem form
                                    : com.mozzarella.item.RienWeaponItem.FORMS) {
                                output.accept(form);
                            }

                            // ========== ② 机制 / 通用道具 ==========

                            // 商店图标（买下即生效、真品永不进背包）
                            output.accept(ModItems.NOWHERE_TO_RUN);
                            output.accept(ModItems.TRAUMA_EXCITE);
                            output.accept(ModItems.TRACE_MARKER);
                            output.accept(com.mozzarella.item.RienFuriosoItem.INSTANCE);
                            // 任务食物：汉堡是古怪神探【天降之物】发的普通食物，无附加效果
                            output.accept(ModItems.HAMBURGER);
                            // 地图作者工具（原挂原版【管理员用品】，第 230 项起只在这里出现）
                            output.accept(com.mozzarella.block.ModBlocks.ELEVATOR_ITEM);
                            output.accept(com.mozzarella.block.ModBlocks.ELEVATOR_BINDING_TOOL);
                            output.accept(com.mozzarella.block.ModBlocks.FORBIDDEN_PANEL_ITEM);

                            // ========== ③ 装饰 / 杂项 ==========
                            // 本模组目前没有纯装饰物品，此段留空。
                        })
                        .build());
    }

    private void registerKoishi() {
        TMMRoles.registerRole(new KoishiRole());
        // Bug 修复 76：去除"每局至多 1 位"与"其它职业无法变为古明地恋"的限制
        //（不再 setRoleMaximum(1)；KoishiRole 构造里的 occupiedRoleCount(1) 一并移除，
        //  暴露表已按玩家维度存储，多恋恋互不串台）。

        // 暴露同步包（S2C）：同时发给古明地恋本人（红光）与被暴露的观察者（可视）
        PayloadTypeRegistry.playS2C().register(ExposureSyncPayload.TYPE, ExposureSyncPayload.CODEC);

        // 开局：给古明地恋的刀施加初始冷却（默认 = 安全时间 ×2）。必须挂在 OnGameStarted，
        // 因为宿主 gameStarted 的 addItemCooldowns 会把刀冷却统一覆盖成安全时间时长，
        // 而 OnGameStarted 在它之后触发。见 KoishiRole#applyInitialKnifeCooldown。
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(KoishiRole::applyInitialKnifeCooldown);
        // 每局清掉"轮选类补施加过"的标志
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> KoishiRole.resetDraftApplyFlag());

        // 轮选类模式补施加（用户 2026/9/30 的检查：原来只认闪电轮抽）。
        // 宿主的闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者四种模式都在 initializeGame 先给全员塞
        // 占位角色 CUSTOM_PENDING、轮选或选择结束才发真职业，OnGameStarted 触发时场上还没有
        // "古明地恋"（查不到角色 → 初始冷却没上）；这四种模式发完真职业后会手动触发一次
        // OnGameTrueStarted，故统一在这里补一次。普通模式的同名事件是"安全时间结束"，
        // 那时再施加会把已经跑掉一段的刀冷却重新压回安全时间时长 —— 由
        // GamePhase.draftLikeStart() 与"本局只做一次"的口子挡住。
        io.wifi.starrailexpress.event.OnGameTrueStarted.EVENT.register(
                com.mozzarella.role.KoishiRole::applyInitialKnifeCooldownIfDraftStart);

        // 卸下古明地恋身份时：重置刀冷却；若仍在对局中则保留暴露数据以便同局切回
        org.agmas.harpymodloader.events.ModdedRoleRemoved.EVENT.register((player, role) -> {
            if (role.identifier().equals(KoishiRole.ID) || role.identifier().equals(
                    com.mozzarella.role.LooseKoishiRole.ID)) {
                KoishiKnifeTracker.resetKills(player.getUUID());
                if (role instanceof KoishiRole) {
                    SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(player.level());
                    if (gw != null && gw.isRunning()) {
                        KoishiRole.SAVED_EXPOSURES.put(player.getUUID(),
                                new java.util.HashMap<>(KoishiRole.exposedOf(player.getUUID())));
                    }
                }
            }
        });
    }

    /**
     * 第 171 项（用户 9/30）：绘画任务（右键方块小镇的画板开始，16×16 填满即完成）。
     *
     * <p>画板是别人的普通方块、没有方块实体，所以整条链路是我们自己的两个包 +
     * 客户端界面；只有"结算"这一步落在宿主的小游戏任务组件上
     * （见 {@code PaintingQuest} 的类注释）。</p>
     */
    private void registerPaintingQuest() {
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.PaintingOpenPayload.TYPE,
                com.mozzarella.network.PaintingOpenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(
                com.mozzarella.network.PaintingDonePayload.TYPE,
                com.mozzarella.network.PaintingDonePayload.CODEC);
        // 第 210 项：画板坐标（任务点透视用）
        PayloadTypeRegistry.playS2C().register(
                com.mozzarella.network.PaintingEaselPayload.TYPE,
                com.mozzarella.network.PaintingEaselPayload.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.PaintingDonePayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> com.mozzarella.minigame.PaintingQuest.onCompleted(
                                context.player(), payload.pos())));
        com.mozzarella.minigame.PaintingQuest.register();
    }
}
