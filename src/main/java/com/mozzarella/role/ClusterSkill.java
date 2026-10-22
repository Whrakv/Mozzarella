package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * 集群主动技能【集群作战】：将所有存活集群传送至施放者自身。所有集群<b>共享冷却</b>（默认 120 秒，可配）。
 *
 * <p>共享冷却仿命运少女疯魔的做法——冷却门槛用 {@link ClusterTeam} 里的世界级时间戳表达，任一集群释放后
 * 把全体集群的技能 HUD 冷却一并设为同一时长，确保换视角/多集群时冷却一致。</p>
 */
public final class ClusterSkill {

    public static final ResourceLocation RALLY_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "cluster_rally");

    private ClusterSkill() {
    }

    public static void register(SRERole clusterRole) {
        int cd = MozzarellaConfig.get().clusterRallyCooldownSeconds;
        RoleSkill.register(clusterRole, RoleSkill.skill(RALLY_ID, "skill.mozzarella.cluster.rally", ClusterSkill::onUse)
                .cooldownSeconds(cd)          // HUD 进度条分母
                .customAnnounce(ClusterSkill::announce)
                .showOnHud(true)
                .build());
    }

    private static boolean onUse(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer caster = ctx.player();
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        if (ClusterTeam.isRallyOnCooldown(level)) {
            caster.displayClientMessage(
                    Component.translatable("message.mozzarella.cluster.rally_cooldown"), true);
            return false; // 共享冷却中，不消耗
        }

        // 把其余所有存活集群传送到施放者身上（施放者不动）
        Vec3 pos = caster.position();
        for (ServerPlayer c : ClusterTeam.livingClusters(level)) {
            if (c.getUUID().equals(caster.getUUID())) {
                continue;
            }
            c.teleportTo(level, pos.x, pos.y, pos.z, c.getYRot(), c.getXRot());
        }
        return true;
    }

    /** 释放成功后：记录共享冷却 + 把全体集群的技能 HUD 冷却设为同一时长。 */
    private static void announce(RoleSkill.AnnounceInfo.AnnounceContext ctx) {
        ServerPlayer caster = ctx.player();
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        int cd = MozzarellaConfig.get().clusterRallyCooldownSeconds;
        ClusterTeam.startRallyCooldown(level, cd);
        int ticks = cd * 20;
        for (ServerPlayer c : ClusterTeam.livingClusters(level)) {
            SREAbilityPlayerComponent.KEY.get(c).setSkillCooldown(ctx.definition().id(), ticks);
        }
    }
}
