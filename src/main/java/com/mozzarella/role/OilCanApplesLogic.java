package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.event.AllowGameEnd;
import io.wifi.starrailexpress.event.OnGameTrueStarted;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.events.ModdedRoleAssigned;
import org.agmas.noellesroles.commands.BroadcastCommand;
import org.agmas.noellesroles.utils.RoleUtils;
import pro.fazeclan.river.stupid_express.constants.SEItems;
import pro.fazeclan.river.stupid_express.constants.SERoles;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;

/**
 * 富士犯的全部事件接线——逐条对应宿主纵火犯的实现
 * （{@code OilDousingHandler} / {@code LighterItem} / {@code ArsonistItemGivingHandler} / {@code ArsonistWinChecker}），
 * 只是把"汽油桶浇油 / 打火机点火"在观感上换成"喂红富士 / 激发饱腹感"。
 *
 * <h3>与纵火犯的机制对照</h3>
 * <table>
 *   <tr><th>环节</th><th>纵火犯</th><th>富士犯</th></tr>
 *   <tr><td>上标记</td><td>手持汽油桶右键玩家 → 泼油</td><td>同（汽油桶＝"红富士"，只换材质与名字）</td></tr>
 *   <tr><td>激发</td><td>手持打火机右键 → 点燃</td><td>同（打火机＝"古典鸡尾酒"）</td></tr>
 *   <tr><td>门槛</td><td>被泼油 ≥ 存活 30%</td><td>被喂食 ≥ 存活 30%（{@link OilCanApplesRole#IGNITE_RATIO}）</td></tr>
 *   <tr><td>成功</td><td>所有被泼油者着火后烧死</td><td>所有被喂食者失明 2 秒后被撑死（{@link OilCanApplesRole#STUFFED_DELAY_TICKS}）</td></tr>
 *   <tr><td>失败</td><td>自己被烧死</td><td>自己被撑死</td></tr>
 *   <tr><td>共用冷却</td><td>喂 / 激发两件都挂在自己身上</td><td>同（挂在汽油桶与打火机上）</td></tr>
 *   <tr><td>胜负</td><td>在场时对局不结束；只剩自己时独立胜利</td><td>同（用职业色做胜利阵营颜色）；<b>只剩自己与外卖员时也判富士犯胜利</b>（Bug 修复 34）</td></tr>
 * </table>
 *
 * <p><b>1.14.0.0-alpha.21 第 56 项（用户裁定）</b>：物品本体就是汽油桶与打火机，
 * 只是<b>材质换成苹果与古典鸡尾酒、名称换成红富士与古典鸡尾酒</b>——
 * 材质由客户端 {@code OilCanApplesItemSkinMixin} 换（把这两件的模型指到原版苹果／古典鸡尾酒的模型上），
 * 名称写在这两份栈的 {@code DataComponents.ITEM_NAME} 上（<b>不是</b> {@code CUSTOM_NAME}：
 * 那个会让名字带上自定义名默认的斜体）。</p>
 *
 * <p>行为差异只有"延迟死亡归因"这一处内部实现：宿主的 {@code BurningEffect} 写死了去找
 * {@code ArsonistRoleData}，直接借用会丢掉击杀归属，所以这里自己排一个 2 秒后的处死队列
 * （见 {@link #PENDING}），把击杀者正确记成富士犯。</p>
 */
public final class OilCanApplesLogic {

    /** 待处死队列：受害者 → 记录（游戏刻 + 击杀者）。 */
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    /** 富士犯 → "被喂过"名单该在哪个游戏刻清空（第 73 项：推迟到撑死结算完）。 */
    private static final Map<UUID, Long> FEED_RESET_AT = new HashMap<>();

    private record Pending(long dueTick, UUID killer) {
    }

    private static SRERole role;

    /** 自家命名空间下的死亡原因 id（撑死 / 激发失败被撑死）。 */
    private static net.minecraft.resources.ResourceLocation reason(String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                com.mozzarella.MozzarellaMod.MOD_ID, path);
    }

    /**
     * 给宿主的物品套一层"替身"：本体不变，只把显示名换成我们的文案。
     *
     * <p>用 {@code DataComponents.ITEM_NAME} 而不是 {@code CUSTOM_NAME}——
     * 后者的名字在 tooltip 里会被原版强制加上斜体（{@code ItemStack#getStyledHoverName}
     * 见到 CUSTOM_NAME 就 <code>withStyle(ITALIC)</code>），ITEM_NAME 则只是"改默认名"，不带斜体。</p>
     */
    public static ItemStack disguised(Item item, String nameKey) {
        ItemStack stack = item.getDefaultInstance();
        stack.set(DataComponents.ITEM_NAME, Component.translatable(nameKey));
        return stack;
    }

    private OilCanApplesLogic() {
    }

    public static void register(SRERole oilCanApples) {
        role = oilCanApples;

        // 1) 开局发装备：汽油桶（显示成红富士）+ 打火机（显示成古典鸡尾酒）
        //    1.14.0.0-alpha.21（第 56 项）：物品本体就是宿主的汽油桶与打火机，
        //    只是**材质换成苹果与古典鸡尾酒、名称换成红富士与古典鸡尾酒**——
        //    所以行为、冷却、回放、招募清扫全都与纵火犯那两件完全一致，
        //    只有外观与名字是替身。名称走 DataComponents.ITEM_NAME（不是 CUSTOM_NAME），
        //    这样不会出现自定义名字默认的斜体。
        ModdedRoleAssigned.EVENT.register((player, assigned) -> {
            if (!OilCanApplesRole.isOilCanApples(assigned)) {
                return;
            }
            player.addItem(disguised(SEItems.JERRY_CAN, "item.mozzarella.oil_can_apples.red_fuji"));
            player.addItem(disguised(SEItems.LIGHTER, "item.mozzarella.oil_can_apples.old_fashioned"));
            OilCanApplesData data = OilCanApplesData.of(player);
            if (data != null) {
                data.reset();
            }
        });

        // 2) 喂食：手持汽油桶（显示成红富士）右键玩家
        UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!(player instanceof ServerPlayer feeder) || !(entity instanceof ServerPlayer victim)) {
                return InteractionResult.PASS;
            }
            if (!feeder.gameMode.isSurvival() || !isRole(feeder)) {
                return InteractionResult.PASS;
            }
            ItemStack held = feeder.getItemInHand(hand);
            if (!held.is(SEItems.JERRY_CAN)) {
                return InteractionResult.PASS;
            }
            if (feeder.getCooldowns().isOnCooldown(SEItems.JERRY_CAN)) {
                return InteractionResult.PASS;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (!game.isSkillAvailable) {
                feeder.displayClientMessage(Component.translatable(
                        "message.stupid_express.generic.skill_not_available").withStyle(ChatFormatting.RED), true);
                return InteractionResult.PASS;
            }
            OilCanApplesData data = OilCanApplesData.of(feeder);
            if (data == null) {
                return InteractionResult.PASS;
            }
            List<ServerPlayer> alive = ((ServerLevel) level).getPlayers(GameUtils::isPlayerAliveAndSurvival);
            int playerCount = alive.size();
            // 与纵火犯同一条冷却公式：45 - 5/3 × 人数，>15 人固定 20 秒
            double seconds = 45 - (5 / 3.0) * playerCount;
            if (playerCount > 15) {
                seconds = 20;
            }
            int cooldownTicks = (int) (seconds * 20);
            feeder.getCooldowns().addCooldown(SEItems.JERRY_CAN, cooldownTicks);
            long fed = alive.stream().filter(p -> data.isFed(p.getUUID())).count();
            // alpha.25 第 82 项：把"喂够了"的判定改成**算上这一下刚喂的人**（重复喂不重复算），
            // 于是打火机进冷却的那一喂，正好就是"喂够门槛"的那一喂——
            // 玩家看到的信号（古典鸡尾酒进冷却）与"冷却结束后可以去激发"完全对齐。
            // 宿主那边用的是"这一下之前"的计数，所以纵火犯的信号会晚一拍；用户实测到
            // 富士犯能在冷却前进就激发，判定就是这个错位。
            long fedAfterThisOne = fed + (data.isFed(victim.getUUID()) ? 0 : 1);
            if (fedAfterThisOne >= OilCanApplesRole.requiredFed(playerCount)) {
                feeder.getCooldowns().addCooldown(SEItems.LIGHTER, cooldownTicks);
            }
            data.feed(victim);
            // alpha.22 第 74 项去掉了喂食的提示；alpha.25 第 81 项按用户口径把音效找回来，
            // 但**只发给喂食者本人**（附近其他玩家听不到，免得凭空暴露有人在喂食）。
            playSoundTo(feeder, SoundEvents.GENERIC_EAT, 1.0f, 1.0f);
            return InteractionResult.CONSUME;
        });

        // 3) 激发饱腹感：手持打火机（显示成古典鸡尾酒）右键
        UseItemCallback.EVENT.register((player, level, hand) -> {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel serverLevel)) {
                return InteractionResultHolder.pass(stack);
            }
            if (!stack.is(SEItems.LIGHTER) || !isRole(sp)) {
                return InteractionResultHolder.pass(stack);
            }
            // 冷却中：只提示、不结算（"冷却完毕后即可激发，不会死亡"）
            if (sp.getCooldowns().isOnCooldown(SEItems.LIGHTER)) {
                sp.displayClientMessage(Component.translatable(
                        "message.mozzarella.oil_can_apples.cooling"), true);
                return InteractionResultHolder.fail(stack);
            }
            ignite(serverLevel, sp);
            return InteractionResultHolder.success(stack);
        });

        // 4) 延迟处死队列每 tick 推进
        ServerTickEvents.END_SERVER_TICK.register(OilCanApplesLogic::tickPending);

        // 5) 开局播报：本局有富士犯时，屏幕上方发一条与纵火犯同款的"登场"提示
        OnGameTrueStarted.EVENT.register(OilCanApplesLogic::announceEntry);

        // 6) 胜负：在场则对局不结束；只剩自己（或只剩自己与外卖员）则独立胜利
        AllowGameEnd.EVENT_END.register((serverWorld, winStatus, isLooseEndsMode) -> {
            if (isLooseEndsMode) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(serverWorld);
            List<ServerPlayer> alive = serverWorld.getPlayers(GameUtils::isPlayerAliveAndSurvival);
            ServerPlayer only = null;
            boolean aliveOilCanApples = false;
            // Bug 修复 34（用户 2026/10/3："只有富士犯与外卖员时对局没结束"）：
            // 记下"除富士犯以外活着的是不是全都是外卖员"。外卖员是中立、按交付数跟随别人获胜，
            // 宿主那边既不算乘客也不算杀手，于是场上只剩这两家时宿主永远算不出胜负，
            // 而下面那句"富士犯在场就不让对局结束"又把 KILLERS/PASSENGERS 的结论挡掉了 —— 对局就卡住了。
            boolean othersAllMeituan = true;
            for (ServerPlayer p : alive) {
                SRERole role = game.getRole(p);
                if (OilCanApplesRole.isOilCanApples(role)) {
                    aliveOilCanApples = true;
                    only = p;
                } else if (!MeituanRole.isMeituan(role)) {
                    othersAllMeituan = false;
                }
            }
            if (!aliveOilCanApples) {
                return GameUtils.WinStatus.NOT_MODIFY;
            }
            // 只剩自己，或只剩自己与外卖员：判富士犯独立胜利（外卖员跟随发放金币最多的人，不与他争胜）。
            if (alive.size() == 1 || othersAllMeituan) {
                RoleUtils.customWinnerWin(serverWorld, GameUtils.WinStatus.CUSTOM,
                        OilCanApplesRole.ID.getPath(),
                        java.util.OptionalInt.of(OilCanApplesRole.COLOR));
                return GameUtils.WinStatus.CUSTOM;
            }
            if (winStatus == GameUtils.WinStatus.KILLERS || winStatus == GameUtils.WinStatus.PASSENGERS) {
                return GameUtils.WinStatus.NONE; // 富士犯还在场：不让对局就这么结束
            }
            return GameUtils.WinStatus.NOT_MODIFY;
        });

        com.mozzarella.MozzarellaMod.LOGGER.info("Oil-can-apples role registered (arsonist variant)");
    }

    /** 与纵火犯互斥：同一局不会同时出现。 */
    public static void linkMutualExclusion(SRERole oilCanApples) {
        oilCanApples.addTwoWayOpposingRole(SERoles.ARSONIST);
    }

    /**
     * 开局播报（1.14.0.0-alpha.21 第 57 项；**第 267 项（用户 2026/10/2）改成与纵火犯同句**）：
     * 本局有富士犯时，给<b>所有玩家</b>在屏幕上方发一条黄字。
     *
     * <p>纵火犯那条在宿主 {@code NRGameStateEvents#registerOnGameTrueStarted} 里：
     * 遍历全场找 {@code SERoles.ARSONIST}，命中就 {@code BroadcastCommand.BroadcastMessage}
     * 发 {@code message.noellesroles.arsonist.entry}（黄色）。我们现在<b>直接发宿主那一句原文</b>
     * ——因为富士犯本来就是"伪装成纵火犯"的换皮职业（轮抽的公开结果、物品材质都装成汽油桶与打火机，
     * 见 {@code RoleRotationFujiDisguiseMixin} 与 {@code OilCanApplesItemSkinMixin}），
     * 播报再单独说一句苹果味等于自曝。用宿主自己的翻译键还能跟着宿主改文案一起走。
     * 我们原先那条 {@code message.mozzarella.oil_can_apples.entry} 已随本项删除（中英各一条）。</p>
     */
    public static void announceEntry(ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null) {
            return;
        }
        boolean present = false;
        for (ServerPlayer p : level.players()) {
            if (OilCanApplesRole.isOilCanApples(game.getRole(p))) {
                present = true;
                break;
            }
        }
        if (!present) {
            return;
        }
        // 与纵火犯完全同一句（宿主键），颜色也照抄黄色
        Component message = Component.translatable("message.noellesroles.arsonist.entry")
                .withStyle(ChatFormatting.YELLOW);
        for (ServerPlayer p : level.players()) {
            BroadcastCommand.BroadcastMessage(p, message);
        }
        // 用户 2026/10/3："宿主的纵火犯在轮抽模式下会弹 2 次提示"——那两次来自
        // `OnGameTrueStarted` 在轮抽类模式里触发两次（轮抽选完那一刻 + 安全时间结束那一刻，
        // 见 SRERoleRotationGameMode#finishRotationPhase 与 GameMode#tickServerSafeTimeChecker）。
        // 宿主那条黄字挂在这个事件上，我们这条也一样（同一个事件、同一个翻译键、同一批收件人），
        // 所以次数天然一致。这行日志把"本局第几次"记下来，一眼就能核对：
        // 轮抽模式应当看到 #1、#2；普通模式只有 #1。
        entryAnnounceCount++;
        com.mozzarella.MozzarellaMod.LOGGER.info(
                "Oil-can-apples entry announcement fired (#{} this round)", entryAnnounceCount);
    }

    /** 本局"登场提示"已经播了几次（{@code OnGameTrueStarted} 在轮抽模式里会触发两次）。 */
    private static int entryAnnounceCount;

    /**
     * 基础喂食距离（格）= 原版 {@code Attributes.ENTITY_INTERACTION_RANGE} 的玩家默认值。
     *
     * <p>实际距离 = 这个值 + (倍率 − 1)（见 {@link #syncReach}）。
     * 职业介绍 / 公告里的"喂食距离"文案用 {@link #feedRangeText()} **现算**，
     * 所以玩家改倍率时文案跟着变，不会写死在文本里。</p>
     */
    public static final int FEED_BASE_RANGE = 3;

    /**
     * "喂食距离"的<b>现算文本</b>（给职业介绍与公告里的 {@code ${snip:oil_can_apples_feed_range}} 用）。
     *
     * <p>倍率 2.0 → {@code "4"}、2.5 → {@code "4.5"}（与配置项一样去掉末尾的零，不印成 4.0）。</p>
     */
    public static String feedRangeText() {
        double extra = Math.max(0.0, com.mozzarella.config.MozzarellaConfig.get().oilCanApplesHeldAppleScale - 1.0);
        return java.math.BigDecimal.valueOf(FEED_BASE_RANGE)
                .add(java.math.BigDecimal.valueOf(extra))
                .stripTrailingZeros()
                .toPlainString();
    }

    /** 喂食距离加成的属性修饰符 id（挂在 {@code ENTITY_INTERACTION_RANGE} 上）。 */
    private static final net.minecraft.resources.ResourceLocation REACH_ID =
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                    com.mozzarella.MozzarellaMod.MOD_ID, "oil_can_apples_reach");

    /** 已经挂上的加成值（UUID → 格数），避免每刻都去动属性。 */
    private static final java.util.Map<UUID, Double> REACH_APPLIED = new java.util.HashMap<>();

    /**
     * 用户 2026/10/3：<b>"调大苹果的大小也会增加苹果的接触距离，每放大 1 倍，增加 1 格"</b>
     * （2 倍 → 4 格、3 倍 → 5 格）。
     *
     * <p>做法是原版的 {@code Attributes.ENTITY_INTERACTION_RANGE} 加一条临时修饰符，
     * 加成 = 倍率 − 1，**只在他手里拿着「红富士」时挂着**：</p>
     * <ul>
     *   <li>客户端准星能不能锁定目标读的就是这个属性（{@code entityInteractionRange()}），
     *       属性会随服务器同步到本人客户端，所以准星范围一起变长，不用自己写拾取；</li>
     *   <li>服务端那两道校验（{@code ServerGamePacketListenerImpl#handleInteract} →
     *       {@code canInteractWithEntity(box, 1.0)}）读的也是它，于是"3.0 + 加成 + 1.0 宽限"一起放宽。</li>
     * </ul>
     *
     * <p>不拿红富士 / 不是富士犯时一律<b>移除</b>（不依赖缓存判断，避免留下挂错的加成）。
     * 只影响"实体交互距离"这一个属性：方块交互距离、攻击伤害那些都没动。</p>
     */
    private static void syncReach(MinecraftServer server) {
        double bonus = Math.max(0.0, com.mozzarella.config.MozzarellaConfig.get().oilCanApplesHeldAppleScale - 1.0);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            var range = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ENTITY_INTERACTION_RANGE);
            if (range == null) {
                continue;
            }
            boolean holding = p.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).is(SEItems.JERRY_CAN)
                    || p.getItemInHand(net.minecraft.world.InteractionHand.OFF_HAND).is(SEItems.JERRY_CAN);
            if (!holding || bonus <= 0.0 || !isRole(p)) {
                // 无条件移除（属性上没这条时就是一次廉价判断）——这样即使 REACH_APPLIED 被清过，
                // 也不会留下挂错的加成。
                REACH_APPLIED.remove(p.getUUID());
                range.removeModifier(REACH_ID);
                continue;
            }
            Double applied = REACH_APPLIED.get(p.getUUID());
            if (applied != null && Math.abs(applied - bonus) < 1.0e-6) {
                continue;                                  // 已经是这个加成，不动属性
            }
            range.removeModifier(REACH_ID);
            range.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    REACH_ID, bonus, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            REACH_APPLIED.put(p.getUUID(), bonus);
        }
    }

    private static boolean isRole(ServerPlayer player) {
        return OilCanApplesRole.isOilCanApples(SREGameWorldComponent.KEY.get(player.level()).getRole(player));
    }

    /**
     * 只把音效发给指定玩家（附近其他人听不到）。
     *
     * <p>{@code playNotifySound} 是"发给附近所有人"，要"只有本人能听见"就得自己发
     * {@code ClientboundSoundPacket}——宿主自己的商店买/失败音效也是这么发的。</p>
     */
    private static void playSoundTo(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume,
            float pitch) {
        if (player.connection == null) {
            return;
        }
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                net.minecraft.core.Holder.direct(sound), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), volume, pitch,
                player.getRandom().nextLong()));
    }

    /**
     * 激发饱腹感。沿用纵火犯的判定与后果，只把"烧死"换成"失明 2 秒后撑死"。
     */
    private static void ignite(ServerLevel level, ServerPlayer owner) {
        OilCanApplesData data = OilCanApplesData.of(owner);
        if (data == null) {
            return;
        }
        // alpha.25 第 82 项：存活人数与宿主的 {@code LighterItem} 同一口径——**全服的**
        // 存活玩家（`getPlayerList().getPlayers()` 过滤），不是"当前维度里的"。
        // 旧实现用 {@code level.getPlayers(...)}，只要有人不在同一维度就会比纵火犯少数一个，
        // 于是"所需目标比纵火犯少一、冷却没进就能激发"。
        List<ServerPlayer> alive = owner.getServer() == null
                ? List.of()
                : owner.getServer().getPlayerList().getPlayers().stream()
                        .filter(GameUtils::isPlayerAliveAndSurvival)
                        .toList();
        int required = OilCanApplesRole.requiredFed(alive.size());
        owner.getCooldowns().addCooldown(SEItems.LIGHTER, OilCanApplesRole.IGNITE_COOLDOWN_TICKS);

        if (data.fedCount >= required) {
            long now = level.getGameTime();
            for (ServerPlayer victim : alive) {
                if (!data.isFed(victim.getUUID())) {
                    continue;
                }
                data.setStuffedKiller(victim.getUUID(), owner.getUUID());
                victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS,
                        OilCanApplesRole.STUFFED_DELAY_TICKS, 0, false, true, true));
                // alpha.25 第 83 项：受害者这边的提示改成富士红的"你感到自己快被撑死了"，
                // 并只给他自己放一声打嗝（本人听得见，别人听不见）。
                victim.displayClientMessage(Component.translatable(
                        "message.mozzarella.oil_can_apples.stuffed")
                        .withStyle(style -> style.withColor(OilCanApplesRole.COLOR)), true);
                playSoundTo(victim, SoundEvents.PLAYER_BURP, 1.0f, 1.0f);
                PENDING.put(victim.getUUID(), new Pending(now + OilCanApplesRole.STUFFED_DELAY_TICKS,
                        owner.getUUID()));
            }
            // 1.14.0.0-alpha.22 第 73 项：**不要**立刻清空"被喂过"名单——那会让受害者的红轮廓
            // 在这 2 秒失明期里当场退回灰色（用户实测到了）。名单推迟到撑死结算完再清。
            FEED_RESET_AT.put(owner.getUUID(), now + OilCanApplesRole.STUFFED_DELAY_TICKS);
            owner.playNotifySound(SoundEvents.FLINTANDSTEEL_USE, SoundSource.PLAYERS, 1.0f, 1.0f);
            owner.playNotifySound(SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.0f, 1.0f);
            // alpha.25 第 83 项：不再给发动者发任何快捷栏提示（原来那句"饱腹感已激发：N 名玩家…"已删）
            io.wifi.starrailexpress.SRE.REPLAY_MANAGER.recordCustomEvent(
                    Component.translatable("replay.event.arsonist.ignite",
                            io.wifi.starrailexpress.api.replay.GameReplayUtils.getReplayPlayerDisplayText(owner, true)));
        } else {
            // 人数不足：自己被身上过多的红富士撑死（对应纵火犯的"点火失败自焚"）
            owner.playNotifySound(SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 1.0f);
            owner.displayClientMessage(Component.translatable(
                    "message.mozzarella.oil_can_apples.ignite_failed"), true);
            GameUtils.killPlayer(owner, true, null, reason("failed_satiety"));
        }
    }

    /** 2 秒后的处死：只对还在世的人结算，击杀者记成富士犯。 */
    private static void tickPending(MinecraftServer server) {
        syncReach(server);
        // 第 73 项：撑死结算完，才把富士犯的"被喂过"名单清空（红轮廓要撑到这一刻）
        if (!FEED_RESET_AT.isEmpty()) {
            long tickNow = server.overworld().getGameTime();
            List<UUID> done = new ArrayList<>();
            for (Map.Entry<UUID, Long> e : FEED_RESET_AT.entrySet()) {
                if (tickNow >= e.getValue()) {
                    done.add(e.getKey());
                }
            }
            for (UUID id : done) {
                FEED_RESET_AT.remove(id);
                ServerPlayer owner = server.getPlayerList().getPlayer(id);
                if (owner != null) {
                    OilCanApplesData data = OilCanApplesData.of(owner);
                    if (data != null) {
                        data.resetFeeds();
                    }
                }
            }
        }
        if (PENDING.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        List<UUID> due = new ArrayList<>();
        for (Map.Entry<UUID, Pending> e : PENDING.entrySet()) {
            if (now >= e.getValue().dueTick()) {
                due.add(e.getKey());
            }
        }
        for (UUID id : due) {
            Pending pending = PENDING.remove(id);
            ServerPlayer victim = server.getPlayerList().getPlayer(id);
            if (victim == null || !GameUtils.isPlayerAliveAndSurvival(victim)) {
                continue;
            }
            ServerPlayer killer = pending.killer() == null ? null
                    : server.getPlayerList().getPlayer(pending.killer());
            OilCanApplesData data = OilCanApplesData.find(victim.level());
            if (data != null) {
                data.setStuffedKiller(id, null);
            }
            GameUtils.killPlayer(victim, true, killer, reason("stuffed"), true);
        }
    }

    /** 每局开始清掉上一局的残留队列。 */
    public static void reset() {
        PENDING.clear();
        FEED_RESET_AT.clear();
        entryAnnounceCount = 0;                        // 本局的"登场提示"计数（见 announceEntry）
        REACH_APPLIED.clear();                         // 加成由 syncReach 每刻按需重建（见那里）
    }
}
