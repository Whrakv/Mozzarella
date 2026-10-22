package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.network.FogShadow2StatePayload;

import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 服务端这边记着的"外观账本"，每秒打成一份 {@link FogShadow2StatePayload} 广播出去。
 *
 * <p>和 {@link FogShadow2Logic} 分开是因为这三样纯粹是<b>给客户端看的</b>：
 * 谁在对谁显露本相、谁是残像、谁顶着谁的皮。判定全都跑在观察者自己的客户端上
 * （隐形与换皮都是客户端的事），所以服务端只负责把账本发过去。</p>
 */
public final class FogShadow2State {

    /** 雾影 UUID → 正在对谁显露本相；不在表里 = 没显形。 */
    private static final Map<UUID, UUID> manifests = new HashMap<>();

    /** 顶着别人皮的雾影 → 那个人的 UUID（散形留下的）。 */
    private static final Map<UUID, UUID> disguises = new HashMap<>();

    /** 残像现在是不是对全场可见（雾影显形时一并现身）。 */
    private static boolean afterimagesVisible = false;

    /**
     * 快照是否把残像收进"隐形名单"。对局结束后职业还没换（要等下一局分配），
     * 若仍实时收集，结算画面里残像玩家会一直隐形到新局——所以
     * {@link FogShadow2Logic#clearAll} 先关掉再广播空名单，新局 {@code onGameStart} 再开（Bug 102）。
     */
    private static boolean collectAfterimages = true;

    private FogShadow2State() {
    }

    public static void setCollectAfterimages(boolean collect) {
        collectAfterimages = collect;
    }

    public static void setManifest(UUID shadow, UUID target) {
        if (target == null) {
            manifests.remove(shadow);
        } else {
            manifests.put(shadow, target);
        }
    }

    public static void setDisguise(UUID shadow, UUID skinOwner) {
        if (skinOwner == null) {
            disguises.remove(shadow);
        } else {
            disguises.put(shadow, skinOwner);
        }
    }

    /** 每 tick 由 {@link FogShadow2Logic} 拨一次：此刻有没有雾影在显形。 */
    public static void setAfterimagesVisible(boolean visible) {
        afterimagesVisible = visible;
    }

    public static void clear() {
        manifests.clear();
        disguises.clear();
        afterimagesVisible = false;
    }

    /** 打一份快照准备广播。 */
    public static FogShadow2StatePayload snapshot(MinecraftServer server) {
        List<UUID> shadows = new ArrayList<>();
        List<UUID> targets = new ArrayList<>();
        for (Map.Entry<UUID, UUID> e : manifests.entrySet()) {
            shadows.add(e.getKey());
            targets.add(e.getValue());
        }
        List<UUID> disguiseShadows = new ArrayList<>();
        List<UUID> disguiseSkins = new ArrayList<>();
        for (Map.Entry<UUID, UUID> e : disguises.entrySet()) {
            disguiseShadows.add(e.getKey());
            disguiseSkins.add(e.getValue());
        }
        Set<UUID> afterimages = new HashSet<>();
        if (collectAfterimages) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                if (FogShadowAfterimageRole.isAfterimage(p) && GameUtils.isPlayerAliveAndSurvival(p)) {
                    afterimages.add(p.getUUID());
                }
            }
        }
        return new FogShadow2StatePayload(List.copyOf(shadows), List.copyOf(targets),
                List.copyOf(afterimages), afterimagesVisible,
                List.copyOf(disguiseShadows), List.copyOf(disguiseSkins));
    }
}
