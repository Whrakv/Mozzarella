package com.mozzarella.client;

import com.mozzarella.item.GreatswordItem;
import com.mozzarella.item.ModItems;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

/**
 * 三四【大剑】蓄满（可攻击）时切换「冒火大剑」模型（Bug 修复 30）。
 *
 * <p>通过物品模型的 {@code custom_model_data} override 实现：蓄满时给本地手持物品
 * 打上 {@code CUSTOM_MODEL_DATA=1}（纯本地显示，不影响服务端），松手/未蓄满则移除。
 * 模型见 {@code models/item/greatsword.json} 的 overrides。</p>
 */
@Environment(EnvType.CLIENT)
public final class GreatswordChargeClient {

    private GreatswordChargeClient() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.player == null || mc.level == null) {
                return;
            }
            ItemStack held = mc.player.getMainHandItem();
            if (!(held.getItem() instanceof GreatswordItem)) {
                return;
            }
            // 黑月大剑附着了黑夜气息时也换成发光那张（照截图：剑身泛淡蓝光）
            boolean fullyCharged = isFullyCharged(mc) || (held.is(ModItems.DARK_MOON_GREATSWORD) && isInfused(mc));
            if (fullyCharged && !held.has(DataComponents.CUSTOM_MODEL_DATA)) {
                held.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
            } else if (!fullyCharged && held.has(DataComponents.CUSTOM_MODEL_DATA)) {
                held.remove(DataComponents.CUSTOM_MODEL_DATA);
            }
        });
    }

    private static boolean isInfused(Minecraft mc) {
        com.mozzarella.role.component.SansiPlayerComponent comp =
                com.mozzarella.role.component.SansiPlayerComponent.KEY.getNullable(mc.player);
        return comp != null && comp.nightInfused;
    }

    /** 蓄满判定（Bug 修复 78/79：用宿主蓄力进度，蓄满（攻击距离达到最大）即着火）。 */
    private static boolean isFullyCharged(Minecraft mc) {
        if (!mc.player.isUsingItem() || !(mc.player.getUseItem().getItem() instanceof GreatswordItem greatsword)) {
            return false;
        }
        return greatsword.getChargePercentage(mc.player.getUseItem(), mc.player, mc.player.getTicksUsingItem())
                >= 1.0f;
    }
}
