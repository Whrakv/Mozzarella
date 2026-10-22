package com.mozzarella.item;

import com.mozzarella.role.vileta.ViletaLogic;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 「迷魇水晶」——维蕾塔的商店道具（400 金币）。
 *
 * <p>右键一名玩家：对他<b>与维蕾塔自己</b>施加 20 秒 {@code <厄运缭绕>}（见 {@link ViletaLogic}）。
 * 同一名玩家单局内至多被指定 2 次；使用后水晶进入 60 秒冷却（冷却中右键只提示、不结算）。</p>
 *
 * <p>放在 {@code com.mozzarella.item} 而不是 {@code role.vileta} 下，是为了跟本模组其它商店/技能物品
 * （{@code EarthWhipItem}、{@code FateGuidanceItem} …）同一层，也方便 {@code ModItems} 统一注册。</p>
 */
public class ViletaCrystalItem extends Item {

    public static final String NAME = "vileta_crystal";

    public ViletaCrystalItem() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
            InteractionHand hand) {
        // 只在服务端结算；客户端等同步（避免预测出两份状态）
        if (player.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return ViletaLogic.useCrystal(player, target, stack);
    }
}
