package com.mozzarella.item;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import io.wifi.starrailexpress.api.ChargeableItem;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.agmas.noellesroles.init.ModEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import com.mozzarella.entity.FakerDummyEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.sounds.SoundEvents;

/**
 * 大剑：蓄力近战武器。最长蓄力是宿主刀（8 tick）的 4 倍（32 tick），蓄力越久攻击距离越远（2~6 格）；
 * 只有蓄力超过刀的 2 倍（16 tick）时才会秒杀命中的玩家，蓄力不够则什么都不发生（本游戏只有击杀、
 * 没有"造成伤害"，所以不够蓄力就是直接不命中）。松开右键时结算，复用蓄力时长决定判定。击杀后独立 20 秒
 * 冷却。挥砍/击杀音效复用宿主刀音效。蓄力动作用 {@link UseAnim#SPEAR}，但原版 SPEAR 姿势插值写死 10 tick
 * 就拉满——见 {@code GreatswordChargeAnimationMixin} 把除数换成 {@link #MAX_CHARGE_TICKS}。蓄满后再定住
 * 3 秒（FREEZE）才自动重置：撑满 getUseDuration 会走 finishUsingItem（未重写，什么都不做），等于"超时重置
 * 不攻击"；期间主动松手走 releaseUsing 正常结算。整合自 Whrakv's Extra Roles。
 *
 * <p><b>蓄力条（1.6.11.0 起）</b>：实现宿主公开接口 {@link ChargeableItem}（与刀的
 * {@code KnifeChargeableItem} 同一机制，宿主体力 HUD 对手持蓄力物品自动渲染蓄力条，零客户端代码）。
 * {@code getMaxChargeTime} 返回 {@link #maxChargeTicks()} 而非 {@code getUseDuration}
 * （后者含 FREEZE 定住时间，会让条走满慢 3 秒）；蓄满后定住期间条保持满格（百分比截断到 1）。
 * 屏幕边缘闪光不走接口的满蓄力回调——大剑的蓝闪在"可击杀"阈值（半蓄力）由
 * {@code MozzarellaClient#registerGreatswordFlash} 触发，时机不同。</p>
 */
public class GreatswordItem extends Item implements ChargeableItem {

    /** 蓄满后再定住不动的时间，超过还不松手就自动重置、不攻击。 */
    private static final int FREEZE_TICKS = 3 * 20;
    /** 蓄力不足时的最小攻击距离（格），固定不变；最大距离随蓄满而线性增长、可配。 */
    private static final double MIN_RANGE = 2.0;
    /**
     * path 必须是 "general_attack"：宿主 XiaoNaoHandler.isXiaoNaoReason() 只比较 deathReason.getPath()，
     * 不看命名空间，"general_attack" 在它的白名单里——这样警/平民阵营误杀好人时才会触发宿主自带的
     * "误杀自尽"惩罚（小脑）。见 memory [[starrailexpress_xiaonao_deathreason]]。
     */
    private static final ResourceLocation DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "general_attack");

    public GreatswordItem(Properties properties) {
        super(properties);
    }

    /**
     * 蓄满所需 tick，走配置、即时生效。客户端 {@code GreatswordChargeAnimationMixin} 也读这里来放慢蓄力姿势插值。
     * 见 {@link MozzarellaConfig#sansiGreatswordChargeTicks}。
     */
    public static int maxChargeTicks() {
        return Math.max(1, MozzarellaConfig.get().sansiGreatswordChargeTicks);
    }

    /**
     * 秒杀所需的最小蓄力：蓄满的一半（与初版「刀两倍蓄力才致命」的比例一致）。
     * public：客户端 {@code MozzarellaClient} 在蓄力越过此阈值时触发蓝色屏幕边缘闪光。
     */
    public static int killThresholdTicks() {
        return maxChargeTicks() / 2;
    }

    /**
     * 这把剑在这个人手里蓄满要多少刻。大剑就是配置值；黑月大剑附着了黑夜气息时会更快
     * （{@link DarkMoonGreatswordItem#chargeTicksFor}）。蓄力条、蓄力姿势、闪光、结算都读这里。
     */
    public int chargeTicksFor(LivingEntity holder) {
        // 2.8.0.27：方块躲猫猫的追踪者蓄力速度 +300%（时间缩到 1/4）。
        // 放在基类里，保证无论手持哪一款大剑都生效（之前只改了黑夜大剑那一支，所以实测没变化）。
        if (holder instanceof net.minecraft.server.level.ServerPlayer sp
                && com.mozzarella.role.WylderRole.isWylder(sp)) {
            return Math.max(2, Math.round(maxChargeTicks() / 4.0F));
        }
        return maxChargeTicks();
    }

    /** 这把剑在这个人手里蓄到多少刻才能杀人：蓄满的一半。 */
    public int killThresholdFor(LivingEntity holder) {
        return chargeTicksFor(holder) / 2;
    }

    /** 蓄满时的最大攻击距离（格），可配。 */
    private static double maxRange() {
        return Math.max(MIN_RANGE, MozzarellaConfig.get().sansiGreatswordMaxRange);
    }

    /** 击杀后的冷却（tick），可配。 */
    private static int killCooldownTicks() {
        return Math.max(0, MozzarellaConfig.get().sansiGreatswordCooldownSeconds) * 20;
    }

    // ==================== 蓄力条（宿主 ChargeableItem，与刀同款） ====================

    @Override
    public int getMaxChargeTime(ItemStack stack, Player player) {
        return chargeTicksFor(player); // 不含 FREEZE：蓄满即满条，定住期间保持满格
    }

    @Override
    public float getChargePercentage(ItemStack stack, Player player, int ticksUsingItem) {
        return Math.min((float) ticksUsingItem / getMaxChargeTime(stack, player), 1f);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        // 安全时间禁用：宿主开局的 addItemCooldowns 只覆盖它自己命名空间的物品，这里自行判 SAFE_TIME 效果
        if (player.hasEffect(ModEffects.SAFE_TIME)) {
            if (!level.isClientSide()) {
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.sansi.greatsword_safe_time")
                                .withStyle(ChatFormatting.GRAY),
                        true);
            }
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        // 不能加 isClientSide 判断：playSound 本就"排除自己"广播给附近其他人，使用者自己听到要靠客户端本地也播一次
        // PLAYER_ATTACK_SWEEP 0.5f：挥剑破风声，天然低沉，非砸铁声
        player.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0f, 0.5f);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return chargeTicksFor(entity) + FREEZE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPEAR;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int timeLeft) {
        if (level.isClientSide() || !(livingEntity instanceof Player player)) {
            return;
        }
        int maxCharge = chargeTicksFor(livingEntity);
        int chargedTicks = Mth.clamp(getUseDuration(stack, livingEntity) - timeLeft, 0, maxCharge);
        double chargeFraction = (double) chargedTicks / maxCharge;
        double range = MIN_RANGE + (maxRange() - MIN_RANGE) * chargeFraction;
        boolean lethal = chargedTicks >= maxCharge / 2;
        try {
            strike(player, chargedTicks, maxCharge, range);
        } finally {
            afterStrike(player, lethal, chargedTicks >= maxCharge);
        }
    }

    /**
     * 挥剑结算之后调用（不论有没有砍中人）。黑月大剑在这里消耗黑夜气息、放剑气。
     *
     * @param lethal    这一下蓄力够不够杀人（够了才算"一次攻击"）
     * @param fullCharge 是否蓄满
     */
    protected void afterStrike(Player player, boolean lethal, boolean fullCharge) {
    }

    private void strike(Player player, int chargedTicks, int maxCharge, double range) {

        // 这条射线原来只认 Player，于是伪造家的【假玩家】它一刀也劈不着——
        // 假人本就是拿来骗刀的，唯独躲得过大剑就成了辨认它的最好办法。
        // 顺带把隐匿中的雾影排掉：他那条裁定是"连射线都打不到"，这里此前也漏了。
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
                candidate -> (candidate instanceof Player target && target != player
                        && GameUtils.isPlayerAliveAndSurvival(target))
                        || candidate instanceof FakerDummyEntity,
                range);
        if (!(hit instanceof EntityHitResult entityHit)) {
            return;
        }
        Entity struck = entityHit.getEntity();

        if (chargedTicks >= maxCharge / 2) {
            // 兜底：蓄力途中进入安全时间（如鹅鸭会议开始）也不能杀
            if (player.hasEffect(ModEffects.SAFE_TIME)) {
                return;
            }
            // 假玩家：只戳破、不算击杀，也不进冷却——与刀枪打它时的表现一致
            // （宿主那几把武器是因为压根没走击杀流程才天然如此，我们这把得自己写出来）。
            // 蓄力不足同样劈不动它：对真人不致命的一下，对假人也不该生效，
            // 否则"这一下没死人"本身就把假人认出来了。
            if (struck instanceof FakerDummyEntity dummy) {
                if (player instanceof ServerPlayer attacker) {
                    dummy.markHit(attacker);
                }
                return;
            }
            if (!(struck instanceof Player target)) {
                return;
            }
            GameUtils.killPlayer(target, true, player, DEATH_REASON);
            target.playSound(TMMSounds.ITEM_KNIFE_STAB, 1.0f, 1.0f);
            player.getCooldowns().addCooldown(this, killCooldownTicks());
        }
    }

    /** 击杀后的冷却刻数（黑月大剑的剑气击杀也用这个）。 */
    public static int killCooldown() {
        return killCooldownTicks();
    }

    /** 大剑与黑月大剑共用的死因（path 必须是 general_attack，见上）。 */
    public static ResourceLocation deathReason() {
        return DEATH_REASON;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
            TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.greatsword.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
