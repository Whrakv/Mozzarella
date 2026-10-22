package com.mozzarella.role;

import java.util.List;
import java.util.function.Supplier;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.modes.WTLooseEndsGameMode;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.network.original.AnnounceWelcomePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 亡命凑so模式（mozzarella:loose_soyokokoda）——1.13 计划第七节。
 *
 * <p>亡命徒模式的凑so变体局：开局<b>全员</b>分配【亡命凑so】，保留亡命徒模式"互杀至最后一人获胜"
 * 的结算（继承 {@link WTLooseEndsGameMode}）。</p>
 *
 * <p>开局流程：分配角色 → 触发角色初始化（{@code onInit}）→ 开局武器冷却（宿主原样）→
 * 发放职业初始物品（狙击枪+倍镜+配置子弹）+ 亡命模式武器组 + 额外 5 发马格南子弹
 * （凑so 默认 0 发开局，亡命局不能干瞪眼）→ 发身份欢迎包。</p>
 */
public class LooseSoyokokodaGameMode extends WTLooseEndsGameMode {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "loose_soyokokoda");

    /** 注册时由 {@code MozzarellaMod#registerLooseModes} 写入。 */
    public static SRERole role;

    /** 注册好的模式实例（{@code /mzrl:setmode random_loose} 随机启动用）。 */
    public static LooseSoyokokodaGameMode instance;

    public LooseSoyokokodaGameMode() {
        super(ID);
    }

    @Override
    public void initializeGame(ServerLevel serverWorld, SREGameWorldComponent gameWorldComponent,
            List<ServerPlayer> players) {
        initRoles(players, gameWorldComponent, serverWorld);
        // 宿主这条 static 方法触发 ModdedRoleAssigned → onInit（本模式没有自定义 onInit，
        // 但保持与宿主角色初始化流程一致，金币保底等行为照旧）
        WTLooseEndsGameMode.triggerRoleAssignedEvent(players, gameWorldComponent);
        initCoolDownItems(players, gameWorldComponent);
        initPlayerItems(players, gameWorldComponent);
        sendWelcomePackets(players, gameWorldComponent, role);
    }

    // 4.4.5：宿主把 WTLooseEndsGameMode#initRoles 加了一个 ServerLevel 参数（见 LooseKoishiGameMode 同一处说明）。
    @Override
    protected void initRoles(List<ServerPlayer> players, SREGameWorldComponent gameWorldComponent,
            ServerLevel world) {
        for (ServerPlayer player : players) {
            gameWorldComponent.addRole(player, role);
        }
    }

    @Override
    protected void initPlayerItems(List<ServerPlayer> players, SREGameWorldComponent gameWorldComponent) {
        // Bug 修复 50/51/68：不发放亡命徒武器组、不发额外子弹、不手动发初始物品——
        // 初始物品（狙击枪+倍镜+撬棍+贯穿马格南×64）已由 ModdedRoleAssigned → RoleInitialItems
        // 链路统一发放（triggerRoleAssignedEvent 触发），手动再发会重复。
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
