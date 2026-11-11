package com.mozzarella.role;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.HiroPhonePayload;
import com.mozzarella.network.HiroSightPayload;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;

/**
 * 二阶堂希罗的全部事件接线（B4；alpha.31 第 111~118 项复核后重写）。
 *
 * <h3>【死亡回溯·情报收集】</h3>
 * <p>开局发一部「希罗的手机」（{@link ModItems#HIRO_PHONE}，右键弹界面）。
 * 手机里的内容是<b>本局</b>开局定稿的那份情报（名字 / 房间号 / 修饰符）——
 * 见 {@link HiroIntel}；"上一局"那套只作为 5% 的彩蛋出现（并额外显示职业）。</p>
 *
 * <h3>【死亡回溯·既视感】（第 114~117 项改口径）</h3>
 * <ul>
 *   <li><b>不再是宿主的被动</b>：宿主会把被动名画在右下角技能栏里，而用户不要那一行
 *       （第 114 项）。现在挂在<b>我们自己的每刻任务</b>上，判定节气 10 刻一次。</li>
 *   <li><b>触发 = 落单且附近有人</b>：半径 {@code hiroDejaVuWarnRadiusBlocks} 格内其他存活玩家
 *       不少于 {@code hiroDejaVuMinOthers}（默认 1）且不多于 {@code hiroDejaVuMaxOthers}（默认 2）；
 *       完全没人不算"附近有人"，不提示（第 115 项）。</li>
 *   <li><b>增强 = 墙后有人</b>：警告期间，半径 {@code hiroDejaVuStrongRadiusBlocks} 格内
 *       有隔着墙（{@code hasLineOfSight} 为假）的玩家 → 档位 2。</li>
 *   <li><b>退化不重复提示</b>：只在<b>升级</b>（0→1、1→2）时提示一次；从"墙后有人"退回
 *       "附近有人"是降级，不再重复喊那句"附近有人"（第 115 项）。</li>
 *   <li><b>触发间隔</b>：从"附近有人"退化到"仅落单"（人数跌到门槛以下）时进入
 *       {@code hiroDejaVuCooldownSeconds}（默认 5 秒）的冷却，期间不再触发——
 *       免得贴着门槛来回走就反复报警（第 116 项）。</li>
 *   <li><b>倒计时按真实刻数走</b>：原先挂在宿主的被动上（10 刻才回调一次）却每回调加 1，
 *       于是显示的时间比真实时间慢十倍（第 117 项）。</li>
 * </ul>
 *
 * <h3>【死亡回溯·局限性】</h3>
 * <p>投稿表那条是"她死后不影响对局"，属于否定式裁定，没有代码要写。</p>
 */
public final class NikaidoHiroLogic {

    /** 既视感判定间隔（刻）：每 10 刻（半秒）判一次；<b>倒计时按每刻累加</b>，与它无关。 */
    private static final int DEJA_VU_INTERVAL = 10;

    /**
     * 2.4.1【存活状况查询】：手机里打上骷髅头的玩家（＝"被目击到了尸体"）。
     *
     * <p>判据是<b>被人看见的尸体</b>而不是"死了没有"：假尸体（葬仪 / 亡语杀手 / 任何能造假尸的职业）
     * 也会把主人打进这张表，而希罗<b>亲眼看见本人还活着</b>时再把对应条目摘掉——
     * 这正是需求里"假尸体也算、看到真人就解除"的那套规则。</p>
     */
    private static final Set<UUID> SKULLS = new HashSet<>();

    private NikaidoHiroLogic() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, path);
    }

    /** 开局携带的那部手机（显示名走 {@code ITEM_NAME}，不带斜体）。 */
    public static ItemStack phone() {
        ItemStack stack = ModItems.HIRO_PHONE.getDefaultInstance();
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.mozzarella.hiro_phone"));
        return stack;
    }

    /** 2.4.1 新增的初始物品「希罗的钢笔」（同样对他人不可见）。 */
    public static ItemStack pen() {
        ItemStack stack = ModItems.HIRO_PEN.getDefaultInstance();
        stack.set(DataComponents.ITEM_NAME, Component.translatable("item.mozzarella.hiro_pen"));
        return stack;
    }

    public static void register(SRERole role) {
        // 1) 拿到职业：重置既视感
        // 第 244 项（用户 2026/10/2）：手机不再在这里手动发——改由 NikaidoHiroRole#getDefaultItems()
        // 声明，宿主的 ModdedRoleAssigned 会自动发放（职业介绍界面的「初始物品」也才看得到手机）。
        ModdedRoleAssigned.EVENT.register((player, assigned) -> {
            if (!NikaidoHiroRole.isNikaidoHiro(assigned)) {
                return;
            }
            HiroDejaVuData data = HiroDejaVuData.of(player);
            if (data != null) {
                data.reset();
            }
        });

        // 2) 每刻：既视感（判定每 10 刻一次）+ 情报采样节拍
        ServerTickEvents.END_SERVER_TICK.register(NikaidoHiroLogic::serverTick);

        // 3) 开局翻页 / 结算收尾（2.4.1：同时清空「存活状况查询」的骷髅头记录）
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> {
            HiroIntel.onGameStart(level.getServer());
            SKULLS.clear();
        });

        // 4) 用户 2026/9/30 追加的检查：轮选类模式（闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者）
        //    在 initializeGame 里先给全员塞 CUSTOM_PENDING 占位角色、轮选结束才发真职业，
        //    而 OnGameStarted 是**在发职业之前**触发的——手机的快照会当场冻在"全员待定"上。
        //    这个事件在那些模式里是"真职业发完"之后手动触发的，这里做一次兜底重拍
        //    （普通模式它等于"安全时间结束"，那时早已定稿，回调里会直接 return）。
        io.wifi.starrailexpress.event.OnGameTrueStarted.EVENT.register(
                level -> HiroIntel.onTrueStarted(level.getServer()));

        // 5) 2.4.1 存活状况查询：客户端目击上报（真尸体 / 隐匿假尸 / 目击活人三条走同一条包）
        ServerPlayNetworking.registerGlobalReceiver(HiroSightPayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> onSight(context.player(), payload.target(), payload.alive())));
    }

    private static void serverTick(MinecraftServer server) {
        boolean judgeTick = server.getTickCount() % DEJA_VU_INTERVAL == 0;
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 第 141 项（用户 9/30）：既视感窗口按"**对局开始后**的刻数"算，而不是"她拿到这份职业之后"。
        // 此前 elapsedTicks 由玩家自己的 tick 累加、又在 ModdedRoleAssigned 里被清零，于是
        // 中后期才变成希罗的人也能从头享受 4 分钟。改成一个全服统一的时钟（宿主开局归零的那份）。
        int roundElapsed = (int) io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY
                .get(server.overworld()).getTicksFromGameStart();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!HiroIntel.isHiro(player)) {
                continue;
            }
            HiroDejaVuData data = HiroDejaVuData.of(player);
            if (data == null) {
                continue;
            }
            data.setRoundElapsed(roundElapsed);
            data.tickCooldowns(); // 第 154 项：冷却按刻走，HUD 才是 0.1 秒步进
            // 第 258 项（用户 10/2 复核）：回人群进度也改成**每刻**推进、0.1 秒同步
            // （原来是塞在 10 刻一次的判定里 += 10，HUD 每跳 0.5 秒，用户："步长改为 0.1"）。
            // 只影响显示精度：阈值仍是按刻比对，累计速率一 tick 一 tick 与原来一致。
            // ⚠️ "此刻在不在人群里" 用的仍是判定拍写下的 data.crowdNow（10 刻刷新一次），
            // 所以起停最多晚 0.5 秒——计数本身是每刻连续的，HUD 看到的 0.1 步进不受影响。
            data.tickCrowd(cfg.hiroDejaVuMode == 1 && !data.passiveEnabled && data.crowdNow);
            if (judgeTick) {
                judgeDejaVu(player, data);
            }
        }
        HiroIntel.tick(server);
        tickPen(server);
    }

    // ==================== 2.4.1【希罗的钢笔】 ====================

    /**
     * 钢笔：放在物品栏里就生效，每 {@code hiroPenIntervalSeconds}（默认 15）秒报一次
     * 「最近的存活玩家距离自己多远」。
     *
     * <p>只报距离、不报名：需求要的是"知道附近有没有人、离多远"，报名字等于白送一堆情报。
     * 判定只认<b>存活且在场</b>的玩家（旁观/死亡/掉线都不算）。</p>
     */
    private static void tickPen(MinecraftServer server) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int interval = Math.max(1, cfg.hiroPenIntervalSeconds) * 20;
        if (server.getTickCount() % interval != 0) {
            return;
        }
        for (ServerPlayer hiro : server.getPlayerList().getPlayers()) {
            if (!HiroIntel.isHiro(hiro) || !GameUtils.isPlayerAliveAndSurvival(hiro)
                    || !carries(hiro, ModItems.HIRO_PEN)) {
                continue;
            }
            ServerPlayer nearest = null;
            double best = Double.MAX_VALUE;
            for (ServerPlayer other : server.getPlayerList().getPlayers()) {
                if (other == hiro || !GameUtils.isPlayerAliveAndSurvival(other)) {
                    continue;
                }
                double d = other.distanceTo(hiro);
                if (d < best) {
                    best = d;
                    nearest = other;
                }
            }
            Component text = nearest == null
                    ? Component.translatable("message.mozzarella.nikaido_hiro.pen_no_one")
                    : Component.translatable("message.mozzarella.nikaido_hiro.pen_nearest",
                            Math.round(best));
            hiro.displayClientMessage(text.copy().withStyle(ChatFormatting.GRAY), true);
        }
    }

    /** 背包里有没有这件东西（只看物品本身，不碰 components）。 */
    private static boolean carries(ServerPlayer player, net.minecraft.world.item.Item item) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    // ==================== 2.4.1【存活状况查询】 ====================

    /**
     * 收到一次目击上报。
     *
     * @param alive false = 看见某个人的尸体（真尸/假尸都算）；true = 希罗本人看见这个人还活着
     */
    public static void onSight(ServerPlayer witness, UUID target, boolean alive) {
        if (witness == null || target == null || !GameUtils.isPlayerAliveAndSurvival(witness)) {
            return;
        }
        if (!(witness.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        if (alive) {
            // 解除骷髅头：只有希罗本人看到"本人还活着"才算，而且服务端要复核（别让客户端瞎报）
            if (!HiroIntel.isHiro(witness)) {
                return;
            }
            ServerPlayer alivePlayer = level.getServer().getPlayerList().getPlayer(target);
            if (alivePlayer == null || !GameUtils.isPlayerAliveAndSurvival(alivePlayer)) {
                return;
            }
            if (SKULLS.remove(target)) {
                pushPhone(level.getServer());
            }
            return;
        }
        // 打上骷髅头：目击者不能是杀手阵营 / 杀手方中立（需求原话）
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(level);
        if (SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(witness))) {
            return;
        }
        if (SKULLS.add(target)) {
            pushPhone(level.getServer());
        }
    }

    /** 骷髅头有变化时，把新数据推给在线的希罗（她的手机重开时也是读这份）。 */
    private static void pushPhone(MinecraftServer server) {
        if (server == null) {
            return;
        }
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (HiroIntel.isHiro(p)) {
                sendPhone(p);
            }
        }
    }

    // ==================== 手机 ====================

    /** 把手机要显示的那份情报发给他（客户端据此开界面）。 */
    public static void sendPhone(ServerPlayer hiro) {
        HiroIntel.Result result = HiroIntel.phoneEntries();
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("showRoles", result.showRoles());
        ListTag list = new ListTag();
        for (HiroIntel.Entry entry : result.entries()) {
            CompoundTag item = new CompoundTag();
            item.putUUID("uuid", entry.uuid());
            item.putString("name", entry.name());
            item.putInt("room", entry.room());
            // 第 179 项（用户 9/30）：职业带上翻译键，客户端按自己的语言解析（服务端只会给英文）
            item.putString("roleKey", entry.roleKey() == null ? "" : entry.roleKey());
            item.putString("role", entry.role() == null ? "" : entry.role());
            item.putInt("roleColor", entry.roleColor());
            // 第 180 项：没被挑中的人连修饰符都不发出去，客户端显示淡灰「未知」。
            // 第 199 项（用户 10/1）：**彩蛋（上一局）模式下全部正常显示**——上一局的修饰符
            // 已经记全了（见 HiroIntel#snapshot），这里按 showRoles 一并放行，不留"未知"。
            boolean reveal = result.showRoles() || entry.modsShown();
            item.putBoolean("modsShown", reveal);
            ListTag mods = new ListTag();
            for (HiroIntel.Mod mod : reveal ? entry.modifiers() : java.util.List.<HiroIntel.Mod>of()) {
                CompoundTag mo = new CompoundTag();
                mo.putString("key", mod.key() == null ? "" : mod.key());
                mo.putString("name", mod.text() == null ? "" : mod.text());
                mo.putInt("color", mod.color());
                mods.add(mo);
            }
            item.put("mods", mods);
            // 2.4.1【存活状况查询】：这位玩家是否已经被目击到尸体（客户端据此画骷髅头）
            item.putBoolean("dead", SKULLS.contains(entry.uuid()));
            list.add(item);
        }
        tag.put("players", list);
        ServerPlayNetworking.send(hiro, new HiroPhonePayload(tag));
    }

    // ==================== 【死亡回溯·既视感】 ====================

    private static void judgeDejaVu(ServerPlayer hiro, HiroDejaVuData data) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int window = Math.max(1, cfg.hiroDejaVuWindowSeconds) * 20;
        // 第 156 项（用户 9/30）：安全时间内不触发既视感（宿主开局那 30 秒）
        boolean safeTime = hiro.hasEffect(org.agmas.noellesroles.init.ModEffects.SAFE_TIME);
        if (data.elapsedTicks > window || safeTime || !GameUtils.isPlayerAliveAndSurvival(hiro)) {
            data.set(HiroDejaVuData.PHASE_NONE);
            data.setMood(HiroDejaVuData.MOOD_NONE);
            // 第 268 项（用户 2026/10/2）：宽容档把 lastMood 当作"**本段里到过不安**"的记忆，
            // 而这条早退（窗口结束 / 安全时间 / 已阵亡）同样等于"整段结束"——一并清掉，
            // 免得换了局却漏走 reset() 时，新的一段一上来就顶着上一段那份"不安"。
            data.lastMood = HiroDejaVuData.MOOD_NONE;
            data.sustainTicks = 0;
            return;
        }

        double warn = Math.max(1, cfg.hiroDejaVuWarnRadiusBlocks);
        double strong = Math.max(1, cfg.hiroDejaVuStrongRadiusBlocks);
        // 第 260 项：半径的平方不再预先算（判定统一走 withinRadius 的"水平距离 + 竖直容差"）
        int minOthers = Math.max(0, cfg.hiroDejaVuMinOthers);
        int maxOthers = Math.max(minOthers, cfg.hiroDejaVuMaxOthers);
        boolean requireSight = cfg.hiroDejaVuCrowdRequireSight;

        int others = 0;
        int crowd = 0; // "人群中"的人数：人群判定半径内 + 在视野锥里 + 按配置是否要求视线
        boolean throughWall = false;
        // 第 260 项（用户 2026/10/2）：三个半径判定都改成"**水平距离**照旧用半径 + 竖直方向只允许
        // ±{@code hiroDejaVuVerticalToleranceBlocks} 格"，免得楼上楼下的人被算进"附近有人/人群中/隔墙"。
        // 水平那一半照古明地恋的 {@code KoishiVision#withinHorizontalRange} 同一套写法（只算 X/Z）。
        double verticalTolerance = Math.max(0, cfg.hiroDejaVuVerticalToleranceBlocks);
        net.minecraft.world.phys.Vec3 look = hiro.getViewVector(1.0f).normalize();
        for (ServerPlayer other : hiro.serverLevel().players()) {
            if (other == hiro || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            double distance = other.distanceToSqr(hiro);
            boolean sight = hiro.hasLineOfSight(other);
            if (withinRadius(hiro, other, warn, verticalTolerance)) {
                others++;
            }
            // 第 148 项（用户 9/30）："回到人群中"要的是**真的看得见人**——
            // 除了半径与（可配的）视线，还要求对方在自己<b>前方约 ±70° 的视野锥</b>里。
            // 旧实现只按半径 + 视线算，于是背对着人群站也能一直攒"放松"进度。
            boolean inFront = false;
            if (distance > 1.0e-6) {
                net.minecraft.world.phys.Vec3 toOther =
                        other.position().subtract(hiro.position()).normalize();
                inFront = look.dot(toOther) > 0.35;
            }
            if (withinRadius(hiro, other, HiroDejaVuData.crowdRadius(), verticalTolerance)
                    && inFront && (!requireSight || sight)) {
                crowd++;
            }
            // 第 146 项（用户 9/30）："隔着墙"改成"中间隔着一堵**合格的墙**"——
            // 高 2 格的不透明方块、厚度不超过连续 2 格（1 格高的栅栏、窗户、玻璃一律不算）。
            if (withinRadius(hiro, other, strong, verticalTolerance) && blockedByWall(hiro, other)) {
                throughWall = true;
            }
        }

        // 第 115 项：完全没人（低于下限）不算"附近有人"
        boolean nearby = others >= minOthers && others <= maxOthers;
        judge(hiro, data, cfg, nearby, throughWall, crowd);
    }

    /**
     * 第 260 项（用户 2026/10/2）：半径判定 = <b>水平距离 ≤ 半径</b> 且 <b>竖直差 ≤ 容差</b>。
     *
     * <p>水平那一半与古明地恋的 {@code KoishiVision#withinHorizontalRange} 完全同一套写法
     * （只算 X/Z，不看 Y），额外加上一条高度限制，用来避免"楼上/楼下隔着一层楼"被算成附近有人——
     * 那正是用户实测到的误触发。容差取 {@code hiroDejaVuVerticalToleranceBlocks}（默认 2 格：
     * 同层走动、上下半砖、跳一下都在范围内，而正常楼层间距 ≥3 格就不会串味）。</p>
     */
    private static boolean withinRadius(ServerPlayer hiro, ServerPlayer other, double radius,
            double verticalTolerance) {
        double dx = other.getX() - hiro.getX();
        double dz = other.getZ() - hiro.getZ();
        if (dx * dx + dz * dz > radius * radius) {
            return false;
        }
        return Math.abs(other.getY() - hiro.getY()) <= verticalTolerance;
    }

    /**
     * 第 146 项（用户 9/30口径）：两点之间是否存在一堵"合格的墙"。
     *
     * <p>判定分三步：</p>
     * <ol>
     *   <li>沿"眼睛 → 眼睛"的连线按 0.25 格采样，挑出挡住视线的方块；</li>
     *   <li>这些方块必须是<b>不透明</b>的（{@code canOcclude} 且真有碰撞体积）——
     *       窗户、玻璃、栏杆、活板门这些"看得穿或只有薄薄一片"的东西不算；</li>
     *   <li>墙体要<b>高 2 格以上</b>（挡路的那格上下至少还有一格同样不透明），且沿视线的
     *       <b>厚度不超过连续 2 格</b>（更厚就当成山体/建筑，不算"一堵墙"）。</li>
     * </ol>
     * <p>方向不参与判定：相当于"假设视野 360°"，与用户口径一致。</p>
     */
    private static boolean blockedByWall(ServerPlayer hiro, ServerPlayer other) {
        net.minecraft.world.level.Level level = hiro.level();
        net.minecraft.world.phys.Vec3 from = hiro.getEyePosition();
        net.minecraft.world.phys.Vec3 to = other.getEyePosition();
        net.minecraft.world.phys.Vec3 delta = to.subtract(from);
        double length = delta.length();
        if (length < 0.01) {
            return false;
        }
        net.minecraft.world.phys.Vec3 step = delta.scale(1.0 / length * 0.25);
        java.util.LinkedHashSet<net.minecraft.core.BlockPos> hits = new java.util.LinkedHashSet<>();
        for (double t = 0.0; t <= length; t += 0.25) {
            net.minecraft.core.BlockPos pos =
                    net.minecraft.core.BlockPos.containing(from.add(step.scale(t / 0.25)));
            if (isOpaqueWall(level, pos)) {
                hits.add(pos);
            }
        }
        if (hits.isEmpty() || hits.size() > 2) {
            return false; // 没有墙，或者厚得不像墙
        }
        for (net.minecraft.core.BlockPos pos : hits) {
            if (!isOpaqueWall(level, pos.above()) && !isOpaqueWall(level, pos.below())) {
                return false; // 只有一格高：栅栏、矮墙、窗台之类，不算墙
            }
        }
        return true;
    }

    /** "不透明的实体方块"＝能挡住视线（{@code canOcclude}）且真的能撞到人。 */
    private static boolean isOpaqueWall(net.minecraft.world.level.Level level,
            net.minecraft.core.BlockPos pos) {
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        return state.canOcclude() && !state.getCollisionShape(level, pos).isEmpty();
    }

    // ==================== 三档判定等级（第 127/128 项） ====================

    /**
     * 判定入口，按 {@code hiroDejaVuMode} 分流：
     * <ul>
     *   <li><b>0 宽容</b>（旧行为）：触发后脱离 → 整段既视感回到"无"才进一次固定冷却（第 145 项）；
     *       内心状态在整段里只升不降、与冷却一起收尾（第 268 项，见 {@link #looseMood}）；</li>
     *   <li><b>1 标准</b>：触发后脱离 → 被动被禁用，直到"回到人群中"累计够时长才恢复；</li>
     *   <li><b>2 严苛</b>：既视感与警告各自单局只能触发一次。</li>
     * </ul>
     * <p>通用部分（三档共用）：2.5 秒蓄力 + "落单且附近有人"才触发既视感；
     * 警告是它的升级状态（即时触发）。</p>
     */
    private static void judge(ServerPlayer hiro, HiroDejaVuData data, MozzarellaConfig cfg,
            boolean nearby, boolean throughWall, int crowd) {
        int mode = Math.max(0, Math.min(2, cfg.hiroDejaVuMode));
        int sustainNeed = Math.max(0, cfg.hiroDejaVuSustainTicks);
        int resetNeed = Math.max(1, cfg.hiroDejaVuResetCount);
        int resetTicks = Math.max(0, cfg.hiroDejaVuResetSeconds) * 20;
        // 第 145 项（用户 9/30）：警告不再是"可独立触发"的东西——它永远依附于提醒，
        // 所以这里没有 independent 这个开关了（配置项 hiroDejaVuWarningIndependent 也已删除）。

        // 1) 两个"能不能触发"的开关（提前算：第 198 项起，蓄力窗口只在"可用"时计数）
        boolean dejaVuAllowed = switch (mode) {
            case 0 -> data.dejaVuCooldown <= 0;
            case 2 -> !data.triggeredNormal;
            default -> data.passiveEnabled;
        };
        // 第 145 项：警告只可能是提醒的升级（不再独立判定），所以开关与提醒一致
        boolean warnAllowed = switch (mode) {
            case 2 -> !data.triggeredWall;
            default -> dejaVuAllowed;
        };

        // 2) 蓄力：条件成立就累加，一断就清零（通用）
        //    第 198 项（用户 10/1）：冷却中 / 被禁用时**不计数**——否则冷却一结束，
        //    攒满的窗口会立刻把它顶起来（"冷却刚走完就又触发"）。
        data.sustainTicks = (dejaVuAllowed && nearby)
                ? data.sustainTicks + DEJA_VU_INTERVAL : 0;
        //    第 197 项（用户 10/1）：警告也要自己的 1.5 秒窗口（沿用同一条蓄力时长配置）——
        //    必须"提醒已经触发过"且"墙后一直有人"持续够时长，才升到 2 级。
        //    第 225 项（用户 10/1）："提醒已经触发过"改成"提醒此刻仍在显示"——旧写法用整轮标志
        //    triggeredNormal，第一段之后一进"附近有人 + 隔墙"就与提醒同步攒满，提醒那句永远被跳过；
        //    严苛档的提醒响过之后在 HUD 上恒显示（phase 可能已落回"无"），所以那一档仍认本局标志。
        boolean reminderOn = data.phase != HiroDejaVuData.PHASE_NONE
                || (mode == 2 && data.triggeredNormal);
        boolean wallSustaining = warnAllowed && nearby && throughWall && reminderOn;
        if (!wallSustaining) {
            data.wallSustainTicks = 0; // 第 225 项（用户 10/1）：累加挪到判定之后，这里只保留"一断就清零"
        }

        // 3) 冷却递减：第 154 项起改由 {@code HiroDejaVuData#tickCooldowns()} 每刻做
        //    （原来是这里每 10 刻减 10，HUD 的 0.1 秒倒计时根本跳不动）。

        // 4) 回人群进度（标准）：够人且够时长 → 被动恢复
        //    第 150 项（用户 9/30）：进度改成**累计**——中途离开人群不再清零重来
        //    （旧实现一断就归零，等于"必须连续站够 10 秒"）。
        data.crowdNow = crowd >= resetNeed; // 第 201 项：内心状态要知道"此刻还在不在人群里"
        // 第 226 项（用户 10/1）：进度只在"被动被禁用期间"累计——被动仍可用时照攒的话，
        // 一旦禁用就已经攒满，"先待够人群 → 触发既视感 → 立刻离开人群"会在下一拍就播恢复提示。
        // 第 258 项（用户 10/2）：这里的 `crowdTicks += DEJA_VU_INTERVAL` 已移除——
        // 进度改由 `HiroDejaVuData#tickCrowd(...)` **每刻**推进（0.1 秒同步），本拍只判"此刻在不在人群里"。
        // 第 226 项（用户 10/1）：恢复还要求"此刻确实在人群里"，否则提示会出现在紧张/不安的那一段里。
        if (mode == 1 && !data.passiveEnabled && data.crowdNow && data.crowdTicks >= resetTicks) {
            data.passiveEnabled = true;
            data.wallLocked = false;
            data.crowdTicks = 0;
            data.sustainTicks = 0;
            data.wallSustainTicks = 0;
            data.sync(); // 第 258 项：进度归零要立刻让 HUD 看到（否则可能停在最后的 9.9/10）
            tip(hiro, "message.mozzarella.nikaido_hiro.deja_vu_reset");
        }

        // 5) 本次显示哪一档
        int next = HiroDejaVuData.PHASE_NONE;
        boolean normalOn = dejaVuAllowed && nearby
                && (data.sustainTicks >= sustainNeed || data.phase != HiroDejaVuData.PHASE_NONE);
        if (normalOn) {
            next = HiroDejaVuData.PHASE_WARN;
        }
        // 第 197 项：提醒 → 墙后有人持续够 1.5 秒 → 升到 2 级；
        // **已经是 2 级时不再降回 1 级**（"警告必须依附于提醒，且触发后不会降至提醒"）。
        // 第 225 项（用户 10/1）：严苛档提醒一响 dejaVuAllowed 就恒为 false、normalOn 恒为 false，
        // 尾部必须补上"本局提醒已触发"，否则严苛档的【警告】一次都触发不了。
        boolean strongOn = warnAllowed && data.wallSustainTicks >= sustainNeed
                && (normalOn || data.phase == HiroDejaVuData.PHASE_STRONG
                        || (mode == 2 && data.triggeredNormal));
        if (strongOn) {
            next = HiroDejaVuData.PHASE_STRONG;
        }

        // 6) 触发记录与提示（只在升级时喊）
        //    第 197 项（用户 10/1）：警告不再有"直接静默触发 2 级"这条路了——
        //    它必须等提醒先响过（wallSustaining 的条件就写着这一条）。
        if (next == HiroDejaVuData.PHASE_STRONG && data.phase != HiroDejaVuData.PHASE_STRONG) {
            data.triggeredNormal = true;
            data.triggeredWall = true;
            announce(hiro, HiroDejaVuData.PHASE_STRONG);
        } else if (next == HiroDejaVuData.PHASE_WARN && data.phase == HiroDejaVuData.PHASE_NONE) {
            data.triggeredNormal = true;
            announce(hiro, HiroDejaVuData.PHASE_WARN);
        }

        // 7) 脱离后的处置（按等级）
        //    第 145 项：宽容档取消"警告冷却"，改为**整段结束（回到"无"）时**才让【既视感】进冷却。
        if (data.phase == HiroDejaVuData.PHASE_WARN && next != HiroDejaVuData.PHASE_WARN) {
            if (mode == 0) {
                if (next == HiroDejaVuData.PHASE_NONE) {
                    data.dejaVuCooldown = Math.max(0, cfg.hiroDejaVuCooldownSeconds) * 20;
                }
            } else if (mode == 1) {
                data.passiveEnabled = false; // 标准：脱离即禁用，回人群才恢复
            }
        }
        if (data.phase == HiroDejaVuData.PHASE_STRONG && next != HiroDejaVuData.PHASE_STRONG) {
            if (mode == 0) {
                // 第 257 项（用户 2026/10/2）：宽容档要**脱离提醒（警告半径那一圈）的范围**才进冷却。
                // 旧写法只要"不再是 2 级"就立刻开始冷却——于是警告响过之后，人从增强半径里退出来、
                // 但还站在提醒半径内（next 仍是 WARN）就已经在走冷却了，比用户口径早了一大截。
                // 现在和上面那条 WARN 分支一样，只在整段回到「无」（= 离开提醒半径）时才起算。
                if (next == HiroDejaVuData.PHASE_NONE) {
                    data.dejaVuCooldown = Math.max(0, cfg.hiroDejaVuCooldownSeconds) * 20;
                }
            } else if (mode == 1) {
                data.wallLocked = true; // 墙后只喊一次（同一轮内不再触发）
                if (next == HiroDejaVuData.PHASE_NONE) {
                    data.passiveEnabled = false;
                }
            }
        }

        data.set(next);
        // 第 225 项（用户 10/1）：警告的 1.5 秒从"提醒响的那一拍"起算——本拍也算一个增量，
        // 所以累加放在判定之后（留在判定前会晚一拍，实际变成 2 秒）。
        boolean reminderOnAfter = next != HiroDejaVuData.PHASE_NONE
                || (mode == 2 && data.triggeredNormal);
        if (warnAllowed && nearby && throughWall && reminderOnAfter) {
            data.wallSustainTicks += DEJA_VU_INTERVAL;
        }
        // 第 149 项：记下"上一次的非放松状态"，脱离人群时好落回去
        int mood = computeMood(data, mode, next);
        if (mode == 0) {
            // 第 268 项（用户 2026/10/2）：宽容档的 lastMood 改成"**本段既视感里到过不安**"的记忆本：
            //  · 心情落回「无」＝整段结束 → 记忆清零（下一次触发重新从紧张起步）；
            //  · 其余情况整体照抄当前心情即可——looseMood 保证"到过不安"这一段里返回值恒为不安
            //    （不会中途降回紧张），所以照抄不会把记忆冲掉。
            data.lastMood = mood;
        } else if (mood == HiroDejaVuData.MOOD_TENSE || mood == HiroDejaVuData.MOOD_UNEASY) {
            data.lastMood = mood;
        }
        data.setMood(mood);
    }

    /**
     * 内心状态（第 129 项）。
     *
     * <p>宽容：整段共用 {@link #looseMood} 那一条收尾逻辑——只判断"有没有"，不降级；
     * 这一段里到过警告（2 级）就一直是不安，冷却走完且没有任何显示态才回到"无"；
     * 这一档没有"放松"（第 268 项把紧张/不安两条收尾路线并成同一段代码）。</p>
     * <p>标准：触发过就一直是紧张/不安；被禁用期间若在人群中（进度 &gt; 0）显示"放松"，
     * 离开人群又退回紧张/不安；恢复（被动可用）后回到"无"。</p>
     * <p>严苛：不显示内心状态（HUD 恒为一行"就绪 / 已触发"），这里恒为"无"。</p>
     */
    private static int computeMood(HiroDejaVuData data, int mode, int phase) {
        if (mode == 2) {
            // 第 227 项（用户 10/1）：严苛档恒为一行（就绪 / 已触发），不再画内心状态——
            // 第 202 项那次"2 级触发过就补一行不安"的做法作废。
            return HiroDejaVuData.MOOD_NONE;
        }
        if (mode == 0) {
            return looseMood(data, phase); // 第 268 项：宽容档整段共用一条收尾逻辑
        }
        // 标准
        if (phase == HiroDejaVuData.PHASE_STRONG) {
            return HiroDejaVuData.MOOD_UNEASY;
        }
        if (phase == HiroDejaVuData.PHASE_WARN) {
            return HiroDejaVuData.MOOD_TENSE;
        }
        if (!data.passiveEnabled) {
            // 第 201 项（用户 10/1）：**只有"此刻还在人群里"才显示放松**。
            // 第 150 项把 crowdTicks 改成累计值之后，"进过人群"会一直留在 > 0，
            // 旧写法于是站在空地上也继续显示"放松"，不落回紧张/不安——用户实测的那个毛病。
            if (data.crowdNow) {
                return HiroDejaVuData.MOOD_RELAX;
            }
            // 第 149 项（用户 9/30）：脱离人群要落回**上次的紧张/不安**。
            // 旧实现回退到 data.mood 自己，上一刻若是"放松"就永远停在"放松（0/10 秒）"。
            if (data.lastMood == HiroDejaVuData.MOOD_UNEASY || data.lastMood == HiroDejaVuData.MOOD_TENSE) {
                return data.lastMood;
            }
            return data.mood == HiroDejaVuData.MOOD_NONE
                    ? HiroDejaVuData.MOOD_TENSE
                    : data.mood;
        }
        return HiroDejaVuData.MOOD_NONE;
    }

    /**
     * 宽容档（{@code hiroDejaVuMode = 0}）的内心状态：<b>紧张与不安共用同一条收尾逻辑</b>（第 268 项）。
     *
     * <p>先把第 145 项那条"只判断有没有、不降级"的口径写清楚——一次既视感叫<b>一段</b>：
     * 从第一次触发（紧张）起算，到【既视感】冷却走完、两个半径里都没人（显示态回到「无」）为止。
     * "本段里到过不安吗"由 {@code lastMood} 记着（见 {@code judge} 末尾的维护），于是：</p>
     *
     * <table border="1">
     *   <caption>宽容档内心状态迁移</caption>
     *   <tr><th>本段里到过不安</th><th>此刻显示态</th><th>内心状态</th></tr>
     *   <tr><td>否</td><td>提醒 / 警告</td><td>紧张</td></tr>
     *   <tr><td>是</td><td>警告</td><td>不安</td></tr>
     *   <tr><td>是</td><td>提醒（刚从警告退回来）</td><td><b>不安</b>（不再降回紧张）</td></tr>
     *   <tr><td>是</td><td>无（冷却中）</td><td><b>不安</b></td></tr>
     *   <tr><td>否</td><td>无（冷却中）</td><td>紧张</td></tr>
     *   <tr><td>任意</td><td>无且冷却已走完</td><td>无（本段结束，记忆清零）</td></tr>
     * </table>
     *
     * <p>第 268 项（用户 2026/10/2）修的正是表里第三行：在那之前"离开增强半径、退回提醒半径"
     * 会让心情当场降回紧张，而且这一降还把 {@code lastMood} 从不安改写成紧张，
     * 于是紧接着（彻底离开提醒半径、进入冷却）的那几秒也一路显示紧张，
     * 与用户口径"升到不安之后不该降回紧张"不符。现在两条收尾路线走的是同一段判断：
     * <b>整段里到过不安 → 一路不安到整段结束；没到过 → 一路紧张到整段结束</b>。</p>
     *
     * <p>注意"整段结束"要求<b>冷却走完</b>且<b>没有任何显示态</b>（既不在提醒半径内、也没有隔墙警告），
     * 与紧张原本的收尾完全一致；{@code hiroDejaVuCooldownSeconds = 0} 时两者也一起变成
     * "离开范围即回到无"。</p>
     */
    private static int looseMood(HiroDejaVuData data, int phase) {
        boolean segmentActive = phase != HiroDejaVuData.PHASE_NONE || data.dejaVuCooldown > 0;
        if (!segmentActive) {
            return HiroDejaVuData.MOOD_NONE; // 冷却走完且范围里没人：整段结束
        }
        boolean reachedUneasy = phase == HiroDejaVuData.PHASE_STRONG
                || data.lastMood == HiroDejaVuData.MOOD_UNEASY;
        return reachedUneasy ? HiroDejaVuData.MOOD_UNEASY : HiroDejaVuData.MOOD_TENSE;
    }

    /** 档位升级时提示（动作栏 + 心跳音）。 */
    private static void announce(ServerPlayer hiro, int phase) {
        if (phase == HiroDejaVuData.PHASE_STRONG) {
            tip(hiro, "message.mozzarella.nikaido_hiro.deja_vu_strong");
            heartbeat(hiro, 1.0f);
        } else if (phase == HiroDejaVuData.PHASE_WARN) {
            tip(hiro, "message.mozzarella.nikaido_hiro.deja_vu_warn");
            heartbeat(hiro, 0.6f);
        }
    }

    /**
     * 既视感升级时的心跳声：**只给希罗自己听**（用户 2026/10/2："令希罗的心跳声仅自己可听见"）。
     *
     * <p>原来是 {@code serverLevel().playSound(null, 坐标…)}——那是<b>广播</b>，附近所有人都听得见
     * （等于把"她心里在紧张"这件事告诉了周围的人）。要点对点就得自己发
     * {@link net.minecraft.network.protocol.game.ClientboundSoundPacket}：坐标照给（方位感不丢），
     * 但只有她能收到。同样的写法见 {@code FogShadow2Logic#playToOne}。</p>
     */
    private static void heartbeat(ServerPlayer hiro, float volume) {
        if (hiro.connection == null) {
            return;
        }
        hiro.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT
                        .wrapAsHolder(SoundEvents.WARDEN_HEARTBEAT),
                SoundSource.PLAYERS, hiro.getX(), hiro.getEyeY(), hiro.getZ(), volume, 1.0f,
                hiro.getRandom().nextLong()));
    }

    private static void tip(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key), true);
    }
}
