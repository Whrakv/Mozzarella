package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.game.KillerKnifeShopEntry;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 集群（cluster）——杀手阵营的团队职业。设定见 {@code docs/roles/集群.md}（作者：恋恋）。
 *
 * <p><b>出现方式</b>（1.14.0.0-alpha.6 起恢复自定义闸门，见 {@link ClusterSpawnControl}）：
 * 先过宿主的硬闸门——需要至少 {@link #MIN_PLAYERS} 名玩家（{@code setDefaultEnableNeededPlayerCount}）、
 * 地图/人数上限/未被打成名册禁用；再按"自身概率闸门（{@code spawnInfo.enableChance}）× 集群在杀手池里的
 * 权重占比"掷一次骰：<b>通过</b>就把集群权重临时拉到极大并把 {@code ROLE_MAX} 抬到 99，
 * 使它占满本局<b>全部杀手名额</b>（18 人局 = 3 个集群）；<b>不通过</b>就把 {@code ROLE_MAX} 压成 0，
 * 本局没有集群。两者都在角色分发结束后立刻恢复配置值。
 * 开局的队伍登记见 {@link ClusterRoster}。核心机制：</p>
 * <ul>
 *   <li><b>共享生命 / 一起死</b>：整支队伍共享生命池（初值 = 集群数 X），每次致死消耗，8 格内其他集群
 *       连带各消耗一条命；生命归零时全体同时死亡。见 {@link #allowDeath} + {@link ClusterTeam}。</li>
 *   <li><b>物品冷却</b>：孤立（>8 格）时冷却 ×300%，抱团（≤8 格）时任一集群加冷却会重置附近集群的冷却。
 *       见 {@code com.mozzarella.mixin.ClusterItemCooldownMixin}。</li>
 *   <li><b>主动【集群作战】</b>：将所有集群传送至自身，共享 120 秒冷却。见 {@link ClusterSkill}。</li>
 * </ul>
 *
 * <p>阵营默认（作者确认）：假心情、初始 100 金币、被动每 60 秒 +5——均为杀手阵营默认，无需手动实现。
 * 商店沿用宿主标准杀手商店（11 件）。</p>
 */
public class ClusterRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "cluster");

    /** 集群色 #7A4A3A（棕）。 */
    public static final int COLOR = 0x7A4A3A;

    /**
     * 出现所需的最小玩家数：<b>18 人</b>。
     *
     * <p>18 人局按宿主杀手名额 = 玩家数 / 6 恰好是 3 狼，正是"集群出现时所有杀手都是集群"的前提
     * （≥3 个集群）；19 只是比设计需要多要一个人。</p>
     */
    public static final int MIN_PLAYERS = 18;

    public ClusterRole(int maxSprintTime) {
        super(
                ID,
                COLOR,
                false,            // isInnocent = false（杀手阵营）
                true,             // canUseKiller = true（杀手，可用刀/直觉）
                MoodType.FAKE,    // 假心情（理智不下降，杀手默认）
                maxSprintTime,
                true              // 可见局内时间（杀手默认）
        );
        // 人数门槛：走宿主原生的最小人数机制，不足 18 人时集群不进池（配置可覆盖）
        this.setDefaultEnableNeededPlayerCount(MIN_PLAYERS);
    }

    /**
     * 共享生命 / 一起死。集群受到致死攻击时：
     * <ol>
     *   <li>本次受创集合 = 受击者 + 其 8 格内其他存活集群，生命池按集合大小叠加扣减（传导）；</li>
     *   <li>生命池仍 &gt; 0 → 全员免死（返回 false），仅消耗生命；</li>
     *   <li>生命池 ≤ 0 → 团灭：把其余所有存活集群一并处死，本受击者正常死亡（返回 true）。</li>
     * </ol>
     * 注意宿主边界：{@code allowDeath} 仅在 {@code forceDeath=false} 时被尊重，{@code forceKillPlayer}
     * 那类保底击杀会绕过（与三四第六感同）。
     */
    @Override
    public boolean allowDeath(Player victim, Player killer, ResourceLocation deathReason, boolean spawnBody) {
        // 团灭进行中：这是我们主动连锁处死其余集群触发的死亡，放行即可，避免重复结算
        if (ClusterTeam.isWipeInProgress()) {
            return true;
        }

        double radius = com.mozzarella.config.MozzarellaConfig.get().clusterProximityBlocks;
        List<Player> nearby = ClusterTeam.otherClustersWithin(victim, radius);
        int consumed = 1 + nearby.size(); // 受击者本人 + 传导到的其他集群，各扣一条命
        int remaining = ClusterTeam.consumeLives(consumed);

        if (remaining > 0) {
            // 生命池未耗尽：全员免死，并给出受创反馈（第 44 项）
            notifyLifeLoss(victim, killer);
            return false;
        }

        // 生命池耗尽 → 团灭：处死其余所有存活集群，本受击者正常死
        ClusterTeam.setWipeInProgress(true);
        try {
            if (victim.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                for (net.minecraft.server.level.ServerPlayer other : ClusterTeam.livingClusters(serverLevel)) {
                    if (other.getUUID().equals(victim.getUUID())) {
                        continue;
                    }
                    com.mozzarella.util.KillSettlement.request(other, true, killer, deathReason, false,
                            task -> () -> {
                                boolean previous = ClusterTeam.isWipeInProgress();
                                ClusterTeam.setWipeInProgress(true);
                                try { task.run(); }
                                finally { ClusterTeam.setWipeInProgress(previous); }
                            }, outcome -> {});
                }
            }
        } finally {
            ClusterTeam.setWipeInProgress(false);
        }
        return true;
    }

    /**
     * 集群挡下一击（未击杀）时的反馈（第 44 项，1.14.0.0-alpha.14）：
     * <ul>
     *   <li><b>攻击者</b>：<b>必须与"打普通护盾"时一模一样</b>——用宿主自己的
     *       {@code message.bartender.armor_broke}（{@code 目标的盾被破坏了}，红色）＋音效
     *       {@code TMMSounds.ITEM_PSYCHO_ARMOUR}。<b>不能</b>用带目标名字或集群专属字样的文案：
     *       那等于告诉攻击者"你打的是集群"（1.14.0.0 第 2 项的用户裁定）。</li>
     *   <li><b>集群全员</b>：{@code message.mozzarella.cluster.lives_reduced}（"你们的生命减少了"）——
     *       这条只发给集群自己，不会泄露给攻击者。</li>
     * </ul>
     */
    private static void notifyLifeLoss(Player victim, Player killer) {
        if (killer instanceof ServerPlayer attacker) {
            attacker.displayClientMessage(
                    Component.translatable("message.bartender.armor_broke").withStyle(ChatFormatting.RED), true);
            attacker.playNotifySound(TMMSounds.ITEM_PSYCHO_ARMOUR, SoundSource.PLAYERS, 1f, 1f);
        }
        Component message = Component.translatable("message.mozzarella.cluster.lives_reduced");
        if (victim instanceof ServerPlayer victimPlayer) {
            victimPlayer.displayClientMessage(message, true);
        }
        if (victim.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            for (ServerPlayer member : ClusterTeam.livingClusters(serverLevel)) {
                if (member == victim) {
                    continue; // 受击者本人上面已经发过
                }
                member.displayClientMessage(message, true);
            }
        }
    }

    /** 宿主标准杀手商店（11 件，作者确认）：价格取 {@link SREConfig} 默认。 */
    /**
     * 把队伍共享生命数同步到该玩家的 {@code status}，供右下角生命 HUD 显示
     * （{@code MozzarellaClient} 里注册的 {@code RoleHudRenderCallback}）。
     * 只在数值变化时 {@code sync()}，避免每 tick 发包；非对局中 / 队伍未登记时置 -1（HUD 隐藏）。
     */
    @Override
    public void serverTick(@NotNull ServerPlayer player) {
        SREAbilityPlayerComponent comp = SREAbilityPlayerComponent.KEY.get(player);
        boolean running = SREGameWorldComponent.KEY.get(player.level()).isRunning();
        int lives = (running && ClusterTeam.isActive()) ? ClusterTeam.getLives() : -1;
        if (comp.status != lives) {
            comp.status = lives;
            comp.sync();
        }
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        SREConfig cfg = SREConfig.instance();
        List<ShopEntry> entries = new ArrayList<>();
        // 武器
        entries.add(new KillerKnifeShopEntry(cfg.knifePrice));                                    // 刀 130
        entries.add(new ShopEntry(TMMItems.REVOLVER.getDefaultInstance(), cfg.revolverPrice, ShopEntry.Type.WEAPON));   // 左轮 285
        entries.add(new ShopEntry(TMMItems.GRENADE.getDefaultInstance(), cfg.grenadePrice, ShopEntry.Type.WEAPON));     // 手榴弹 330
        entries.add(new ShopEntry(new ItemStack(org.agmas.noellesroles.init.ModItems.SHORT_SHOTGUN),
                cfg.shortShotgunPrice, ShopEntry.Type.WEAPON));                                    // 短管霰弹枪 300
        entries.add(new ShopEntry(TMMItems.PSYCHO_MODE.getDefaultInstance(), cfg.psychoModePrice, ShopEntry.Type.WEAPON)); // 疯狂模式 400
        // 工具
        entries.add(new ShopEntry(TMMItems.FIRECRACKER.getDefaultInstance(), cfg.firecrackerPrice, ShopEntry.Type.TOOL)); // 鞭炮 10
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), cfg.lockpickPrice, ShopEntry.Type.TOOL));     // 开锁器 80
        entries.add(new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(), cfg.crowbarPrice, ShopEntry.Type.TOOL));       // 撬棍 35
        entries.add(new ShopEntry(TMMItems.BODY_BAG.getDefaultInstance(), cfg.bodyBagPrice, ShopEntry.Type.TOOL));      // 裹尸袋 100
        entries.add(ModShopEntries.blackout(cfg.blackoutPrice));                                                        // 停电 100（买下即黑）
        entries.add(new ShopEntry(TMMItems.NOTE.getDefaultInstance(), cfg.notePrice, ShopEntry.Type.TOOL));             // 便签 10
        return entries;
    }
}
