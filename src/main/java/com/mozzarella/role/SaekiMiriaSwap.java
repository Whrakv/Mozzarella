package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.SaekiMiriaLockPayload;
import com.mozzarella.network.SaekiMiriaSkinPayload;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.network.original.AnnounceWelcomePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 【魔法·互换】的全部状态：<b>蓄力</b>与<b>互换中</b>两张表，外加一张<b>定格</b>表。
 *
 * <h3>蓄力</h3>
 * <p>技能键按下去只是<b>开了个头</b>，真正的判定在之后每一刻的 {@code Phase.HOLD} 里：
 * 目标还在不在 4 格内、还活着没有、<b>有没有挪窝</b>。任何一条不成立当场作废，
 * 并且<b>把冷却退回去</b>——蓄力失败不该按一次完整的技能来罚。</p>
 *
 * <p>"松手"是<b>数出来的</b>，不是收到的：宿主的 {@code Phase.RELEASE} 压根不会走到
 * handler 里（{@code useUnified} 在调用 handler 之前就 {@code stopCasting} 并 return 了），
 * 所以只能反过来看——连着 {@link #HOLD_GRACE_TICKS} 刻没有 HOLD 送上门，就算他放开了。</p>
 *
 * <h3>互换中</h3>
 * <p>一组互换记两个人：{@code miria} 是原来的米莉亚（此刻顶着对方的身份），
 * {@code partner} 是被互换的那个人（此刻是<b>新的米莉亚</b>，提前结束的开关在他手上）。</p>
 *
 * <p>换的是四样：<b>职业、修饰符、皮肤、位置</b>。物品与金币<b>默认不换</b>（用户裁定），
 * 但各有一个开关（{@code saekiMiriaSwapItems} / {@code saekiMiriaSwapBalance}）。
 * 两个开关的取值在<b>互换成立的那一刻就记进这一组里</b>，换回时照记下的来——
 * 否则管理员中途一改配置，东西就只出去、不回来了。
 * 换回时是"同一套动作再来一遍"，位置也跟着再换一次——所以隔了 90 秒，两人多半会
 * 被拽到对方此刻所在的地方，而不是各自回到原点。</p>
 *
 * <h3>定格</h3>
 * <p>中途<b>谁死了都不再换回</b>（投稿明写），活着的那位就这么顶下去。这时那张换皮映射
 * 得<b>留在表里</b>——"永久保持对应状态"当然也包括那张脸。掉线换不回来时同样处理。</p>
 */
public final class SaekiMiriaSwap {

    /** 连着几刻没收到 HOLD 就判定为松手。旧值 4 在服务器高负载/玩家高延迟下太脆（掉几 tick 包就误判
     * 中断——"别人频繁不生效、房主测不出来"的典型成因）。放宽到 10（0.5s）：蓄力进度已改为<b>按时间
     * 推进</b>（见 {@code Charge.pressAt}），HOLD 掉包不再拖慢进度，宽限只负责"松开后多久判定松手"。 */
    private static final int HOLD_GRACE_TICKS = 10;

    /** 目标"静止不动"允许的位移（格）。站着不动时坐标是<b>纹丝不动</b>的，这点余量只防抖。 */
    private static final double STILL_TOLERANCE = 0.15;

    /** 蓄力进度多久刷一次 actionbar（刻）。 */
    private static final int PROGRESS_INTERVAL = 4;

    /** 正在蓄力：米莉亚 UUID → 进度。 */
    private static final Map<UUID, Charge> charging = new HashMap<>();

    /** 正在互换中的每一组。 */
    private static final List<Swap> swaps = new ArrayList<>();

    /** 已经定格、再也换不回去的换皮映射：这个人 → 他脸上顶着的那位。 */
    private static final Map<UUID, UUID> frozenSkins = new LinkedHashMap<>();

    /** 1.13.0.5「永久锁定」：新米莉亚蹲下+技能键主动锁定的双方。锁定后不再自动换回、技能永久不可用。 */
    private static final Set<UUID> LOCKED_FOREVER = new HashSet<>();

    /** 上一次广播出去的换皮表，用来避免每刻重复发包。 */
    private static List<UUID> lastPlayers = List.of();
    private static List<UUID> lastSkins = List.of();

    private SaekiMiriaSwap() {
    }

    private static final class Charge {
        /** 活人模式：目标玩家；尸体模式：那具尸体的主人（死者）。 */
        final UUID target;
        /** 尸体模式：尸体实体自己的 UUID（用来逐刻确认"还是同一具"）；活人模式为 null。 */
        final UUID corpse;
        /** 目标开始蓄力时所在的位置——之后每刻拿它对一次，动了就作废。 */
        final Vec3 anchor;
        /** 按下技能键（PRESS 到达服务端）的 gameTime——蓄力进度<b>从这一拍开始计</b>。
         *  之前以"第一个 HOLD 到达"为起点：客户端长按流建立晚几秒（网络/客户端 tick 延迟），
         *  倒计时就晚几秒才开始（"过了好几秒才从 10 往下减"）；抖动重发 PRESS 还会重建 Charge
         *  把进度打回 10 秒（"卡在 10 不往下减"）。按下即计时后，进度只取决于服务端时间，
         *  HOLD 包只负责"确认玩家仍按住"，晚到/掉包都不再拖慢蓄力。 */
        final long pressAt;
        /** 是否收到过至少一个 HOLD（长按流确认）。在它之前绝不完成蓄力——按下即松手的 tap、
         *  从未建立长按流的幽灵态都不能互换（1.13.0.6 语义）。 */
        boolean holdReceived = false;
        long lastHold;

        Charge(UUID target, UUID corpse, Vec3 anchor, long now) {
            this.target = target;
            this.corpse = corpse;
            this.anchor = anchor;
            this.pressAt = now;
            this.lastHold = now;
        }

        /** 这一次蓄力瞄的是尸体（【未完成的心愿】）而不是活人。 */
        boolean wish() {
            return corpse != null;
        }
    }

    private static final class Swap {
        /** 原来的米莉亚：互换期间顶着对方的身份，对这 90 秒<b>无能为力</b>。 */
        final UUID miria;
        /** 被互换的人：互换期间是"新的米莉亚"，<b>提前结束的开关在他手上</b>。 */
        final UUID partner;
        final long endsAt;
        /** 互换成立那一刻的两个开关，换回时照这个来，不重读配置。 */
        final boolean withItems;
        final boolean withBalance;

        Swap(UUID miria, UUID partner, long endsAt, boolean withItems, boolean withBalance) {
            this.miria = miria;
            this.partner = partner;
            this.endsAt = endsAt;
            this.withItems = withItems;
            this.withBalance = withBalance;
        }

        boolean has(UUID id) {
            return miria.equals(id) || partner.equals(id);
        }
    }

    // ==================== 对外：技能的两个阶段 ====================

    /**
     * 技能键<b>按下</b>：先看是不是"新米莉亚要收场"，否则开始蓄力。
     *
     * @return 是否要让宿主认为技能已释放（<b>只有 true 才会进入 {@code Phase.HOLD}</b>——
     *         宿主的 {@code shouldRunHold} 认的是 {@code markSkillUsed} 里记下的
     *         {@code castingSkill}，PRESS 返回 false 就再也没有下文了）
     */
    public static boolean onPress(ServerPlayer player) {
        // 1.13.0.5：已被永久锁定的双方——【魔法·互换】永久不可用，按了只提示
        if (LOCKED_FOREVER.contains(player.getUUID())) {
            deny(player, "message.mozzarella.miria.locked_forever");
            return false;
        }
        Swap swap = swapOf(player.getUUID());
        if (swap != null) {
            if (player.getUUID().equals(swap.partner)) {
                // 1.13.0.5：蹲下+技能键 = 永久锁定（双方身份就此定格），
                // 不再自动换回，技能也随之永久失效。
                if (player.isCrouching()) {
                    dbg(player, "新米莉亚蹲下+技能键 → 永久锁定");
                    lockForever(player.getServer(), swap);
                    return true;
                }
                // 新的米莉亚按下技能键 = 提前结束。投稿的脚注：主动权在被互换的人手里。
                dbg(player, "新米莉亚按下技能键→提前结束");
                finish(player.getServer(), swap, "message.mozzarella.miria.ended_early");
                return true;
            }
            // 理论上走不到：原米莉亚此刻顶着对方的职业，技能键连的不是这里。
            dbg(player, "互换中原米莉亚按技能键(应到不了)");
            return false;
        }
        boolean ok = beginCharge(player);
        if (!ok) {
            dbg(player, "PRESS→beginCharge 失败(无目标/目标忙/命运少女)");
        }
        return ok;
    }

    /**
     * 技能键<b>按住</b>的每一刻。一律返回 false——蓄力途中什么都不该"算作一次释放"，
     * 而且此时技能正冷着（PRESS 那下已经 {@code markSkillUsed}），返回 true 会让宿主
     * {@code stopCasting}，HOLD 当场断供。
     */
    public static boolean onHold(ServerPlayer player) {
        Charge charge = charging.get(player.getUUID());
        MinecraftServer server = player.getServer();
        if (charge == null || server == null) {
            return false;
        }
        charge.lastHold = now(server);
        charge.holdReceived = true; // 首个 HOLD：长按流确认。此后的蓄力完成只看 pressAt 起的耗时。

        MozzarellaConfig cfg = MozzarellaConfig.get();
        String failure = validate(player, charge, cfg);
        if (failure != null) {
            abort(player, failure);
            return false;
        }

        int need = Math.max(1, cfg.saekiMiriaChargeSeconds) * 20;
        long elapsed = now(server) - charge.pressAt;
        if (elapsed >= need) {
            dbg(player, "蓄满 " + elapsed + " tick → " + (charge.wish() ? "performWish" : "perform"));
            charging.remove(player.getUUID());
            if (charge.wish()) {
                SaekiMiriaWish.perform(server, player, charge.corpse);
            } else {
                perform(server, player, server.getPlayerList().getPlayer(charge.target));
            }
            return false;
        }
        // 进度提示按经过时间刷（PROGRESS_INTERVAL tick 一次）
        if (elapsed % PROGRESS_INTERVAL == 0) {
            if (elapsed % 20 == 0) {
                dbg(player, "蓄力中 elapsed=" + elapsed + "/" + need);
            }
            int left = (int) ((need - elapsed + 19) / 20);
            player.displayClientMessage(Component.translatable("message.mozzarella.miria.charging",
                    chargeName(server, charge), left).withStyle(ChatFormatting.GOLD), true);
        }
        return false;
    }

    /** 蓄力提示里显示谁的名字：活人目标用玩家名，尸体用主人的名字（离线时退回尸体上记的名字）。 */
    private static Component chargeName(MinecraftServer server, Charge charge) {
        if (charge.wish()) {
            // 第 190 项（用户 10/1）：尸体支显示什么由 {@code SaekiMiriaWish#corpseDisplayName}
            // 一处说了算（含"是否隐藏尸体身份"的常量开关）——预览法阵这条快捷栏提示与它同源。
            return SaekiMiriaWish.corpseDisplayName(server, charge.target);
        }
        ServerPlayer target = server.getPlayerList().getPlayer(charge.target);
        // 第 190 项（用户 10/1）：快捷栏提示统一用**原始玩家名**，不要带 ID 外观的显示名
        return target == null ? Component.literal("?") : SaekiMiriaWish.plainName(target);
    }

    // ==================== 蓄力 ====================

    private static boolean beginCharge(ServerPlayer miria) {
        // 1.13.0.10：已有进行中的蓄力时，重复 PRESS（按键抖动 / 客户端点击事件重发）直接放行，
        // 不重建 Charge——否则进度被打回 pressAt、倒计时反复从 10 秒开始（"卡在 10 不往下减"）。
        if (charging.containsKey(miria.getUUID())) {
            return true;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 1.14.0.0-alpha.38：同一条射线现在也认尸体——指着尸体按住就是【互换·未完成的心愿】。
        Entity aimed = SaekiMiriaSkill.aimAny(miria, cfg.saekiMiriaRange);
        UUID targetId;
        UUID corpseId = null;
        Vec3 anchor;
        if (aimed instanceof ServerPlayer target) {
            targetId = target.getUUID();
            anchor = target.position();
        } else if (aimed instanceof PlayerBodyEntity body) {
            targetId = body.getPlayerUuid();
            corpseId = body.getUUID();
            anchor = body.position();
            if (!SaekiMiriaWish.canUse()) {
                deny(miria, SaekiMiriaWish.usedThisRound() ? "message.mozzarella.miria.wish_used"
                        : "message.mozzarella.miria.wish_not_ready",
                        SaekiMiriaWish.threshold(), SaekiMiriaWish.deathsThisRound());
                dbg(miria, "尸体模式但心愿不可用（已用=" + SaekiMiriaWish.usedThisRound()
                        + "，死亡=" + SaekiMiriaWish.deathsThisRound() + "）");
                return false;
            }
        } else {
            deny(miria, "message.mozzarella.miria.no_target");
            return false;
        }
        // 1.13.1.8：使用【互换】要花钱——按下（开始蓄力）先查余额，不够就当场提示、不进施法也不进冷却。
        // 蓄满那一刻（perform）会再查一次并真正扣款，防止蓄力期间把金币花掉。
        int cost = Math.max(0, cfg.saekiMiriaSkillCost);
        if (cost > 0 && SREPlayerShopComponent.KEY.get(miria).balance < cost) {
            deny(miria, "message.mozzarella.miria.no_money", cost);
            dbg(miria, "金币不足，无法开始施法（需要 " + cost + "）");
            return false;
        }
        // 1.13.0.5：目标"不可互换"（命运少女等）与"正在互换中"的判定<b>不再放在按下瞬间</b>——
        // 立刻提示等于免费验身份（照着点一下就暴露对面是命运少女）。改为蓄力全程沉默，
        // 到蓄满那一刻才在 {@link #perform} 里揭晓并作废（只退冷却）。这里只拦"根本没锁到人"。
        charging.put(miria.getUUID(),
                new Charge(targetId, corpseId, anchor, now(miria.getServer())));
        dbg(miria, (corpseId == null ? "开始蓄力，目标=" + aimed.getName().getString()
                : "开始蓄力（心愿），尸体=" + corpseId));
        return true;
    }

    /** 蓄力还成不成立；不成立返回该报的那句话的 key。 */
    private static String validate(ServerPlayer miria, Charge charge, MozzarellaConfig cfg) {
        if (!GameUtils.isPlayerAliveAndSurvival(miria)) {
            return "message.mozzarella.miria.interrupted";
        }
        if (charge.wish()) {
            // 心愿：尸体还在不在、有没有走远、准心还指着它、门槛是否仍然成立（不至于半路被人用掉）
            PlayerBodyEntity body = SaekiMiriaWish.corpseById(miria, charge.corpse);
            if (body == null) {
                return "message.mozzarella.miria.wish_corpse_gone";
            }
            if (miria.distanceToSqr(body) > cfg.saekiMiriaRange * cfg.saekiMiriaRange) {
                return "message.mozzarella.miria.target_far";
            }
            if (!SaekiMiriaWish.canUse()) {
                return SaekiMiriaWish.usedThisRound() ? "message.mozzarella.miria.wish_used"
                        : "message.mozzarella.miria.wish_not_ready";
            }
            Entity aimed = SaekiMiriaSkill.aimAny(miria, cfg.saekiMiriaRange);
            if (aimed == null || !aimed.getUUID().equals(charge.corpse)) {
                return "message.mozzarella.miria.aim_lost";
            }
            return null;
        }
        ServerPlayer target = miria.getServer() == null ? null
                : miria.getServer().getPlayerList().getPlayer(charge.target);
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            return "message.mozzarella.miria.target_gone";
        }
        if (target.position().distanceToSqr(charge.anchor) > STILL_TOLERANCE * STILL_TOLERANCE) {
            return "message.mozzarella.miria.target_moved";
        }
        if (miria.distanceToSqr(target) > cfg.saekiMiriaRange * cfg.saekiMiriaRange) {
            return "message.mozzarella.miria.target_far";
        }
        // 隔着墙也算数（投稿明写），所以只要准心还在人身上就行，不复核视线。
        Entity aimed = SaekiMiriaSkill.aimAny(miria, cfg.saekiMiriaRange);
        if (aimed == null || !aimed.getUUID().equals(charge.target)) {
            return "message.mozzarella.miria.aim_lost";
        }
        return null;
    }

    /** 蓄力作废：清表 + 退冷却 + 报一句。 */
    private static void abort(ServerPlayer miria, String messageKey) {
        dbg(miria, "蓄力作废：" + messageKey);
        charging.remove(miria.getUUID());
        SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
        deny(miria, messageKey);
    }

    // ==================== 互换 ====================

    /** 蓄满 5 秒，正式互换。 */
    private static void perform(MinecraftServer server, ServerPlayer miria, ServerPlayer target) {
        dbg(miria, "perform：与 " + (target == null ? "?" : target.getGameProfile().getName()) + " 互换");
        // 1.13.0.6：蓄满后的最终校验只剩硬性冲突（目标已不在 / 已卷入别人的互换）。
        // 命运少女等"允许互换"的职业不再免疫（用户裁定，见下方注释）；提示延后到蓄满的
        // 设计保留，避免"按下即提示"泄露目标身份——但现在不存在"蓄满才揭晓不可互换"
        // 的职业了，校验只剩目标是否还活着 / 是否忙。
        if (target == null || !GameUtils.isPlayerAliveAndSurvival(target)) {
            dbg(miria, "蓄满后目标已不在/死亡");
            SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
            deny(miria, "message.mozzarella.miria.target_gone");
            return;
        }
        // 1.13.0.6：命运少女等"允许互换"的职业不再免疫（移除 perform 里的命运少女拦截）。
        // 之前的拦截本意是防"按下即提示泄露目标身份"（判定延后），与"不被夺舍"（宿主
        // changeRole 专属，我们走 addRole 天然绕开）混为一谈；用户裁定命运少女可作为
        // 米莉亚的互换对象，故此处仅保留"目标正卷入别人的互换"这一硬性冲突检查。
        if (swapOf(target.getUUID()) != null) {
            dbg(miria, "蓄满后目标已卷入互换→无法互换");
            SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
            deny(miria, "message.mozzarella.miria.busy_target");
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // 1.13.1.8：互换成立前查余额并扣款——蓄力那 10 秒里金币可能已被花掉/被扣走。
        // 扣款必须在 apply <b>之前</b>：开了"互换金币"时 apply 会把双方余额对调，之后从米莉亚
        // 手上扣就变成"让对面替她付账"了。apply 失败则原路退款。
        int cost = Math.max(0, cfg.saekiMiriaSkillCost);
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(miria);
        if (cost > 0) {
            if (shop.balance < cost) {
                dbg(miria, "蓄满但金币不足（需要 " + cost + "，现有 " + shop.balance + "）→ 作废");
                SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
                deny(miria, "message.mozzarella.miria.no_money", cost);
                return;
            }
            shop.addToBalance(-cost);
        }
        boolean withItems = cfg.saekiMiriaSwapItems;
        boolean withBalance = cfg.saekiMiriaSwapBalance;
        if (!apply(miria, target, withItems, withBalance)) {
            dbg(miria, "apply 失败(角色为空等)");
            if (cost > 0) {
                shop.addToBalance(cost); // 互换没成，钱退回去
            }
            SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
            return;
        }
        dbg(miria, "apply 成功");
        if (cost > 0) {
            miria.displayClientMessage(Component.translatable("message.mozzarella.miria.cost_paid", cost)
                    .withStyle(ChatFormatting.GRAY), true);
            dbg(miria, "扣除互换花费 " + cost + " 金币");
        }
        // Bug 修复 6/85：互换后旧米莉亚的技能 HUD 还停在「魔法·互换 就绪」却用不了——
        // 技能面板读的是客户端缓存的角色与技能状态，addRole 的 CCA 同步未必及时覆盖两边，
        // 这里逐个玩家把角色映射与技能状态再推一遍。
        // 新米莉亚得能<b>随时</b>按下技能键收场，所以先把他那份技能的冷却清零
        // （万一他先前当过米莉亚、状态里还留着冷却，这个开关就按不动了）——
        // Bug 修复 121：清零必须在 refreshSkillHud 发包<b>之前</b>完成，否则新值推不出去。
        SREAbilityPlayerComponent.KEY.get(target).setSkillCooldown(SaekiMiriaSkill.ID, 0);
        refreshSkillHud(miria);
        refreshSkillHud(target);
        int seconds = Math.max(1, cfg.saekiMiriaSwapSeconds);
        Swap swap = new Swap(miria.getUUID(), target.getUUID(), now(server) + seconds * 20L,
                withItems, withBalance);
        swaps.add(swap);
        // Bug 修复 143：互换成立那一刻 → 双方收一份"发起方（原米莉亚）技能已锁定"的通知。
        sendSwapLock(server, swap, true);
        // 1.14.0.0-alpha.38（第 131 项）：互换成立后的头几秒双方"说不出话"——
        // 身份与脸都换了，当场开麦/打字对上口径就白换了。默认 10 秒，0 = 不静音。
        int muteSeconds = Math.max(0, cfg.saekiMiriaSwapMuteSeconds);
        if (muteSeconds > 0) {
            muteBriefly(miria, muteSeconds);
            muteBriefly(target, muteSeconds);
        }
        broadcastSkins(server);
        miria.displayClientMessage(Component.translatable("message.mozzarella.miria.swapped_self",
                target.getDisplayName(), seconds).withStyle(ChatFormatting.GOLD), true);
        target.displayClientMessage(Component.translatable("message.mozzarella.miria.swapped_target",
                seconds).withStyle(ChatFormatting.GOLD), true);
    }

    /** Bug 修复 6/85：把某人的角色映射与技能状态强制推给其客户端，技能 HUD 据此刷新。 */
    static void refreshSkillHud(ServerPlayer player) {
        io.wifi.starrailexpress.cca.SRERoleWorldComponent roleWorld =
                io.wifi.starrailexpress.cca.SRERoleWorldComponent.KEY.get(player.level());
        if (roleWorld != null) {
            roleWorld.syncWith(player);
        }
        SREAbilityPlayerComponent.KEY.get(player).sync();
    }

    /**
     * 1.13.0.5：按玩家重建 RoleData（镜像宿主 {@code SRERoleDataPlayerComponent#serverInit}）。
     *
     * <p>玩家的 {@code SRERoleDataPlayerComponent.roleData} 是<b>单份、开局建一次</b>的
     * （谁开局是什么职业就建谁的）。秉烛人蜡烛、部分技能等用
     * {@code RoleData.getOptional(数据类, player)} 判定"我是不是这个职业的持有者"——
     * 互换走 {@code addRole} 直覆盖不会重建它，顶了新职业的玩家仍挂着旧（或空）RoleData，
     * 于是该职业的物品/技能全部判"不存在"。这里在角色换好后把旧数据清掉、按新职业重建并
     * {@code init()}（与宿主的 initSync 流程一致），再同步客户端。</p>
     */
    private static void reinitRoleData(ServerPlayer player) {
        io.wifi.starrailexpress.cca.SRERoleDataPlayerComponent dataComp =
                io.wifi.starrailexpress.cca.SRERoleDataPlayerComponent.KEY.get(player);
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        SRERole role = game == null ? null : game.getRole(player);
        if (dataComp.roleData != null) {
            dataComp.roleData.clear(); // 旧职业数据收尾（镜像 onRemoveRole 语义）
        }
        dataComp.roleData = null;
        dataComp.playerRole = role;
        java.util.function.Function<io.wifi.starrailexpress.api.data.RoleDataContext,
                io.wifi.starrailexpress.api.data.RoleData> factory =
                role == null ? null : role.getRoleDataFunc();
        if (factory != null) {
            io.wifi.starrailexpress.api.data.RoleDataContext ctx =
                    new io.wifi.starrailexpress.api.data.RoleDataContext(
                            player, role, dataComp::sync, dataComp::syncTo);
            dataComp.roleData = factory.apply(ctx);
            if (dataComp.roleData != null) {
                dataComp.roleData.init();
            }
        }
        dataComp.sync();
    }

    /**
     * 互换（或换回）后按"换到的那份职业"重建技能状态。
     *
     * <p>宿主正常分配角色时会给 {@link SREAbilityPlayerComponent} 建好该职业技能的
     * {@code SkillState} 并同步客户端（技能 HUD 与按键放行都依赖它）；而互换用
     * {@code addRole} 直覆盖、绕过了分配流程，客户端镜像里新职业技能的状态表是空的，
     * 于是互换期间顶着对方职业的玩家会出现"技能 HUD 不显示 / 有 HUD 但按了没反应"。
     * 这里先清掉旧职业的"蓄力中"残留，再把选中技能指回新职业 0 号——{@code selectSkill}
     * 内部会 {@code ensureSkills}（为新职业技能补建状态）+ {@code sync}（推给客户端）。</p>
     */
    private static void reinitNewRoleSkills(ServerPlayer player, SRERole newRole) {
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(player);
        if (ability.getCastingSkill() != null) {
            ability.stopCasting(ability.getCastingSkill());
        }
        java.util.List<RoleSkill.Definition> defs = RoleSkill.getDefinitions(newRole);
        if (!defs.isEmpty()) {
            ability.selectSkill(0, defs);
        } else {
            ability.sync(); // 无统一技能的职业：上面 stopCasting 的清除也要推出去
        }
    }

    /**
     * 第 131 项：让这个人"说不出话"这么多秒——宿主的 {@code CHAT_BAN}（打字）+
     * {@code VOICE_SILENCE}（语音），与静语者、【命运创伤】同一套效果。
     * 图标可见（受害者得知道自己为什么张不开嘴）、不冒粒子；到点自然过期，不需要收拾。
     */
    private static void muteBriefly(ServerPlayer player, int seconds) {
        int ticks = seconds * 20;
        player.addEffect(new MobEffectInstance(ModEffects.CHAT_BAN, ticks, 0, true, false, true));
        player.addEffect(new MobEffectInstance(ModEffects.VOICE_SILENCE, ticks, 0, true, false, true));
    }

    /**
     * 互换的<b>那一套动作</b>：职业、修饰符、位置。换过去和换回来用的是同一套
     * （投稿说的"无视条件的互换"就是原样再做一遍），皮肤表由调用方另行维护。
     */
    private static boolean apply(ServerPlayer a, ServerPlayer b, boolean withItems, boolean withBalance) {
        return applySwap(a, b, withItems, withBalance, true);
    }

    /**
     * 同上，{@code movePositions = false} 时<b>不</b>对调位置。
     *
     * <p>【互换·未完成的心愿】走的就是这一支：位置要留给"把人拉回哪儿"来决定
     * （见 {@link SaekiMiriaWish#perform}），不能拿尸体那具旁观态的位置去对调。</p>
     */
    static boolean applySwap(ServerPlayer a, ServerPlayer b, boolean withItems, boolean withBalance,
            boolean movePositions) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(a.level());
        if (game == null) {
            return false;
        }
        SRERole roleA = game.getRole(a);
        SRERole roleB = game.getRole(b);
        if (roleA == null || roleB == null) {
            return false;
        }

        // 1) 职业。逐人 addRole 覆盖，不用 setRoles——后者会把同职业的其他玩家 resetRole 掉。
        // 集群可以参与互换（用户裁定）：swap 作用域内放行"把某人改成集群"，
        // 因为同一次互换里另一个人正好交出集群，集群总数不变；
        // ClusterTeam 的成员判定以角色表为准，所以换了人之后共享生命/团灭/HUD 会自动跟着新持有者。
        ClusterChangeGuard.beginSwap();
        try {
            game.addRole(a, roleB, false);
            game.addRole(b, roleA, false);
            game.syncRoles();
        } finally {
            ClusterChangeGuard.endSwap();
        }

        // 1.13.0.5：addRole 直覆盖<b>不会</b>给新职业技能建 SkillState——宿主正常分配时会给
        // 玩家的能力组件 ensureSkills，互换绕过分配流程后，客户端镜像里没有新职业任何技能的
        // 状态 → 技能 HUD 不出现、按键被客户端放行门拦下。这里给两人按"换到的那份职业"
        // 重建技能状态并推给客户端（selectSkill 内部 = 复位选中 + ensureSkills + sync）。
        reinitNewRoleSkills(a, roleB);
        reinitNewRoleSkills(b, roleA);
        // 1.13.0.5：同一根因还打在<b>按玩家的 RoleData</b> 上——秉烛人蜡烛等职业物品、部分
        // 职业技能都是 {@code RoleData.getOptional(数据类, player)} 判定，而 RoleData 只在
        // 开局分配时建一次。互换/换回时按新职业重建两人的 RoleData（镜像宿主 serverInit）。
        reinitRoleData(a);
        reinitRoleData(b);

        // Bug 修复 122：addRole 直覆盖<b>不触发</b> ModdedRoleAssigned/ModdedRoleRemoved，
        // 依赖这两个事件的角色状态不会自动迁移，这里手动补齐外卖员身份变化：
        //   · 换前是外卖员、换后不是（原外卖员交出身份）：脱外卖服 + 名下订单直接作废并提示顾客；
        //   · 换后成为外卖员（接手外卖员身份）：新外卖员无单不穿服，补发默认物品（开锁器）。
        //     互换只是临时换走身份，换回时订单不会跟着回来（已作废），正合"旧订单不继承"。
        // 注意：<b>补发默认物品必须放在物品整包互换之后</b>（Bug 修复 152）——若先补发，
        // 原外卖员的开锁器随 swapInventories 一起换到新外卖员手里，两把开锁器就重复了；
        // grantMeituanDefaults 内也带"背包已有同款不补"的双保险。
        MinecraftServer srv = a.serverLevel().getServer();
        if (MeituanRole.isMeituan(roleA)) { // a 原是外卖员 → 互换后交出
            MeituanOrders.removeSuit(a);
            MeituanOrders.cancelMeituanOrders(a, srv, "meituan_gone");
        }
        if (MeituanRole.isMeituan(roleB)) { // b 原是外卖员 → 互换后交出
            MeituanOrders.removeSuit(b);
            MeituanOrders.cancelMeituanOrders(b, srv, "meituan_gone");
        }

        // 2) 修饰符。整套端过去，不逐个走 addModifier / removeModifier：那两个会触发
        //    ModifierAssigned / ModifierRemoved，而这里是"身份搬家"，不是新分配。
        swapModifiers(a, b);

        // “那个”属于随身份交换的状态；一并搬走彩蛋皮肤标记，换回时同一段 apply 再对调。
        PigBoConversion.swapStatus(a, b);

        // 3) 物品与金币。默认都不换（投稿只列了四样），各有一个开关。
        if (withItems) {
            swapInventories(a, b);
        }
        if (withBalance) {
            swapBalances(a, b);
        }

        // 3.5) 物品互换后，再给接手外卖员身份的补发默认物品（Bug 修复 122 + 152）。
        if (MeituanRole.isMeituan(roleB)) { // a 接手外卖员身份（roleB 是外卖员）
            grantMeituanDefaults(a, roleB, srv);
        }
        if (MeituanRole.isMeituan(roleA)) { // b 接手外卖员身份（roleA 是外卖员）
            grantMeituanDefaults(b, roleA, srv);
        }

        // 4) 位置。【未完成的心愿】那一支跳过这步（位置由"把人拉回哪儿"决定）。
        if (movePositions) {
            swapPositions(a, b);
        }

        // Bug 修复 151：互换/换回完成后，向"现任"外卖员重推一遍订单快照。交接清理里的
        // cancelMeituanOrders 已把（空）快照直接发给被交出一方本人（见 MeituanOrders 149/151
        // 修复），但<b>接手方</b>在 addRole 覆盖后的第一份快照可能还是旧账（换回时原外卖员的
        // 客户端残留互换前的旧订单）——这里按当前职业归属统一再推一次，确保 HUD/透视轮廓
        // 与服务端账本一致（旧订单已作废 → 空快照）。
        MeituanOrders.sync(srv);

        // 5) 补发身份介绍——addRole 只同步职业映射，介绍页是不发的。
        announce(game, a, roleB);
        announce(game, b, roleA);
        return true;
    }

    /** Bug 修复 122：换进外卖员身份 → 补发 onInit 默认物品（开锁器），且手上无旧订单/旧服。 */
    private static void grantMeituanDefaults(ServerPlayer player, SRERole meituanRole,
            MinecraftServer srv) {
        // 防御：目标现在必须是外卖员（addRole 已生效）
        SREGameWorldComponent gw = SREGameWorldComponent.KEY.get(player.level());
        if (gw == null || !MeituanRole.isMeituan(gw.getRole(player))) {
            return;
        }
        for (ItemStack stack : meituanRole.getDefaultItems()) {
            // Bug 修复 152：互换含整包物品时，原外卖员的默认物品（开锁器）会随背包一起
            // 换到新外卖员手里——这里再补发就多出一把。背包里已有同款就不补。
            if (hasItem(player, stack)) {
                continue;
            }
            if (!player.getInventory().add(stack.copy())) {
                player.drop(stack.copy(), false);
            }
        }
    }

    /** 背包里是否已有与 {@code wanted} 同种的物品（主背包 + 快捷栏）。 */
    private static boolean hasItem(ServerPlayer player, ItemStack wanted) {
        if (wanted.isEmpty()) {
            return true;
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (!s.isEmpty() && s.is(wanted.getItem())) {
                return true;
            }
        }
        return false;
    }

    private static void swapModifiers(ServerPlayer a, ServerPlayer b) {
        WorldModifierComponent mods = WorldModifierComponent.KEY.get(a.level());
        if (mods == null) {
            return;
        }
        // 1.13.1.3：适配宿主 4.4.0 正式版——getModifiers(UUID) 的返回类型从 HashSet 改成 Set，
        // 且"没有记录的人"返回的是不可变的 EMPTY_SET，就地 clear()/addAll() 会抛
        // UnsupportedOperationException。改为各取一份副本，再用官方 setModifiers 写回
        //（它自己会打 dirty 标记并 sync）。
        Set<SREModifier> setA = new HashSet<>(mods.getModifiers(a.getUUID()));
        Set<SREModifier> setB = new HashSet<>(mods.getModifiers(b.getUUID()));
        mods.setModifiers(a.getUUID(), setB);
        mods.setModifiers(b.getUUID(), setA);
    }

    /** 整包物品：{@code getContainerSize} 覆盖 主背包 + 快捷栏 + 盔甲 + 副手。 */
    private static void swapInventories(ServerPlayer a, ServerPlayer b) {
        Inventory ia = a.getInventory();
        Inventory ib = b.getInventory();
        int size = Math.max(ia.getContainerSize(), ib.getContainerSize());
        for (int i = 0; i < size; i++) {
            ItemStack sa = ia.getItem(i).copy();
            ItemStack sb = ib.getItem(i).copy();
            ia.setItem(i, sb);
            ib.setItem(i, sa);
        }
        ia.setChanged();
        ib.setChanged();
        a.inventoryMenu.broadcastChanges();
        b.inventoryMenu.broadcastChanges();
    }

    /**
     * 对调金币。<b>先把两边都读出来再写</b>，否则写完第一个，读到的已经是新值。
     * {@code setBalance} 在数值变化时自带 {@code sync()}。
     */
    private static void swapBalances(ServerPlayer a, ServerPlayer b) {
        SREPlayerShopComponent shopA = SREPlayerShopComponent.KEY.get(a);
        SREPlayerShopComponent shopB = SREPlayerShopComponent.KEY.get(b);
        if (shopA == null || shopB == null) {
            return;
        }
        int balanceA = shopA.balance;
        int balanceB = shopB.balance;
        shopA.setBalance(balanceB);
        shopB.setBalance(balanceA);
    }

    private static void swapPositions(ServerPlayer a, ServerPlayer b) {
        Vec3 pa = a.position();
        Vec3 pb = b.position();
        a.teleportTo(pb.x, pb.y, pb.z);
        b.teleportTo(pa.x, pa.y, pa.z);
        a.level().playSound(null, pa.x, pa.y, pa.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 1.0f, 1.3f);
        b.level().playSound(null, pb.x, pb.y, pb.z, SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.PLAYERS, 1.0f, 1.3f);
    }

    private static void announce(SREGameWorldComponent game, ServerPlayer player, SRERole role) {
        int killers = game.getAllKillerTeamPlayers().size();
        int innocents = Math.max(0, game.getRoles().size() - killers);
        ServerPlayNetworking.send(player,
                new AnnounceWelcomePayload(role.identifier().toString(), killers, innocents));
    }

    /** 换回去：同一套动作再来一遍 + 撤掉换皮 + 给新米莉亚记上冷却。 */
    private static void finish(MinecraftServer server, Swap swap, String messageKey) {
        swaps.remove(swap);
        if (server == null) {
            return;
        }
        // Bug 修复 143：这组互换到此收尾（自然到期 / 被换方提前结束 / 有人掉线转定格），
        // 双方各自解锁——即使下面走"定格"分支也要先发，掉线那位反正收不到（客户端已断线重置）。
        sendSwapLock(server, swap, false);
        ServerPlayer miria = server.getPlayerList().getPlayer(swap.miria);
        ServerPlayer partner = server.getPlayerList().getPlayer(swap.partner);
        if (miria == null || partner == null) {
            // 有人不在线，换不回来——按"定格"处理，通知还在的那位。
            freeze(swap);
            broadcastSkins(server);
            ServerPlayer left = miria != null ? miria : partner;
            if (left != null) {
                left.displayClientMessage(Component.translatable("message.mozzarella.miria.stuck")
                        .withStyle(ChatFormatting.GOLD), true);
            }
            return;
        }
        apply(miria, partner, swap.withItems, swap.withBalance);
        // Bug 修复 6/85/121：换回后先设好冷却（给恢复成米莉亚的 miria），再统一刷新双方技能 HUD——
        // 顺序反了的话新值推不出去（旧实现把冷却设给恢复成原职业的 partner，方向都错了）。
        int cd = Math.max(0, MozzarellaConfig.get().saekiMiriaCooldownSeconds);
        SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, cd * 20);
        refreshSkillHud(miria);
        refreshSkillHud(partner);
        broadcastSkins(server);
        Component text = Component.translatable(messageKey).withStyle(ChatFormatting.GOLD);
        miria.displayClientMessage(text, true);
        partner.displayClientMessage(text, true);
    }

    /** 这组互换再也换不回去了：把两张脸留在定格表里。 */
    private static void freeze(Swap swap) {
        freezeSkins(swap.miria, swap.partner);
    }

    /**
     * 把两个人的脸<b>彼此定格</b>（以后各画对方的脸，且不再随互换结束而换回）。
     *
     * <p>死亡定格与【未完成的心愿】都走这里。用户口径：身份锁定了，<b>皮肤也要一起锁定</b>——
     * 所以定格之后要立刻重播一次换皮表；客户端那份表是按 UUID 查<b>对方的原皮</b>
     * （见 {@code SaekiMiriaSkinState}），不再依赖"对方此刻还在场上"，人死了也不会变回原样。</p>
     */
    static void freezeSkins(UUID a, UUID b) {
        frozenSkins.put(a, b);
        frozenSkins.put(b, a);
    }

    /**
     * 第 157/158 项（用户 9/30 口径）：【未完成的心愿】默认口径下这次互换等于"<b>对方已经死了</b>"
     * ——新的米莉亚（被复活的那位）身份就此定格：技能名改显「——」、【互换】永久不可用，
     * 原米莉亚已经倒下。走的是"蹲下 + 技能键"那条永久锁定同一套
     * （{@link #LOCKED_FOREVER} + {@code permanent} 广播）。
     */
    static void lockForeverForWish(MinecraftServer server, ServerPlayer fallen, ServerPlayer revived) {
        LOCKED_FOREVER.add(fallen.getUUID());
        LOCKED_FOREVER.add(revived.getUUID());
        if (server != null) {
            SaekiMiriaLockPayload payload =
                    new SaekiMiriaLockPayload(fallen.getUUID(), revived.getUUID(), false, true);
            sendSwapLockTo(server, fallen.getUUID(), payload);
            sendSwapLockTo(server, revived.getUUID(), payload);
        }
        refreshSkillHud(revived);
    }

    /**
     * 1.13.0.5：新米莉亚<b>蹲下 + 技能键</b> → 永久锁定。与死亡定格不同，这是主动选择：
     * 双方身份就此定格，不再自动换回；两名当事人之后也无法再用【魔法·互换】做任何事
     * （{@link #onPress} 顶部被 {@link #LOCKED_FOREVER} 拦下）。皮肤走定格表（永久保持）。
     */
    private static void lockForever(MinecraftServer server, Swap swap) {
        swaps.remove(swap);
        if (server != null) {
            // 收尾口径：把窗口锁广播撤掉，同时标 permanent —— 技能名此后改显「——」。
            sendSwapLock(server, swap, false, true);
        }
        LOCKED_FOREVER.add(swap.miria);
        LOCKED_FOREVER.add(swap.partner);
        freeze(swap);
        if (server != null) {
            broadcastSkinsNow(server);
            ServerPlayer partner = server.getPlayerList().getPlayer(swap.partner);
            ServerPlayer miria = server.getPlayerList().getPlayer(swap.miria);
            Component text = Component.translatable("message.mozzarella.miria.locked_forever")
                    .withStyle(ChatFormatting.GOLD);
            if (partner != null) {
                partner.displayClientMessage(text, true);
            }
            if (miria != null) {
                miria.displayClientMessage(text, true);
            }
        }
    }

    /**
     * 第 256 项（用户 10/2）：这个人是不是已经被<b>永久锁定</b>了。
     *
     * <p>{@link #LOCKED_FOREVER} 里的双方，技能键按下去在 {@link #onPress} 顶部就被拦下——
     * 于是【魔法·互换】和它下面那条【未完成的心愿】<b>一起</b>用不了了。身份屏蔽
     * （{@code SaekiMiriaWish#gateOpen}）存在的意义正是"她还留着一次心愿没用"，心愿既然
     * 再也用不出去，旁观者就该把杀手直觉要回来（用户实测：身份锁定后旁观者一直被罚着）。</p>
     *
     * <p>查询交给 {@code SaekiMiriaWish} 用，所以是 public。</p>
     */
    public static boolean isLockedForever(UUID player) {
        return player != null && LOCKED_FOREVER.contains(player);
    }

    // ==================== 每刻 ====================

    public static void serverTick(MinecraftServer server) {
        long now = now(server);

        if (!charging.isEmpty()) {
            Iterator<Map.Entry<UUID, Charge>> it = charging.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Charge> entry = it.next();
                ServerPlayer miria = server.getPlayerList().getPlayer(entry.getKey());
                if (miria == null) {
                    it.remove();
                    continue;
                }
                Charge charge = entry.getValue();
                // 蓄力中死亡/退出存活态：当场作废并退冷却（不再等 RELEASE）
                if (!GameUtils.isPlayerAliveAndSurvival(miria)) {
                    it.remove();
                    SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
                    dbg(miria, "蓄力中死亡/脱离存活态 → 作废");
                    continue;
                }
                // 1.13.0.5 彻底化（对齐犹大刺刀"不依赖每 tick 包"的思路）：
                // 松手 <b>只认宿主处理 RELEASE 后的权威信号</b>——客户端松开技能键会发 RELEASE，
                // 宿主在 useUnified 的 RELEASE 分支执行 stopCasting，把能力组件的 castingSkill 清掉。
                // 只要 castingSkill 仍是 miria_swap，就认为"仍在按住"：期间 HOLD 包因服务器延迟/
                // 丢包不来也<b>不会误判松手</b>（这是旧实现"高负载下别人频繁中断"的根因——
                // 它把"收不到 HOLD"当成了松手，而犹大刺刀是原版物品蓄力、根本不靠 HOLD）。
                SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(miria);
                net.minecraft.resources.ResourceLocation casting = ability == null ? null : ability.getCastingSkill();
                if (casting == null || !casting.equals(SaekiMiriaSkill.ID)) {
                    it.remove();
                    ability.setSkillCooldown(SaekiMiriaSkill.ID, 0);
                    deny(miria, "message.mozzarella.miria.released");
                    dbg(miria, "宿主已清 castingSkill → 判定真实松手/打断");
                    continue;
                }
                // 病态兜底：从未收到过 HOLD 且已远超一次完整蓄力时长（20s）——说明客户端既没
                // 建立长按流也没发 RELEASE（幽灵态），别再让蓄力挂着。正常长按流下 HOLD 每 tick
                // 都到，走不到这里；真实松手早已被上面的 castingSkill 分支处理。
                if (!charge.holdReceived && now - charge.lastHold > 400) {
                    it.remove();
                    ability.setSkillCooldown(SaekiMiriaSkill.ID, 0);
                    deny(miria, "message.mozzarella.miria.released");
                    dbg(miria, "从未收到HOLD且超20s(幽灵态兜底)");
                    continue;
                }
                // 蓄力进度按时间推进（起点 = pressAt，首个 HOLD 只作长按确认）：到点即互换
                // （perform 自带最终校验，作废会退冷却）。收尾那一拍即使 HOLD 恰好没到也不影响。
                // 1.13.0.6 语义保留：holdReceived 之前（长按流未确认）绝不提前生效——按下即松手
                // 的 tap、幽灵态都不会"无需施法立刻互换"。
                int need = Math.max(1, MozzarellaConfig.get().saekiMiriaChargeSeconds) * 20;
                if (charge.holdReceived && now - charge.pressAt >= need) {
                    dbg(miria, "蓄力完成（elapsed=" + (now - charge.pressAt) + "/" + need + "）→ "
                            + (charge.wish() ? "performWish" : "perform"));
                    it.remove();
                    if (charge.wish()) {
                        SaekiMiriaWish.perform(server, miria, charge.corpse);
                    } else {
                        ServerPlayer target = server.getPlayerList().getPlayer(charge.target);
                        if (target != null) {
                            perform(server, miria, target);
                        }
                    }
                }
            }
        }

        if (swaps.isEmpty()) {
            return;
        }
        for (Swap swap : List.copyOf(swaps)) {
            if (now >= swap.endsAt) {
                finish(server, swap, "message.mozzarella.miria.ended");
            }
        }
    }

    /**
     * 互换期间有人死了：<b>不再换回</b>，活着的那位永久保持现在这副样子，并被告知。
     * 换皮映射转进定格表——"永久保持对应状态"当然也包括那张脸。
     */
    public static void onPlayerDeath(ServerPlayer victim) {
        Swap swap = swapOf(victim.getUUID());
        if (swap == null) {
            // 第 188 项（用户 10/1）：没有"进行中的互换"时也要对齐一次尸体皮肤——
            // 【未完成的心愿】那条路走完，swap 早已不在表里（原米莉亚已死、被救的人顶着她的脸），
            // 但两人的脸还记在 frozenSkins 里；此时死亡若不看这张表，尸体就会变回原皮。
            alignCorpseSkin(victim, frozenSkins.get(victim.getUUID()));
            return;
        }
        swaps.remove(swap);
        freeze(swap);
        // 第 178 项（用户 9/30 实测口径）：皮肤变换过的人死后，<b>尸体继承他此刻那张脸</b>，
        // 而不是变回原皮——"谁顶着谁"记在 swaps/frozenSkins 里，而尸体渲染器读的是
        // PlayerBodyEntityComponent#skinUuid，这里把它对齐过去。
        // 时机没问题：宿主在 {@code GameMode#killPlayer} 里先生成尸体（spawnBody 分支），
        // 之后才触发 OnGameStarted… 死亡事件，所以这一刻尸体已经存在。
        UUID skinOwner = victim.getUUID().equals(swap.miria) ? swap.partner : swap.miria;
        alignCorpseSkin(victim, skinOwner);
        MinecraftServer server = victim.getServer();
        // 第 182 项（用户 10/1）：死亡定格要和"蹲下 + 技能键"、【未完成的心愿】走同一套**永久锁定**——
        // 双方进 LOCKED_FOREVER、广播 permanent=true，于是活着的那位技能名改显「——」、
        // 【互换】从此不可用。（原来这里只 freeze 了皮肤、还发了 permanent=false，
        // 于是"身份锁定了，技能却既没改名也还能用"。）
        LOCKED_FOREVER.add(swap.miria);
        LOCKED_FOREVER.add(swap.partner);
        sendSwapLock(server, swap, false, true);
        if (server == null) {
            return;
        }
        // 1.14.0.0-alpha.38：这里必须<b>强制</b>重播一次换皮表。定格前后这张表的"内容"是一样的
        // （互换中那张脸 = 定格后那张脸），按内容比对会被判定为"没变"而不发包；而用户实测的
        // 症状正是"身份锁定了、皮肤却变回原样"。强制重播把客户端的表重新按 UUID 对齐一次。
        broadcastSkinsNow(server);
        ServerPlayer other = server.getPlayerList().getPlayer(
                victim.getUUID().equals(swap.miria) ? swap.partner : swap.miria);
        if (other != null) {
            other.displayClientMessage(Component.translatable("message.mozzarella.miria.permanent")
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** 把某个人的尸体皮肤对齐到指定 UUID（null = 不动）。178/188 共用。 */
    private static void alignCorpseSkin(ServerPlayer victim, UUID skinOwner) {
        if (skinOwner == null) {
            return;
        }
        // 第 224 项（用户 10/1）：原来用宿主 {@code GameUtils.findPlayerBodyEntity}，它取的是
        // **第一具**匹配 UUID 的尸体；而心愿默认口径**故意保留**上一轮那具旧尸体
        // （{@code SaekiMiriaWish#perform} 里只有"保留原身份"档才 discard），于是同一个 UUID
        // 可能同时存在两具以上尸体，皮肤会被写到旧的那具上。这里改成取"刚倒下的那一具"。
        PlayerBodyEntity corpse = latestCorpseOf(victim);
        if (corpse != null) {
            PlayerBodyEntityComponent bodyComp = PlayerBodyEntityComponent.KEY.get(corpse);
            if (bodyComp != null) {
                bodyComp.setSkinUuid(skinOwner);
            }
        }
    }

    /** 尸体在倒下那一刻就生成在 victim 脚下（宿主 {@code spawnBodyEntity} 取身前 1 格）。 */
    private static final double CORPSE_MATCH_RADIUS_SQR = 3.0 * 3.0;

    /**
     * 第 224 项（用户 10/1）：按"这一具"取 victim 的尸体——宿主那个"第一具"在有多具同 UUID
     * 尸体时会取错。两步走：
     * <ol>
     * <li>先按距离取<b>最近</b>的那具（≤ {@link #CORPSE_MATCH_RADIUS_SQR} 的开方格）：尸体
     * 生成在倒下位置，所以正在死的那一具就在脚边，旧尸体会躺在别处；</li>
     * <li>一具都不在近处（比如 victim 在死亡事件前被挪走了）时退回 {@code tickCount} 最小的
     * 那具——{@code tickCount} 从实体生成起算，刚生成的更小。单独用它不保险（区块卸载重载会
     * 归零），所以只当距离之外的兜底。</li>
     * </ol>
     */
    private static PlayerBodyEntity latestCorpseOf(ServerPlayer victim) {
        PlayerBodyEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;
        PlayerBodyEntity newest = null;
        for (Entity entity : victim.serverLevel().getAllEntities()) {
            if (!(entity instanceof PlayerBodyEntity body) || body.isRemoved()
                    || !victim.getUUID().equals(body.getPlayerUuid())) {
                continue;
            }
            if (newest == null || body.tickCount < newest.tickCount) {
                newest = body;
            }
            double dist = body.position().distanceToSqr(victim.position());
            if (dist <= CORPSE_MATCH_RADIUS_SQR && dist < nearestDist) {
                nearestDist = dist;
                nearest = body;
            }
        }
        return nearest != null ? nearest : newest;
    }

    // ==================== 皮肤广播 ====================

    /**
     * 把"谁顶着谁的皮"整份发给所有人。换皮判定跑在观察者自己的客户端上，服务端说了不算。
     *
     * <p>定格的那些先写，正在互换中的后写——客户端按顺序填表，<b>后写的盖住先写的</b>，
     * 于是一个已经定格过、又卷进新一轮互换的人，会先显示当下这一轮的脸，等这轮结束再落回定格那张。</p>
     *
     * <p>表没变就不发：这里每刻都可能被调到。</p>
     */
    private static void broadcastSkins(MinecraftServer server) {
        broadcastSkins(server, false);
    }

    /** 强制重播（表没变也发）：定格 / 复活这类"客户端必须重画脸"的时刻用。 */
    static void broadcastSkinsNow(MinecraftServer server) {
        broadcastSkins(server, true);
    }

    private static void broadcastSkins(MinecraftServer server, boolean force) {
        List<UUID> players = new ArrayList<>();
        List<UUID> skins = new ArrayList<>();
        frozenSkins.forEach((player, skin) -> {
            players.add(player);
            skins.add(skin);
        });
        for (Swap swap : swaps) {
            players.add(swap.miria);
            skins.add(swap.partner);
            players.add(swap.partner);
            skins.add(swap.miria);
        }
        if (!force && players.equals(lastPlayers) && skins.equals(lastSkins)) {
            return;
        }
        lastPlayers = List.copyOf(players);
        lastSkins = List.copyOf(skins);
        SaekiMiriaSkinPayload payload = new SaekiMiriaSkinPayload(lastPlayers, lastSkins);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (ServerPlayNetworking.canSend(player, SaekiMiriaSkinPayload.TYPE)) {
                ServerPlayNetworking.send(player, payload);
            }
        }
    }

    // ==================== 开局 / 结算 ====================

    /**
     * 清干净并广播。<b>先清表再广播</b>——反过来的话客户端收到的还是旧那份，
     * 结算画面里两个人就一直顶着对方的脸（雾影踩过这个坑）。
     */
    public static void clearAll(MinecraftServer server) {
        charging.clear();
        // Bug 修复 143：开局 / 结算兜底——若有互换还挂着，逐组解锁（正常情况下
        // 它们早被 finish / onPlayerDeath 清掉了，这里只防漏网之鱼）。
        for (Swap swap : List.copyOf(swaps)) {
            sendSwapLock(server, swap, false);
        }
        // 1.13.0.6：永久锁定的当事人（身份定格、技能名「——」）随局清除——仍连着的
        // 客户端要收一份 permanent=false，否则下一局技能名还显示「——」。
        for (UUID id : List.copyOf(LOCKED_FOREVER)) {
            ServerPlayer p = server == null ? null : server.getPlayerList().getPlayer(id);
            if (p != null) {
                ServerPlayNetworking.send(p,
                        new SaekiMiriaLockPayload(id, id, false, false));
            }
        }
        swaps.clear();
        frozenSkins.clear();
        LOCKED_FOREVER.clear(); // 1.13.0.5：永久锁定的当事人名单随局清空
        if (server != null) {
            broadcastSkins(server);
        }
    }

    // ==================== Bug 143：互换锁定广播 ====================

    /**
     * 把这一组互换的「锁定状态」推给<b>双方</b>（各自收到同一份，客户端拿
     * {@code miria} 与自己比对）。{@code active = true} 在互换成立那一刻发，
     * {@code false} 在每一次收尾（自然换回 / 提前结束 / 死亡定格 / 全局清理）发；
     * {@code permanent = true} 仅永久锁定（{@link #lockForever}）发——技能名改显「——」。
     * 只发给还在线的——掉线那位的客户端已在断开时重置。
     */
    private static void sendSwapLock(MinecraftServer server, Swap swap, boolean active,
            boolean permanent) {
        if (server == null) {
            return;
        }
        SaekiMiriaLockPayload payload =
                new SaekiMiriaLockPayload(swap.miria, swap.partner, active, permanent);
        sendSwapLockTo(server, swap.miria, payload);
        sendSwapLockTo(server, swap.partner, payload);
    }

    /** 收尾口径（非永久）：与 1.13.0.5 一致的 active 翻转。 */
    private static void sendSwapLock(MinecraftServer server, Swap swap, boolean active) {
        sendSwapLock(server, swap, active, false);
    }

    private static void sendSwapLockTo(MinecraftServer server, UUID uuid, SaekiMiriaLockPayload payload) {
        ServerPlayer player = server.getPlayerList().getPlayer(uuid);
        if (player != null && ServerPlayNetworking.canSend(player, SaekiMiriaLockPayload.TYPE)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    // ==================== 小工具 ====================

    /** 这个人是不是正卷在某一组互换里。 */
    private static Swap swapOf(UUID player) {
        for (Swap swap : swaps) {
            if (swap.has(player)) {
                return swap;
            }
        }
        return null;
    }

    /** 全服统一的一个时基；分维度各问各的 {@code getGameTime} 没必要。 */
    private static long now(MinecraftServer server) {
        return server == null ? 0L : server.overworld().getGameTime();
    }

    private static void deny(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(
                Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    /** 临时诊断日志（定位"长按 5 秒互换未生效"用）。1.13.2.24：降到 debug，默认不落盘。 */
    private static void dbg(ServerPlayer player, String msg) {
        if (!com.mozzarella.MozzarellaMod.LOGGER.isDebugEnabled()) {
            return;
        }
        com.mozzarella.MozzarellaMod.LOGGER.debug("[MiriaDBG] {} {}: {}",
                player == null ? "?" : player.getGameProfile().getName(),
                player == null ? "?" : player.getUUID(), msg);
    }
}
