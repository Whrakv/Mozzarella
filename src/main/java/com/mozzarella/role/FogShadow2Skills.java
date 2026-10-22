package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 雾影·改<b>唯一</b>的技能：【显形】。技能键按下去就是它，没有切换。
 *
 * <p>另外两个能力 1.11.14.0 / 1.11.16.0 起都搬走了，为的就是<b>取消技能切换</b>——
 * 三个能力挤在一个技能键上要 Shift 来回切，实战里太别扭：</p>
 * <ul>
 *   <li><b>【蔓延】→ 右键尸体</b>（{@code FogShadow2Logic.onUseBody}）。本来就得对着尸体用，
 *       走实体交互比"切到第二个技能再按"直接得多。</li>
 *   <li><b>【替形】→ 商店条目</b>（{@code FogShadow2Role.getShopEntries}，买下即触发、不发物品）。</li>
 * </ul>
 *
 * <p>技能<b>先查钱再动手</b>，钱不够就 {@code return false}——宿主的技能框架收到 false
 * 不会消耗冷却（见 {@code RoleSkill$Handler.use} 的约定）。</p>
 */
public final class FogShadow2Skills {

    private static final ResourceLocation MANIFEST_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "fog2_manifest");
    /** 选人的射线长度（格）。 */
    private static final double REACH = 5.0;

    private FogShadow2Skills() {
    }

    public static void register(SRERole role) {
        MozzarellaConfig cfg = MozzarellaConfig.get();

        RoleSkill.Definition manifest = RoleSkill.skill(MANIFEST_ID,
                "skill.mozzarella.fog2.manifest", ctx -> {
                    ServerPlayer shadow = ctx.player();
                    MozzarellaConfig live = MozzarellaConfig.get();
                    if (FogShadow2Logic.isManifesting(shadow)) {
                        return false;
                    }
                    ServerPlayer target = aimPlayer(shadow);
                    if (target == null) {
                        deny(shadow, "message.mozzarella.fog2.no_target");
                        return false;
                    }
                    if (!charge(shadow, live.fog2ManifestCost)) {
                        return false;
                    }
                    return FogShadow2Logic.beginManifest(shadow, target);
                })
                .cooldownSeconds(cfg.fog2ManifestCooldownSeconds)
                .customAnnounce(SkillCooldowns.live(c -> c.fog2ManifestCooldownSeconds))
                .showOnHud(true)
                .build();

        RoleSkill.register(role, manifest);
    }

    // ==================== 瞄准 ====================

    /** 准心前方的存活玩家。 */
    private static ServerPlayer aimPlayer(ServerPlayer shadow) {
        Entity hit = raycast(shadow, e -> e instanceof Player p
                && GameUtils.isPlayerAliveAndSurvival(p) && p != shadow);
        return hit instanceof ServerPlayer sp ? sp : null;
    }

    /**
     * 一条只找实体的射线。
     *
     * <p>刻意<b>不看方块</b>：技能是贴脸用的，隔一堵墙点到人的概率远低于"蹲在尸体边上却因为
     * 准心蹭到地面而点不着"的概率。</p>
     */
    private static Entity raycast(ServerPlayer shadow, java.util.function.Predicate<Entity> filter) {
        Vec3 eye = shadow.getEyePosition();
        Vec3 view = shadow.getViewVector(1.0f);
        Vec3 end = eye.add(view.scale(REACH));
        AABB box = shadow.getBoundingBox().expandTowards(view.scale(REACH)).inflate(1.0);
        HitResult hit = ProjectileUtil.getEntityHitResult(shadow.level(), shadow, eye, end, box, filter);
        return hit instanceof EntityHitResult ehr ? ehr.getEntity() : null;
    }

    // ==================== 钱 ====================

    private static boolean charge(ServerPlayer player, int cost) {
        if (cost <= 0) {
            return true;
        }
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
        if (shop == null || shop.balance < cost) {
            player.displayClientMessage(Component.translatable("message.mozzarella.fog2.too_poor", cost)
                    .withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        shop.addToBalance(-cost);
        shop.sync();
        return true;
    }

    private static void deny(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }
}
