package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.network.FakerFreeChargesPayload;

import io.wifi.starrailexpress.shop.ShopPriceSyncServer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 伪造家 1.13 商店特惠状态（Bug 修复 44/47，87 加 HUD 广播）。
 *
 * <ul>
 *   <li><b>击杀后【伪造枪】免费 1 次</b>：伪造家击杀其他玩家 → 获得 1 次免费购买【伪造枪】的机会；
 *       买完恢复原价（再击杀再送）。商店条目价格按 {@link #currentFaker} 的剩余次数动态定价（显示 0），
 *       购买成功时消耗 1 次。</li>
 *   <li><b>假玩家被其他玩家攻击后【伪造食物】免费（次数可叠加）</b>：每次假玩家被"除伪造家本人外"
 *       的玩家攻击，伪造家获得 1 次免费购买【伪造食物】的机会，可累计；购买成功时消耗 1 次。</li>
 * </ul>
 *
 * <p>伪造家通常每局只有一名（maxSpawn 1），{@link #currentFaker} 记最近一次产生特惠的伪造家，
 * 商店条目（宿主按角色共享）据此定价。</p>
 *
 * <p>每次次数变化都往对应伪造家的客户端推一份 {@link FakerFreeChargesPayload}（Bug 修复 87）：
 * 右下角 HUD 常驻显示剩余免费次数；客户端收到后经 {@link #mirrorCharges} 镜像进本地账本，
 * 让商店 UI 本地重算出的条目价与服务端一致（Bug 141）。服务端另会同步宿主的价格快照表。</p>
 */
public final class FakerKillState {

    /** 最近产生特惠的伪造家（商店条目按他定价；伪造家唯一）。 */
    private static UUID currentFaker;

    /** 伪造家 → 免费【伪造枪】购买次数。 */
    private static final Map<UUID, Integer> FREE_GUN = new HashMap<>();

    /** 伪造家 → 免费【伪造食物】购买次数。 */
    private static final Map<UUID, Integer> FREE_FOOD = new HashMap<>();

    private FakerKillState() {
    }

    public static UUID currentFaker() {
        return currentFaker;
    }

    /** 伪造家击杀其他玩家：伪造枪免费 1 次（Bug 修复 102：已有免费次数时不叠加，仅在 0 时 +1）。 */
    public static void onKillerKill(MinecraftServer server, UUID faker) {
        if (faker == null) {
            return;
        }
        currentFaker = faker;
        if (FREE_GUN.getOrDefault(faker, 0) <= 0) {
            FREE_GUN.put(faker, 1);
        }
        broadcast(server, faker);
    }

    /** 假玩家被其他玩家攻击：给假人主人记一次免费【伪造食物】。 */
    public static void grantFreeFood(MinecraftServer server, UUID faker) {
        if (faker == null) {
            return;
        }
        currentFaker = faker;
        FREE_FOOD.merge(faker, 1, Integer::sum);
        broadcast(server, faker);
    }

    public static int freeGunCharges(UUID faker) {
        return faker == null ? 0 : FREE_GUN.getOrDefault(faker, 0);
    }

    public static int freeFoodCharges(UUID faker) {
        return faker == null ? 0 : FREE_FOOD.getOrDefault(faker, 0);
    }

    /** 消耗一次免费【伪造枪】购买次数；没有可用次数返回 false。 */
    public static boolean consumeFreeGun(MinecraftServer server, UUID faker) {
        boolean ok = consume(FREE_GUN, faker);
        if (ok) {
            broadcast(server, faker);
        }
        return ok;
    }

    /** 消耗一次免费【伪造食物】购买次数；没有可用次数返回 false。 */
    public static boolean consumeFreeFood(MinecraftServer server, UUID faker) {
        boolean ok = consume(FREE_FOOD, faker);
        if (ok) {
            broadcast(server, faker);
        }
        return ok;
    }

    /**
     * Bug 修复 87：把当前免费次数推给对应伪造家（服务端 → 其客户端）。
     *
     * <p>Bug 141：宿主客户端商店渲染（{@code LimitedInventoryScreen$StoreItemWidget}）每帧重取
     * 条目后，还会用 {@code ShopPriceClientCache.overrideBasePrice} 把显示价覆盖成一张
     * "服务器价格快照表"里的值；这张表只在玩家进服握手 / {@code /sre config reload} 时重建，
     * 平时是陈旧的（伪造家通常开局进服，快照里没有免费次数 → 枪 100 / 食物 25）。
     * 所以只在服务端把条目 price 定成 0 不够，UI 仍会显示旧快照价。
     * 这里在每次次数变化后让快照表失效并单独给伪造家重发握手，快照随之按当前条目价重建
     * （免费 → 0，买完 → 恢复原价），UI 打开期间也能即时刷新。</p>
     */
    private static void broadcast(MinecraftServer server, UUID faker) {
        if (server == null || faker == null) {
            return;
        }
        ServerPlayer p = server.getPlayerList().getPlayer(faker);
        if (p != null) {
            ServerPlayNetworking.send(p, new FakerFreeChargesPayload(
                    freeGunCharges(faker), freeFoodCharges(faker)));
            ShopPriceSyncServer.invalidate();
            ShopPriceSyncServer.syncTo(p);
        }
    }

    private static boolean consume(Map<UUID, Integer> map, UUID faker) {
        if (faker == null) {
            return false;
        }
        int left = map.getOrDefault(faker, 0);
        if (left <= 0) {
            return false;
        }
        if (left == 1) {
            map.remove(faker);
        } else {
            map.put(faker, left - 1);
        }
        return true;
    }

    /**
     * 开局 / 结算清理跨局残留；若给了 server，顺带重建宿主的价格快照表
     * （Bug 141：把上一局留下的"免费 0 元"快照刷回原价，避免下局伪造家没次数却显示 0）。
     */
    public static void reset() {
        reset(null);
    }

    public static void reset(MinecraftServer server) {
        if (server != null && currentFaker != null) {
            // 先把"已归零"推给上一局的伪造家，清掉他客户端镜像/HUD 里的残留次数。
            ServerPlayer p = server.getPlayerList().getPlayer(currentFaker);
            if (p != null) {
                ServerPlayNetworking.send(p, new FakerFreeChargesPayload(0, 0));
            }
        }
        currentFaker = null;
        FREE_GUN.clear();
        FREE_FOOD.clear();
        if (server != null) {
            ShopPriceSyncServer.resyncAll(server);
        }
    }

    /**
     * Bug 141：把服务端刚广播的剩余次数镜像进本进程的静态账本。
     *
     * <p>只应在【伪造家本人的客户端】收到 {@link FakerFreeChargesPayload} 时调用：商店 UI
     * 的条目/价格是客户端本地重新执行 {@code FakerRole#getShopEntries()} 算出来的，读的正是
     * 这份账本——不镜像的话客户端永远按"没有免费次数"定价（显示原价），与服务端实际免费不符。
     * 服务端进程里的账本照旧只由击杀/购买/结算事件维护，两端各写各的，互不干扰。
     * 传 {@code owner == null}（如断线清理）等价于清空镜像。</p>
     */
    public static void mirrorCharges(UUID owner, int gun, int food) {
        if (owner == null) {
            currentFaker = null;
            FREE_GUN.clear();
            FREE_FOOD.clear();
            return;
        }
        currentFaker = owner;
        if (gun > 0) {
            FREE_GUN.put(owner, gun);
        } else {
            FREE_GUN.remove(owner);
        }
        if (food > 0) {
            FREE_FOOD.put(owner, food);
        } else {
            FREE_FOOD.remove(owner);
        }
    }
}
