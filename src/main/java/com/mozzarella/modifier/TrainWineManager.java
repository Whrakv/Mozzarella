package com.mozzarella.modifier;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.TrainWinePayload;

import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import org.agmas.harpymodloader.component.WorldModifierComponent;

/**
 * 【列车的酒】修饰符：带着它的人在 {@code trainWineWindowSeconds}（默认 5）秒内喝下两杯酒水，就"上头"——
 * 对周围 {@code trainWineRadius}（默认 3）格放一段 bgm，自己变成果冻上下弹，持续
 * {@code trainWineDurationSeconds}（默认 7）秒。
 *
 * <ul>
 *   <li><b>酒水</b> = 任何能完成口渴任务的饮品。宿主所有饮用路径（鸡尾酒、药水 / 蜂蜜瓶、可饮用食物、
 *       自定义物品、西瓜葫芦……）最后都汇到 {@code SREPlayerMoodComponent#drinkCocktail}，
 *       {@code mixin/TrainWineDrinkMixin} 挂在那一处，调到这里的 {@link #onDrink}。</li>
 *   <li><b>bgm</b>：用户给的视频音频按节拍<b>首尾相接、互不重叠</b>切成 {@link #CLIP_COUNT} 段，
 *       每段从鼓点起、整 24 拍（130 BPM，约 11.1 秒），注册成声音事件 {@code train_wine_bgm_1..N}。
 *       服务端按"洗牌"抽段：一轮里每段只出一次，抽完再洗，相邻两次也不会是同一段。
 *       大家听到的、看到的弹跳节拍是同一份。</li>
 *   <li><b>延长</b>（用户 2026/10/24）：上头期间每再喝一杯，延长 {@code trainWineExtendSeconds}（默认 3）秒，
 *       音乐接着放、不重新开始；一次上头最多延长 {@code trainWineMaxExtends} 次（默认 0 = 不限）。</li>
 *   <li><b>跟着弹</b>（用户 2026/10/24）：上头期间，bgm 听得见的范围内<b>别的玩家</b>喝下酒水，
 *       也开始果冻弹跳，踩着同一段 bgm 的节拍，直到这段 bgm 结束（不另放音乐）。</li>
 *   <li><b>弹跳</b>：客户端按从示范视频逐帧量出来的波形播放（{@code TrainWineClient}）。</li>
 * </ul>
 *
 * <p>死亡、对局开始 / 结束时提前结束。</p>
 */
public final class TrainWineManager {

    public static final int CLIP_COUNT = 16;
    public static final SoundEvent[] BGM = new SoundEvent[CLIP_COUNT];
    /** 听得见的范围外还有这么宽的淡出带（格），与客户端一致；"范围内"按 radius + 这一段算。 */
    private static final double FADE_BAND = 1.5;

    static {
        for (int i = 0; i < CLIP_COUNT; i++) {
            BGM[i] = SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "train_wine_bgm_" + (i + 1)));
        }
    }

    private static final class Active {
        final long start;
        long until;
        final byte clip;
        /** 已经延长了几次。 */
        int extends_;

        Active(long start, long until, byte clip) {
            this.start = start;
            this.until = until;
            this.clip = clip;
        }
    }

    /** 玩家 → 上一杯喝下时的游戏刻。 */
    private static final Map<UUID, Long> LAST_DRINK = new HashMap<>();
    /** 正在上头（放 bgm）的人。 */
    private static final Map<UUID, Active> ACTIVE = new HashMap<>();
    /** 跟着弹的人 → 他跟的那位上头的人。 */
    private static final Map<UUID, UUID> FOLLOWERS = new HashMap<>();
    /** 洗好的 bgm 段序号，从末尾往外取。 */
    private static final List<Byte> BAG = new ArrayList<>();
    private static byte lastClip;

    private TrainWineManager() {
    }

    public static void register() {
        for (SoundEvent e : BGM) {
            Registry.register(BuiltInRegistries.SOUND_EVENT, e.getLocation(), e);
        }
        ServerTickEvents.END_SERVER_TICK.register(TrainWineManager::tick);
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clearAll(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clearAll(level.getServer()));
    }

    /** 喝下一杯能完成口渴任务的饮品（服务端，任何玩家喝都会调到这里）。 */
    public static void onDrink(Player player) {
        if (!(player instanceof ServerPlayer sp) || !GameUtils.isPlayerAliveAndSurvival(sp)) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        long now = sp.level().getGameTime();
        UUID id = sp.getUUID();
        float radius = Math.max(1, cfg.trainWineRadius);

        // 正在上头：这一杯用来延长，音乐接着放
        Active active = ACTIVE.get(id);
        if (active != null) {
            int extend = Math.max(0, cfg.trainWineExtendSeconds) * 20;
            int maxExtends = Math.max(0, cfg.trainWineMaxExtends); // 0 = 不限
            if (extend > 0 && (maxExtends == 0 || active.extends_ < maxExtends)) {
                active.extends_++;
                active.until += extend;
                send(sp.serverLevel(), new TrainWinePayload(sp.getId(), active.clip,
                        (int) (active.until - active.start), radius, -1));
            }
            return;
        }

        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(sp.level());
        if (modifiers != null && modifiers.isModifier(sp, ModModifiers.TRAIN_WINE)) {
            Long last = LAST_DRINK.get(id);
            long window = Math.max(1, cfg.trainWineWindowSeconds) * 20L;
            if (last != null && now - last <= window) {
                LAST_DRINK.remove(id);
                start(sp, now, radius);
                return;
            }
            LAST_DRINK.put(id, now); // 第一杯（照样可能顺带跟着别人弹，见下）
        }

        // 别人正在上头、这一杯是在他的 bgm 听得见的范围内喝的：跟着弹
        if (!FOLLOWERS.containsKey(id)) {
            ServerPlayer leader = nearestLeader(sp, radius + FADE_BAND);
            if (leader != null) {
                FOLLOWERS.put(id, leader.getUUID());
                send(sp.serverLevel(), new TrainWinePayload(sp.getId(), TrainWinePayload.FOLLOW, 0, radius,
                        leader.getId()));
            }
        }
    }

    private static void start(ServerPlayer sp, long now, float radius) {
        int duration = Math.max(1, MozzarellaConfig.get().trainWineDurationSeconds) * 20;
        byte clip = nextClip(sp);
        ACTIVE.put(sp.getUUID(), new Active(now, now + duration, clip));
        FOLLOWERS.remove(sp.getUUID()); // 自己上头了就不再跟别人（客户端收到开始包会替换掉跟随）
        send(sp.serverLevel(), new TrainWinePayload(sp.getId(), clip, duration, radius, -1));
    }

    /** 洗牌抽段：一轮里每段一次，抽完再洗；新一轮的第一段不与上一段相同。 */
    private static byte nextClip(ServerPlayer sp) {
        if (BAG.isEmpty()) {
            for (int i = 1; i <= CLIP_COUNT; i++) {
                BAG.add((byte) i);
            }
            Collections.shuffle(BAG, new java.util.Random(sp.getRandom().nextLong()));
            if (CLIP_COUNT > 1 && BAG.get(BAG.size() - 1) == lastClip) {
                Collections.swap(BAG, 0, BAG.size() - 1);
            }
        }
        lastClip = BAG.remove(BAG.size() - 1);
        return lastClip;
    }

    private static ServerPlayer nearestLeader(ServerPlayer drinker, double range) {
        ServerPlayer best = null;
        double bestSq = range * range;
        for (UUID leaderId : ACTIVE.keySet()) {
            ServerPlayer leader = drinker.getServer().getPlayerList().getPlayer(leaderId);
            if (leader == null || leader == drinker || leader.level() != drinker.level()) {
                continue;
            }
            double sq = leader.getEyePosition().distanceToSqr(drinker.getEyePosition());
            if (sq <= bestSq) {
                bestSq = sq;
                best = leader;
            }
        }
        return best;
    }

    private static void tick(MinecraftServer server) {
        if (ACTIVE.isEmpty() && FOLLOWERS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Active>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Active> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                it.remove();
                continue;
            }
            if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                it.remove();
                send(player.serverLevel(), stop(player));
                continue;
            }
            if (player.level().getGameTime() >= e.getValue().until) {
                it.remove(); // 自然结束：客户端按时长自己停（跟着弹的人也跟着停），不用发包
            }
        }
        // 跟着弹：领头那段 bgm 没了就散；自己死了就提前停
        Iterator<Map.Entry<UUID, UUID>> fit = FOLLOWERS.entrySet().iterator();
        while (fit.hasNext()) {
            Map.Entry<UUID, UUID> e = fit.next();
            if (!ACTIVE.containsKey(e.getValue())) {
                fit.remove();
                continue;
            }
            ServerPlayer follower = server.getPlayerList().getPlayer(e.getKey());
            if (follower == null) {
                fit.remove();
            } else if (!GameUtils.isPlayerAliveAndSurvival(follower)) {
                fit.remove();
                send(follower.serverLevel(), stop(follower));
            }
        }
    }

    private static void clearAll(MinecraftServer server) {
        List<UUID> ids = new ArrayList<>(ACTIVE.keySet());
        ids.addAll(FOLLOWERS.keySet());
        for (UUID id : ids) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                send(player.serverLevel(), stop(player));
            }
        }
        ACTIVE.clear();
        FOLLOWERS.clear();
        LAST_DRINK.clear();
    }

    private static TrainWinePayload stop(ServerPlayer player) {
        return new TrainWinePayload(player.getId(), (byte) 0, 0, 0f, -1);
    }

    private static void send(ServerLevel level, TrainWinePayload payload) {
        for (ServerPlayer target : level.players()) {
            ServerPlayNetworking.send(target, payload);
        }
    }
}
