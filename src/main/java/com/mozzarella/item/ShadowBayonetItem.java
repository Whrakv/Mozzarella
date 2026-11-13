package com.mozzarella.item;

import java.util.List;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.JudasShadow;

import io.wifi.starrailexpress.api.ChargeableItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 【暗仪刺刀】——堕化犹大的专属武器。右键按住即刻遁入暗影，最长按配置（默认 5 秒）；
 * 提前松手或蓄满都会结束遁影并进入冷却。
 *
 * <p>它不像普通刀那样"蓄力后捅一下"——蓄力过程<b>本身</b>就是技能：遁影期间穿过谁，谁就被定住并
 * 染上暗影标记。结算与形态切换都在 {@link JudasShadow}，这里只负责蓄力条与起止钩子。</p>
 */
public class ShadowBayonetItem extends Item implements ChargeableItem {

    /**
     * 注册时写死的耐久，只是让这把刀<b>天生就是可损耗物品</b>（耐久条、损坏音效、
     * 高级提示都走原版），真正生效的是配置里的 {@code judasBayonetDurability}——
     * 商店发货时会照配置把 {@code MAX_DAMAGE} 重新盖一遍（见 {@link #freshStack()}）。
     *
     * <p>为什么不在注册时读配置：物品注册跑在 mod 初始化里，那会儿配置未必已经就位，
     * 而且注册值改不了、做不到"改完即时生效"。宿主的刀也是这个路子——
     * {@code KillerKnifeDurability.applyFreshDurability} 就是往 stack 上盖组件。</p>
     */
    public static final int DEFAULT_DURABILITY = 4;

    public ShadowBayonetItem(Properties properties) {
        super(properties);
    }

    // ==================== 耐久 ====================

    /** 配置里的耐久点数 = 能遁影几次。0 = 不损耗。 */
    public static int maxUses() {
        return Math.max(0, MozzarellaConfig.get().judasBayonetDurability);
    }

    /**
     * 一把崭新的刺刀：按当前配置盖上耐久。
     *
     * <p>配置为 0 时把两个组件一起摘掉——{@code ItemStack#isDamageableItem} 要求
     * 有 {@code MAX_DAMAGE} 才算可损耗，摘掉就等于"这把刀不会坏"，耐久条也不画。</p>
     */
    public static ItemStack freshStack() {
        ItemStack stack = new ItemStack(ModItems.SHADOW_BAYONET);
        int uses = maxUses();
        if (uses <= 0) {
            stack.remove(DataComponents.MAX_DAMAGE);
            stack.remove(DataComponents.DAMAGE);
        } else {
            stack.set(DataComponents.MAX_DAMAGE, uses);
            stack.set(DataComponents.DAMAGE, 0);
        }
        return stack;
    }

    /** 最长蓄力秒数，走配置（服务端与客户端都读同一份同步过的值，两边时长一致）。 */
    public static int maxChargeSeconds() {
        return Math.max(1, MozzarellaConfig.get().judasBayonetChargeSeconds);
    }

    private static int maxChargeTicks() {
        return maxChargeSeconds() * 20;
    }

    // ==================== 蓄力条（宿主 ChargeableItem，与刀同款） ====================

    @Override
    public int getMaxChargeTime(ItemStack stack, Player player) {
        return maxChargeTicks();
    }

    /**
     * 蓄力条进度：按配置的最长蓄力时长走满，和宿主的刀一个语义。
     *
     * <p>1.7.9.0 曾把它钉死在 1f（本意是让第一人称那段蓄力动作一直保持"举满"的姿势），
     * 结果钉错了地方：宿主的 {@code ChargeableItemRegistry#getChargeInfo} 只要主手拿着可蓄力物品
     * 就会算一次，<b>与有没有按住右键无关</b>，于是刺刀一拿在手上蓄力条就永远是满的。
     * 而第一人称的举枪动作是 vanilla {@link UseAnim#SPEAR} 自己按 10 tick 拉满后保持的，
     * 压根不看这个值——所以钉它既没帮上动画，又把血条位置的蓄力条弄坏了。</p>
     *
     * <p>{@code ticksUsingItem} 在没使用时是 0，所以只拿着不按是空条，按住才涨。</p>
     */
    @Override
    public float getChargePercentage(ItemStack stack, Player player, int ticksUsingItem) {
        return Math.min((float) ticksUsingItem / getMaxChargeTime(stack, player), 1f);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return maxChargeTicks();
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    // ==================== 起：遁入暗影 ====================

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        // 安全时间禁用：宿主开局的 addItemCooldowns 只覆盖它自己命名空间的物品，这里自行判 SAFE_TIME。
        if (player.hasEffect(ModEffects.SAFE_TIME)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.judas.safe_time")
                                .withStyle(ChatFormatting.GRAY),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        // Bug 修复 158：任何进行中的遁影期间右键<b>不重复进入</b>——技能键进入的只能由技能键
        // 结束；右键进入的只能由松开右键结束。
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer sp
                && JudasShadow.isInShadow(sp)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            JudasShadow.enterShadow(sp);
        }
        return InteractionResultHolder.consume(stack);
    }

    // ==================== 止：提前松手 / 蓄满 ====================

    /** 右键蓄力模式：松开右键（{@link #releaseUsing}）或蓄满（{@link #finishUsingItem}）。 */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide() || !(entity instanceof ServerPlayer sp)) {
            return;
        }
        finish(sp, stack);
    }

    /** 撑满 {@link #getUseDuration}（蓄力到配置上限）。 */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer sp) {
            finish(sp, stack);
        }
        return stack;
    }

    /**
     * 一次遁影收尾：退出暗影、进冷却、<b>扣一点耐久</b>。
     *
     * <p>耐久扣在这里而不是 {@code use()} 的开头，是因为遁影可能被安全时间之类的前置挡下来——
     * 挡下来的那次连 {@code startUsingItem} 都没走到，不该收费。松手与蓄满都汇到这一条路上，
     * 所以"点一下就松"和"按满五秒"一样是一点。</p>
     *
     * <p>{@code hurtAndBreak} 扣到 0 会自己把这一格清空并放损坏音效；
     * 我们从 {@code finishUsingItem} 里返回的还是同一个 stack 引用，
     * 原版 {@code completeUsingItem} 只在引用变了才回写手上那格，所以就地清空是安全的
     * （原版工具坏在手里走的也是这条路）。</p>
     */
    private void finish(ServerPlayer judas, ItemStack stack) {
        // Bug 修复 157/158：右键松手/蓄满只收尾「右键模式」的遁影。技能键模式由技能键 / 到点 /
        // 死亡收尾——客户端没按住右键会立刻发 RELEASE 包，这里若照常收尾，技能键遁影就会
        // "没按右键立刻结束"（157）。收尾被吞掉后把假举刀顶回去，保持第一人称举刀姿势。
        if (JudasShadow.isToggleMode(judas)) {
            if (!judas.isUsingItem()) {
                judas.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                ((com.mozzarella.mixin.LivingEntityUseItemAccessor) judas)
                        .mozzarella$setUseItemRemaining(72000);
            }
            return;
        }
        finishShadow(judas);
    }

    /**
     * 一次遁影收尾的统一出口（右键松手/蓄满/技能键退出/技能键模式超时强制都走这里）：
     * 退出暗影 + 刺刀进冷却 + 扣一点耐久。
     *
     * <p>1.13.0.5 彻底化：耐久按 {@code JudasShadow.PENDING_USE} 记账销账——进影记一笔，
     * 这里<b>销到账才扣</b>（且只扣一次），死亡收尾只销不扣。扣的目标：优先收尾瞬间的
     * 主手刺刀；主手已不是刺刀（中途换手等旁路）则退回背包里找一把刺刀扣，保证"用了一次
     * 就少一次"，不会因为收尾路径不同而出现刺刀永远不断。</p>
     */
    public static void finishShadow(ServerPlayer judas) {
        // 1.13.0.5：整条收尾按"销到账"执行——本次遁影只收尾一次。丢包兜底先收、真实 RELEASE
        // 后到（或反之）时，第二次调用直接返回，避免冷却/无碰撞残留/开门的重复副作用。
        if (!com.mozzarella.role.JudasShadow.consumePendingUse(judas)) {
            return;
        }
        // 2.4.0：冷却按「本次噬影人数 / 场上还有没有别的杀手」动态浮动。
        // 人数必须在 exitShadow 之前取——那一步会把本次遁影的接触记录删掉。
        int victims = com.mozzarella.role.JudasShadow.victimCount(judas);
        int cooldownSeconds = com.mozzarella.role.JudasShadow.dynamicCooldownSeconds(judas, victims);
        int cooldownTicks = Math.max(0, cooldownSeconds) * 20;
        JudasShadow.exitShadow(judas);
        judas.getCooldowns().addCooldown(ModItems.SHADOW_BAYONET, cooldownTicks);
        // Bug 修复 171：右下角技能面板的【遁影】冷却与暗仪刺刀冷却同步（同一秒数），
        // 不再一直显示"就绪"。三条收尾路（右键松手/技能键/超时强制）都汇到这里。
        io.wifi.starrailexpress.cca.SREAbilityPlayerComponent ability =
                io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(judas);
        if (ability != null) {
            ability.setSkillCooldown(com.mozzarella.role.JudasShadowSkill.SKILL_ID, cooldownTicks);
        }
        ItemStack stack = judas.getMainHandItem();
        if (!stack.is(ModItems.SHADOW_BAYONET) || !stack.isDamageableItem()) {
            // 收尾瞬间主手不是刺刀：退回背包找一把还能用的刺刀扣（保持"一次遁影=一点耐久"）
            stack = null;
            for (int i = 0; i < judas.getInventory().getContainerSize(); i++) {
                ItemStack s = judas.getInventory().getItem(i);
                if (s.is(ModItems.SHADOW_BAYONET) && s.isDamageableItem()
                        && s.getDamageValue() < s.getMaxDamage()) {
                    stack = s;
                    break;
                }
            }
            if (stack == null) {
                return; // 手上/背包都没有刺刀（理论上进影时必有），不扣
            }
        }
        stack.hurtAndBreak(1, judas, EquipmentSlot.MAINHAND);
    }

    /**
     * 技能键开关（1.13 计划新增入口，右键蓄力保留不动）：
     * 已在遁影 → 收尾退出；未在遁影 → 校验（冷却 / 安全时间 / 手持刺刀 / 存活）后遁入。
     *
     * @return true = 本次按键被消费（宿主会对返回 true 的 PRESS 执行 markSkillUsed）
     */
    public static boolean toggleShadow(ServerPlayer judas) {
        if (JudasShadow.isInShadow(judas)) {
            // Bug 修复 158/184：技能键只能结束「技能键进入」的遁影；右键进入的（toggleEndAt
            // 不在案）只能由松开右键收尾。
            //
            // Bug 194（1.12.2.24 修订）：两分支一律 <b>return false</b>——宿主管线对返回 true
            // 的 PRESS 会补一次 markSkillUsed，把本技能的 SkillState.cooldown 按定义写回 0，
            // 直接盖掉 finishShadow 刚写入的刺刀冷却（技能面板永远显示「就绪」，Bug 171 复发）。
            // 返回 false 后宿主跳过 markSkillUsed / announce / afterUse，冷却数值由 finishShadow
            // 独占写入，面板立显冷却并正常倒数。false 对宿主无副作用（该返回值无人消费）。
            if (JudasShadow.isToggleMode(judas)) {
                finishShadow(judas);
            } else {
                // Bug 194：右键蓄力模式 → 吞键（不结束）；记录按键时刻，
                // 服务端据此吞掉宿主随后 ≤2 tick 内附带的 RELEASE_USE_ITEM。
                JudasShadow.markRmbSkillPress(judas);
                com.mozzarella.MozzarellaMod.LOGGER.info(
                        "[Bug194X-S] 右键遁影中技能键被吞（handler 已执行），记录按键时刻");
            }
            return false;
        }
        if (judas.getCooldowns().isOnCooldown(ModItems.SHADOW_BAYONET)) {
            judas.displayClientMessage(
                    Component.translatable("message.mozzarella.judas.shadow_cooldown")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        if (judas.hasEffect(ModEffects.SAFE_TIME)) {
            judas.displayClientMessage(
                    Component.translatable("message.mozzarella.judas.safe_time")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        if (!judas.getMainHandItem().is(ModItems.SHADOW_BAYONET)) {
            judas.displayClientMessage(
                    Component.translatable("message.mozzarella.judas.shadow_need_bayonet")
                            .withStyle(ChatFormatting.GRAY),
                    true);
            return false;
        }
        if (!io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(judas)) {
            return false;
        }
        JudasShadow.enterShadowToggle(judas);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述只留这一份、放在 tooltip 最上端，样式统一走 ModTooltips
        //（淡灰、无斜体）。原先这里与客户端 ItemTooltipCallback 读同一个
        // item.mozzarella.shadow_bayonet.desc，描述显示了两遍——那条回调已删除。
        ModTooltips.addDesc(tooltip, "item.mozzarella.shadow_bayonet.desc", maxChargeSeconds());
        // 耐久点数就是剩余遁影次数，直接写出来比让人去数耐久条清楚。
        if (stack.isDamageableItem()) {
            ModTooltips.addDesc(tooltip, "item.mozzarella.shadow_bayonet.uses",
                    stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage());
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
