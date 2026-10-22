package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.item.ModItems;
import com.mozzarella.item.EarthWhipItem;
import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** 超级无敌牛福波奇大帝：以大地之鞭转化目标的杀手。 */
public final class PigBoRole extends NormalRole {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "pig_bo");

    public PigBoRole() {
        super(ID, 0xDA8FFF, false, true, MoodType.FAKE, Integer.MAX_VALUE, true);
        // 初始金币不发在这里：宿主的 ModdedRoleAssigned 监听器会在每次角色落位时按 initialCoinCount
        // 无条件 setBalance，中途换职会把玩家已有的余额重置成这个数（外卖员的 Bug 174 同款坑）。
        // 改由 {@link #register()} 挂在分配事件上，按"是不是中途换职"决定发不发。
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        setCanUseInstinct(true);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    /** 开局初始金币（照外卖员 Bug 174 的口径：只做"低于该值抬到该值"的保底）。 */
    private static final int START_COINS = 100;

    /** 换职窗口（tick）：卸职与下一次分配相距超过这么久就不再认作"同一次换职"。 */
    private static final long SWITCH_WINDOW_TICKS = 100;

    /** 玩家 UUID → 最近一次卸职时的余额快照（中途换职不发初始金币的依据）。 */
    private static final Map<UUID, Integer> SWITCH_BALANCE = new HashMap<>();

    /** 玩家 UUID → 卸职时的游戏刻。 */
    private static final Map<UUID, Long> SWITCH_AT = new HashMap<>();

    /**
     * 注册开局金币的发放。
     *
     * <p>口径：<b>中途换职不补发</b>（卸职快照还在换职窗口内 → 保留换职前的余额），
     * <b>开局真正分配才发</b>（无快照）→ 低于 {@link #START_COINS} 时抬到该值，不覆盖更高的余额。
     * 与外卖员（Bug 174）保持一致。</p>
     */
    public static void register() {
        org.agmas.harpymodloader.events.ModdedRoleRemoved.EVENT.register((player, role) -> {
            if (!(player instanceof ServerPlayer sp)) {
                return;
            }
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(sp);
            SWITCH_BALANCE.put(sp.getUUID(), shop == null ? 0 : shop.balance);
            SWITCH_AT.put(sp.getUUID(), sp.level().getGameTime());
        });
        org.agmas.harpymodloader.events.ModdedRoleAssigned.EVENT.register((player, role) -> {
            if (!(player instanceof ServerPlayer sp) || role == null || !ID.equals(role.identifier())) {
                return;
            }
            Long removedAt = SWITCH_AT.remove(sp.getUUID());
            SWITCH_BALANCE.remove(sp.getUUID());
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(sp.level());
            boolean running = game != null && game.isRunning();
            if (removedAt != null && running
                    && sp.level().getGameTime() - removedAt < SWITCH_WINDOW_TICKS) {
                return; // 中途换职：余额原样保留（宿主已不再重置）
            }
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(sp);
            if (shop != null && shop.balance < START_COINS) {
                shop.setBalance(START_COINS);
            }
        });
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> {
            SWITCH_BALANCE.clear();
            SWITCH_AT.clear();
        });
    }

    public static boolean isPigBo(Player player) {
        if (player == null) return false;
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && game.getRole(player) != null && ID.equals(game.getRole(player).identifier());
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        SREConfig cfg = SREConfig.instance();
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(ModShopEntries.withRepurchaseDiscount(EarthWhipItem.freshStack(),
                130, ShopEntry.Type.WEAPON, 50));
        entries.add(new ShopEntry(TMMItems.REVOLVER.getDefaultInstance(), cfg.revolverPrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(TMMItems.GRENADE.getDefaultInstance(), cfg.grenadePrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(new ItemStack(org.agmas.noellesroles.init.ModItems.SHORT_SHOTGUN),
                cfg.shortShotgunPrice, ShopEntry.Type.WEAPON));
        entries.add(new ShopEntry(TMMItems.FIRECRACKER.getDefaultInstance(), cfg.firecrackerPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), cfg.lockpickPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(), cfg.crowbarPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.BODY_BAG.getDefaultInstance(), cfg.bodyBagPrice, ShopEntry.Type.TOOL));
        entries.add(ModShopEntries.blackout(cfg.blackoutPrice));
        entries.add(new ShopEntry(TMMItems.NOTE.getDefaultInstance(), cfg.notePrice, ShopEntry.Type.TOOL));
        return entries;
    }
}
