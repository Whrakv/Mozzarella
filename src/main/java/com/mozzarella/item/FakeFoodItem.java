package com.mozzarella.item;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.ModSounds;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.FakerRole;

import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * 【伪造食物】——外观是毒马铃薯，作用是把别人的口粮掉包。
 *
 * <p>两种形态，靠有没有 {@link ModDataComponents#DISGUISED_ITEM} 区分：</p>
 * <ul>
 *   <li><b>空白</b>（商店刚买的）：右键<b>一名玩家</b>，从他背包里随机挑一份食物或饮料，
 *       自己拿走一个真的，把那一格换成长得一模一样的赝品。对方全程没有任何提示。
 *       他身上没吃的就什么也不发生，也不消耗。</li>
 *   <li><b>已伪装</b>（塞进别人背包的那些）：显示成原物品的名字和贴图，
 *       但咬下去吃不到东西，只有一声女巫的嗤笑，眼前一黑（黑暗效果数秒），
 *       外加当场扣掉<b>总心情值</b>的八成（比例与时长都可配）。</li>
 * </ul>
 *
 * <p>伪造家自己是假心情，掉不了 san，所以他误食只会听个响。</p>
 */
public class FakeFoodItem extends Item {

    public FakeFoodItem(Properties properties) {
        super(properties);
    }

    // ==================== 空白形态：右键玩家掉包 ====================

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
            InteractionHand hand) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (isDisguised(stack) || !(target instanceof Player victim) || !(player instanceof ServerPlayer faker)) {
            return InteractionResult.PASS;
        }

        List<Integer> slots = foodSlots(victim.getInventory());
        if (slots.isEmpty()) {
            faker.displayClientMessage(Component.translatable("message.mozzarella.faker.food.no_target")
                    .withStyle(s -> s.withColor(FakerRole.COLOR)), true);
            return InteractionResult.CONSUME;
        }

        int slot = slots.get(faker.getRandom().nextInt(slots.size()));
        ItemStack real = victim.getInventory().getItem(slot);
        ItemStack stolen = real.copyWithCount(1);
        // 名字要在塞进背包<b>之前</b>取：Inventory#add 会就地把 stolen 掏空
        // （装进去多少就 shrink 多少），装完之后再 getHoverName() 拿到的是"空气"。
        Component stolenName = stolen.getHoverName();

        // 整格换成同样数量的赝品：不留半真半假的两格，免得数量一变就露馅。
        // 场上的吃食基本都是 stacksTo(1)，实际就是一换一。
        victim.getInventory().setItem(slot, disguisedAs(real, real.getCount()));

        if (!faker.getInventory().add(stolen)) {
            faker.drop(stolen, false);
        }
        stack.shrink(1);
        // Bug 修复 142：购买冷却 → 使用冷却（掉包成功后才进冷却，购买不限频）。
        int useCd = Math.max(0, MozzarellaConfig.get().fakerFoodUseCooldownSeconds);
        if (useCd > 0) {
            faker.getCooldowns().addCooldown(stack.getItem(), useCd * 20);
        }
        faker.displayClientMessage(Component.translatable("message.mozzarella.faker.food.swapped",
                stolenName).withStyle(s -> s.withColor(FakerRole.COLOR)), true);
        return InteractionResult.CONSUME;
    }

    /** 背包里所有装着食物或饮料的槽位。判定口径与宿主一致：有 FOOD 组件，或使用动作是"喝"。 */
    private static List<Integer> foodSlots(Inventory inventory) {
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack candidate = inventory.getItem(i);
            if (candidate.isEmpty() || candidate.getItem() instanceof FakeFoodItem) {
                continue;
            }
            if (candidate.has(DataComponents.FOOD) || candidate.getUseAnimation() == UseAnim.DRINK) {
                slots.add(i);
            }
        }
        return slots;
    }

    /**
     * 造一份伪装成 {@code original} 的赝品：贴图由物品 id 反查（客户端的模型重定向），
     * 名字则<b>直接把原物品的显示名抄进 {@link DataComponents#ITEM_NAME}</b>。
     *
     * <p>名字为什么不只靠 {@link #getName} 反查：{@code ItemStack#getHoverName} 的取名顺序是
     * {@code CUSTOM_NAME → ITEM_NAME → Item#getName(stack)}，我们那个覆写排在最后一位，
     * 前面任何一环有值都轮不到它。写进 {@code ITEM_NAME} 就跳到了第二位，谁读都是原物品的名字；
     * 而且原物品要是被改过名（宿主有不少带名字的吃食），连那个名字也一并抄了过来，
     * 靠反查是抄不到的。{@code ITEM_NAME} 不像 {@code CUSTOM_NAME} 会让名字变斜体，正合用。</p>
     */
    private static ItemStack disguisedAs(ItemStack original, int count) {
        ItemStack fake = new ItemStack(ModItems.FAKE_FOOD, count);
        fake.set(ModDataComponents.DISGUISED_ITEM, BuiltInRegistries.ITEM.getKey(original.getItem()));
        fake.set(DataComponents.ITEM_NAME, original.getHoverName());
        return fake;
    }

    // ==================== 已伪装形态：咬一口只有嗤笑 ====================

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isDisguised(stack)) {
            if (!level.isClientSide && player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.mozzarella.faker.food.hint")
                        .withStyle(s -> s.withColor(FakerRole.COLOR)), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide || !(player instanceof ServerPlayer victim)) {
            return InteractionResultHolder.consume(stack);
        }

        level.playSound(null, victim.getX(), victim.getEyeY(), victim.getZ(),
                ModSounds.FAKER_SNEER, SoundSource.PLAYERS, 1.0F, 1.0F);

        int percent = Math.max(0, Math.min(100, MozzarellaConfig.get().fakerFoodMoodLossPercent));
        if (percent > 0) {
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(victim);
            if (mood != null) {
                // 扣的是<b>总心情值</b>的百分比，不是当前值的百分比：宿主心情满值为 1f，
                // 所以 80% 就是实打实的 -0.8，剩多少扣多少（setMood 自己会夹到 0）。
                // 用 addMood 而不是 setMood(getMood() - x)——getMood() 对假心情角色恒返回 1，
                // 拿它做减法会得出一个假的基数。
                mood.addMood(-percent / 100.0f);
            }
        }
        // 眼前一黑：这几秒既是惩罚，也正好够伪造家从他身边走开。
        // showParticles = false、showIcon = true：黑暗本来就没有粒子，图标留着让人知道自己中了什么。
        int darkSeconds = Math.max(0, MozzarellaConfig.get().fakerFoodDarknessSeconds);
        if (darkSeconds > 0) {
            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, darkSeconds * 20, 0,
                    false, false, true));
        }

        victim.displayClientMessage(Component.translatable("message.mozzarella.faker.food.bitten")
                .withStyle(s -> s.withColor(FakerRole.COLOR)), true);

        stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }

    // ==================== 显示：顶着原物品的名字 ====================

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation disguise = stack.get(ModDataComponents.DISGUISED_ITEM);
        if (disguise != null) {
            return BuiltInRegistries.ITEM.getOptional(disguise)
                    .map(item -> item.getDescription())
                    .orElseGet(() -> super.getName(stack));
        }
        return super.getName(stack);
    }

    public static boolean isDisguised(ItemStack stack) {
        return stack.has(ModDataComponents.DISGUISED_ITEM);
    }

    /** 客户端渲染用：这份赝品该画成哪个物品。 */
    public static ItemStack disguiseAppearance(ItemStack stack) {
        ResourceLocation disguise = stack.get(ModDataComponents.DISGUISED_ITEM);
        if (disguise == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.getOptional(disguise)
                .map(ItemStack::new)
                .orElse(null);
    }

    /**
     * 第 229 项（用户 10/1）：本物品原先没有任何描述（客户端那条扫命名空间的回调也读不到键），
     * 现补上——描述放在 tooltip 最上端、样式统一走 ModTooltips（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.fake_food.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
