package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;

/**
 * 雾影的唯一主动技能【显形】。
 *
 * <p>投稿原文没给冷却——节奏完全由"只能在刚完成任务后的窗口里发动"限制，所以默认冷却是 0。
 * 但按本模组的惯例仍然做成可配（{@code fogShadowSkillCooldownSeconds}），
 * 万一实测觉得显形太频繁可以直接加上去。</p>
 *
 * <p>{@link FogShadowLogic#tryManifest} 在不满足条件时返回 {@code false}，
 * {@link RoleSkill.Handler} 据此跳过冷却——没打出去就不该罚冷却。</p>
 */
public final class FogShadowSkill {

    public static final ResourceLocation MANIFEST_ID = ResourceLocation.fromNamespaceAndPath(
            MozzarellaMod.MOD_ID, "fog_shadow_manifest");

    private FogShadowSkill() {
    }

    public static void register(SRERole role) {
        int cd = MozzarellaConfig.get().fogShadowSkillCooldownSeconds;
        RoleSkill.register(role,
                RoleSkill.skill(MANIFEST_ID, "skill.mozzarella.fog_shadow.manifest",
                        ctx -> FogShadowLogic.tryManifest(ctx.player()))
                        .cooldownSeconds(cd)
                        .customAnnounce(SkillCooldowns.live(c -> c.fogShadowSkillCooldownSeconds))
                        .showOnHud(true)
                        .build());
    }
}
