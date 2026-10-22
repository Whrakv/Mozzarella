package com.mozzarella.role;

import java.util.Comparator;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.entity.RcCarEntity;
import com.mozzarella.item.ModItems;
import com.mozzarella.rccar.RcCarControlManager;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 稀音的运行时逻辑：
 * <ul>
 *   <li><b>特质/被动 tick</b>：对局中存活的稀音，未骑乘摄影车时持续给缓慢（等级可配，0=关）；
 *       始终给宿主 MOOD_DRAIN_REDUCTION 效果减缓 san 掉落（等级可配，0=关）——
 *       宿主 mood 衰减公式里现成的倍率钩子（1 级 -30% / 2 级 -60% / 3 级 -90%）。</li>
 *   <li><b>主动【回收】</b>：收回遥控距离内最近的一辆自己的摄影车（返还物品），
 *       CD 可配即时生效（{@link SkillCooldowns#live}）；回收后对该玩家的摄影车物品加
 *       "再部署冷却"（{@code ItemCooldowns}，{@code RcCarItem.useOn} 会拒绝）。</li>
 * </ul>
 */
public final class SceneLogic {

    public static final ResourceLocation RECALL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "scene_recall");

    /** 效果刷新周期（tick）：每秒补一次、时长给 3 秒，避免闪烁也避免每 tick new 实例。 */
    private static final int EFFECT_REFRESH_INTERVAL = 20;
    private static final int EFFECT_DURATION = 60;

    private SceneLogic() {
    }

    public static void register(SRERole sceneRole) {
        RoleSkill.register(sceneRole, RoleSkill.skill(RECALL_ID, "skill.mozzarella.scene.recall", SceneLogic::onRecall)
                .cooldownSeconds(MozzarellaConfig.get().sceneRecallCooldownSeconds)
                .customAnnounce(SkillCooldowns.live(c -> c.sceneRecallCooldownSeconds))
                .showOnHud(true)
                .build());
        ServerTickEvents.END_SERVER_TICK.register(SceneLogic::onServerTick);

        // 第 169 项（用户 9/30）：**任意左键攻击**都能拆掉摄影车——但**车上的人除外**
        // （骑在车上左键不该自毁；遥控模式下左键是拍照，走不到这条路）。
        // 车自己的 hurt 已经"一击即碎"，但它只覆盖走原版伤害那条路（近战 / 投射物 / 生物）；
        // 宿主有些武器的攻击是自家逻辑、根本不碰 hurt，于是这里补一条统一入口。
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register(
                (player, level, hand, entity, hitResult) -> {
                    if (level.isClientSide() || !(entity instanceof RcCarEntity car) || car.isRemoved()) {
                        return net.minecraft.world.InteractionResult.PASS;
                    }
                    if (car.isRiddenBy(player)) {
                        return net.minecraft.world.InteractionResult.PASS;
                    }
                    car.destroyCar();
                    // SUCCESS = 这一下由我们受理（原版那条伤害与武器自己的逻辑都不再走）
                    return net.minecraft.world.InteractionResult.SUCCESS;
                });
    }

    // ==================== 特质/被动 tick ====================

    private static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % EFFECT_REFRESH_INTERVAL != 0) {
            return;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        for (ServerLevel level : server.getAllLevels()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
            if (!game.isRunning()) {
                continue;
            }
            for (ServerPlayer player : level.players()) {
                if (!isScene(game.getRole(player)) || !GameUtils.isPlayerAliveAndSurvival(player)) {
                    continue;
                }
                // 特质：未骑乘摄影车时缓慢
                if (cfg.sceneSlownessLevel > 0 && !(player.getVehicle() instanceof RcCarEntity)) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            EFFECT_DURATION, cfg.sceneSlownessLevel - 1, true, false, false));
                }
                // 被动：san 掉落减缓
                if (cfg.sceneMoodDrainReductionLevel > 0) {
                    player.addEffect(new MobEffectInstance(
                            org.agmas.noellesroles.init.ModEffects.MOOD_DRAIN_REDUCTION,
                            EFFECT_DURATION, cfg.sceneMoodDrainReductionLevel - 1, true, false, false));
                }
            }
        }
    }

    public static boolean isScene(SRERole role) {
        return role != null && role.identifier().equals(SceneRole.ID);
    }

    /** player 当前是否是稀音（对局未开始/没有角色时返回 false）。 */
    public static boolean isScenePlayer(Player player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        return isScene(SREGameWorldComponent.KEY.get(level).getRole(player));
    }

    // ==================== 主动【回收】 ====================

    private static boolean onRecall(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer caster = ctx.player();
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        double range = Math.max(8, MozzarellaConfig.get().rcCarControlRangeBlocks);
        List<? extends RcCarEntity> cars = level.getEntities(
                ModEntities.RC_CAR, car -> car.isOwner(caster)
                        && car.distanceToSqr(caster) <= range * range);
        RcCarEntity nearest = cars.stream()
                .min(Comparator.comparingDouble(car -> car.distanceToSqr(caster)))
                .orElse(null);
        if (nearest == null) {
            caster.displayClientMessage(
                    Component.translatable("message.mozzarella.scene.recall_none"), true);
            return false; // 不消耗冷却
        }

        RcCarControlManager.onCarRemoved(nearest);
        nearest.discard();
        ItemStack car = new ItemStack(ModItems.RC_CAR);
        if (!caster.getInventory().add(car)) {
            caster.drop(car, false);
        }
        // 再部署冷却：物品冷却直观可见，RcCarItem.useOn 期间拒绝放置
        int redeployTicks = Math.max(0, MozzarellaConfig.get().sceneRedeployCooldownSeconds) * 20;
        if (redeployTicks > 0) {
            caster.getCooldowns().addCooldown(ModItems.RC_CAR, redeployTicks);
        }
        caster.playNotifySound(SoundEvents.ITEM_PICKUP, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.0f);
        return true;
    }
}
