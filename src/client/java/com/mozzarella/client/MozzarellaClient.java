package com.mozzarella.client;

import com.mozzarella.config.ConfigText;
import com.mozzarella.item.GreatswordItem;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.ExposureSyncPayload;
import com.mozzarella.network.OpenConfigScreenPayload;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.ClusterRole;
import com.mozzarella.role.KoishiRole;
import com.mozzarella.role.KoishiVision;
import com.mozzarella.skill.DestinyEchoSkill;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.event.AllowItemShowInHand;
import io.wifi.starrailexpress.event.OnGameEnd;
import io.wifi.starrailexpress.event.client.CommonInstinctEvents;
import io.wifi.starrailexpress.util.TrueFalseAndCustomResult;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 客户端入口。注册：
 * <ul>
 *   <li>{@link OpenConfigScreenPayload} 接收器——服务端 {@code /mzrl:config} 弹出配置界面；</li>
 *   <li>古明地恋的隐身/直觉客户端逻辑——{@link ExposureSyncPayload} 暴露同步、直觉高亮着色、
 *       隐身时隐藏手持物、右下角"无聊"倒计时 HUD、局结束清理。隐身渲染由 {@code client.mixin.*}
 *       三个 mixin 承担。</li>
 * </ul>
 *
 * <p>不再用客户端命令注册 {@code /mzrl:config}——那会与服务端 {@code /mozzarella} 命令根冲突。</p>
 */
public class MozzarellaClient implements ClientModInitializer {

    private static final int COLOR_LIGHT_GREEN = 0xCDFFCD;
    private static final int COLOR_SAFORI_PINK = 0xEAA5C4;
    private static final int COLOR_RED = 0xFF5555;
    /** 集群抱团色：8 格内的其他集群在直觉里显示为红棕，与集群基色 #7A4A3A 同系但更偏红。 */
    private static final int COLOR_CLUSTER_NEAR = 0xA5432A;
    private static boolean wasGameRunning = false;

    /**
     * zh_cn.json 整理（文本优化期新增）：注册 ConfigText 的 <code>${key:名字}</code> 键位标记。
     * lang 里写「右键 / 潜行 / 技能键」的地方可换成标记，渲染时显示该键<b>此刻的绑定</b>。
     *
     * <p>取显示名在渲染那一刻才求值（游戏内改键即时生效）；注册本身只存 lambda，
     * 不碰 {@code Minecraft}，服务器端不注册、遇标记原样保留并记 WARN（见 {@link ConfigText}）。</p>
     */
    private static void registerKeyTextMarkers() {
        registerVanillaKey("use", o -> o.keyUse);
        registerVanillaKey("attack", o -> o.keyAttack);
        registerVanillaKey("sneak", o -> o.keyShift);
        registerVanillaKey("sprint", o -> o.keySprint);
        registerVanillaKey("jump", o -> o.keyJump);
        registerVanillaKey("drop", o -> o.keyDrop);
        registerVanillaKey("inventory", o -> o.keyInventory);
        registerVanillaKey("pick", o -> o.keyPickItem);
        registerVanillaKey("forward", o -> o.keyUp);
        registerVanillaKey("back", o -> o.keyDown);
        registerVanillaKey("left", o -> o.keyLeft);
        registerVanillaKey("right", o -> o.keyRight);
        // 宿主统一技能键（G，可改绑）——文案里说「技能键」的地方用它。
        ConfigText.registerKeyName("ability", () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.options == null) {
                return null;
            }
            return org.agmas.noellesroles.client.NoellesrolesClient.abilityBind
                    .getTranslatedKeyMessage().getString();
        });
        // 宿主狙击装填键（默认 R，lang key.starrailexpress.sniper_reload，可改绑）——
        // 凑so/亡命凑so 介绍里「按R装填」的 R 用它动态显示。
        ConfigText.registerKeyName("reload", () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.options == null) {
                return null;
            }
            return io.wifi.starrailexpress.client.InputHandler.sniperReloadKeybind
                    .getTranslatedKeyMessage().getString();
        });
        // 宿主的**技能切换键**（默认 Y，lang key.noellesroles.next_ability，可改绑，见
        // 第 105 项）——文案里说「切换键 / V 切换」的地方用它动态显示该键此刻的绑定。
        ConfigText.registerKeyName("switch", () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.options == null) {
                return null;
            }
            return org.agmas.noellesroles.client.NoellesrolesClient.nextAbilityBind
                    .getTranslatedKeyMessage().getString();
        });
        // 二阶堂希罗的【死亡回溯·既视感】说明片段：随"判定等级"换段落（第 127 项）。
        // 职业介绍是静态 lang 键，所以那里写 ${snip:nikaido_hiro_deja_vu}，由这里拼当前等级的说明。
        // 用户 2026/10/2：这三段说明里也要跟着配置走（"冷却 5 秒""半径 12 格"这类数字），
        // 而 ConfigText.fill 是单遍替换、不会回头再扫片段里的占位符，所以这里自己再 fill 一次。
        // （片段文本里不能出现 ${snip:…}，否则会自己调自己。）
        com.mozzarella.config.ConfigText.registerSnippet("nikaido_hiro_deja_vu", () -> {
            int mode = net.minecraft.util.Mth.clamp(
                    com.mozzarella.config.MozzarellaConfig.get().hiroDejaVuMode, 0, 2);
            return com.mozzarella.config.ConfigText.fill(
                    net.minecraft.locale.Language.getInstance()
                            .getOrDefault("info.screen.mozzarella.nikaido_hiro.deja_vu." + mode));
        });
        // 富士犯"喂食距离"的现算片段（用户 2026/10/3）：职业介绍与公告里写
        // ${snip:oil_can_apples_feed_range}，渲染时按当前倍率现算（基础 3 格 + 每放大 1 倍 +1 格），
        // 于是玩家把倍率改成 3 倍，文案里就自己变成 5 格，不用改文本。
        // 倍率本身直接用配置字段占位符 ${oilCanApplesHeldAppleScale}（ConfigText 会把 2.0 印成 2）。
        com.mozzarella.config.ConfigText.registerSnippet("oil_can_apples_feed_range",
                com.mozzarella.role.OilCanApplesLogic::feedRangeText);
    }

    /** 注册一个原版键位：名字 → 从 {@code Options} 取对应 KeyMapping 的当前绑定显示名。 */
    private static void registerVanillaKey(String name,
            java.util.function.Function<net.minecraft.client.Options, net.minecraft.client.KeyMapping> pick) {
        ConfigText.registerKeyName(name, () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.options == null) {
                return null;
            }
            net.minecraft.client.KeyMapping mapping = pick.apply(mc.options);
            return mapping == null ? null : mapping.getTranslatedKeyMessage().getString();
        });
    }

    /**
     * 古明地恋"被发现（暴露）"玩家的高亮颜色（Bug 修复 41：纯红色，与职业介绍
     * 「能够看见你的玩家显示为红色高亮」一致，不再渐变）。
     */
    private static int koishiExposedGradient() {
        return 0xFF5555;
    }

    @Override
    public void onInitializeClient() {
        com.mozzarella.client.RienClient.register();
        // 维蕾塔：厄运状态/透视名单的接收、深紫高亮三条链路、下毒痕迹事件（见 ViletaClient）
        com.mozzarella.client.ViletaClient.register();
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.PigBoConvertedPayload.TYPE,
                (payload, context) -> context.client().execute(() -> PigBoClientState.accept(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.PigBoBlockedKillPayload.TYPE,
                (payload, context) -> context.client().execute(PigBoRestrictedHud::show));
        PigBoRestrictedHud.register();
        // 【辘轳首·伸长】：状态接收、相机接管、长条头渲染
        PigBoNeckClient.register();
        // 【列车的酒】修饰符：bgm（只在附近听得见）与果冻弹跳
        TrainWineClient.register();
        DarkMoonClient.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> {
                    PigBoClientState.clear();
                    PigBoRestrictedHud.clear();
                });
        registerKeyTextMarkers();
        // 内置资源包：覆盖宿主职业文本（运动员改造 / 仇杀客伪装左轮），模组加载即始终启用
        FabricLoader.getInstance().getModContainer("mozzarella").ifPresent(container ->
                ResourceManagerHelper.registerBuiltinResourcePack(
                        ResourceLocation.fromNamespaceAndPath("mozzarella", "mozzarella_overrides"),
                        container,
                        Component.translatable("resourcepack.mozzarella.overrides"),
                        ResourcePackActivationType.ALWAYS_ENABLED));

        // 【暗仪刺刀】的手持模型（斜着的那张）不属于任何物品，原版不会去烤，得手动报登记
        ShadowBayonetHeldModel.register();

        // 狙击枪诊断（配置 sniperDiagnostics）：END_CLIENT_TICK 结算上一次开火尝试的判定，
        // 采样点在 SniperDiagClickMixin（鼠标回调）/ SniperSlotSyncMixin（发包那一刻）
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(SniperDiag::tick);

        // 在 SRE 职业介绍（U 键）中添加"花菜"独立分类
        // 含自制职业（mozzarella:*）+ 修改职业（运动员、仇杀客）+ 自制修饰符
        org.agmas.noellesroles.client.screen.RoleIntroduceScreen.CATEGORIES.add(
                new org.agmas.noellesroles.client.screen.RoleIntroduceScreen.RoleCategory(
                        "screen.roleintroduce.category.mozzarella",
                        0xFFE0A050,
                        item -> (item instanceof io.wifi.starrailexpress.api.SRERole r
                                && (r.identifier().getNamespace().equals("mozzarella")
                                        || r.identifier().equals(
                                                org.agmas.noellesroles.role.ModRoles.ATHLETE_ID)
                                        || r.identifier().equals(
                                                org.agmas.noellesroles.role.ModRoles.BLOOD_FEUDIST_ID)))
                                || (item instanceof org.agmas.harpymodloader.modifiers.SREModifier m
                                        && m.identifier().getNamespace().equals("mozzarella"))));

        // 服务端 /mzrl:config → 弹出配置界面
        ClientPlayNetworking.registerGlobalReceiver(OpenConfigScreenPayload.ID, (payload, context) -> {
            Minecraft mc = context.client();
            mc.execute(() -> mc.setScreen(MozzarellaConfigScreen.create(null)));
        });

        // 第 171 项：服务端允许在画板上作画 → 开绘画界面（16×16，填满即完成）
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.PaintingOpenPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> context.client().setScreen(new PaintingScreen(payload.pos()))));

        // 第 210 项：本局画板坐标（任务点透视用）+ 挂上我们自己的任务点类型
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.PaintingEaselPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> PaintingEaselClientState.accept(payload.easels())));
        PaintingHighlightRenderer.register();
        // 第 221 项（用户 10/1）：断线时清掉画板坐标，否则下一张没有画板的地图会留着上一局的幽灵线框。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> PaintingEaselClientState.reset());

        // 配置界面保存 → 若正连着装有本模组的服务器，把改动上传给服务端（OP 校验后应用并广播给全员）。
        // 不在服务器上（主菜单里改）则只落本地文件，行为不变。
        com.mozzarella.config.MozzarellaConfig.HANDLER.getHandler().registerSaveListener((holder, data) -> {
            uploadConfigToServer();
            return net.minecraft.world.InteractionResult.PASS;
        });

        // 第 229 项（用户 10/1）：这里原先有一条"扫全命名空间"的 ItemTooltipCallback，
        // 对本模组每件物品按 item.mozzarella.<名字>.desc / .desc1 / .desc2 查 lang 补灰字。
        // 它与各物品类自己的 appendHoverText 读的是**同一个 lang 键**，于是像【命运的指引】
        // 这种"键叫 .desc、又写了 appendHoverText"的物品，同一段描述在 tooltip 里出现两份——
        // 就是用户报的"物品描述多了一份"。
        // 现按用户口径收敛成唯一一份：删掉这条回调，描述一律由各物品的 appendHoverText 提供，
        // 位置固定在 tooltip 最上端、样式统一走 com.mozzarella.item.ModTooltips
        //（淡灰色 + 显式 withItalic(false)）。

        // 服务端 /mzrl:vote → 弹出角色投票窗口
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OpenVoteScreenPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(new VoteScreen(payload.options())));
                });

        // 玩家 ID 外观：全量样式（头顶名牌要用）
        // 第 273 项：收到的条目数在 PlayerIdClientCache#accept 里打 INFO 日志（[ID] client cache ...），
        // 与单机兜底那条路共用同一行格式，用户一看日志就知道"收到没有"。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.PlayerIdSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> PlayerIdClientCache.accept(payload)));
        // 第 273 项顺带（用户 2026/10/2 的"单机样式全丢"排查里发现的）：断线时把这份缓存清掉。
        // 原先没人调 PlayerIdClientCache#clear，于是"从服务器退出来再进单机世界"时会**残留上一台服务器
        // 的样式**（只是碰巧查不到才会被兜底覆盖，查得到就一直错）。清掉之后下一局照常由同步包/兜底填。
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register(
                (handler, client) -> PlayerIdClientCache.clear());

        // 第 138 项（**根因就在这里**）：宿主对局里"看别人叫什么"靠的是准星指着那一行小字
        // （{@code RoleNameRenderer#renderHud} → 宿主的 {@code getName(target)}），
        // 它**根本不经过 {@code Player#getDisplayName}**——所以我们之前那两条 getDisplayName 注入
        // 在玩家真正看得见的界面上等于没接上（这也是"任何界面 ID 都没渲染"的由来）。
        // 宿主为变装留了 RENDER_PLAYER_NAME（阿蒙/窃皮者/变形都用它返回 custom 组件），
        // ID 外观照同一条路走：有样式就返回自定义组件，没有就 pass 让宿主照旧。
        io.wifi.starrailexpress.event.client.OnRenderRoleName.RENDER_PLAYER_NAME.register(
                (self, target, ctx, delta, font) -> {
                    // 第 261 项（用户 10/2）：**ID 不再跟着皮肤走**。189 那套"存活于局内的观察者
                    // 看到的是脸主人的 ID"按用户口径撤销——不管谁顶着谁的脸，显示的一律是目标的
                    // 真实身份（真身什么职业/什么 ID，看到的就是什么）。
                    com.mozzarella.id.PlayerIdAppearance.IdStyle style =
                            PlayerIdClientCache.of(target.getUUID());
                    if (style == null) {
                        // 没设 ID 外观就整段交回宿主（= 宿主的 getName，含变形 / 帽子 / 窃皮者那套）。
                        return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.pass();
                    }
                    // 名字基底**取宿主的显示名**而不是裸档案名：窃皮者 / 阿蒙 / 变形这类伪装
                    // 在准星上必须照旧显示伪装对象的名字与标记，我们只往外面套 ID 前后缀。
                    // 4.4.5：显示名的取用口从 MorphApi 拆到了客户端专用的 MorphApiClient（宿主的
                    // RoleNameRenderer / SREClientEvents 也都改读它了）；这里本来就是客户端代码。
                    net.minecraft.network.chat.Component crosshairBase =
                            io.wifi.starrailexpress.morph.MorphApiClient.getDisplayedName(target);
                    // 用户 2026/10/3：**对局进行时准星上只渲染 ID 本身**（不带前缀与后缀），
                    // 免得局内互看时"前缀 + ID + 后缀"那一串太长挡住视野；ID 自己的样式照常渲染。
                    // 判据用宿主的对局状态（ACTIVE / STOPPING / INITIATING 都算进行中），
                    // 大厅准备阶段与结算之后一律回到完整的前缀 + ID + 后缀。
                    // **只动准星这一处**：Tab / 记分板 / 头顶名牌 / 聊天栏四处都走 decorate，不受影响。
                    boolean inRound = io.wifi.starrailexpress.client.SREClient.isGameRunning();
                    // 第 249 项：前缀 / ID / 后缀统一交给 decorate（前缀后缀是原版组件 JSON，
                    // 样式覆盖与去重都在里面处理；第 242 项"流动被退化成整体缓动"那个坑也随之收口）
                    return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.custom(
                            inRound
                                    ? com.mozzarella.id.PlayerIdAppearance.decorateNameOnly(crosshairBase, style)
                                    : com.mozzarella.id.PlayerIdAppearance.decorate(crosshairBase, style));
                });

        // 局外职业投票：open=true 弹窗，否则只刷新已打开的界面（别人投票时票数实时跳）。
        // 结果面板开着时也要转给它——否则战况更新会被静默丢掉。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.RolePollSyncPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (payload.open()) {
                            mc.setScreen(new RolePollScreen(payload));
                        } else if (mc.screen instanceof RolePollScreen poll) {
                            poll.apply(payload);
                        } else if (mc.screen instanceof RolePollResultScreen result) {
                            result.applyToParent(payload);
                        }
                    });
                });

        // 古怪神探【慷慨解囊】：收款人事先在背包界面挑，服务端每次改选都推一份回执过来。
        // 背包界面扩展见 FannyRoleScreenExtension（照宿主巫毒师那一套）。
        com.mozzarella.MozzarellaMod.fannyRole()
                .setInventoryScreenExtensionFactory(FannyRoleScreenExtension::new);
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FannyDonateStatePayload.TYPE,
                (payload, context) -> context.client().execute(() -> FannyDonateState.accept(payload)));

        // 命运少女【你有我有】（1.13.2）：转账对象同样事先在背包界面里挑，回执由服务端推。
        // 背包界面扩展见 HaiqingTransferScreenExtension（照古怪神探那一套）。
        com.mozzarella.MozzarellaMod.haiqingRole()
                .setInventoryScreenExtensionFactory(HaiqingTransferScreenExtension::new);
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.HaiqingTransferStatePayload.TYPE,
                (payload, context) -> context.client().execute(() -> HaiqingTransferState.accept(payload)));

        // 命运少女【命运的指引】（1.13.2 第二批）：右键后服务端推来"可邀请的杀手名单" → 开选择窗口
        ClientPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.OpenHaiqingGuidanceSelectPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(new HaiqingGuidanceSelectScreen(payload)));
                });

        // 服务端报来它装的版本 → 与自己这份比对，不一致才提醒
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.VersionInfoPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> VersionCheckClient.accept(payload.version())));

        // 公告系统（用户 9/30 新增）：服务端说"该看公告了" → 弹「更新公告」页面。
        // manual=true（/mzrl:news）每次都弹；manual=false（进服务器时）只在
        // "这个服务器 + 这个模组版本"还没弹过时弹一次，弹完记进客户端配置目录。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.MozzarellaNewsPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (!payload.manual() && MozzarellaNews.alreadySeen()) {
                            return;
                        }
                        MozzarellaNews.markSeen();
                        mc.setScreen(new MozzarellaNewsScreen());
                    });
                });

        // 古怪神探觉醒后的【麻烦制造者】 → 弹出二选一窗口
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OpenMapPoolPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(new RandomMapPoolScreen(payload)));
                });
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OpenFannyChoicePayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(new FannyChoiceScreen(payload)));
                });

        // 夏目安安【洗脑】按下技能键 → 弹出选人窗口
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OpenBrainwashSelectPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(new BrainwashSelectScreen(payload.mode())));
                });

        // 伪造家：假人顶谁的脸事先在背包界面挑，服务端每次改选都推一份回执过来。
        com.mozzarella.MozzarellaMod.fakerRole()
                .setInventoryScreenExtensionFactory(FakerRoleScreenExtension::new);
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerSkinStatePayload.TYPE,
                (payload, context) -> context.client().execute(() -> FakerSkinState.accept(payload)));

        // 【洗脑·使用物品】：被操控者本地走一遍原版右键流程。必须在客户端做——枪械的命中判定
        // 整个在 Item#use 的客户端分支里，服务端直接 useItem 不会开枪。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.ForceUseItemPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (mc.player != null && mc.gameMode != null) {
                            mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND);
                        }
                    });
                });

        registerLooseInstinctImmunity();
        registerLooseHasteWindow(); // Bug 187：亡命凑so【隐匿行踪·急行】窗口（单发本人）
        TonoHannaClient.register(); // 第 65 项：汉娜商店变化时重建背包界面里的商品格子
        registerKoishiClient();
        registerHaiqingClient();
        registerAthleteClient();
        registerSansiClient();
        // 三四【大剑】蓄力攻击距离指示（准心射线 + 目标高亮，1.13 计划）
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST
                .register(com.mozzarella.client.GreatswordRangeRenderer::render);
        // Bug 修复 30：大剑蓄满切换「冒火大剑」模型（纯本地显示）
        com.mozzarella.client.GreatswordChargeClient.register();
        registerMeituanClient();
        registerCrossRoundCleanup();
        registerElevatorJumpSender();

        // 堕化犹大遁影期间自己屏幕四边的暗影边框（只画给他自己看）。
        JudasShadowHud.register();

        // 泽渡可可【千里眼魔法】的注视者面板（右侧分区列出正在看照片/出镜直播的人）。
        CocoGazeHud.register();
        // 凝视/观看直播的视角接管（Shift 退出、目标消失自动收回）。
        CocoGazeCamera.register();

        // 遁影中犹大脚下的影子（模型隐去后这是他唯一的可见标识）。
        JudasShadowRenderer.register();
        // 2.4.0：遁影状态的拖尾（纯客户端，读的是同一份"谁在遁影"本地表）。
        JudasShadowTrail.register();
        // 调试：遁影中犹大（含自己）的受击判定箱轮廓（配置 judasShadowHitboxDebug，默认关）
        com.mozzarella.client.JudasShadowHitboxRenderer.register();
        // Bug 修复 33：技能键遁影的持续时间进度条（物品栏上方）
        JudasShadowBarHud.register();

        // 暗影标记层数（只发给犹大）：直觉黄色预警读它。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.JudasMarkSyncPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> com.mozzarella.role.JudasShadowClientState
                            .setMarks(payload.target(), payload.marks()));
                });

        // 堕化犹大遁影状态广播：模型隐藏、姿势、移动速度与影子渲染都读这份本地表。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.JudasShadowStatePayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        com.mozzarella.role.JudasShadowClientState
                                .set(payload.judas(), payload.active(), payload.birthright(),
                                        payload.remainingTicks(), payload.maxTicks(),
                                        mc.level == null ? 0L : mc.level.getGameTime());
                        // Bug 修复 105 + 130：本地持刺刀且处于遁影时，把"使用中"状态在客户端对齐：
                        //  - 105（右键蓄力随穿人加成延长）：服务端穿人加成会延长 useItemRemainingTicks
                        //    （原版倒计时按 getUseDuration 定死，客户端不加就按旧值自减提前收尾）。
                        //  - 130（技能键遁影举刀视觉）：第一人称 renderArmWithItem 只认
                        //    isUsingItem()（flag 由服务端 enterShadowToggle 置好并同步）且
                        //    getUseItemRemainingTicks()>0 才走举刀插值；技能键模式客户端本地没有
                        //    useItem/useItemRemaining（不经 use()），这里用 startUsingItem 把本地字段
                        //    顶上（客户端版本只设字段、不置 flag、不发包、不回调 use()），再把剩余
                        //    tick 对齐服务端权威值，举刀插值才有数据。
                        // 收尾（active=false / 剩余归零）时把本地 useItem 字段清掉。
                        if (payload.judas().equals(mc.player != null ? mc.player.getUUID() : null)
                                && mc.player != null && mc.player.isAlive()) {
                            boolean holding = mc.player.getMainHandItem()
                                    .is(com.mozzarella.item.ModItems.SHADOW_BAYONET);
                            if (payload.active() && payload.remainingTicks() > 0 && holding) {
                                if (!mc.player.isUsingItem()) {
                                    mc.player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                                }
                                ((com.mozzarella.mixin.LivingEntityUseItemAccessor) mc.player)
                                        .mozzarella$setUseItemRemaining(payload.remainingTicks());
                            } else if (mc.player.isUsingItem() && holding
                                    && mc.player.getUseItem().is(com.mozzarella.item.ModItems.SHADOW_BAYONET)) {
                                // 只清"遁影伪造/蓄力"的使用态；若玩家此刻在正常右键蓄力但广播
                                // 已结束（理论上不会同时发生），清掉也无害——服务端已收尾。
                                mc.player.stopUsingItem();
                            }
                        }
                    });
                });

        // 魔女化状态：期间全场所有人都进她的千里眼。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.CocoWitchStatePayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> CocoGazeHud.setWitchActive(payload.active()));
                });

        // Shift+技能键：弹出【千里眼·凝视】选人界面。名单用客户端本地的千里眼结果。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OpenGazeSelectPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> mc.setScreen(
                            new CocoGazeSelectScreen(CocoGazeHud.currentWatchers())));
                });

        // 进/出直播间：服务端通知接管或归还视角。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.LivestreamViewPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (!payload.enable()) {
                            CocoGazeCamera.stop(mc);
                            return;
                        }
                        if (mc.level != null) {
                            net.minecraft.world.entity.Entity device = mc.level.getEntity(payload.entityId());
                            if (device != null) {
                                CocoGazeCamera.watch(device);
                            }
                        }
                    });
                });
        registerGreatswordFlash();

        // 钩爪（三四用）：沿飞行方向朝向渲染，粒子尾迹由实体 tick 发出模拟索线
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.GRAPPLE_HOOK,
                com.mozzarella.client.render.GrappleHookRenderer::new);

        // “镜头”小车：模型层 + 渲染器 + 遥控（视角切换/输入打包/HUD）
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
                com.mozzarella.client.render.RcCarModel.LAYER,
                com.mozzarella.client.render.RcCarModel::createBodyLayer);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.RC_CAR,
                com.mozzarella.client.render.RcCarRenderer::new);
        RcCarClientControl.register();

        // 【蛆】：一个模型层 + 两个只差贴图的渲染器 + 操控端（发按键/HUD，视角由原版旁观者附身负责）
        net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry.registerModelLayer(
                com.mozzarella.client.model.WormModel.LAYER,
                com.mozzarella.client.model.WormModel::createBodyLayer);
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.RAINBOW_WORM,
                ctx -> new com.mozzarella.client.render.WormRenderer(ctx,
                        com.mozzarella.client.render.WormRenderer.RAINBOW_TEXTURE));
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.BUG_WORM,
                ctx -> new com.mozzarella.client.render.WormRenderer(ctx,
                        com.mozzarella.client.render.WormRenderer.BUG_TEXTURE));
        WormClientControl.register();

        // 第 206 项（用户 10/1）：创造模式手持【禁止镶板】时，画面上那片镶板显示方块粒子
        // （与"手持屏障看屏障"一致）。条件只有客户端知道，所以方块那边留了个钩子。
        com.mozzarella.block.ForbiddenPanelBlock.setMarkerVisible(() -> {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && mc.player.isCreative()
                    && mc.player.getMainHandItem().is(com.mozzarella.block.ModBlocks.FORBIDDEN_PANEL_ITEM);
        });
        // 1.13.2.6/1.13.2.7：主菜单旋转背景换成自带全景——由客户端 mixin 直接接管宿主的全景渲染
        // （见 {@code MozzarellaTitlePanoramaMixin}），不再依赖资源包覆盖的优先级。
        // 1.13.2.1：配置"区：旁观者透视"关闭时，维持"区"状态的玩家不再有直觉透视轮廓。
        registerWormSpectatorXray();
        // 准星指着假人时，照宿主那套在准星下方显示它冒充的名字（头顶名牌已在渲染器里关掉）。
        FakerDummyNameHud.register();

        // 直播设备：复用照片物品的渲染，出镜时转得更快
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.LIVESTREAM,
                com.mozzarella.client.render.LivestreamRenderer::new);

        // 【卫！】修饰符：给玩家脸上叠一层表情包面具的特性渲染层（挂到所有玩家渲染器上）
        net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register(
                (entityType, entityRenderer, registrationHelper, context) -> {
                    if (entityRenderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) {
                        registrationHelper.register(new com.mozzarella.client.render.WeiMaskFeatureRenderer(pr));
                    }
                });

        registerFaker();
        registerFogShadow();
        registerFogShadow2();
        registerLooseKoishiSkin();
        registerSaekiMiria();
    }

    /** 恋跳·古明地恋职业皮肤（1.13.0.5）：当局内该职业的玩家在别人眼里显示为素材皮肤。
     *  条件实时判定：对局未运行 / 无职业 / 目标成为旁观者时一律回落原皮（无需显式清理）。 */
    private void registerLooseKoishiSkin() {
        io.wifi.starrailexpress.event.OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            if (!(player instanceof net.minecraft.client.player.AbstractClientPlayer p)
                    || SREClient.gameComponent == null
                    || !SREClient.gameComponent.isRunning()
                    || p.isSpectator()) {
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.SKIP;
            }
            io.wifi.starrailexpress.api.SRERole role = SREClient.gameComponent.getRole(p);
            if (role == null
                    || !com.mozzarella.role.LooseKoishiRole.ID.equals(role.identifier())) {
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.SKIP;
            }
            return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult
                    .playerSkin(looseKoishiSkin(originalSkin));
        });
    }

    /** 恋跳·古明地恋的皮肤 PlayerSkin（素材 64×64，模型沿用本人原皮：宽/窄）。 */
    private static net.minecraft.client.resources.PlayerSkin looseKoishiSkin(
            net.minecraft.client.resources.PlayerSkin originalSkin) {
        net.minecraft.client.resources.PlayerSkin.Model model = originalSkin != null
                ? originalSkin.model()
                : net.minecraft.client.resources.PlayerSkin.Model.WIDE;
        net.minecraft.resources.ResourceLocation texture = net.minecraft.resources.ResourceLocation
                .fromNamespaceAndPath(com.mozzarella.MozzarellaMod.MOD_ID,
                        "textures/entity/loose_koishi/skin.png");
        return new net.minecraft.client.resources.PlayerSkin(texture, null, null, null, model, true);
    }

    /** 佐伯米莉亚：【魔法·互换】期间两个人对调脸。 */
    private void registerSaekiMiria() {
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.SaekiMiriaSkinPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> SaekiMiriaSkinState.set(payload.players(), payload.skins())));
        // Bug 修复 143：互换进行中发起方技能被锁 → 技能名改显「暂无法使用」（成立 / 收尾各发一次）。
        // 1.13.0.6：同一包多一个 permanent 位——永久锁定后技能名改显「——」。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.SaekiMiriaLockPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> SaekiMiriaLockState.update(payload.miria(), payload.partner(),
                                payload.active(), payload.permanent())));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> {
                    SaekiMiriaSkinState.reset();
                    SaekiMiriaLockState.reset();
                });

        io.wifi.starrailexpress.event.OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            net.minecraft.client.resources.PlayerSkin swapped = SaekiMiriaSkinState.skinFor(player);
            if (swapped == null) {
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.SKIP;
            }
            return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.playerSkin(swapped);
        });

        // 第 261 项（用户 10/2）：这里原有 189 那套 {@code OnResolveDisplayedSkinOwner} 登记
        // （"准星显示脸主人的名字"），已按用户口径**撤销**——ID 与名字一律走真实身份，
        // 宿主的这个扩展点就此交回宿主自己（窃皮者 / 入殓师等照旧）。
    }

    /**
     * 雾影·改：残像的可见性（模型交给 {@code FogShadow2AfterimageInvisibleMixin}，
     * 这里管手持物）、本相 / 散形换皮、被显形时的强制转头。
     */
    private void registerFogShadow2() {
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FogShadow2StatePayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> FogShadow2ClientState.accept(payload)));
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FogShadow2StarePayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> FogShadow2ClientState.setStare(payload.shadowEntityId(), payload.ticks())));
        // Bug 修复 146：雾影·改 本人右下角两行 HUD 数据（恐惧累计 / 蔓延剩余）
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FogShadow2HudPayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FogShadow2Hud.accept(payload.fear(), payload.winThreshold(),
                                payload.spreadLeft(), payload.manifesting())));
        FogShadow2Hud.register();

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(FogShadow2ClientState::clientTick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> FogShadow2ClientState.reset());

        // 本相（只有被显形的那个人看得见）与散形换皮（所有人都看得见）。
        io.wifi.starrailexpress.event.OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            net.minecraft.client.resources.PlayerSkin swapped = FogShadow2ClientState.skinFor(player);
            if (swapped == null) {
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.SKIP;
            }
            return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.playerSkin(swapped);
        });

        // 残像看不见时手上的东西也别露出来（原版隐身只藏身体）。
        io.wifi.starrailexpress.event.AllowItemShowInHand.EVENT.register((player, stack, mainHand) -> {
            if (FogShadow2ClientState.isHiddenFromLocal(player)) {
                return net.minecraft.world.item.ItemStack.EMPTY;
            }
            return null;
        });
    }

    /**
     * 雾影：隐匿态的可见性（模型交给 {@code FogShadowInvisibleMixin}，这里管手持物与名字牌）、
     * 纯黑本相皮肤、显形时的强制转头。
     */
    private void registerFogShadow() {
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FogShadowStatePayload.TYPE,
                (payload, context) -> context.client().execute(() -> FogShadowClientState.set(
                        payload.player(), payload.active(), payload.manifest(), payload.skinVariant())));
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FogShadowStarePayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FogShadowClientState.setStare(payload.fogShadowId(), payload.ticks())));

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(FogShadowClientState::clientTick);
        // 皮肤换位表在 tick 里维护：隐回去时洗一次牌，显形期间撤掉。
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(FogShadowScrambledSkins::clientTick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> {
                    FogShadowClientState.reset();
                    FogShadowScrambledSkins.reset();
                });

        // 本相：纯黑人形。走宿主的皮肤事件而不是自己 mixin——事件内不能调 player.getSkin()（会崩），
        // 但我们本来就不需要原皮肤，直接给材质即可。
        //
        // 必须用 playerSkin(...) 而不是 texture(...)：唯一消费这个事件的
        // AbstractClientPlayerSkinMixin 只认 type == 2（playerSkin），type == 1（texture）
        // 被它原样丢掉了（源码里那句"材质还是会变，在 PlayerEntityRendererMixin 中"是过时的，
        // 那个 mixin 里根本没有换材质的代码）。1.9.1.0 就栽在这上面——皮肤压根没变黑。
        io.wifi.starrailexpress.event.OnGettingPlayerSkin.EVENT.register((player, originalSkin) -> {
            ResourceLocation texture = FogShadowClientState.skinTexture(player.getUUID());
            if (texture != null) {
                net.minecraft.client.resources.PlayerSkin.Model model = originalSkin != null
                        ? originalSkin.model()
                        : net.minecraft.client.resources.PlayerSkin.Model.WIDE;
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult
                        .playerSkin(texture, model);
            }
            // 隐匿中的雾影看别人：整张皮肤换成另一个人的，谁都不是自己（见 FogShadowScrambledSkins）。
            // 本相那张黑皮优先，所以他看自己仍然是黑的。
            net.minecraft.client.resources.PlayerSkin swapped =
                    FogShadowScrambledSkins.skinFor(player);
            if (swapped != null) {
                return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult
                        .playerSkin(swapped);
            }
            return io.wifi.starrailexpress.event.OnGettingPlayerSkin.PlayerSkinResult.SKIP;
        });

        // 隐匿时连手上的东西也别露出来（原版隐身只藏身体，手持物照画——宿主的亡魂刺客同样要单独处理）。
        io.wifi.starrailexpress.event.AllowItemShowInHand.EVENT.register((player, stack, mainHand) -> {
            if (FogShadowClientState.isHiddenFrom(player, Minecraft.getInstance().player)) {
                return net.minecraft.world.item.ItemStack.EMPTY;
            }
            return null;
        });

        // 名字牌同理：它不受 isInvisible 影响，得单独关掉。
        io.wifi.starrailexpress.event.AllowNameRender.EVENT.register(
                player -> !FogShadowClientState.isHiddenFrom(player, Minecraft.getInstance().player));
    }

    /** 伪造家：假玩家渲染 + 三份"只改画面"的状态（持枪伪装 / 换皮 / 盯脸惩罚）。 */
    private void registerFaker() {
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.FAKER_DUMMY,
                com.mozzarella.client.render.FakerDummyRenderer::new);

        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerGunDisguisePayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FakerClientState.setGunDisguise(payload.player(), payload.ticks())));
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerSkinSwapPayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FakerClientState.setSkinSwap(payload.player(), payload.skinOwner(), payload.ticks())));
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerStarePayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FakerClientState.setStare(payload.dummyId(), payload.ticks())));

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(FakerClientState::clientTick);
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> FakerClientState.reset());

        // Bug 修复 143：假人在场 → 本人【伪造】技能名改显「暂无法使用」。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerDummyActivePayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        FakerDummyActiveState.setOwnDummyActive(payload.active())));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> FakerDummyActiveState.reset());

        // Bug 修复 87：免费【伪造枪】/【伪造食物】次数 HUD（右下角常驻显示）。
        // Bug 141：同一份广播顺带镜像进 FakerKillState 的本地账本——商店条目的价格是
        // 客户端本地重新执行 FakerRole#getShopEntries() 算出来的，不镜像 UI 会一直显示原价。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.FakerFreeChargesPayload.TYPE,
                (payload, context) -> context.client().execute(() -> {
                    FakerFreeChargesHud.accept(payload.gunCharges(), payload.foodCharges());
                    var mc = context.client();
                    com.mozzarella.role.FakerKillState.mirrorCharges(
                            mc.player != null ? mc.player.getUUID() : null,
                            payload.gunCharges(), payload.foodCharges());
                }));
        FakerFreeChargesHud.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> {
                    FakerFreeChargesHud.reset();
                    com.mozzarella.role.FakerKillState.mirrorCharges(null, 0, 0);
                });

        // 【伪造枪】开火后的 3 秒：别人眼里他手上还是左轮。
        // 走宿主的 AllowItemShowInHand 而不是自己 mixin——这个事件同时覆盖第一人称与第三人称，
        // 所以要把"自己第一人称"这一路排除掉（裁定 4：他自己得看见真实手持物）。
        io.wifi.starrailexpress.event.AllowItemShowInHand.EVENT.register((player, stack, mainHand) -> {
            if (!mainHand || !FakerClientState.hasGunDisguise(player.getUUID())) {
                return null;
            }
            Minecraft mc = Minecraft.getInstance();
            if (player == mc.player && mc.options.getCameraType().isFirstPerson()) {
                return null;
            }
            return io.wifi.starrailexpress.index.TMMItems.REVOLVER.getDefaultInstance();
        });
    }

    /**
     * 配置界面保存时把 {@code @ConfigSync} 字段上传给服务端（配置共享，见
     * {@code MozzarellaConfigSync#applyFromClient}）。宿主的同步是 S2C 单向的，
     * 没有这条反向通道时界面改动只写本地文件、无法共享给其他玩家。
     */
    private static void uploadConfigToServer() {
        if (com.mozzarella.config.MozzarellaConfigSync.isApplyingUpload()) {
            return; // 集成服：服务端应用上传时自身 save() 触发的回环，跳过
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getConnection() == null) {
            return; // 主菜单里改配置：没有服务器可上传
        }
        if (!ClientPlayNetworking.canSend(com.mozzarella.network.UploadConfigPayload.TYPE)) {
            return; // 所连服务器没装本模组
        }
        ClientPlayNetworking.send(new com.mozzarella.network.UploadConfigPayload(
                com.mozzarella.config.MozzarellaConfigSync.encodeSyncFields()));
    }

    // ==================== 运动员改造客户端 HUD ====================

    /** 运动员：右下角"奔跑目标"进度 HUD（进度由 AthleteSprintMixin 写入通用技能组件）。 */
    private void registerAthleteClient() {
        RoleHudRenderCallback.EVENT.register(org.agmas.noellesroles.role.ModRoles.ATHLETE_ID,
                (context, tickCounter) -> {
                    Minecraft client = Minecraft.getInstance();
                    if (client == null || client.player == null) {
                        return;
                    }
                    var abpc = SREAbilityPlayerComponent.KEY.get(client.player);
                    if (abpc.maxCharges <= 0) {
                        return;
                    }
                    var font = client.font;
                    Component text = Component.translatable("hud.mozzarella.athlete_sprint",
                            abpc.charges, abpc.maxCharges);
                    // 放在原技能文本上方一行，避免重叠
                    context.drawString(font, text,
                            context.guiWidth() - font.width(text) - 10,
                            context.guiHeight() - 10 - font.lineHeight * 3 - 16,
                            0x4169E1);
                });
    }

    // ==================== 跨对局残留清理 / 聊天限制 ====================

    /** 本局是否已经清过跨局残留（一局只清一次，免得把当场的 HUD 数据擦掉）。 */
    private static boolean crossRoundCleanupRun;
    /** 客户端 tick 用的"上一 tick 对局是否运行中"（边沿检测，见 {@link #registerCrossRoundCleanup}）。 */
    private static boolean crossRoundGameWasRunning;

    /**
     * 跨局残留清理的唯一实现（三条触发路径共用）。清完之后当场的账本都是空的，重复调用无副作用。
     *
     * <p>1.13.2.25 新增 {@link MeituanTopCustomerHud#reset()}：外卖员右下角「最佳顾客」
     * （名字 + 头像 + 金额）原来只在断线时清，上一局的最佳顾客会跟着外卖员进新一局。</p>
     */
    private static void clearCrossRoundClientState() {
        com.mozzarella.role.JudasShadowClientState.clear();
        MeituanClientState.clear();
        MeituanTopCustomerHud.reset();
        HaiqingTraumaClientState.clear();
        // Bug 172：亡命凑so【隐匿行踪】免疫账本跨局清理
        com.mozzarella.role.InstinctImmunityClientState.clear();
        // Bug 187：亡命凑so【隐匿行踪·急行】窗口账本跨局清理
        com.mozzarella.role.LooseHasteWindowClientState.clear();
        // 第 134 项：凑so【隐匿行踪·代偿】就绪账本跨局清理
        com.mozzarella.role.SoyokokodaCompensationClientState.clear();
        // 第 136 项：【接单机】窗口的"待接取"账本跨局清理
        MeituanOrderBoardClientState.clear();
        // 恋恋暴露账本与命运少女标记账本同样是"只该存在于一局之内"的观察者侧状态
        // （它们各自的旧清理路径挂在直觉事件上，机制与本函数此前的缺陷一模一样，一并收进来）。
        KoishiExposureTracker.clear();
        HaiqingMarkTracker.clear();
        // 波奇：被转化者名单与独立 HUD 原来只挂在断线事件上（1.13.2.48 收进统一清理）。
        // 服务端开局也会广播空名单，多数情况下能自愈；断线重连等边界仍以这里为准。
        PigBoClientState.clear();
        PigBoRestrictedHud.clear();
    }

    /** 对局结束后没有重置完全的客户端状态，都在这里兜底（服务端 OnGameEnd 只跑主机进程）。 */
    private void registerCrossRoundCleanup() {
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> {
            clearCrossRoundClientState();
            crossRoundCleanupRun = true;
        });

        // 【主路径】客户端每 tick 检测"对局从停止变为运行中"。
        // 旧实现只挂在直觉事件（ALIVE_COMMON_BEFORE_EVENT）上，而那条事件只在"本人存活且正在算直觉
        // 高亮"时才触发——死后观战、没有直觉、或大厅里根本没有高亮目标的客户端永远走不到 else 分支，
        // 清理标志就一直停在 true，于是<b>新一局一次都不清</b>：上一局的订单快照（顾客透视轮廓、
        // 订单 HUD 倒计时）与最佳顾客一起被带进新一局（用户报告的跨局继承）。
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK
                .register(client -> {
                    boolean running = io.wifi.starrailexpress.client.SREClient.gameComponent != null
                            && io.wifi.starrailexpress.client.SREClient.gameComponent.isRunning();
                    if (running) {
                        if (!crossRoundGameWasRunning) {
                            clearCrossRoundClientState(); // 新一局：清一次
                            crossRoundCleanupRun = true;
                        }
                    } else {
                        crossRoundCleanupRun = false; // 对局结束 / 尚未开局：允许下一局再清
                    }
                    crossRoundGameWasRunning = running;
                });

        // 【兜底】直觉事件那条老路径保留：本局还没清过就补清一次（幂等）。
        io.wifi.starrailexpress.event.client.CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT
                .register((self, target, isInstinctEnabled) -> {
                    if (io.wifi.starrailexpress.client.SREClient.gameComponent != null
                            && io.wifi.starrailexpress.client.SREClient.gameComponent.isRunning()
                            && !crossRoundCleanupRun) {
                        clearCrossRoundClientState();
                        crossRoundCleanupRun = true;
                    }
                    return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.pass();
                });
        // 外卖员存活时不显示聊天 HUD：宿主默认在游戏运行中禁聊，
        // 这里按身份再兜一条（防止中立鉴定路径差异让他看到聊天栏）
        io.wifi.starrailexpress.rules.ChatHudRules.cantUseChatHud.add(player -> {
            if (io.wifi.starrailexpress.client.SREClient.gameComponent == null
                    || !io.wifi.starrailexpress.client.SREClient.gameComponent.isRunning()) {
                return false;
            }
            return com.mozzarella.role.MeituanRole.isMeituan(player)
                    && io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(player);
        });
    }

    // ==================== 亡命凑so【隐匿行踪】"不被直觉透视"（Bug 172） ====================

    /**
     * Bug 172：收服务端广播 + 在直觉通用事件<b>最前头</b>短路免疫目标的轮廓渲染。
     *
     * <p>机制：亡命凑so 的【隐匿行踪】平时路径 = 十秒"不被直觉透视"。直觉高亮（红轮廓）
     * 由宿主 {@code InstinctManager} 在<b>观察者自己的客户端</b>逐目标计算，服务端改不到
     * 别人屏幕上的这一帧渲染，只能把免疫状态广播给全场（{@code InstinctImmunityPayload}），
     * 这里把它记进 {@link com.mozzarella.role.InstinctImmunityClientState}；随后每帧渲染任何
     * 存活目标前（{@code ALIVE_COMMON_BEFORE_EVENT}，先于目标 BeSeen 判定与宿主默认着色），
     * 若目标正免疫 → 返回 FALSE：宿主把整条着色管线当作"不可透视"短路掉（bytecode 里
     * BEFORE 事件任一 handler 返回 false → {@code disallow()} → 该目标不画轮廓）。</p>
     *
     * <p>只有目标在免疫期才短路，其余一律 {@code pass()} 交回原逻辑，不影响别的着色
     * （外卖员顾客透视 / 海清标记 / 恋跳隔墙互视等都照常）。免疫只存在于亡命凑so 模式，
     * 该模式里不会出现那些职业专属轮廓，短路对象不会误伤其它机制。</p>
     *
     * <p>1.13.0.3 修正：创造 / 旁观模式的游戏外观战者不参与短路——他们的直觉是观战工具，
     * 免疫中的亡命凑so 依旧照出，不会被【隐匿行踪】藏起来。</p>
     */
    private void registerLooseInstinctImmunity() {
        ClientPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.InstinctImmunityPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> com.mozzarella.role.InstinctImmunityClientState
                            .set(payload.player(), payload.remainingTicks(),
                                    mc.level == null ? 0L : mc.level.getGameTime()));
                });
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register((self, target, isInstinctEnabled) -> {
            if (!(target instanceof Player other) || self == null || other == self) {
                return TrueFalseAndCustomResult.pass();
            }
            if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
                return TrueFalseAndCustomResult.pass();
            }
            if (!com.mozzarella.role.InstinctImmunityClientState.isImmune(other.getUUID(),
                    self.level().getGameTime())) {
                return TrueFalseAndCustomResult.pass();
            }
            // 1.13.0.3：创造/旁观模式的游戏外观战者，其直觉是观战工具，不受【隐匿行踪】影响
            if (self.isSpectator() || self.isCreative()) {
                return TrueFalseAndCustomResult.pass();
            }
            // 目标正处免疫期：局内玩家的直觉照不出他 → FALSE 短路宿主整条直觉着色管线
            return TrueFalseAndCustomResult.disallow();
        });
    }

    // ==================== 区：旁观者透视（1.13.2.1） ====================

    /**
     * 配置「区：旁观者透视」（{@code wormSpectatorXray}，默认关）的客户端实现。
     *
     * <p>玩家死亡后操控"区"时仍是旁观者，而宿主的直觉系统<b>对旁观者同样出轮廓</b>
     * （观战工具）。本开关关闭（默认）时，<b>只要本地玩家此刻正维持着"区"的状态</b>，
     * 就对每个目标返回 {@code disallow()} 短路直觉着色——屏幕上不再有任何透视轮廓；
     * 停止当区（Shift 松手 / 区被打死 / 掉线，{@code WormClientControl} 会清掉操控状态）后
     * 立刻恢复原样。</p>
     *
     * <p><b>1.13.2.2 关键修正</b>：1.13.2.1 只挂了 {@code ALIVE_COMMON_BEFORE_EVENT}，
     * 而宿主 {@code InstinctManager#getInstinctHighlight} 是<b>按玩家存活与否分流</b>的：
     * 死掉的人（也就是当区的玩家）根本不走 ALIVE 那条，走的是旁观者专用的
     * {@link CommonInstinctEvents#SPECTATOR_COMMON_EVENT}——所以上版完全没拦到，
     * 当区时透视照旧。现在两条都挂（ALIVE 那条留作兜底），并在客户端
     * {@code WormInstinctXrayMixin} 上再兜一层（连"死亡惩罚白色轮廓"这种在事件<b>之前</b>
     * 就 return 的分支也一并封掉）。</p>
     *
     * <p>判断完全在客户端本地：{@link WormClientControl#isControlling()} 由
     * {@code WormCameraPayload} 维护，无需额外网络包；配置值随 {@code MozzarellaConfig} 同步。</p>
     */
    private void registerWormSpectatorXray() {
        // 旁观者路径：死亡后当区走的就是这条（上版漏掉的那条）
        CommonInstinctEvents.SPECTATOR_COMMON_EVENT.register(MozzarellaClient::wormXrayCheck);
        // 存活者路径：留作兜底（正常情况下当区的人已经不是存活者）
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::wormXrayCheck);
    }

    /** 当区且配置关闭 → 不给透视；其余一律 pass 交回宿主原逻辑。 */
    private static TrueFalseAndCustomResult<Integer> wormXrayCheck(
            net.minecraft.client.player.LocalPlayer self,
            net.minecraft.world.entity.Entity target, boolean isInstinctEnabled) {
        if (com.mozzarella.config.MozzarellaConfig.get().wormSpectatorXray) {
            return TrueFalseAndCustomResult.pass(); // 配置开：保留旁观者透视
        }
        if (!WormClientControl.isControlling()) {
            return TrueFalseAndCustomResult.pass(); // 不当区（含普通旁观）：透视照旧
        }
        return TrueFalseAndCustomResult.disallow(); // 正在当区且配置关：不给透视
    }

    // ==================== 亡命凑so【隐匿行踪·急行】窗口（Bug 187） ====================

    /**
     * Bug 187：收服务端单发的急行窗口包，记进 {@link LooseHasteWindowClientState}。
     *
     * <p>亡命凑so 每次开枪后 5 秒（可配）内，技能栏里【隐匿行踪】的名字要临时换成
     * 【隐匿行踪·急行】——换键 mixin（{@code LooseHasteWindowNameMixin}）逐帧读这份
     * 客户端账本。名字只改本地玩家自己的技能栏，所以服务端只发本人（
     * {@code LooseHasteWindowPayload}），不广播。</p>
     */
    private void registerLooseHasteWindow() {
        ClientPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.LooseHasteWindowPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> com.mozzarella.role.LooseHasteWindowClientState
                            .set(payload.player(), payload.remainingTicks(),
                                    mc.level == null ? 0L : mc.level.getGameTime()));
                });
        // 第 134 项：凑so 的【隐匿行踪·代偿】就绪标记（同样是"只改本人技能栏名字"的那类包）
        ClientPlayNetworking.registerGlobalReceiver(
                com.mozzarella.network.SoyokokodaCompensationPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> com.mozzarella.role.SoyokokodaCompensationClientState
                                .set(payload.player(), payload.armed())));
    }

    // ==================== 电梯（Bug 修复 132：起跳发包） ====================

    /** 上一 tick 是否在地面（起跳边沿检测用）。 */
    private static boolean elevatorPrevOnGround;

    /**
     * Bug 修复 132：站在电梯间上<b>按跳跃键起跳</b>的那一帧发包给服务端。
     *
     * <p>服务端靠 {@code onGround && deltaMovement.y>0} 抓起跳帧不可靠——玩家移动是客户端驱动，
     * 服务端那份 deltaMovement 常读不到向上的速度（107/132 反复复现的根因）。跳跃意图只有客户端
     * 自己知道：本 tick 按着跳跃键、上一 tick 还在地上、本 tick 已经离地 = 起跳帧，发包最准。</p>
     *
     * <p>只在"确实要向上走"时发：不是电梯间 / 没起跳都跳过。潜行下移仍由服务端边沿检测驱动
     * （潜行是持续状态键，服务端能同步，此前一直正常）。</p>
     */
    private void registerElevatorJumpSender() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (player == null || client.level == null || player.isSpectator()) {
                elevatorPrevOnGround = false;
                return;
            }
            boolean onGround = player.onGround();
            boolean jumping = player.input.jumping;
            if (jumping && elevatorPrevOnGround && !onGround) {
                net.minecraft.core.BlockPos foot = player.getBlockPosBelowThatAffectsMyMovement();
                if (client.level.getBlockState(foot).is(com.mozzarella.block.ModBlocks.ELEVATOR)) {
                    net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                            new com.mozzarella.network.ElevatorJumpPayload());
                }
            }
            elevatorPrevOnGround = onGround;
        });
    }

    // ==================== 外卖员客户端 ====================

    /** 外卖员：订单机订货界面、订单 HUD、顾客透视轮廓、摩托渲染。 */
    private void registerMeituanClient() {
        // 订单机报价 → 弹订货界面（下标回传给 SubmitOrderPayload）。
        // Bug 修复 3：界面已打开时（如职业互换后的重推）只刷新不重开。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OrderMachineEntriesPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (mc.screen instanceof OrderMachineScreen screen) {
                            screen.update(payload);
                        } else {
                            mc.setScreen(new OrderMachineScreen(payload));
                        }
                    });
                });

        // Bug 修复 119：订单机 UI 开着时职业变化的<b>静默刷新</b>——UI 开着就原地更新，
        // UI 没开（请求发出后刚关掉）就直接忽略，绝不把购买界面重新弹出来。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.OrderMachineRefreshPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (mc.screen instanceof OrderMachineScreen screen) {
                            screen.update(new com.mozzarella.network.OrderMachineEntriesPayload(
                                    payload.entries()));
                        }
                    });
                });

        // 订单快照（只发给外卖员本人）：HUD 与透视轮廓都读它
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.MeituanOrdersSyncPayload.TYPE,
                (payload, context) -> context.client().execute(() -> MeituanClientState.accept(payload)));

        // 需求 5（补接单界面）：待外卖员表态的订单 → 弹出接单界面（顾客名 / 金额 / 种类 + 接单·拒单）。
        // 请求已结束（被界面按钮处理、被右键备选操作处理、超时自动接单）时服务端推 active=false，
        // 界面自己关掉，不会停在一笔失效的请求上。
        // ⚠️ 第 136 项起服务端<b>不再</b>推这条"自动弹窗"（改成手持【接单机】右键自己开），
        // 这里留着是为了兜住旧局面（以及将来若要恢复弹窗）。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.MeituanOrderRequestPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        if (payload.active()) {
                            mc.setScreen(new MeituanOrderRequestScreen(payload));
                        } else if (mc.screen instanceof MeituanOrderRequestScreen) {
                            mc.setScreen(null);
                        }
                    });
                });

        // 第 136 项：【接单机】窗口的内容。open=true（玩家刚右键）→ 开窗；
        // open=false（接/拒一笔之后的刷新）→ 只在窗口已经开着时就地刷新，不主动弹窗。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.MeituanOrderBoardPayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    mc.execute(() -> {
                        MeituanOrderBoardClientState.accept(payload);
                        if (payload.open()) {
                            mc.setScreen(new MeituanOrderBoardScreen());
                        } else if (mc.screen instanceof MeituanOrderBoardScreen board) {
                            board.refreshFromState();
                        }
                    });
                });

        // Bug 修复 153：交付后推送的「最佳顾客」（外卖员本人右下角 HUD）
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.MeituanTopCustomerPayload.TYPE,
                (payload, context) -> context.client().execute(() ->
                        MeituanTopCustomerHud.accept(payload.customer(), payload.name(), payload.amount())));
        MeituanTopCustomerHud.register();
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT
                .register((handler, client) -> MeituanTopCustomerHud.reset());

        // 订单 HUD（右侧列表 + 倒计时）
        MeituanOrderHud.register();

        // 外卖摩托骑乘输入采集（Bug 修复 13）
        MotorcycleClientControl.register();

        // 顾客透视轮廓：挂在直觉通用事件<b>最前头</b>（BEFORE 在目标 BeSeen 判定之前跑，
        // 小透明那类"不可透视"的顾客下了单也照样被外卖员看见——他们该为下单负责）。
        io.wifi.starrailexpress.event.client.CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT
                .register((self, target, isInstinctEnabled) -> {
                    if (!(target instanceof net.minecraft.world.entity.player.Player customer)) {
                        return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.pass();
                    }
                    if (io.wifi.starrailexpress.client.SREClient.gameComponent == null
                            || !com.mozzarella.role.MeituanRole.isMeituan(
                                    io.wifi.starrailexpress.client.SREClient.gameComponent.getRole(self))) {
                        return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.pass();
                    }
                    if (!MeituanClientState.hasOrder(customer.getUUID())) {
                        return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.pass();
                    }
                    // 货已到手 = 职业色；还差取货 = 白色（裁定 6）
                    int color = MeituanClientState.customerHasGoods(customer.getUUID())
                            ? 0xFFE1E347
                            : 0xFFFFFFFF;
                    return io.wifi.starrailexpress.util.TrueFalseAndCustomResult.custom(color);
                });

        // 摩托渲染：bbmodel 网格直渲，不走 ModelPart
        net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry.register(
                com.mozzarella.entity.ModEntities.MOTORCYCLE,
                com.mozzarella.client.render.MotorcycleRenderer::new);

        // Bug 修复 119：订单机 UI 开着时职业变了 → UI 原地刷新报价，不重开不弹窗。
        // 旧实现是"职业变化 → 服务端直接推报价"，会让没开 UI（甚至没订单机）的玩家
        // 也被弹开一次购买界面（Bug 修复 61 拆掉的正是那条）。现在反过来：
        // 只有 UI 正开着时客户端才发请求，服务端用"静默刷新"包回推（见 OrderMachineItem#pushEntriesSilent）。
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || io.wifi.starrailexpress.client.SREClient.gameComponent == null) {
                lastOrderMachineRole = null;
                return;
            }
            if (!(client.screen instanceof OrderMachineScreen)) {
                lastOrderMachineRole = null; // 没开着：复位，等下次打开再比对
                return;
            }
            var role = io.wifi.starrailexpress.client.SREClient.gameComponent.getRole(client.player);
            String roleId = role == null ? null : role.identifier().toString();
            if (roleId == null) {
                return;
            }
            if (lastOrderMachineRole != null && !lastOrderMachineRole.equals(roleId)) {
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
                        new com.mozzarella.network.OrderMachineRefreshRequestPayload());
            }
            lastOrderMachineRole = roleId;
        });
    }

    /** Bug 修复 119：上一次记录到的本地职业（订单机 UI 开着时比对职业变化用）。 */
    private static String lastOrderMachineRole;

    // ==================== 三四（小骑士）客户端 HUD ====================

    /** 三四被动「第六感」右下角文本：职业色 + 绿色/红色状态。 */
    private void registerSansiClient() {
        RoleHudRenderCallback.EVENT.register(com.mozzarella.role.SansiRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.player == null
                    || client.player.isSpectator() || client.player.isCreative()) {
                return;
            }
            boolean used = com.mozzarella.role.component.SansiPlayerComponent.KEY
                    .get(client.player).usedSixthSense;
            int roleColor = 0x2244FF;
            if (SREClient.gameComponent != null) {
                var role = SREClient.gameComponent.getRole(client.player);
                if (role != null) {
                    roleColor = role.color();
                }
            }
            var font = client.font;
            Component label = Component.translatable("hud.mozzarella.sansi.sixth_sense");
            Component state = Component.translatable(
                    used ? "hud.mozzarella.sansi.sixth_sense_triggered"
                            : "hud.mozzarella.sansi.sixth_sense_ready");
            int stateColor = used ? 0xFF5555 : 0x55FF55;
            Component line = label.copy().append(" ").append(state.copy().withStyle(s -> s.withColor(stateColor)));
            context.drawString(font, line,
                    context.guiWidth() - font.width(line) - 10,
                    context.guiHeight() - 10 - font.lineHeight,
                    roleColor);
        });
    }

    /** 大剑蓄力越过「可击杀」阈值时的屏幕边缘闪光颜色（与三四主色一致的蓝），沿用宿主刀的闪光机制。 */
    private static final int GREATSWORD_FLASH_COLOR = new java.awt.Color(34, 68, 255).getRGB();
    /** 本次蓄力是否已经闪过，避免同一次蓄力里每 tick 反复触发。 */
    private boolean greatswordFlashedThisCharge = false;

    /**
     * 大剑蓄力到「可以击杀」（达到 {@link GreatswordItem#killThresholdTicks()}）的那一刻，
     * 复用宿主刀满蓄力时的屏幕边缘闪光（{@code StaminaRenderer.triggerScreenEdgeEffect}，同一套渲染），
     * 只是把颜色换成蓝色。刀是在 100% 满蓄力(onFullyCharged)时闪白，大剑的「可击杀」阈值在半蓄力，
     * 宿主没有对应回调，所以这里客户端自己检测蓄力进度、越过阈值时触发一次。
     */
    private void registerGreatswordFlash() {
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (player == null || player.isSpectator()) {
                greatswordFlashedThisCharge = false;
                return;
            }
            ItemStack using = player.getUseItem();
            if (!player.isUsingItem() || !(using.getItem() instanceof GreatswordItem greatsword)) {
                greatswordFlashedThisCharge = false; // 松手/换手/切物品 → 复位，下次蓄力可再闪
                return;
            }
            int chargedTicks = using.getUseDuration(player) - player.getUseItemRemainingTicks();
            if (!greatswordFlashedThisCharge && chargedTicks >= greatsword.killThresholdFor(player)) {
                greatswordFlashedThisCharge = true;
                io.wifi.starrailexpress.client.StaminaRenderer.triggerScreenEdgeEffect(
                        GREATSWORD_FLASH_COLOR, 300L, 0.5f);
            }
        });
    }

    // ==================== 命运少女客户端逻辑 ====================

    /** 命运少女主题色 #A0CBF5——被标记玩家在其直觉视野中的特殊光辉，及被动 HUD 文字色。 */
    private static final int COLOR_HAIQING = 0xA0CBF5;

    private void registerHaiqingClient() {
        // 标记同步包接收
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.HaiqingMarkPayload.TYPE,
                (payload, context) -> HaiqingMarkTracker.set(payload.player(), payload.marked()));

        // 刀锁同步包接收 + 刀的着色：锁着时她自己那把刀是红的
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.HaiqingKnifeLockPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> HaiqingKnifeLockTracker.set(payload.locked())));
        net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register(
                HaiqingKnifeLockTracker::tint, io.wifi.starrailexpress.index.TMMItems.KNIFE);

        // 局结束：清空标记集合与刀锁状态
        OnGameEnd.EVENT.register((level, cca) -> {
            HaiqingMarkTracker.clear();
            HaiqingKnifeLockTracker.clear();
        });

        // 命运少女的杀手直觉：被【宿命回响】标记的玩家泛起 #A0CBF5 特殊光辉
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::haiqingMarkColor);

        // 【命运创伤】（1.13 计划）：全服广播创伤者列表 → 所有杀手的直觉中显示深蓝色高亮
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.HaiqingTraumaSyncPayload.TYPE,
                (payload, context) -> context.client().execute(
                        () -> HaiqingTraumaClientState.accept(payload)));
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::haiqingTraumaColor);
    }

    /**
     * 杀手直觉高亮：处于【命运创伤】的玩家对所有杀手阵营（含杀手方中立）显示深蓝色轮廓。
     * 挂在 {@code haiqingMarkColor} 之后注册（BEFORE 事件按注册顺序短路，两者目标集合不重叠）。
     */
    private static TrueFalseAndCustomResult<Integer> haiqingTraumaColor(
            LocalPlayer self, Entity target, boolean isInstinctEnabled) {
        if (!(target instanceof Player targetPlayer) || self == null || targetPlayer == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!isInstinctEnabled || self.isSpectator() || self.isCreative()) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        if (viewerRole == null || !SREClient.gameComponent.isKillerTeamRole(viewerRole)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (HaiqingTraumaClientState.isTraumatized(targetPlayer.getUUID())) {
            int color = 0xFF000000 | (com.mozzarella.config.MozzarellaConfig.get().haiqingTraumaColor & 0xFFFFFF);
            return TrueFalseAndCustomResult.custom(color);
        }
        return TrueFalseAndCustomResult.pass();
    }

    /**
     * 杀手直觉高亮：被【宿命回响】标记的玩家对所有杀手阵营成员显示 #A0CBF5 淡蓝色光辉。
     * 标记集合已广播到所有客户端，此处按杀手阵营判定可见性；非杀手阵营一律 {@code pass()}。
     *
     * <p>Bug 修复 145：目标<b>同时被标记与创伤</b>时，本方法（先注册、先短路）返回两色
     * （标记淡蓝 ↔ 创伤深蓝）随时间渐变的光辉；仅标记则纯淡蓝，仅创伤由
     * {@code haiqingTraumaColor}（后注册）补上深蓝——两 hook 目标不再互斥。</p>
     *
     * <p>Bug 修复 188/192 曾把它改成「逐通道相加 / 通道相乘」的<b>固定色</b>；
     * Bug 193（用户定稿）改回<b>平滑往返渐变</b>：标记淡蓝 ↔ 创伤深蓝每 2 秒
     * ping-pong 一次（三角波，无跳变），alpha 恒 0xFF。</p>
     */
    private static TrueFalseAndCustomResult<Integer> haiqingMarkColor(
            LocalPlayer self, Entity target, boolean isInstinctEnabled) {
        if (!(target instanceof Player targetPlayer) || self == null || targetPlayer == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!isInstinctEnabled || self.isSpectator() || self.isCreative()) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        if (viewerRole == null
                || !SREClient.gameComponent.isKillerTeamRole(viewerRole)) {
            return TrueFalseAndCustomResult.pass();
        }
        boolean marked = HaiqingMarkTracker.isMarked(targetPlayer.getUUID());
        boolean traumatized = HaiqingTraumaClientState.isTraumatized(targetPlayer.getUUID());
        if (!marked) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!traumatized) {
            return TrueFalseAndCustomResult.custom(COLOR_HAIQING);
        }
        // Bug 193（取代 192 的"固定相乘色"，参考小骑士三四/夏目等角色的多色渐变先例）：
        // 同时被标记 + 创伤 → 标记浅蓝 ↔ 创伤深蓝之间<b>平滑往返渐变</b>。以客户端游戏刻计
        // 三角波（周期 40 tick = 2 秒，t<20 上行 / 后半下行），无跳变；alpha 恒 0xFF。
        long time = self.level() == null ? 0 : self.level().getGameTime();
        int wave = (int) (time % 40);
        float frac = wave < 20 ? wave / 20f : (40 - wave) / 20f;
        return TrueFalseAndCustomResult.custom(lerpArgb(COLOR_HAIQING,
                0xFF000000 | (com.mozzarella.config.MozzarellaConfig.get().haiqingTraumaColor & 0xFFFFFF), frac));
    }

    /**
     * Bug 193：两色 ARGB 线性插值（两端均为不透明 RGB，直接按分量插值即可），
     * 用于"标记 + 创伤"同存时的直觉高亮色随时间的往返渐变。
     *
     * @param a 端点色（ARGB，如 {@link #COLOR_HAIQING} 标记浅蓝）
     * @param b 端点色（ARGB，如创伤深蓝）
     * @param t 插值系数，0f = 纯 a，1f = 纯 b
     * @return 插值后的 ARGB（alpha 恒 0xFF）
     */
    private static int lerpArgb(int a, int b, float t) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    // ==================== 古明地恋客户端逻辑 ====================

    private void registerKoishiClient() {
        // 暴露同步包接收
        ClientPlayNetworking.registerGlobalReceiver(ExposureSyncPayload.TYPE, (payload, context) -> {
            if (payload.exposed()) {
                KoishiExposureTracker.markExposed(payload.koishi(), payload.observer());
            } else {
                KoishiExposureTracker.markUnexposed(payload.koishi(), payload.observer());
            }
        });

        // 局结束：清理暴露数据
        OnGameEnd.EVENT.register((level, cca) -> {
            KoishiExposureTracker.clear();
            KoishiRole.SAVED_EXPOSURES.clear();
        });

        // 局开始检测：清空跨局残留的暴露/标记数据（非主机客户端唯一清理路径）
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register((self, target, isInstinctEnabled) -> {
            if (SREClient.gameComponent != null && SREClient.gameComponent.isRunning()) {
                if (!wasGameRunning) {
                    KoishiExposureTracker.clear();
                    HaiqingMarkTracker.clear();
                    wasGameRunning = true;
                }
            } else {
                wasGameRunning = false;
            }
            return TrueFalseAndCustomResult.pass();
        });

        // 古明地恋的杀手直觉：乘客阵营走专属着色（已暴露=红紫渐变 / 近距=粉 / 远距=淡绿），
        // 杀手与各类中立 pass 交回宿主、与普通杀手看到的颜色完全一致
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::koishiInstinctColor);

        // 集群的直觉：抱团半径（clusterProximityBlocks，默认 8 格）内的其他集群显示红棕色，
        // 与冷却重置/孤立惩罚的生效范围一致——一眼看出谁还在抱团圈内。范围外交回宿主着色。
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::clusterInstinctColor);

        // 富士犯的直觉（1.14.0.0）：按职业 id 注册宿主的 RoleInstinctEvents——
        // 40 格内、被喂过苹果的玩家苹果红、其余灰色；与宿主纵火犯同一套写法。
        // 顺带它是"本局有没有富士犯"的判断来源（客户端物品材质替换要用）。
        com.mozzarella.client.OilCanApplesClient.register();

        // 宝生玛格（1.14.0.0）：右下角【魔力】计数；「痕迹」的直觉轮廓走
        // HoushouMargoTraceInstinctMixin + HoushouMargoTraceCandidateMixin（宿主那条白名单也要放行）。
        com.mozzarella.client.HoushouMargoClient.register();

        // 二阶堂希罗（1.14.0.0 B4）：既视感 HUD + 「希罗的手机」界面（数据整块由服务端发来）
        com.mozzarella.client.HiroDejaVuHud.register();
        // 2.4.1：目击上报（尸体 / 活人）——手机的骷髅头靠它
        com.mozzarella.client.HiroSightWatcher.register();
        // 手机的情报包：解析成条目后开界面（上一局的名字 / 房间号 / 修饰符）
        //
        // ⚠️ 这条接收器是"收到就开界面"——所以服务端<b>只允许在希罗自己右键手机时</b>发这个包
        //    （NikaidoHiroLogic#sendPhone）。2.4.1 里曾在"骷髅头状态变化"时主动推过一份，
        //    结果任何一次目击都会替她把手机界面弹开（用户实测报的 bug），2.4.3 起已删掉那个推送。
        ClientPlayNetworking.registerGlobalReceiver(com.mozzarella.network.HiroPhonePayload.TYPE,
                (payload, context) -> {
                    Minecraft mc = context.client();
                    var entries = com.mozzarella.client.HiroPhoneScreen.parse(payload.data());
                    boolean showRoles = com.mozzarella.client.HiroPhoneScreen.showRoles(payload.data());
                    mc.execute(() -> mc.setScreen(
                            new com.mozzarella.client.HiroPhoneScreen(entries, showRoles)));
                });

        // 堕化犹大的直觉：还差一层就会被暗影标记杀死的人显示为黄色预警。
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register(MozzarellaClient::judasInstinctColor);

        // 隐身时隐藏手持物品
        AllowItemShowInHand.EVENT.register((player, itemStack, mainHand) -> {
            if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
                return null;
            }
            SRERole role = SREClient.gameComponent.getRole(player);
            if (role != null && KoishiRole.isKoishiLike(role)) {
                if (player.hasEffect(MobEffects.INVISIBILITY)) {
                    return ItemStack.EMPTY;
                }
            }
            return null;
        });

        // 右下角集群共享生命数 HUD。宿主技能面板锚定 guiHeight()-panelH-20，底部留着 20px 空隙，
        // 这里画在该空隙内（与恋恋的无聊倒计时同一行位），不会和技能面板重叠。
        // 生命数由服务端 ClusterRole#serverTick 写进 SREAbilityPlayerComponent#status 同步过来。
        RoleHudRenderCallback.EVENT.register(ClusterRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.player == null
                    || client.player.isSpectator() || client.player.isCreative()) {
                return;
            }
            int lives = SREAbilityPlayerComponent.KEY.get(client.player).status;
            if (lives < 0) {
                return; // 未开局 / 队伍未登记
            }
            var font = client.font;
            Component text = Component.translatable("hud.mozzarella.cluster.lives", lives);
            context.drawString(font, text,
                    context.guiWidth() - font.width(text) - 10,
                    context.guiHeight() - 10 - font.lineHeight,
                    ClusterRole.COLOR);
        });

        // 右下角"无聊"倒计时 HUD（普通恋恋与恋跳·古明地恋共用同一渲染）
        RoleHudRenderCallback.EVENT.register(KoishiRole.ID, MozzarellaClient::koishiBoredomHud);
        RoleHudRenderCallback.EVENT.register(com.mozzarella.role.LooseKoishiRole.ID,
                MozzarellaClient::koishiBoredomHud);

        // 恋跳·古明地恋（1.13）：隔墙时互相透视——两恋跳恋之间"无视线（有墙等遮挡）"才显示轮廓；
        // 无遮挡时按正常被动（4 格外不可见，进 4 格照常暴露）；已暴露/安全时间内本来就能看见，
        // 不需要透视轮廓。挂在直觉通用事件最前头（BEFORE），与外卖员顾客透视同一通道。
        CommonInstinctEvents.ALIVE_COMMON_BEFORE_EVENT.register((self, target, isInstinctEnabled) -> {
            if (!(target instanceof Player other) || self == null || other == self) {
                return TrueFalseAndCustomResult.pass();
            }
            if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
                return TrueFalseAndCustomResult.pass();
            }
            if (self.isSpectator() || self.isCreative()) {
                return TrueFalseAndCustomResult.pass();
            }
            SRERole viewerRole = SREClient.gameComponent.getRole(self);
            if (viewerRole == null || !com.mozzarella.role.LooseKoishiRole.isLooseKoishi(viewerRole)) {
                return TrueFalseAndCustomResult.pass();
            }
            SRERole targetRole = SREClient.gameComponent.getRole(other);
            if (targetRole == null || !com.mozzarella.role.LooseKoishiRole.isLooseKoishi(targetRole)) {
                return TrueFalseAndCustomResult.pass();
            }
            if (!io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(other)) {
                return TrueFalseAndCustomResult.pass();
            }
            // 安全时间内被动不隐身（普通恋恋也一样）→ 本来就能看见，不需要透视轮廓
            if (self.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME)) {
                return TrueFalseAndCustomResult.pass();
            }
            // 已暴露过（这具恋跳恋暴露给过自己，正常可见）→ 不需要透视轮廓
            if (KoishiExposureTracker.isExposed(other.getUUID(), self.getUUID())) {
                return TrueFalseAndCustomResult.pass();
            }
            // 有视线（无遮挡）→ 按正常被动，不透视
            if (self.hasLineOfSight(other)) {
                return TrueFalseAndCustomResult.pass();
            }
            return TrueFalseAndCustomResult.custom(COLOR_LIGHT_GREEN);
        });
    }

    /** 恋恋系"无聊"倒计时 HUD（普通恋恋 + 恋跳·古明地恋共用）。 */
    private static void koishiBoredomHud(io.wifi.utils.client.betterrender.FakeGuiGraphics context,
            net.minecraft.client.DeltaTracker tickCounter) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.player == null) {
            return;
        }
        if (client.player.isSpectator() || client.player.isCreative()) {
            return;
        }
        int sec = SREAbilityPlayerComponent.KEY.get(client.player).status;
        if (sec <= 0) {
            return;
        }
        var font = client.font;
        Component text = Component.translatable("hud.mozzarella.koishi.boredom", sec);
        context.drawString(font, text,
                context.guiWidth() - font.width(text) - 10,
                context.guiHeight() - 10 - font.lineHeight,
                COLOR_LIGHT_GREEN);
        if (sec <= 30) {
            Component warn = Component.translatable("hud.mozzarella.koishi.boredom_warn");
            int w = font.width(warn);
            context.drawString(font, warn,
                    context.guiWidth() / 2 - w / 2,
                    context.guiHeight() - 60,
                    COLOR_RED);
        }
    }

    /**
     * 古明地恋看向他人的直觉高亮颜色（宿主新 API：{@code ALIVE_EVENT}，返回
     * {@link TrueFalseAndCustomResult}）。{@code pass()} 表示不干预、走宿主默认；{@code custom(color)}
     * 返回自定义颜色。
     */
    /** 暗影标记预警色：再挨一下就会死的人。 */
    private static final int JUDAS_MARK_WARNING = 0xFFD400;

    /**
     * 堕化犹大的杀手直觉着色：把"还差一层就死"的人染黄。
     *
     * <p>门槛跟着【长子名分】走——没带时 3 层致死、于是 2 层起预警；带了则 2 层致死、1 层就预警。
     * 换句话说黄色恒定表示"再补一刀就没了"。</p>
     *
     * <p>是否持有长子名分直接查自己背包即可，不必让服务端同步：那是观察者自己的物品。</p>
     */
    private static TrueFalseAndCustomResult<Integer> judasInstinctColor(
            LocalPlayer self, Entity target, boolean isInstinctEnabled) {
        if (!(target instanceof Player targetPlayer) || self == null || targetPlayer == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning() || !isInstinctEnabled) {
            return TrueFalseAndCustomResult.pass();
        }
        if (self.isSpectator() || self.isCreative()) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        if (viewerRole == null || !viewerRole.identifier().equals(
                com.mozzarella.role.JudasRole.ID)) {
            return TrueFalseAndCustomResult.pass();
        }

        // 2.4.0：长子名分不再把致死层数降到 2，预警阈值恒等于 judasMarksToKill。
        // 这里必须跟着服务端一起改，否则"黄色预警"会比实际致死早起一层，成了假情报。
        int threshold = com.mozzarella.config.MozzarellaConfig.get().judasMarksToKill;
        int marks = com.mozzarella.role.JudasShadowClientState.marksOn(targetPlayer.getUUID());
        if (marks >= Math.max(1, threshold - 1)) {
            return TrueFalseAndCustomResult.custom(JUDAS_MARK_WARNING);
        }
        return TrueFalseAndCustomResult.pass();
    }

    /**
     * 背包里是否有【长子名分】。
     *
     * <p>2.4.0 起直觉预警不再看这一项（致死层数恒为 {@code judasMarksToKill}，长子名分的收益
     * 挪到失明光环与噬影加时上），原有的一整套"按 tick 缓存扫描"随之删除。</p>
     */
    private static boolean hasBirthright(LocalPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(com.mozzarella.item.ModItems.BIRTHRIGHT)) {
                return true;
            }
        }
        return false;
    }

    /** 1.13.0.4 优化：{@link #hasBirthright} 整包扫描按 tick 缓存——同一 tick 内物品栏不会变，
     * 直觉重算（~4Hz×每目标）不再重复扫 36 格背包，每 tick 最多扫一次。 */
    private static long birthrightCacheTick = Long.MIN_VALUE;
    private static boolean birthrightCached;

    private static boolean birthrightOf(LocalPlayer player) {
        long tick = player.level() == null ? 0L : player.level().getGameTime();
        if (tick != birthrightCacheTick) {
            birthrightCached = hasBirthright(player);
            birthrightCacheTick = tick;
        }
        return birthrightCached;
    }


    private static TrueFalseAndCustomResult<Integer> koishiInstinctColor(
            LocalPlayer self, Entity target, boolean isInstinctEnabled) {
        if (!(target instanceof Player targetPlayer)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (self == null) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        if (viewerRole == null || !KoishiRole.isKoishiLike(viewerRole)) {
            return TrueFalseAndCustomResult.pass();
        }
        if (targetPlayer == self) {
            return TrueFalseAndCustomResult.pass();
        }
        // 遵循杀手直觉开关（与正常杀手一致）
        if (!isInstinctEnabled) {
            return TrueFalseAndCustomResult.pass();
        }
        // 旁观者 / 创造：使用 SRE 默认直觉
        if (self.isSpectator() || self.isCreative()) {
            return TrueFalseAndCustomResult.pass();
        }

        SRERole targetRole = SREClient.gameComponent.getRole(targetPlayer);
        // 小透明（noellesroles:ghost）：不在这里处理——本事件只负责"提前给颜色"，
        // 而宿主 InstinctManager#getInstinctHighlight 只认 isCustom()，返回 no()/pass() 都会继续
        // 走宿主默认分支、仍可能画出轮廓。真正的拦截在 KoishiInstinctGhostMixin（HEAD 短路 → 无高亮）。
        // 杀手阵营 / 杀手方中立：黑色高亮，与红紫渐变平民明确区分
        if (targetRole != null && SREClient.gameComponent.isKillerTeamRole(targetRole)) {
            return TrueFalseAndCustomResult.custom(0x000000);
        }
        // 安全时间内所有玩家淡绿色
        if (self.hasEffect(ModEffects.SAFE_TIME)) {
            return TrueFalseAndCustomResult.custom(COLOR_LIGHT_GREEN);
        }
        // 已暴露（服务端 packet 同步——按 (恋恋, 观察者) 对，多恋跳恋同局互不串台）：纯红
        if (KoishiExposureTracker.isExposed(self.getUUID(), targetPlayer.getUUID())) {
            return TrueFalseAndCustomResult.custom(koishiExposedGradient());
        }
        // 被动无效半径按【水平距离】判定，与服务端 KoishiRole#serverTick 同口径——此前这里用三维距离，
        // 垂直高差大时（楼上楼下）会把已进入可暴露范围的观察者显示成"安全"的淡绿，粉色预警失效。
        if (!KoishiVision.withinHorizontalRange(self, targetPlayer, KoishiRole.passiveRadius())) {
            return TrueFalseAndCustomResult.custom(COLOR_LIGHT_GREEN);
        }
        // 观察者正看着恋恋（朝向 + 无遮挡）→ 暴露（红紫渐变），否则粉
        return TrueFalseAndCustomResult.custom(
                KoishiVision.canSee(targetPlayer, self) ? koishiExposedGradient() : COLOR_SAFORI_PINK);
    }

    /**
     * 集群看向其他集群的直觉高亮：处于抱团半径
     * （{@link com.mozzarella.config.MozzarellaConfig#clusterProximityBlocks}，默认 8 格）内的队友显示
     * {@link #COLOR_CLUSTER_NEAR} 红棕色；范围外 {@code pass()} 交回宿主按普通杀手着色。
     * 该半径与"冷却重置 / 孤立惩罚"的判定是同一个配置，所以颜色直接反映抱团机制是否生效。
     */
    private static TrueFalseAndCustomResult<Integer> clusterInstinctColor(
            LocalPlayer self, Entity target, boolean isInstinctEnabled) {
        if (!(target instanceof Player targetPlayer) || self == null || targetPlayer == self) {
            return TrueFalseAndCustomResult.pass();
        }
        if (!isInstinctEnabled || self.isSpectator() || self.isCreative()) {
            return TrueFalseAndCustomResult.pass();
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return TrueFalseAndCustomResult.pass();
        }
        SRERole viewerRole = SREClient.gameComponent.getRole(self);
        SRERole targetRole = SREClient.gameComponent.getRole(targetPlayer);
        if (viewerRole == null || targetRole == null
                || !viewerRole.identifier().equals(ClusterRole.ID)
                || !targetRole.identifier().equals(ClusterRole.ID)) {
            return TrueFalseAndCustomResult.pass();
        }
        double radius = MozzarellaConfig.get().clusterProximityBlocks;
        if (self.distanceToSqr(targetPlayer) > radius * radius) {
            return TrueFalseAndCustomResult.pass(); // 抱团圈外：交回宿主按普通杀手着色
        }
        return TrueFalseAndCustomResult.custom(COLOR_CLUSTER_NEAR);
    }
}
