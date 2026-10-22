package com.mozzarella.modifier;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.WormEntity;
import com.mozzarella.network.WormCameraPayload;
import com.mozzarella.network.WormControlPayload;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

import org.agmas.harpymodloader.component.WorldModifierComponent;

/**
 * 【蛆】修饰符的全部服务端逻辑：死亡时生成化身、把操控权交给死者、每 tick 校验会话。
 *
 * <p><b>刻意不碰死亡结算的任何一环</b>：只挂在 {@code OnPlayerDeath} 之后做加法——
 * 人该怎么死还怎么死、该算谁赢还算谁赢，蛆只是一具在场上乱爬的遗物。
 * 也不改玩家的游戏模式，死后是不是旁观者由宿主说了算，我们只切相机。</p>
 *
 * <p>会话管理照搬遥控摄影车的 {@code RcCarControlManager}：静态表 + 每 tick 体检 +
 * 输入包身份校验。区别是这里的操控者<b>已经死了</b>，所以校验里绝不能带
 * "必须存活" 那一条——那正是小车那套的退出条件之一。</p>
 */
public final class WormControlManager {

    /** 操控者 UUID → 被控蛆的实体 id。 */
    private static final Map<UUID, Integer> SESSIONS = new HashMap<>();

    private WormControlManager() {
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(WormCameraPayload.TYPE, WormCameraPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(WormControlPayload.TYPE, WormControlPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(WormControlPayload.TYPE,
                (payload, context) -> context.server().execute(
                        () -> handleInput(context.player(), payload)));

        ServerTickEvents.END_SERVER_TICK.register(WormControlManager::tick);

        // 死亡即化蛆。注册在 OnPlayerDeath 上——这是宿主判定死亡<b>之后</b>的通知，
        // 我们只做加法，不参与"能不能死"的决策（那是 AllowPlayerDeath 那条线的事）。
        io.wifi.starrailexpress.event.OnPlayerDeath.EVENT.register((victim, reason) -> {
            if (victim instanceof ServerPlayer sp) {
                onPlayerDeath(sp);
            }
        });

        // 1.13.2.1：区可以被<b>任何</b>近战攻击打死——不必手持刀。
        // 宿主把所有近战伤害收在 PlayerEntityMixin#attack 的一道门里：非创造/旁观、手里不是刀、
        // 不是 LeftClickHurtable、且两个事件都没放行时，攻击直接被吞掉（SRE 里平民本来就不能打人）。
        // IsPlayerPunchable 是"按<b>目标</b>放行"的那道门，返回 true 即该实体可被近战攻击，
        // 于是空手或拿着任何物品左键都能打到区。
        io.wifi.starrailexpress.event.IsPlayerPunchable.EVENT.register(
                entity -> entity instanceof WormEntity);

        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((serverLevel, gameCCA) -> clearAll(serverLevel));
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(WormControlManager::clearAll);
    }

    // ==================== 死亡 → 化蛆 ====================

    private static void onPlayerDeath(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        WorldModifierComponent modifiers = WorldModifierComponent.KEY.get(level);
        if (modifiers == null || !modifiers.isModifier(player, ModModifiers.WORM)) {
            return;
        }
        spawnFor(player, level, player.position());
    }

    /** 在指定位置放一只顶着这名玩家脑袋的虫子，并把操控权交给他。彩虹蛆 / Bug蛆<b>各一半概率</b>。 */
    public static WormEntity spawnFor(ServerPlayer player, ServerLevel level, Vec3 pos) {
        EntityType<WormEntity> type = level.getRandom().nextBoolean()
                ? ModEntities.RAINBOW_WORM
                : ModEntities.BUG_WORM;
        WormEntity worm = type.create(level);
        if (worm == null) {
            return null;
        }
        worm.moveTo(pos.x, pos.y, pos.z, player.getYRot(), 0.0F);
        worm.finalizeSpawn(level, level.getCurrentDifficultyAt(worm.blockPosition()),
                MobSpawnType.TRIGGERED, null);
        worm.setHeadOwner(player.getUUID(), player.getGameProfile().getName());
        worm.setCustomName(player.getName().copy());
        worm.setCustomNameVisible(MozzarellaConfig.get().wormShowName);
        level.addFreshEntity(worm);
        level.playSound(null, worm.blockPosition(), SoundEvents.SILVERFISH_AMBIENT,
                SoundSource.HOSTILE, 0.8F, 0.8F);
        start(player, worm);
        return worm;
    }

    // ==================== 会话 ====================

    public static boolean isControlling(ServerPlayer player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    public static void start(ServerPlayer player, WormEntity worm) {
        if (worm.isRemoved()) {
            return;
        }
        stop(player);
        SESSIONS.put(player.getUUID(), worm.getId());
        worm.setControlled(true);
        // 视角交给原版的"旁观者附身"：ServerPlayer#doTick 每 tick 会把本体拖到相机实体身上
        // 并推动区块加载，比自己发相机包稳得多——爬到多远都不会因为实体不在跟踪范围而变成瞎子。
        player.setCamera(worm);
        ServerPlayNetworking.send(player, new WormCameraPayload(worm.getId(), true));
        player.displayClientMessage(Component.translatable("message.mozzarella.worm.take_control")
                .withStyle(ChatFormatting.GREEN), false);
    }

    /**
     * 结束操控：视角还给本体，<b>蛆当场消失</b>。
     *
     * <p>它没有任何 AI，松手之后留在场上就是一具卡死的模型；而且这东西本来就是
     * "死者还能动的那几分钟"，人不玩了就该收摊。所以 Shift 松手、操控者掉线、对局结束
     * 三条路都走这里，一律 {@code discard}。</p>
     */
    public static void stop(ServerPlayer player) {
        Integer wormId = SESSIONS.remove(player.getUUID());
        if (wormId == null) {
            return;
        }
        if (player.level().getEntity(wormId) instanceof WormEntity worm) {
            worm.setControlled(false);
            worm.level().playSound(null, worm.blockPosition(), SoundEvents.SILVERFISH_DEATH,
                    SoundSource.HOSTILE, 0.6F, 1.2F);
            worm.discard();
        }
        player.setCamera(null);
        ServerPlayNetworking.send(player, new WormCameraPayload(wormId, false));
    }

    private static void handleInput(ServerPlayer player, WormControlPayload payload) {
        if (SESSIONS.getOrDefault(player.getUUID(), -1) != payload.wormId()) {
            return;
        }
        Entity entity = player.level().getEntity(payload.wormId());
        if (!(entity instanceof WormEntity worm) || worm.isRemoved()) {
            return;
        }
        if ((payload.bits() & WormControlPayload.BIT_STOP) != 0) {
            stop(player);
            return;
        }
        worm.acceptInput(payload.bits());
    }

    /**
     * 每 tick 体检：人下线（连蛆一起收走）/ 蛆没了（结束会话）。
     *
     * <p><b>没有"存活"这一条</b>：操控者本来就是死人，照抄小车那套会当场把会话踢掉。
     * 也没有距离限制——他是旁观者，本体在哪儿都不重要。</p>
     */
    private static void tick(MinecraftServer server) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Integer>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Integer> e = it.next();
            ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
            if (player == null) {
                // 操控者掉线：蛆没人管了，直接收走（它没有 AI，留着就是个卡死的模型）
                for (ServerLevel level : server.getAllLevels()) {
                    if (level.getEntity(e.getValue()) instanceof WormEntity worm) {
                        worm.discard();
                        break;
                    }
                }
                it.remove();
                continue;
            }
            Entity entity = player.level().getEntity(e.getValue());
            if (!(entity instanceof WormEntity worm) || worm.isRemoved()) {
                it.remove();
                player.setCamera(null);
                ServerPlayNetworking.send(player, new WormCameraPayload(e.getValue(), false));
            }
        }
    }

    /** 开局 / 结算：清掉上一局的会话与场上残留的蛆。 */
    public static void clearAll(ServerLevel level) {
        MinecraftServer server = level.getServer();
        if (server != null) {
            for (Map.Entry<UUID, Integer> e : SESSIONS.entrySet()) {
                ServerPlayer player = server.getPlayerList().getPlayer(e.getKey());
                if (player != null) {
                    player.setCamera(null);
                    ServerPlayNetworking.send(player, new WormCameraPayload(e.getValue(), false));
                }
            }
        }
        SESSIONS.clear();
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof WormEntity worm) {
                worm.discard();
            }
        }
    }
}
