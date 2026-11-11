package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.game.KillerKnifeShopEntry;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 命运少女（haiqing）——杀手阵营。
 *
 * <p>核心玩法（详见 {@code docs/roles/命运少女.md}）：</p>
 * <ul>
 *   <li><b>【命运创伤】（1.13 计划，取代旧"刀锁"）</b>：场上存在"有击杀能力的杀手队友"（≥1）时，
 *       命运少女的刀仍可用，但命中<b>不击杀</b>、改为对目标施加【命运创伤】（禁言/禁语音/
 *       物品全冷却/杀手直觉深蓝高亮；队友清零后创伤者累计 30 秒处死，击杀者记命运少女）。
 *       判定走 {@link HaiqingKnifeLock#isTraumaMode}，状态机见 {@link HaiqingTrauma}；</li>
 *   <li>核心道具【命运的指引】：长按 6 秒与杀手互换职业+全部物品，见
 *       {@link com.mozzarella.item.FateGuidanceItem} / {@link HaiqingSwap}；</li>
 *   <li>被动【幸运点】与主动【宿命回响】/无护盾疯魔：见
 *       {@link HaiqingLuckyPoints} / {@link DestinyEchoSkill} / {@link HaiqingState}。</li>
 * </ul>
 *
 * <p>设定来自职业提交表（作者：三四）：颜色 #A0CBF5，假心情，无限体力，初始 100 金币，
 * 商店 6 件（命运的指引 / 刀 / 开锁器 / 撬棍 / 鞭炮 / 便签）。</p>
 */
public class HaiqingRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "haiqing");

    // 【命运的指引】售价改走 MozzarellaConfig#haiqingGuidancePrice（1.6.25.0 由固定 120 下调为可配、默认 60）；
    // 其余标准道具沿用 SREConfig 默认价，与提交表一致。

    public HaiqingRole() {
        super(
                ID,
                0xA0CBF5,            // #A0CBF5 浅蓝
                false,               // isInnocent = false（杀手阵营）
                true,                // canUseKiller = true（杀手，可用刀/直觉）
                MoodType.FAKE,       // 假心情
                Integer.MAX_VALUE,   // 无限体力（提交表填 0 = 无限；宿主里 0 反而是不能疾跑，MAX_VALUE 才跳过体力限制）
                true                 // 可见局内时间（【幸运点】依赖时间事件）
        );
        // Bug 修复 40/128：命运少女只在「2 狼及以上」的对局出现——宿主杀手名额 = 玩家数 / 6，
        // 12 人局恰好 2 名杀手（参考集群旧版 3 狼门槛的做法；命令强制杀手数时此门槛仍生效）。
        // 128 根因：只写 spawnInfo.minEnabledPlayer=12 会被 config json
        // （starrailexpress-spawninfo.json，宿主每局开局把磁盘值写回 spawnInfo）覆盖回 -1；
        // 所以走 defaultEnableNeedPlayerCount（生成 json 的门槛字段，集群 19 人同款写法）。
        // 1.14.0.0-alpha.5：12 只是**默认值**，不再豁免 config json —— 需要时可以
        // /tmm:config spawn_info role mozzarella:haiqing set min_player <n> 覆盖。
        setDefaultEnableNeededPlayerCount(12);
        this.spawnInfo.minEnabledPlayer = 12;
    }

    /**
     * 客户端预检：创伤模式下刀<b>照常能用</b>（只是命中不击杀），故不再拦截。
     * 宿主 {@code KnifeItem#releaseUsing} 在客户端调用本方法，直接放行。
     */
    @Override
    public boolean onUseKnife(Player player) {
        return super.onUseKnife(player);
    }

    /**
     * 服务端权威命中判定：创伤模式（存在击杀能力队友）→ 取消击杀、对目标施加【命运创伤】；
     * 队友清零 → 正常击杀。
     */
    @Override
    public boolean onUseKnifeHit(Player player, Player target) {
        if (HaiqingKnifeLock.isTraumaMode(player)) {
            if (target instanceof net.minecraft.server.level.ServerPlayer sp) {
                HaiqingTrauma.apply(sp);
                // Bug 修复 83：施加创伤的音效，仅命运少女自己可听见
                player.playNotifySound(net.minecraft.sounds.SoundEvents.ENDERMAN_TELEPORT,
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 0.8f);
            }
            // Bug 修复 37：施加创伤后刀照常进入冷却（宿主默认刀冷却；onUseKnifeHit 返回 false
            // 会跳过宿主那套冷却结算，这里补上）。
            if (!player.isCreative()) {
                player.getCooldowns().addCooldown(io.wifi.starrailexpress.index.TMMItems.KNIFE,
                        io.wifi.starrailexpress.game.GameConstants.ITEM_COOLDOWNS.getOrDefault(
                                io.wifi.starrailexpress.index.TMMItems.KNIFE, 80));
            }
            return false;
        }
        return super.onUseKnifeHit(player, target);
    }

    /**
     * 【被动·你有我有】：宿主按杀手任务结算金币（默认 +5），然后技能结算队友到账额
     * 与自己的任务净收入（分别默认 +10、0）。平民任务奖励从未发给杀手，不能再扣一次。
     */
    @Override
    public void onFinishQuest(net.minecraft.world.entity.player.Player player, String quest) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
            HaiqingTransfer.payOut(sp);
        }
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        List<ShopEntry> entries = new ArrayList<>();
        // 【命运的指引】1.13.2 起<b>不再出售</b>：只能靠「你有我有」累计转账
        //（{@code haiqingGuidanceFromTransfers} 次）或【宿命回响】者死亡时补发，
        // 所以商店里原来那一行被移除（配置项 haiqingGuidancePrice 也一并删除）。
        // 刀（走宿主动态刀条目：murder 模式带耐久、耗尽可替换、首购 -50%）
        entries.add(new KillerKnifeShopEntry(SREConfig.instance().knifePrice));
        // 假左轮手枪（2.2.8，用户 10/29）：宿主的 noellesroles:fake_revolver，能开枪但杀不了人；0 = 不上架
        int fakeRevolverPrice = MozzarellaConfig.get().haiqingFakeRevolverPrice;
        if (fakeRevolverPrice > 0) {
            entries.add(new ShopEntry(
                    org.agmas.noellesroles.init.ModItems.FAKE_REVOLVER.getDefaultInstance(),
                    fakeRevolverPrice, ShopEntry.Type.WEAPON));
        }
        // 开锁器 / 撬棍 / 鞭炮 / 便签（价格与提交表一致，即宿主默认价）
        entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(),
                SREConfig.instance().lockpickPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.CROWBAR.getDefaultInstance(),
                SREConfig.instance().crowbarPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.FIRECRACKER.getDefaultInstance(),
                SREConfig.instance().firecrackerPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(TMMItems.NOTE.getDefaultInstance(),
                SREConfig.instance().notePrice, ShopEntry.Type.TOOL));
        // 停电（关灯）：买下即全场漆黑、不发道具（与宿主及其它职业商店同一套写法）
        entries.add(ModShopEntries.blackout(MozzarellaConfig.get().haiqingBlackoutPrice));
        // 【创伤激发】（第 135 项）：买下<b>即立刻激发</b>场上全部现存命运创伤，不发道具、
        // 不消耗、不占背包；条目自己进 60 秒冷却（可配）。场上一个创伤者都没有时购买不成立、钱不扣。
        MozzarellaConfig cfg = MozzarellaConfig.get();
        if (cfg.haiqingTraumaExcitePrice > 0) {
            net.minecraft.world.item.ItemStack icon =
                    com.mozzarella.item.ModItems.TRAUMA_EXCITE.getDefaultInstance();
            icon.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                    net.minecraft.network.chat.Component
                            .translatable("item.mozzarella.trauma_excite"));
            entries.add(ModShopEntries.instantAction(icon, cfg.haiqingTraumaExcitePrice,
                    ShopEntry.Type.TOOL,
                    p -> p instanceof net.minecraft.server.level.ServerPlayer sp
                            && HaiqingTrauma.exciteAll(sp.getServer()),
                    cfg.haiqingTraumaExciteCooldownSeconds));
        }
        // 【宿命回响·追加次数】（2.4.0）：花 haiqingEchoBuyPrice（默认 120）金币把【宿命回响】的
        // 使用次数 +1，买下即生效、不发道具、不占背包；不设购买冷却（有钱就能一直买）。
        // 次数走与"互换身份"同一个入口 HaiqingState#addSwap()，所以 HUD 的 ×N 立刻 +1。
        if (cfg.haiqingEchoBuyPrice > 0) {
            net.minecraft.world.item.ItemStack icon =
                    net.minecraft.world.item.Items.ECHO_SHARD.getDefaultInstance();
            icon.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                    net.minecraft.network.chat.Component.translatable("item.mozzarella.haiqing_echo"));
            entries.add(ModShopEntries.instantAction(icon, cfg.haiqingEchoBuyPrice,
                    ShopEntry.Type.TOOL,
                    p -> {
                        if (!(p instanceof net.minecraft.server.level.ServerPlayer sp)) {
                            return false;
                        }
                        HaiqingState.get().addSwap();
                        // 立刻把新次数推到技能栏（echo_swaps 也决定 maxCharges，refreshHud 幂等）
                        com.mozzarella.skill.DestinyEchoSkill.refreshHud(sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component
                                .translatable("message.mozzarella.haiqing.echo_refreshed")
                                .withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), true);
                        return true;
                    },
                    0));
        }
        return entries;
    }
}
