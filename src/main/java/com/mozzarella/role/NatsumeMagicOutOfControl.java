package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.ModSounds;
import com.mozzarella.network.ForceUseItemPayload;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import org.agmas.noellesroles.packet.EmbalmerSkinSwapS2CPacket;

/**
 * 【魔法失控（洗脑）】状态机（Stage 3）。夏目安安洗脑走火时，她本人陷入短暂失控：
 * <ul>
 *   <li>触发瞬间：以自身为中心 {@value #AUDIO_RADIUS} 格内所有人播放背景音频；清空自己的理智（mood=0）；</li>
 *   <li>失控期间（≈音频时长 {@value #DURATION_TICKS} tick）：每 {@value #INTERVAL_TICKS} tick（≈2/3 秒）
 *       随机切换物品栏并右键使用一次，同时随机变换皮肤（复用嬉命人 {@link EmbalmerSkinSwapS2CPacket} 换肤渲染，
 *       映射自己→随机在线玩家）；</li>
 *   <li>结束：恢复理智（mood=1），清除换肤。</li>
 * </ul>
 *
 * <p>已知限制：换肤走嬉命人那套<b>全局</b>换肤通道（{@code EmbalmerSkinSwapS2CPacket} 的 swaps 是整表替换），
 * 若同局同时有嬉命人在换肤，两者会互相覆盖。属罕见并发，暂接受。</p>
 */
public final class NatsumeMagicOutOfControl {

    /** 失控时长（tick）= 音频长度 ≈ 23.45s。 */
    public static final int DURATION_TICKS = 469;
    /** 每 2/3 秒（≈13 tick）随机切栏用物品 + 换肤一次。 */
    private static final int INTERVAL_TICKS = 13;
    /** 播放 / 见证半径（格）。 */
    private static final double AUDIO_RADIUS = 10.0;

    /** 失控波及半径（格）：这个范围内的人被一起卷进失控。 */
    private static final double AFFLICT_RADIUS = 8.0;

    /** 施法者 UUID → 失控结束的服务器 gametime。 */
    private static final Map<UUID, Long> active = new HashMap<>();

    /**
     * 被卷入失控的旁人 UUID → 结束的服务器 gametime。
     * 与施法者的区别：只跟着乱切栏、乱右键，不清理智也不换肤——换肤是夏目自己的失态。
     */
    private static final Map<UUID, Long> afflicted = new HashMap<>();

    private NatsumeMagicOutOfControl() {
    }

    /** 触发失控：播音频、清理智、把近旁的人一起卷进来，然后进入循环。 */
    public static void activate(ServerPlayer caster) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        long endAt = level.getGameTime() + DURATION_TICKS;
        for (ServerPlayer near : level.players()) {
            double d2 = near.distanceToSqr(caster);
            if (d2 <= AUDIO_RADIUS * AUDIO_RADIUS) {
                near.playNotifySound(ModSounds.NATSUME_MAGIC, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            if (near.getUUID().equals(caster.getUUID())
                    || d2 > AFFLICT_RADIUS * AFFLICT_RADIUS
                    || !GameUtils.isPlayerAliveAndSurvival(near)) {
                continue;
            }
            afflicted.put(near.getUUID(), endAt);
            near.displayClientMessage(
                    Component.translatable("message.mozzarella.natsume.afflicted"), true);
            chaosStep(near, level, false);
        }
        SREPlayerMoodComponent.KEY.get(caster).setMood(0F);
        active.put(caster.getUUID(), endAt);
        chaosStep(caster, level, true);
    }

    /** 每 tick 推进施法者与被卷入者。挂在 END_SERVER_TICK。 */
    public static void serverTick(MinecraftServer server) {
        if (!active.isEmpty()) {
            tickGroup(server, active, true);
        }
        if (!afflicted.isEmpty()) {
            tickGroup(server, afflicted, false);
        }
    }

    /**
     * 推进一组失控中的玩家。
     *
     * @param isCaster true = 夏目本人（会换肤，结束时恢复理智并清换肤）；
     *                 false = 被卷入的旁人（只乱切栏乱右键）
     */
    private static void tickGroup(MinecraftServer server, Map<UUID, Long> group, boolean isCaster) {
        List<UUID> toRemove = new ArrayList<>();
        for (Map.Entry<UUID, Long> e : group.entrySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !(p.level() instanceof ServerLevel level)
                    || !GameUtils.isPlayerAliveAndSurvival(p)
                    || !SREGameWorldComponent.KEY.get(level).isRunning()) {
                if (p != null && isCaster) {
                    end(p);
                }
                toRemove.add(e.getKey());
                continue;
            }
            if (level.getGameTime() >= e.getValue()) {
                if (isCaster) {
                    end(p);
                }
                toRemove.add(e.getKey());
                continue;
            }
            if (level.getGameTime() % INTERVAL_TICKS == 0) {
                chaosStep(p, level, isCaster);
            }
        }
        for (UUID id : toRemove) {
            group.remove(id);
        }
    }

    /**
     * 随机切栏用一次物品；施法者还会随机换肤。
     *
     * <p>右键<b>必须让本人的客户端去执行</b>（{@link ForceUseItemPayload}）：枪械的命中判定整个在
     * {@code Item#use} 的客户端分支里，服务端直接 {@code gameMode.useItem} 不会开枪——与
     * 【洗脑·使用物品】踩的是同一个坑。</p>
     */
    private static void chaosStep(ServerPlayer player, ServerLevel level, boolean isCaster) {
        int slot = player.getRandom().nextInt(9);
        player.getInventory().selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
        player.swing(InteractionHand.MAIN_HAND, true);
        ServerPlayNetworking.send(player, ForceUseItemPayload.INSTANCE);

        if (!isCaster) {
            return;
        }
        List<ServerPlayer> others = new ArrayList<>(level.getServer().getPlayerList().getPlayers());
        others.removeIf(p -> p.getUUID().equals(player.getUUID()));
        if (!others.isEmpty()) {
            ServerPlayer skinOf = others.get(player.getRandom().nextInt(others.size()));
            EmbalmerSkinSwapS2CPacket packet = new EmbalmerSkinSwapS2CPacket(
                    Map.of(player.getUUID(), skinOf.getUUID()), Map.of(), INTERVAL_TICKS * 3);
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(p, packet);
            }
        }
    }

    /** 开局清理跨局残留：两张表都按 gametime 判定，留到下一局会误命中。 */
    public static void reset() {
        active.clear();
        afflicted.clear();
    }

    /** 结束：恢复理智、清除换肤。 */
    private static void end(ServerPlayer caster) {
        SREPlayerMoodComponent.KEY.get(caster).setMood(1F);
        for (ServerPlayer p : caster.getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, EmbalmerSkinSwapS2CPacket.clear());
        }
    }
}
