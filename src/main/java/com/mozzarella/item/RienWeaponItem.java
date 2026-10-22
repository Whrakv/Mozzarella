package com.mozzarella.item;

import java.util.List;
import com.mozzarella.role.RienRole;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import com.mozzarella.role.rien.RienScythePreview;
import io.wifi.starrailexpress.content.item.api.SREItemProperties;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.Level;

/** One staff across six forms; standard weapons delegate to the host, with batch settlement around hits. */
public class RienWeaponItem extends Item implements SREItemProperties.TrainWeapon {
    public static final RienWeaponItem STAFF = new RienWeaponItem(-1);
    public static final RienWeaponItem[] FORMS = new RienWeaponItem[6];
    public static final String[] NAMES = { "knife", "revolver", "shotgun", "grenade", "scythe", "spoon" };
    public final int form;
    private RienWeaponItem(int form) { super(properties(form)); this.form = form; }
    private static Properties properties(int form) {
        Properties properties = new Properties().stacksTo(1);
        // Host knife supplies +0.5 attack knockback through an exact-item tick check.
        // Equip the same attribute on this form; attacks themselves still use the host pipeline.
        if (form == RienRules.KNIFE) properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_KNOCKBACK, new AttributeModifier(RienLogic.id("rien_knife_knockback"),
                        .5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND).build());
        Item nativeItem = nativeItem(form);
        if (nativeItem != null && nativeItem.getDefaultInstance().getMaxDamage() > 0)
            properties.durability(nativeItem.getDefaultInstance().getMaxDamage());
        return properties;
    }
    public static Item nativeItem(int form) {
        return switch (form) {
            case RienRules.KNIFE -> io.wifi.starrailexpress.index.TMMItems.KNIFE;
            case RienRules.REVOLVER -> io.wifi.starrailexpress.index.TMMItems.REVOLVER;
            case RienRules.GRENADE -> io.wifi.starrailexpress.index.TMMItems.GRENADE;
            case RienRules.SHOTGUN -> org.agmas.noellesroles.init.ModItems.SHORT_SHOTGUN;
            default -> null;
        };
    }
    private static final class GunForm extends RienWeaponItem implements SREItemProperties.HeldLikeRevolver {
        private GunForm() { super(RienRules.REVOLVER); }
    }
    private static final class ShotgunForm extends RienWeaponItem implements SREItemProperties.HeldLikeBat {
        private ShotgunForm() { super(RienRules.SHOTGUN); }
    }
    public static void register() {
        Registry.register(BuiltInRegistries.ITEM, RienLogic.id("rien_staff"), STAFF);
        for (int i = 0; i < FORMS.length; i++) {
            FORMS[i] = i == RienRules.REVOLVER ? new GunForm() : i == RienRules.SHOTGUN ? new ShotgunForm() : new RienWeaponItem(i);
            Registry.register(BuiltInRegistries.ITEM, RienLogic.id("rien_" + NAMES[i]), FORMS[i]);
        }
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) {
        return nativeItem(form) == null ? 72000 : nativeItem(form).getUseDuration(stack, user);
    }
    @Override public UseAnim getUseAnimation(ItemStack stack) {
        if (form == RienRules.SPOON) return UseAnim.SPEAR;
        return nativeItem(form) == null ? UseAnim.NONE : nativeItem(form).getUseAnimation(stack);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (RienScythePreview.isPreviewItem(stack) && !RienScythePreview.enabled(player))
            return InteractionResultHolder.fail(stack);
        if (!RienLogic.canUse(player, this)) return InteractionResultHolder.fail(stack);
        if (!level.isClientSide && player instanceof ServerPlayer sp && !RienRole.isRien(player) && form != RienRules.SPOON) {
            player.setItemInHand(hand, new ItemStack(FORMS[RienRules.SPOON]));
            return InteractionResultHolder.fail(player.getItemInHand(hand));
        }
        if (nativeItem(form) != null) return nativeItem(form).use(level, player, hand);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (form == RienRules.KNIFE) {
            nativeItem(form).releaseUsing(stack, level, user, remaining);
            return;
        }
        if (user instanceof ServerPlayer player) RienLogic.release(player, stack, getUseDuration(stack, user) - remaining);
    }
    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (form == RienRules.KNIFE) return nativeItem(form).finishUsingItem(stack, level, user);
        return super.finishUsingItem(stack, level, user);
    }
    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && entity instanceof ServerPlayer p && RienScythePreview.isPreviewItem(stack)
                && !RienScythePreview.enabled(p)) {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++)
                if (p.getInventory().getItem(i) == stack) p.getInventory().setItem(i, ItemStack.EMPTY);
            return;
        }
        if (!level.isClientSide && entity instanceof ServerPlayer p && !RienRole.isRien(p)) {
            int first = -1, actual = -1;
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                ItemStack current = p.getInventory().getItem(i);
                if (first < 0 && current.getItem() instanceof RienWeaponItem) first = i;
                if (current == stack) actual = i;
            }
            if (actual < 0) return;
            if (actual != first) p.getInventory().setItem(actual, ItemStack.EMPTY);
            else if (form != RienRules.SPOON || stack.getCount() != 1)
                p.getInventory().setItem(actual, new ItemStack(FORMS[RienRules.SPOON]));
        }
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        // 第 229 项（用户 10/1）：描述一律是 tooltip 最上端的第一批 add；斜体显式关掉。
        // 里恩这套"红=核心 / 青=参数 / 暗红=外人不可用"的分色是刻意保留的信息层级，
        // 故颜色照旧、只统一"位置 + 无斜体"，走 ModTooltips.colored。
        lines.add(Component.translatable("item.mozzarella.rien_staff.tooltip")
                .withStyle(ModTooltips.colored(ChatFormatting.GRAY)));
        if (form >= 0) lines.add(Component.translatable("item.mozzarella.rien_" + NAMES[form] + ".tooltip",
                RienLogic.scytheChargeTicks() / 20).withStyle(ModTooltips.colored(ChatFormatting.AQUA)));
        lines.add(Component.translatable("item.mozzarella.rien_staff.foreign")
                .withStyle(ModTooltips.colored(ChatFormatting.DARK_RED)));
        super.appendHoverText(stack, context, lines, flag);
    }
}
