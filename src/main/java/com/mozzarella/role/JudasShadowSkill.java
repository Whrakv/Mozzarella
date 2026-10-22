package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.item.ShadowBayonetItem;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * 堕化犹大的【遁影】技能键入口（1.13 计划：<b>新增</b>触发方式，保留长按右键蓄力）。
 *
 * <p>手持暗仪刺刀时按技能键：不在遁影 → 遁入暗影；已在遁影 → 退出（收尾：冷却 + 耐久）。
 * 与右键蓄力共用同一套遁影状态机（{@link JudasShadow}）；最大持续时长到点由
 * {@code JudasShadow.serverTick} 强制收尾。冷却在<b>退出时</b>开始计入（与右键路径一致）。</p>
 */
public final class JudasShadowSkill {

    /** 技能定义 id（Bug 修复 171：把暗仪刺刀冷却同步到技能面板时也用它）。 */
    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_shadow_toggle");

    private JudasShadowSkill() {
    }

    public static void register(SRERole role) {
        RoleSkill.Definition toggle = RoleSkill.skill(SKILL_ID,
                "skill.mozzarella.judas.shadow_toggle", ctx -> {
                    ServerPlayer player = ctx.player();
                    if (player.isSpectator()) {
                        return false;
                    }
                    io.wifi.starrailexpress.cca.SREGameWorldComponent game =
                            io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(player.level());
                    io.wifi.starrailexpress.api.SRERole current = game == null ? null : game.getRole(player);
                    if (current == null || !JudasRole.ID.equals(current.identifier())) {
                        return false;
                    }
                    return ShadowBayonetItem.toggleShadow(player);
                })
                .showOnHud(true)
                .build();
        RoleSkill.register(role, toggle);
    }
}
