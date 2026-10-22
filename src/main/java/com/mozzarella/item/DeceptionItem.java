package com.mozzarella.item;

import java.util.List;
import java.util.UUID;

import com.mozzarella.ModSounds;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.role.FakerDisguise;
import com.mozzarella.role.FakerDummyManager;
import com.mozzarella.role.FakerRole;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 【欺诈】——伪造家开局白送的一次性道具（商店不卖，所以一局只能用这一次）。
 *
 * <p>右键：和场上那具假玩家<b>互换位置，并互换皮肤</b> 15 秒。
 * 换皮是双向的——他顶着假人那张脸出现在假人原来的地方，假人顶着他的脸出现在他刚才站的地方，
 * 正好把看见这一幕的人骗个彻底。</p>
 *
 * <p>假人的 15 秒寿命<b>照旧走</b>，不因为换位重置（裁定 11）。
 * 场上没有假人时用它只会得到一句提示，道具不消耗。</p>
 */
public class DeceptionItem extends Item {

    public DeceptionItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer faker)
                || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.consume(stack);
        }

        FakerDummyEntity dummy = FakerDummyManager.findDummy(faker);
        if (dummy == null) {
            faker.displayClientMessage(Component.translatable("message.mozzarella.faker.deception.no_dummy")
                    .withStyle(s -> s.withColor(FakerRole.COLOR)), true);
            return InteractionResultHolder.fail(stack);
        }

        Vec3 fakerPos = faker.position();
        Vec3 dummyPos = dummy.position();
        UUID dummySkin = dummy.getSkinUuid();

        // 换位
        faker.teleportTo(serverLevel, dummyPos.x, dummyPos.y, dummyPos.z,
                java.util.Set.of(), dummy.getYRot(), 0.0F);
        dummy.moveTo(fakerPos.x, fakerPos.y, fakerPos.z, faker.getYRot(), 0.0F);
        dummy.getNavigation().stop();

        // 换皮（双向）
        int ticks = Math.max(1, MozzarellaConfig.get().fakerDeceptionSkinSeconds) * 20;
        FakerDisguise.startSkinSwap(faker, dummySkin, ticks);
        dummy.setSkinUuid(faker.getUUID());

        for (Vec3 pos : new Vec3[] { fakerPos, dummyPos }) {
            serverLevel.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y + 1.0, pos.z,
                    24, 0.3, 0.6, 0.3, 0.05);
        }
        // 使用音<b>只发给伪造家自己</b>：playNotifySound 走的是"发给这一个玩家的客户端"
        // 那条包，别人一点动静都听不到。换位换皮本来就是要瞒着人做的，
        // 若在原地炸出一声全场都听得见的音效，这道具就没得玩了。
        faker.playNotifySound(ModSounds.FAKER_DECEPTION_USE, SoundSource.PLAYERS, 0.9F, 1.0F);
        // 从此刻起这具假人顶的是伪造家的脸，挨打与消散都换成另一套声音。
        dummy.markDeceived();

        faker.displayClientMessage(Component.translatable("message.mozzarella.faker.deception.used")
                .withStyle(s -> s.withColor(FakerRole.COLOR)), true);
        stack.shrink(1);
        return InteractionResultHolder.consume(stack);
    }

    /**
     * 第 229 项（用户 10/1）：本物品原先没有任何描述（客户端那条扫命名空间的回调也读不到键），
     * 现补上——描述放在 tooltip 最上端、样式统一走 ModTooltips（淡灰、无斜体）。
     */
    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ModTooltips.addDesc(tooltip, "item.mozzarella.deception.desc");
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
