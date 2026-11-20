package com.mozzarella.item;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.wifi.starrailexpress.content.item.CrowbarItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * 2.8.21：「仪礼剑」。
 *
 * <p>2.8.23：右键效果改为与撬棍相同（宿主 {@link CrowbarItem}，可开启小门），
 * 但加 10 秒冷却；基础手感仍接近球棒。</p>
 */
public class RitualSwordItem extends CrowbarItem {

    /** 每名玩家下一次可用时刻（gameTime）。 */
    private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
    private static final int COOLDOWN_TICKS = 10 * 20;

    public RitualSwordItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context.getLevel().isClientSide()) {
            return super.useOn(context);
        }
        if (context.getPlayer() == null) {
            return super.useOn(context);
        }
        UUID id = context.getPlayer().getUUID();
        long now = context.getLevel().getGameTime();
        Long until = COOLDOWN.get(id);
        if (until != null && now < until) {
            return InteractionResult.FAIL;
        }
        InteractionResult result = super.useOn(context);
        if (result.consumesAction()) {
            COOLDOWN.put(id, now + COOLDOWN_TICKS);
            // 宿主撬棍逻辑会给 900 tick（45 秒）冷却，这里覆盖成 10 秒
            context.getPlayer().getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        return result;
    }
}