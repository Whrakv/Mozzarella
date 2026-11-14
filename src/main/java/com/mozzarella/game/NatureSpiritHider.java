package com.mozzarella.game;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 方块躲猫猫·躲藏方（自然精灵）在本模式里的专属规则（2.8.0.3）。
 *
 * <h3>已实现</h3>
 * <ul>
 *   <li><b>自然经济</b>：每存活满 1 分钟 +{@code blockHideSeekHiderCoinsPerMinute}（默认 150）金币，
 *       用来买商店道具；只在 {@link BlockHideAndSeekMode} 这一局里发，局外不生效。</li>
 * </ul>
 *
 * <h3>待补</h3>
 * <ul>
 *   <li>变身冷却：本模式内归零（需要按模式条件拦宿主的冷却写入，属 mixin 活）；</li>
 *   <li>变身时告知玩家"你变成了什么方块"的中文名（需要拿到服务端的变身状态）；</li>
 *   <li>本模式击杀不加时。</li>
 * </ul>
 */
public final class NatureSpiritHider {

    /** 玩家 → 本局已存活刻数。 */
    private static final Map<UUID, Integer> ALIVE_TICKS = new HashMap<>();
    /** 已发过几次金币（用于只在整分钟那一刻发）。 */
    private static final Map<UUID, Integer> PAID_MINUTES = new HashMap<>();

    private NatureSpiritHider() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(NatureSpiritHider::tick);

        // 2.8.4（bug5）：命中即给包（第 2.8.0.30 版用过的可靠路径），与击杀判定那条并行。
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide() && player instanceof ServerPlayer atk && entity instanceof ServerPlayer vic
                    && com.mozzarella.role.WylderRole.isWylder(vic)) {
                SREGameWorldComponent g = SREGameWorldComponent.KEY.get(vic.level());
                if (BlockHideAndSeekMode.isActive(g) && isHider(g, atk)) {
                    awardBun(atk);
                }
            }
            return net.minecraft.world.InteractionResult.PASS;
        });

        // 2.8.0.31：奶酪包改由"击杀判定成立但被第六感挡下"那一刻发放，
        // 见 WylderRole.registerPassives 里的 AllowPlayerDeathWithKiller。
    }

    /** 给这名自然精灵发一个马苏里拉奶酪包（由第六感拦截点调用）。 */
    public static void awardBun(ServerPlayer attacker) {
        if (attacker == null) {
            return;
        }
        attacker.getInventory().add(
                new net.minecraft.world.item.ItemStack(com.mozzarella.item.ModItems.MOZZARELLA_BUN));
        BUNS.merge(attacker.getUUID(), 1, Integer::sum);
    }

    /** 玩家 → 本局获得的奶酪包数量（用于左侧/顶栏排行）。 */
    private static final java.util.Map<java.util.UUID, Integer> BUNS = new java.util.HashMap<>();
    private static net.minecraft.server.level.ServerBossEvent bunBar;

    /** 追踪者的顶栏：显示场上还剩多少自然精灵（2.8.0.24）。 */
    private static net.minecraft.server.level.ServerBossEvent hiderBar;
    private static final java.util.Set<java.util.UUID> BAR_VIEWERS = new java.util.HashSet<>();

    private static void updateBar(MinecraftServer server) {
        int alive = 0;
        java.util.List<ServerPlayer> seekers = new java.util.ArrayList<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (!BlockHideAndSeekMode.isActive(game)) {
                continue;
            }
            var role = game.getRole(player);
            if (role == null) {
                continue;
            }
            if (ModRoles.NATURE_SPIRIT_ID.equals(role.identifier())
                    && io.wifi.starrailexpress.game.GameUtils.isPlayerAliveAndSurvival(player)) {
                alive++;
            } else if (com.mozzarella.role.WylderRole.ID.equals(role.identifier())) {
                seekers.add(player);
            }
        }
        if (seekers.isEmpty()) {
            return;
        }
        if (hiderBar == null) {
            hiderBar = new net.minecraft.server.level.ServerBossEvent(
                    net.minecraft.network.chat.Component.empty(),
                    net.minecraft.world.BossEvent.BossBarColor.RED,
                    net.minecraft.world.BossEvent.BossBarOverlay.PROGRESS);
            hiderBar.setProgress(1.0F);
        }
        hiderBar.setName(net.minecraft.network.chat.Component
                .translatable("message.mozzarella.block_hide_seek.hiders_left", alive)
                .withStyle(net.minecraft.ChatFormatting.RED));
        for (ServerPlayer seeker : seekers) {
            if (BAR_VIEWERS.add(seeker.getUUID())) {
                seeker.displayClientMessage(hiderBar.getName(), true);
            }
        }
        BAR_VIEWERS.removeIf(uuid -> seekers.stream().noneMatch(p -> p.getUUID().equals(uuid)));

        // 2.8.0.32：屏幕顶端再挂一条，实时显示"当前拥有最多马苏里拉奶酪包的玩家"。
        java.util.UUID topId = null;
        int topCount = 0;
        for (var entry : BUNS.entrySet()) {
            if (entry.getValue() > topCount) {
                topCount = entry.getValue();
                topId = entry.getKey();
            }
        }
        if (bunBar == null) {
            bunBar = new net.minecraft.server.level.ServerBossEvent(
                    net.minecraft.network.chat.Component.empty(),
                    net.minecraft.world.BossEvent.BossBarColor.YELLOW,
                    net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10);
            bunBar.setProgress(1.0F);
        }
        if (topId != null && topCount > 0) {
            ServerPlayer top = server.getPlayerList().getPlayer(topId);
            if (top != null) {
                bunBar.setName(net.minecraft.network.chat.Component
                        .translatable("message.mozzarella.block_hide_seek.bun_leader",
                                top.getGameProfile().getName(), topCount)
                        .withStyle(net.minecraft.ChatFormatting.YELLOW));
            }
        } else {
            bunBar.setName(net.minecraft.network.chat.Component
                    .translatable("message.mozzarella.block_hide_seek.bun_leader_none")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (BAR_VIEWERS.contains(player.getUUID())) {
                player.displayClientMessage(bunBar.getName(), true);
            }
        }
    }

    /** 每局开局/结算清账。 */
    public static void reset() {
        ALIVE_TICKS.clear();
        PAID_MINUTES.clear();
        BUNS.clear();
        // 2.8.4（bug3）：结算时把两条顶栏从所有玩家身上摘掉，避免残留到下一局。
        if (hiderBar != null) {
            hiderBar.removeAllPlayers();
            hiderBar = null;
        }
        if (bunBar != null) {
            bunBar.removeAllPlayers();
            bunBar = null;
        }
        BAR_VIEWERS.clear();
    }

    private static void tick(MinecraftServer server) {
        if (server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (!BlockHideAndSeekMode.isActive(game)) {
                continue;
            }
            boolean hider = isHider(game, player);
            boolean seeker = com.mozzarella.role.WylderRole.isWylder(player);
            if (!hider && !seeker) {
                ALIVE_TICKS.remove(player.getUUID());
                PAID_MINUTES.remove(player.getUUID());
                continue;
            }
            if (seeker) {
                updateBar(server);
            }
            int ticks = ALIVE_TICKS.merge(player.getUUID(), 1, Integer::sum);

            // 2.8.0.24：雷劈按秒级间隔（默认 30 秒，最后一分钟 15 秒），是否发光都可配。
            // 2.8.0.26：只劈躲藏方（自然精灵），追踪者不会被劈。
            if (hider && player.level() instanceof net.minecraft.server.level.ServerLevel lvl) {
                long clock = io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY.get(lvl) == null
                        ? Long.MAX_VALUE
                        : io.wifi.starrailexpress.cca.SREGameTimeComponent.KEY.get(lvl).getTime();
                boolean finalMinute = clock <= 60 * 20;
                int interval = Math.max(5, finalMinute
                        ? MozzarellaConfig.get().blockHideSeekLightningFinalIntervalSeconds
                        : MozzarellaConfig.get().blockHideSeekLightningIntervalSeconds);
                if (ticks % (interval * 20) == 0) {
                    var bolt = net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(lvl);
                    if (bolt != null) {
                        bolt.moveTo(player.getX(), player.getY(), player.getZ());
                        bolt.setVisualOnly(true);
                        lvl.addFreshEntity(bolt);
                    }
                    boolean glow = finalMinute
                            ? MozzarellaConfig.get().blockHideSeekLightningFinalGlow
                            : MozzarellaConfig.get().blockHideSeekLightningGlow;
                    if (glow) {
                        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                                net.minecraft.world.effect.MobEffects.GLOWING, 5 * 20, 0, false, false, false));
                    }
                }
            }

            // 2.8.0.18：本模式内自然精灵的变身技能<b>没有冷却</b>——每 10 tick 清一次全部技能冷却。
            if (ticks % 10 == 0) {
                var ability = io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(player);
                if (ability != null) {
                    ability.resetAllCooldowns();
                }
            }

            int minutes = ticks / (60 * 20);
            int paid = PAID_MINUTES.getOrDefault(player.getUUID(), 0);
            if (minutes > paid) {
                int gain = hider
                        ? MozzarellaConfig.get().blockHideSeekHiderCoinsPerMinute
                        : MozzarellaConfig.get().blockHideSeekSeekerCoinsPerMinute;
                if (gain > 0) {
                    SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(player);
                    if (shop != null) {
                        shop.addToBalance(gain);
                    }
                }
                PAID_MINUTES.put(player.getUUID(), minutes);
                // 2.8.0.20：追踪者每满 1 分钟发一把「一次性手枪」（noellesroles:once_revolver）。
                if (!hider) {
                    player.getInventory().add(new net.minecraft.world.item.ItemStack(
                            org.agmas.noellesroles.init.ModItems.ONCE_REVOLVER));
                }
                player.displayClientMessage(Component
                        .translatable("message.mozzarella.block_hide_seek.minute_income", gain, minutes)
                        .withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    /** 这名玩家这局是不是躲藏方（自然精灵）。 */
    private static boolean isHider(SREGameWorldComponent game, ServerPlayer player) {
        var role = game.getRole(player);
        return role != null && ModRoles.NATURE_SPIRIT_ID.equals(role.identifier());
    }
}
