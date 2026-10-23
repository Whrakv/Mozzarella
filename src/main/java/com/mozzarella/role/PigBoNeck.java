package com.mozzarella.role;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.PigBoNeckPayload;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 超级无敌牛福波奇大帝的技能【辘轳首·伸长】：<b>按住</b>技能键，头沿按下时的视线方向一直往前伸（长条状），
 * 视角跟着头的最前端走；<b>松开</b>就往回收。
 *
 * <ul>
 *   <li>方向在按下那一刻定死；伸的过程中鼠标照常转动，只转视角、不改方向（用来四处张望）。</li>
 *   <li>最远 {@code pigBoNeckMaxLength} 格，<b>穿墙</b>（用户 2026/10/23 定）。按住不放就停在最远处。</li>
 *   <li>伸、收同速 {@code pigBoNeckSpeed} 格/秒。<b>一松手就只能收</b>，收回途中再按不会接着伸。</li>
 *   <li>伸长期间身体被定住（宿主现成的 {@code MOVE_BANED}）；能不能用道具看 {@code pigBoNeckAllowItems}，
 *       不能时挂 {@code USED_BANED}。技能键不受影响（那是 {@code SKILL_BANED} 管的）。</li>
 *   <li><b>头算本体的一部分</b>：伸出去的头被枪、刀打中，等于打中本人（见 {@link #reachDistance}）。</li>
 *   <li>冷却 {@code pigBoNeckCooldownSeconds}，从头<b>完全收回</b>时开始算。</li>
 * </ul>
 *
 * <p><b>长按在宿主框架里的三个坑</b>（{@code RoleSkill#useUnified}，另见 {@code SaekiMiriaSkill}）：</p>
 * <ul>
 *   <li>PRESS 必须返回 true，HOLD 才会来（{@code shouldRunHold} 认 {@code markSkillUsed} 记下的
 *       {@code castingSkill}）。</li>
 *   <li><b>技能一冷着，HOLD 在进 handler 之前就被丢掉</b>（{@code phase == HOLD && !skillReady}）。
 *       而 PRESS 返回 true 会让 {@code markSkillUsed} 按注册时的冷却记账——所以按下时要在
 *       announce 回调里把冷却<b>立刻清零</b>，真正的冷却等头完全收回时再挂上。
 *       注册时仍写 {@code cooldownSeconds}，只为技能栏进度条的分母。</li>
 *   <li>HOLD 必须返回 false（返回 true 又会 {@code markSkillUsed}）；RELEASE 根本不进 handler，
 *       松手只能靠数：连着 {@link #RELEASE_GRACE_TICKS} 刻没收到 HOLD 就当松开了。</li>
 * </ul>
 *
 * <p>只做服务端的状态与校验；相机接管、长条渲染、隐藏原来的头都在客户端
 * {@code client/PigBoNeckClient}。</p>
 */
public final class PigBoNeck {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo_neck");

    /** 头的中心比眼睛高这么多（与客户端 {@code PigBoNeckClient.HEAD_LIFT} 一致）。 */
    public static final double HEAD_LIFT = 0.1;
    /** 头部方块半边长（格），原版头 8 像素。 */
    public static final double HEAD_HALF = 0.25;
    /** 定身/禁用效果的时长与续期间隔（tick）：短时长 + 定期续，状态意外丢了也会自己消失。 */
    private static final int EFFECT_TICKS = 15;
    private static final int EFFECT_REFRESH = 10;
    /** 连着这么多刻没收到 HOLD 就算松手。客户端每刻都发，留几刻余量给网络抖动。 */
    private static final int RELEASE_GRACE_TICKS = 5;

    private static final class State {
        final float yaw;
        final float pitch;
        final float maxLen;
        final float speed;
        float length;
        boolean retracting;
        int age;
        /** 最近一次收到 PRESS/HOLD 时的 {@link #age}。 */
        int lastHold;

        State(float yaw, float pitch, float maxLen, float speed) {
            this.yaw = yaw;
            this.pitch = pitch;
            this.maxLen = maxLen;
            this.speed = speed;
        }
    }

    private static final Map<UUID, State> STATES = new HashMap<>();

    private PigBoNeck() {
    }

    public static void register(SRERole role) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        RoleSkill.Definition neck = RoleSkill.skill(ID, "skill.mozzarella.pig_bo.neck", ctx -> {
            if (ctx.phase() == RoleSkill.Phase.PRESS) {
                return onPress(ctx.player());
            }
            if (ctx.phase() == RoleSkill.Phase.HOLD) {
                onHold(ctx.player());
            }
            return false; // HOLD 必须返回 false，见类注释
        })
                .continuous(1) // 按住期间每刻一个 HOLD
                .cooldownSeconds(cfg.pigBoNeckCooldownSeconds) // 只为进度条分母，见类注释
                // 按下成功后框架已按上面的冷却记了账，这里立刻清零，否则后续 HOLD 全被丢掉
                .customAnnounce((java.util.function.Consumer<RoleSkill.AnnounceInfo.AnnounceContext>)
                        ctx -> SREAbilityPlayerComponent.KEY.get(ctx.player()).setSkillCooldown(ID, 0))
                .showOnHud(true)
                .build();
        RoleSkill.register(role, neck);

        ServerTickEvents.END_SERVER_TICK.register(PigBoNeck::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (Map.Entry<UUID, State> e : STATES.entrySet()) {
                ServerPlayNetworking.send(handler.getPlayer(), payload(e.getKey(), e.getValue()));
            }
        });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clearAll(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clearAll(level.getServer()));
    }

    public static boolean isActive(UUID player) {
        return STATES.containsKey(player);
    }

    // ==================== 头算本体的一部分 ====================

    /**
     * 宿主收到"打中了某玩家"后量的是<b>身体</b>到攻击者的距离（枪 30 格、刀 3 格），
     * 头伸出去以后打中的是头，身体可能远在射程外，宿主会把这一下作废。
     * {@code mixin/PigBoNeckHitReachMixin} 把那两句距离换成本方法：取身体距离与"到这根头的最近距离"中较小的那个，
     * 于是打中头就等于打中本人，后续护盾、击杀、误杀惩罚全由宿主照常结算。
     *
     * @param original 宿主原本量出来的距离（不是平方）
     */
    public static double reachDistance(ServerPlayer target, Entity attacker, double original) {
        double best = original;
        // 攻击者自己伸着头、且道具从视角处发出：量"视角处到目标身体"
        Vec3 from = attacker.getEyePosition();
        if (eyeOverride(attacker, 1.0f) != null) {
            best = Math.min(best, Math.sqrt(target.getBoundingBox().distanceToSqr(from)));
        }
        // 目标伸着头：量"攻击者到那根头"
        State st = STATES.get(target.getUUID());
        if (st != null) {
            Vec3 base = rawEye(target, 1.0f).add(0, HEAD_LIFT, 0);
            Vec3 tip = base.add(direction(st.yaw, st.pitch).scale(st.length));
            best = Math.min(best, Math.max(0, distanceToSegment(from, base, tip) - HEAD_HALF));
        }
        return best;
    }

    // ==================== 道具从视角处发出 ====================

    /**
     * 客户端的头尖位置（{@code client/PigBoNeckClient} 启动时填进来）。服务端不认识客户端类，
     * 而眼睛位置的覆盖是两端共用的一条 mixin，所以客户端那半边经这里转一手。
     */
    public static volatile java.util.function.BiFunction<Entity, Float, Vec3> clientTip;

    /**
     * 不经过下面那条覆盖的眼睛位置。伸头时 {@code getEyePosition} 会变成头尖，
     * 而相机、长条渲染、"到头的距离"这些都要从<b>身体</b>的眼睛算起，必须用这一份，不然会自己叠自己。
     */
    public static Vec3 rawEye(Entity e, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, e.xo, e.getX()),
                Mth.lerp(partialTick, e.yo, e.getY()) + e.getEyeHeight(),
                Mth.lerp(partialTick, e.zo, e.getZ()));
    }

    /**
     * 【辘轳首·伸长】且 {@code pigBoNeckAllowItems} 开着时，把这名玩家的"眼睛"挪到头尖——也就是镜头所在的位置。
     * 由 {@code mixin/PigBoNeckEyeMixin} 接到 {@code Entity#getEyePosition} 的两个重载上：原版的准星拾取、
     * 方块/实体交互距离校验，宿主枪刀的瞄准射线（{@code ProjectileUtil.getHitResultOnViewVector}）全都从眼睛出发，
     * 于是两端一起改成从镜头处发出，彼此对得上。不能用道具时不挪，免得伸头隔墙去开远处的门。
     *
     * @return 头尖位置；不需要覆盖时返回 null（调用极频繁，先走最便宜的判断）
     */
    public static Vec3 eyeOverride(Entity e, float partialTick) {
        if (!(e instanceof Player) || !MozzarellaConfig.get().pigBoNeckAllowItems) {
            return null;
        }
        if (e.level().isClientSide()) {
            java.util.function.BiFunction<Entity, Float, Vec3> tip = clientTip;
            return tip == null ? null : tip.apply(e, partialTick);
        }
        if (STATES.isEmpty()) {
            return null;
        }
        State st = STATES.get(e.getUUID());
        return st == null ? null : rawEye(e, 1.0f).add(direction(st.yaw, st.pitch).scale(st.length));
    }

    /** 大地之鞭用的距离：道具从视角处发出时从镜头量到目标身体，否则同 {@code distanceTo}。 */
    public static double reach(ServerPlayer attacker, ServerPlayer target) {
        if (eyeOverride(attacker, 1.0f) == null) {
            return attacker.distanceTo(target);
        }
        return Math.sqrt(target.getBoundingBox().distanceToSqr(attacker.getEyePosition()));
    }

    /** 大地之鞭用的视线：道具从视角处发出时从镜头看，否则同 {@code hasLineOfSight}。 */
    public static boolean canSee(ServerPlayer attacker, ServerPlayer target) {
        if (eyeOverride(attacker, 1.0f) == null) {
            return attacker.hasLineOfSight(target);
        }
        Vec3 from = attacker.getEyePosition();
        Vec3 to = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        return attacker.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, attacker)).getType() == HitResult.Type.MISS;
    }

    /** 伸出方向，与客户端同一公式。 */
    public static Vec3 direction(float yaw, float pitch) {
        return Vec3.directionFromRotation(pitch, yaw);
    }

    private static double distanceToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSqr = ab.lengthSqr();
        double t = lenSqr < 1.0e-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(ab) / lenSqr));
        return p.distanceTo(a.add(ab.scale(t)));
    }

    // ==================== 按键 ====================

    /** 冷却中的按键框架已经拦下并提示过了，能走到这里的都是可以放的。 */
    private static boolean onPress(ServerPlayer player) {
        if (STATES.containsKey(player.getUUID())) {
            // 一松手就只能收：收回途中再按不会接着伸。返回 false 不记 castingSkill，HOLD 也就不会再来
            return false;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(player) || player.hasEffect(ModEffects.MOVE_BANED)) {
            return false; // 已经被别人定住时不放：收回时要摘效果，不能摘到别人挂的
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 穿墙：不做地形射线，伸多远只看配置
        float maxLen = Math.max(1, cfg.pigBoNeckMaxLength);
        float speed = Math.max(1, cfg.pigBoNeckSpeed) / 20.0f;
        State st = new State(player.getYRot(), player.getXRot(), maxLen, speed);
        STATES.put(player.getUUID(), st);
        freeze(player);
        broadcast(player.getServer(), player.getUUID(), st);
        return true;
    }

    private static void onHold(ServerPlayer player) {
        State st = STATES.get(player.getUUID());
        if (st != null && !st.retracting) {
            st.lastHold = st.age;
        }
    }

    // ==================== 逐 tick ====================

    /** 与客户端 {@code PigBoNeckClient} 完全相同的推进规则：伸到 maxLen 停，收到 0 结束。 */
    private static void advance(State st) {
        if (st.retracting) {
            st.length = Math.max(0f, st.length - st.speed);
        } else {
            st.length = Math.min(st.maxLen, st.length + st.speed);
        }
    }

    private static void tick(MinecraftServer server) {
        if (STATES.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, State>> it = STATES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, State> e = it.next();
            State st = e.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            boolean valid = player != null && GameUtils.isPlayerAliveAndSurvival(player)
                    && PigBoRole.isPigBo(player) && isRunning(player);
            if (!valid) {
                // 死了 / 换职了 / 下线了 / 对局停了：当场缩回，不走收回动画，也不另记冷却
                it.remove();
                if (player != null) {
                    unfreeze(player);
                }
                sendEnd(server, e.getKey());
                continue;
            }
            st.age++;
            if (!st.retracting && st.age - st.lastHold > RELEASE_GRACE_TICKS) {
                st.retracting = true; // 松手了
                broadcast(server, e.getKey(), st);
            }
            advance(st);
            if (st.retracting && st.length <= 0f) {
                it.remove();
                unfreeze(player);
                sendEnd(server, e.getKey());
                // 冷却从完全收回这一刻算，按实时配置（按下时的那份已清零）
                SREAbilityPlayerComponent.KEY.get(player).setSkillCooldown(ID,
                        Math.max(0, MozzarellaConfig.get().pigBoNeckCooldownSeconds) * 20);
                continue;
            }
            if (st.age % EFFECT_REFRESH == 0) {
                freeze(player);
            }
        }
    }

    private static boolean isRunning(ServerPlayer player) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.isRunning();
    }

    private static void clearAll(MinecraftServer server) {
        if (STATES.isEmpty()) {
            return;
        }
        for (UUID id : STATES.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                unfreeze(player);
            }
            sendEnd(server, id);
        }
        STATES.clear();
    }

    // ==================== 定身 ====================

    private static void freeze(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, EFFECT_TICKS, 0, true, false, false));
        // 道具：配置决定。允许时用的仍是身体那一处的视线（开枪、捅刀都从身体出发），不是头那里
        if (!MozzarellaConfig.get().pigBoNeckAllowItems) {
            player.addEffect(new MobEffectInstance(ModEffects.USED_BANED, EFFECT_TICKS, 0, true, false, false));
        } else {
            removeOwn(player, ModEffects.USED_BANED); // 中途把配置改成允许时，摘掉之前挂的
        }
    }

    /** 只摘我们自己挂的那份（剩余时长不超过续期时长）；别人中途挂的长效定身留着。 */
    private static void unfreeze(ServerPlayer player) {
        removeOwn(player, ModEffects.MOVE_BANED);
        removeOwn(player, ModEffects.USED_BANED);
    }

    private static void removeOwn(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance inst = player.getEffect(effect);
        if (inst != null && inst.getDuration() <= EFFECT_TICKS) {
            player.removeEffect(effect);
        }
    }

    // ==================== 同步 ====================

    private static PigBoNeckPayload payload(UUID id, State st) {
        return new PigBoNeckPayload(id,
                st.retracting ? PigBoNeckPayload.PHASE_RETRACT : PigBoNeckPayload.PHASE_EXTEND,
                st.yaw, st.pitch, st.maxLen, st.length, st.speed);
    }

    private static void broadcast(MinecraftServer server, UUID id, State st) {
        PigBoNeckPayload p = payload(id, st);
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(target, p);
        }
    }

    private static void sendEnd(MinecraftServer server, UUID id) {
        PigBoNeckPayload p = new PigBoNeckPayload(id, PigBoNeckPayload.PHASE_NONE, 0f, 0f, 0f, 0f, 0f);
        for (ServerPlayer target : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(target, p);
        }
    }
}
