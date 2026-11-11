package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.skill.DestinyEchoSkill;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.original.AnnounceWelcomePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 命运少女【命运的指引】的互换实现，以及公用的"正前方目标"取用工具。
 *
 * <p>互换 = 交换双方职业（{@link SREGameWorldComponent#addRole} 逐人覆盖，<b>不用</b>
 * {@code setRoles}，因为后者会 {@code resetRole} 掉同职业的其他玩家）+ 交换双方整包物品
 * （主背包 / 快捷栏 / 盔甲 / 副手）+ 12 格内 {@code block.portal.travel} 音效 + 给双方补发
 * 身份介绍（{@link AnnounceWelcomePayload}，因为 addRole 只同步角色映射、不发介绍）+
 * <b>刷新【宿命回响】为可用</b>（1.6.8.0 起互换即刷新使用次数；已打出的标记保留）并刷新
 * 新命运少女的技能 HUD。</p>
 *
 * <p>2.4.0 起 {@link #perform} 面向的是<b>任意两名玩家</b>（【命运的指引】可以给两名存活玩家互换身份），
 * 不再假设第一个参数一定是命运少女：身份介绍、互换提示、道具冷却锁、HUD 刷新与"次数 +1"通知
 * 都按<b>互换之后的真实职业</b>分别判定，旧的特例流程（她自己 + 杀手队友）与新的两人组合走同一套。</p>
 */
public final class HaiqingSwap {

    private HaiqingSwap() {
    }

    /** 取正前方 range 格内、存活的玩家（不限阵营，供【宿命回响】标记使用）。 */
    public static Player frontPlayer(ServerPlayer user, double range) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(user,
                (Entity e) -> e instanceof Player p && p != user && GameUtils.isPlayerAliveAndSurvival(p),
                range);
        if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof Player p) {
            return p;
        }
        return null;
    }

    /** 取正前方 range 格内、存活且"拥有击杀能力（{@link SRERole#isKiller()}）"的玩家。 */
    public static Player frontKillerTarget(ServerPlayer user, double range) {
        Player front = frontPlayer(user, range);
        if (front instanceof ServerPlayer sp
                && isValidKillerTarget(sp, SREGameWorldComponent.KEY.get(user.level()))) {
            return front;
        }
        return null;
    }

    /** 目标是否为有效的互换对象：存活 + 是拥有击杀能力的杀手。 */
    public static boolean isValidKillerTarget(ServerPlayer target, SREGameWorldComponent game) {
        if (!GameUtils.isPlayerAliveAndSurvival(target)) {
            return false;
        }
        SRERole role = game.getRole(target);
        return role != null && role.isKiller();
    }

    /**
     * 执行两名玩家之间的身份互换。调用前应已校验双方存活、且阵营互斥矩阵通过
     * （见 {@link HaiqingFactions#canSwap}）。
     */
    public static void perform(ServerPlayer first, ServerPlayer second, SREGameWorldComponent game) {
        SRERole firstRole = game.getRole(first);
        SRERole secondRole = game.getRole(second);
        if (firstRole == null || secondRole == null) {
            return;
        }

        // 1) 交换职业（逐人覆盖，避免 resetRole 影响同职业其他玩家），再统一同步。
        // 集群可以参与互换（用户裁定）：swap 作用域内放行"把某人改成集群"，
        // 因为同一次互换里另一个人正好交出集群，集群总数不变；
        // ClusterTeam 的成员判定以角色表为准，共享生命/团灭/HUD 会自动跟着新持有者。
        ClusterChangeGuard.beginSwap();
        try {
            game.addRole(first, secondRole, false);
            game.addRole(second, firstRole, false);
            game.syncRoles();
        } finally {
            ClusterChangeGuard.endSwap();
        }

        // 2) 交换整包物品（getContainerSize 覆盖 主背包+快捷栏+盔甲+副手），金币按配置决定是否一起换。
        swapInventories(first, second);
        // 1.13.2 第二批（用户定稿）：互换身份时<b>一律连金币一起换</b>——原来要开
        // haiqingSwapBalance 才换。该配置项保留在配置里但不再生效（免得旧配置文件报错）。
        swapBalances(first, second);

        // 3) 用户裁定 77：互换<b>不继承</b>对方身份的状态（原 Bug 43 由本条取代）——
        //    恋恋的暴露名单、刀命中数等一律不随身份转移；互换后双方各自 onInit 重建
        //    （addRole(..., false) 不触发 onInit，这里手动补上）。
        //    命运少女接手杀手身份后由步骤 4 刷新【宿命回响】。
        net.minecraft.server.MinecraftServer server = first.serverLevel().getServer();
        secondRole.onInit(server, first);
        firstRole.onInit(server, second);

        // 4) 互换身份 → 【宿命回响】次数 +1（可叠加，不清空已用；Bug 命运少女-2：未使用再互换
        //    会 +1 而不是始终保持 1），并让每名"互换后持有命运少女身份"的玩家 HUD 立刻反映剩余次数。
        HaiqingState state = HaiqingState.get();
        boolean refreshed = !state.isFrenzyUnlocked() && state.remainingUses() <= 0;
        state.addSwap();
        announceEchoRefresh(first, secondRole, refreshed);
        announceEchoRefresh(second, firstRole, refreshed);

        // 5) 给双方补发身份介绍（addRole 不会自动发）。
        int killerCount = game.getAllKillerTeamPlayers().size();
        int total = game.getRoles().size();
        int innocentCount = Math.max(0, total - killerCount);
        ServerPlayNetworking.send(first,
                new AnnounceWelcomePayload(secondRole.getIdentifier().toString(), killerCount, innocentCount));
        ServerPlayNetworking.send(second,
                new AnnounceWelcomePayload(firstRole.getIdentifier().toString(), killerCount, innocentCount));

        // actionbar：参与互换的通常是杀手阵营，看不到聊天栏
        first.displayClientMessage(Component.translatable("message.mozzarella.haiqing.swap_done"), true);
        second.displayClientMessage(Component.translatable("message.mozzarella.haiqing.swap_done"), true);

        // 6) 互换后双方 N 秒内不能使用任何道具（对各自背包里的全部道具施加冷却，不缩短更长的已有冷却）。
        int lockTicks = MozzarellaConfig.get().haiqingSwapItemLockSeconds * 20;
        lockAllItems(first, lockTicks);
        lockAllItems(second, lockTicks);

        // 7) 互换音效：0 格 = 仅互换双方可闻（1.13）；>0 = 半径广播（旧行为）。
        playSwapSound(first, second);
    }

    /**
     * 互换后：只对<b>新身份是命运少女</b>的那位刷 HUD；若这次互换刚好把她从"无次数"拉回"有次数"，
     * 再补一条"命运重启"的 actionbar 提示（旧实现只提示第二个参数，2.4.0 起两人都可能是命运少女）。
     */
    private static void announceEchoRefresh(ServerPlayer player, SRERole newRole, boolean refreshed) {
        if (newRole == null || !HaiqingRole.ID.equals(newRole.getIdentifier())) {
            return;
        }
        DestinyEchoSkill.refreshHud(player);
        if (refreshed && HaiqingState.get().remainingUses() > 0) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.haiqing.echo_refreshed"), true);
        }
    }

    /** 给玩家背包内所有道具施加至少 {@code ticks} 的冷却，实现互换后短暂无法用任何道具。 */
    private static void lockAllItems(ServerPlayer player, int ticks) {
        if (ticks <= 0 || !(player.getCooldowns() instanceof ClusterCooldownDuck duck)) {
            return;
        }
        Inventory inv = player.getInventory();
        java.util.Set<net.minecraft.world.item.Item> seen = new java.util.HashSet<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var stack = inv.getItem(i);
            if (!stack.isEmpty() && seen.add(stack.getItem())) {
                duck.mozzarella$ensureCooldown(stack.getItem(), ticks);
            }
        }
    }

    /**
     * 对调双方金币（{@code haiqingSwapBalance} 开启时）。先把两边余额都读出来再写，避免写第一个后
     * 读到的已是新值。{@code setBalance} 在数值变化时自带 {@code sync()}，无需另行同步。
     */
    private static void swapBalances(ServerPlayer a, ServerPlayer b) {
        SREPlayerShopComponent shopA = SREPlayerShopComponent.KEY.get(a);
        SREPlayerShopComponent shopB = SREPlayerShopComponent.KEY.get(b);
        int balanceA = shopA.balance;
        int balanceB = shopB.balance;
        shopA.setBalance(balanceB);
        shopB.setBalance(balanceA);
    }

    private static void swapInventories(ServerPlayer a, ServerPlayer b) {
        Inventory ia = a.getInventory();
        Inventory ib = b.getInventory();
        int size = Math.max(ia.getContainerSize(), ib.getContainerSize());
        for (int i = 0; i < size; i++) {
            var sa = ia.getItem(i).copy();
            var sb = ib.getItem(i).copy();
            ia.setItem(i, sb);
            ib.setItem(i, sa);
        }
        ia.setChanged();
        ib.setChanged();
        a.inventoryMenu.broadcastChanges();
        b.inventoryMenu.broadcastChanges();
    }

    /**
     * 互换成功音效：{@code haiqingSwapSoundRadius} 为 0 时只播给<b>互换双方</b>（1.13 计划）；
     * 大于 0 时恢复旧版"半径内所有玩家可闻"。
     */
    private static void playSwapSound(ServerPlayer maiden, ServerPlayer target) {
        int radius = MozzarellaConfig.get().haiqingSwapSoundRadius;
        if (radius <= 0) {
            maiden.playNotifySound(SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F);
            target.playNotifySound(SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F);
            return;
        }
        ServerLevel level = maiden.serverLevel();
        double r2 = (double) radius * radius;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(maiden) <= r2) {
                p.playNotifySound(SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
    }
}
