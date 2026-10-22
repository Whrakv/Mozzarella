package com.mozzarella.role;

import java.util.List;
import java.util.function.Supplier;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.modes.WTLooseEndsGameMode;
import io.wifi.starrailexpress.network.original.AnnounceWelcomePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 恋跳·古明地恋模式（mozzarella:loose_koishi）——1.13 计划第七节。
 *
 * <p>亡命徒模式的恋跳恋变体局：开局<b>全员</b>分配【恋跳·古明地恋】，保留亡命徒模式
 * "互杀至最后一人获胜"的结算（继承 {@link WTLooseEndsGameMode}）。</p>
 *
 * <p>开局流程：分配角色 → 触发角色初始化（{@code onInit}：发刀、金币清零、无聊计时）→
 * 开局武器冷却（宿主原样）→ 发放职业初始物品 + 亡命模式武器组 → 发身份欢迎包。</p>
 *
 * <p>恋跳恋没有初始刀冷却（刀无击杀冷却），但宿主 {@code initCoolDownItems} 给刀/德林杰的
 * 开局 10 秒保护冷却仍保留（那是开局保护，不是击杀冷却）。</p>
 */
public class LooseKoishiGameMode extends WTLooseEndsGameMode {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "loose_koishi");

    /** 注册时由 {@code MozzarellaMod#registerLooseModes} 写入。 */
    public static SRERole role;

    /** 注册好的模式实例（{@code /mzrl:setmode random_loose} 随机启动用）。 */
    public static LooseKoishiGameMode instance;

    public LooseKoishiGameMode() {
        super(ID);
    }

    @Override
    public void initializeGame(ServerLevel serverWorld, SREGameWorldComponent gameWorldComponent,
            List<ServerPlayer> players) {
        initRoles(players, gameWorldComponent, serverWorld);
        // 触发角色初始化（ModdedRoleAssigned → onInit）：恋跳恋 onInit 发刀、金币清零、重置无聊计时。
        WTLooseEndsGameMode.triggerRoleAssignedEvent(players, gameWorldComponent);
        initCoolDownItems(players, gameWorldComponent);
        initPlayerItems(players, gameWorldComponent);
        sendWelcomePackets(players, gameWorldComponent, role);
    }

    // 4.4.5：宿主把 WTLooseEndsGameMode#initRoles 加了一个 ServerLevel 参数（它自己 initializeGame 里
    // 也是 initRoles(players, gameWorldComponent, serverWorld)），我们的覆盖要跟着签名走。
    @Override
    protected void initRoles(List<ServerPlayer> players, SREGameWorldComponent gameWorldComponent,
            ServerLevel world) {
        for (ServerPlayer player : players) {
            gameWorldComponent.addRole(player, role);
        }
    }

    @Override
    protected void initPlayerItems(List<ServerPlayer> players, SREGameWorldComponent gameWorldComponent) {
        // Bug 修复 50：不再发放亡命徒武器组——职业初始物品（恋跳恋的刀）已由
        // ModdedRoleAssigned → onInit 链路发放（triggerRoleAssignedEvent 触发）。
        // 1.13.0.5：只回收通用发放的钥匙/信件（宿主原版亡命模式靠这里清背包挡掉，见 LooseKeyLetterGuard）。
        LooseKeyLetterGuard.stripAll(players);
    }

    @Override
    protected void sendWelcomePackets(List<ServerPlayer> players, SREGameWorldComponent gameWorldComponent,
            SRERole ignored) {
        for (ServerPlayer player : players) {
            ServerPlayNetworking.send(player,
                    new AnnounceWelcomePayload(role.identifier().toString(), -1, -1));
        }
    }
}
