package com.mozzarella.item;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.FakerDisguise;

import io.wifi.starrailexpress.content.item.RevolverItem;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.original.ShootMuzzleS2CPayload;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 【伪造枪】——伪造家的空包弹。造型和左轮一模一样（直接继承 {@link RevolverItem} 拿它的模型与举枪姿态），
 * 但打不死人：右键只是<b>把枪声和枪口火焰照原样演一遍</b>，然后自己消耗掉。
 *
 * <p>开完这一枪，接下来 3 秒里<b>别人眼中</b>他手上一直是左轮，就算他立刻切成刀也一样
 * （见 {@link FakerDisguise}）。关键在于这层伪装<b>只改渲染</b>：物品、动作、音效全都是真的，
 * 所以伪装期间捅刀依旧会发出刀声——这正是投稿备注"声音不会被消音，比如刀声"要的效果，
 * 反过来说，绝不能用"临时把手上的东西换成枪"来实现，那样会把刀声一起吃掉。</p>
 *
 * <p>枪声音量取 5.0F，与宿主真左轮开火（{@code GunShootPayload}）完全一致，
 * 免得听声辨位的人靠传播距离识破。</p>
 */
public class FakeGunItem extends RevolverItem {

    public FakeGunItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer shooter)) {
            return InteractionResultHolder.consume(stack);
        }

        // 与真左轮同音效、同音量（5.0F），随机微调音高
        level.playSound(null, shooter.getX(), shooter.getEyeY(), shooter.getZ(),
                TMMSounds.ITEM_REVOLVER_SHOOT, SoundSource.PLAYERS, 5f,
                1f + shooter.getRandom().nextFloat() * .1f - .05f);

        // 枪口火焰：宿主真开枪也是发给所有追踪者外加自己
        ShootMuzzleS2CPayload muzzle = new ShootMuzzleS2CPayload(shooter.getId());
        for (ServerPlayer tracking : PlayerLookup.tracking(shooter)) {
            ServerPlayNetworking.send(tracking, muzzle);
        }
        ServerPlayNetworking.send(shooter, muzzle);

        FakerDisguise.startGunDisguise(shooter,
                Math.max(1, MozzarellaConfig.get().fakerGunDisguiseSeconds) * 20);

        stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }

    /** 阻止宿主左轮的 inventoryTick（空弹自动丢弃之类）。 */
    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
    }

    /** 阻止宿主左轮"用完就丢枪"的收尾逻辑。 */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        return stack;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    /**
     * 第 229 项（用户 10/1）：描述以前只由 MozzarellaClient 的客户端 ItemTooltipCallback 补，
     * 那条回调已删除，改成本物品自己给——描述放在 tooltip 最上端，样式统一走 ModTooltips
     *（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.fake_gun.desc");
        ModTooltips.addDesc(tooltip, "item.mozzarella.fake_gun.desc2");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
