package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.component.SoyokokodaPlayerComponent;
import com.mozzarella.skill.SkillCooldowns;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * soyokokoda 的免疫技能：花钱换 5 秒免疫致盲/失明/缓慢，顺带刷新狙击枪自身的装填冷却。
 * 整合自 Whrakv's Extra Roles，效果不变。
 */
public final class SoyokokodaRoleLogic {

    private static final ResourceLocation IMMUNITY_SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "soyokokoda_immunity");

    private SoyokokodaRoleLogic() {
    }

    public static void register(SRERole soyokokoda) {
        // 冷却走配置：注册时读一次决定 HUD 进度条分母，announce 回调再按实时配置覆盖冷却门槛
        int cooldownSeconds = MozzarellaConfig.get().soyokokodaImmunityCooldownSeconds;
        RoleSkill.Definition immunitySkill = RoleSkill.skill(IMMUNITY_SKILL_ID, "skill.mozzarella.soyokokoda.immunity", ctx -> {
            ServerPlayer player = ctx.player();
            ItemStack mainHand = player.getItemInHand(InteractionHand.MAIN_HAND);
            if (!mainHand.is(TMMItems.SNIPER_RIFLE)) {
                return false; // 没拿着狙击枪，不消耗冷却
            }

            int cost = MozzarellaConfig.get().soyokokodaImmunityCost;
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
            if (shop.balance <= cost) {
                // actionbar：存活玩家看不到聊天栏
                player.displayClientMessage(
                        Component.translatable("message.mozzarella.soyokokoda.immunity_too_poor", cost), true);
                return false; // 金币不够，不消耗冷却
            }

            shop.addToBalance(-cost);
            shop.sync();

            int durationTicks = Math.max(1, MozzarellaConfig.get().soyokokodaImmunityDurationSeconds) * 20;
            SoyokokodaPlayerComponent comp = SoyokokodaPlayerComponent.KEY.get(player);
            comp.immunityEndTick = player.level().getGameTime() + durationTicks;
            comp.sync();

            if (player.getCooldowns().isOnCooldown(TMMItems.SNIPER_RIFLE)) {
                player.getCooldowns().removeCooldown(TMMItems.SNIPER_RIFLE);
            }
            return true;
        })
                .cooldownSeconds(cooldownSeconds)
                .customAnnounce(SkillCooldowns.live(c -> c.soyokokodaImmunityCooldownSeconds))
                .showOnHud(true)
                .build();

        RoleSkill.register(soyokokoda, immunitySkill);
    }

    /**
     * 目标玩家是否被某个当前处于松鼠形态的诺亚诱惑着。
     *
     * <p>诺亚角色未整合进 Mozzarella，因此这里恒为 {@code false}——效果上等同于"场上没有松鼠诺亚"，
     * soyokokoda 举狙击枪时始终会施加失明/黑暗（原逻辑里唯一会被抑制这两个 debuff 的来源就是被松鼠诺亚
     * 诱惑）。</p>
     */
    public static boolean isSeducedBySquirrelNoah(ServerPlayer player) {
        return false;
    }
}
