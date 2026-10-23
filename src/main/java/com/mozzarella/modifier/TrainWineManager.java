package com.mozzarella.modifier;

import java.util.HashMap;
import java.util.Iterator;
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
 * {@code trainWineDurationSeconds}（默认 5）秒。
 *
 * <ul>
 *   <li><b>酒水</b> = 任何能完成口渴任务的饮品。宿主所有饮用路径（鸡尾酒、药水 / 蜂蜜瓶、可饮用食物、
 *       自定义物品、西瓜葫芦……）最后都汇到 {@code SREPlayerMoodComponent#drinkCocktail}，
 *       {@code mixin/TrainWineDrinkMixin} 挂在那一处，调到这里的 {@link #onDrink}。</li>
 *   <li><b>bgm</b>：用户给的视频音频里随机截出的 8 段，每段从鼓点起、整 11 拍（130 BPM，约 5.08 秒），
 *       注册成 8 个声音事件 {@code train_wine_bgm_1..8}，每次上头由服务端随机挑一段同步给所有人，
 *       大家听到的、看到的弹跳节拍是同一份。</li>
 *   <li><b>弹跳</b>：客户端按从示范视频逐帧量出来的波形播放（{@code TrainWineClient}）。</li>
 * </ul>
 *
 * <p>上头期间再连喝两杯不会重新开始（避免 bgm 叠音）；死亡、对局开始 / 结束时提前结束。</p>
 */
public final class TrainWineManager {

    public static final int CLIP_COUNT = 8;
    public static final SoundEvent[] BGM = new SoundEvent[CLIP_COUNT];

    static {
        for (int i = 0; i < CLIP_COUNT; i++) {
            BGM[i] = SoundEvent.createVariableRangeEvent(
                    ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "train_wine_bgm_" + (i + 1)));
        }
    }

    /** 玩家 → 上一杯喝下时的游戏刻。 */
    private static final Map<UUID, Long> LAST_DRINK = new HashMap<>();
    /** 玩家 → 上头结束的游戏刻。 */
    private static final Map<UUID, Long> ACTIVE_UNTIL = new HashMap<>();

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

    /** 喝下一杯能完成口渴任务的饮品（服务端）。 */
    public static void onDrink(Player player) {
        if (!(player instanceof ServerPlayer sp) || !GameUtils.isPlayerAliveAndSurvival(sp)) {
            return;
        }
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(sp.level());
        if (modifiers == null || !modifiers.isModifier(sp, ModModifiers.TRAIN_WINE)) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        long now = sp.level().getGameTime();
        UUID id = sp.getUUID();
        if (ACTIVE_UNTIL.containsKey(id)) {
            return; // 正在上头：这一杯不算，免得结束后马上又连上
        }
        Long last = LAST_DRINK.get(id);
        long window = Math.max(1, cfg.trainWineWindowSeconds) * 20L;
        if (last == null || now - last > window) {
            LAST_DRINK.put(id, now); // 第一杯
            return;
        }
        LAST_DRINK.remove(id);
        int duration = Math.max(1, cfg.trainWineDurationSeconds) * 20;
        ACTIVE_UNTIL.put(id, now + duration);
        byte clip = (byte) (1 + sp.getRandom().nextInt(CLIP_COUNT));
        send(sp.serverLevel(), new TrainWinePayload(sp.getId(), clip, duration, Math.max(1, cfg.trainWineRadius)));
    }

    private static void tick(MinecraftServer server) {
        if (ACTIVE_UNTIL.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Long>> it = ACTIVE_UNTIL.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Long> e = it.next();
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
            if (player.level().getGameTime() >= e.getValue()) {
                it.remove(); // 自然结束：客户端按时长自己停，不用发包
            }
        }
    }

    private static void clearAll(MinecraftServer server) {
        for (UUID id : ACTIVE_UNTIL.keySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                send(player.serverLevel(), stop(player));
            }
        }
        ACTIVE_UNTIL.clear();
        LAST_DRINK.clear();
    }

    private static TrainWinePayload stop(ServerPlayer player) {
        return new TrainWinePayload(player.getId(), (byte) 0, 0, 0f);
    }

    private static void send(ServerLevel level, TrainWinePayload payload) {
        for (ServerPlayer target : level.players()) {
            ServerPlayNetworking.send(target, payload);
        }
    }
}
