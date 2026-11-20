package com.mozzarella.role.hiro;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.ModSounds;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.role.NikaidoHiroRole;
import com.mozzarella.role.SakurabaEmaRole;
import com.mozzarella.role.WitchHiroRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameRoundEndComponent;
import io.wifi.starrailexpress.cca.SREGameTimeComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerMoodComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMEntities;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.agmas.harpymodloader.component.WorldModifierComponent;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 2.8.21：二阶堂希罗新增被动「目的明确的死亡回溯」。
 *
 * <ol>
 *   <li>当她成为场上最后一名平民（含警长口径）时，获得「超凡升天」；</li>
 *   <li>在有天花板的位置下方手持长按 5 秒 → 「死亡回溯时刻」：
 *       全员复活、回出生位（开局快照）、物品/金币/理智/修饰符/对局计时回滚、尸体清除；</li>
 *   <li>随后她变成 {@link WitchHiroRole}（无限体力、速度 II、偏执、理智锁 5%、
 *       1 层护盾、魔女透视），并获得「仪礼剑」；</li>
 *   <li>她死亡、或她亲手击杀的平民数 ≥ 开局人数的一半 → 杀阵获胜。</li>
 * </ol>
 */
public final class HiroAscension {

    private record Snap(Vec3 pos, float yaw, float pitch, List<ItemStack> inv,
            int coins, float mood, Set<SREModifier> mods, boolean alive,
            net.minecraft.world.level.GameType gameMode) {
    }

    private static final Map<UUID, Snap> SNAPS = new HashMap<>();
    private static SRERole witchRole;
    private static long snapshotAt = -1L;
    private static boolean snapshotted;
    private static boolean ropeGiven;
    private static boolean triggered;
    private static int openCount;
    private static UUID witchId;
    private static int civilianKills;

    private HiroAscension() {
    }

    public static void register(SRERole witch) {
        witchRole = witch;
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset(level.getGameTime()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, cca) -> reset(-1L));
        ServerTickEvents.END_SERVER_TICK.register(HiroAscension::tick);
        io.wifi.starrailexpress.event.OnPlayerDeathWithBody.EVENT.register(HiroAscension::onDeath);
    }

    private static void reset(long startTick) {
        SNAPS.clear();
        snapshotAt = startTick < 0 ? -1L : startTick + 200L;
        snapshotted = false;
        ropeGiven = false;
        triggered = false;
        witchId = null;
        civilianKills = 0;
        openCount = 0;
    }

    // ==================== 每 tick ====================

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || !game.isRunning()) {
            return;
        }

        // 开局快照（等房间分配完再拍）
        if (!snapshotted && snapshotAt > 0 && now >= snapshotAt) {
            snapshot(server, level, game);
        }

        // 长按引导：锁移动 + 视听效果
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.isUsingItem() || !p.getUseItem().is(ModItems.ASCENSION_ROPE)) {
                continue;
            }
            p.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, 10, 0, false, false, false));
            if (now % 5 == 0) {
                level.sendParticles(ParticleTypes.PORTAL, p.getX(), p.getY() + 1.0, p.getZ(),
                        12, 0.6, 1.0, 0.6, 0.1);
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(),
                        8, 0.4, 1.0, 0.4, 0.02);
            }
            if (now % 10 == 0) {
                float pitch = 1.2F + (p.getUseItemRemainingTicks() % 100) * 0.01F;
                level.playSound(null, p.getX(), p.getY(), p.getZ(),
                        SoundEvents.NOTE_BLOCK_HAT, SoundSource.PLAYERS, 0.8F, pitch);
            }
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 40, 0, false, false, false));
        }

        // 最后一名平民 → 发「超凡升天」
        if (!ropeGiven && !triggered) {
            ServerPlayer hiro = lastCivilianHiro(server, game);
            if (hiro != null) {
                ropeGiven = true;
                hiro.getInventory().add(ModItems.ASCENSION_ROPE.getDefaultInstance());
                MozzarellaMod.LOGGER.info("HiroAscension: rope given to {}", hiro.getGameProfile().getName());
                hiro.displayClientMessage(Component.translatable("message.mozzarella.hiro.rope_given")
                        .withStyle(ChatFormatting.DARK_PURPLE), false);
            }
        }

        // 魔女化：维持效果与理智锁
        if (witchId != null) {
            ServerPlayer witch = server.getPlayerList().getPlayer(witchId);
            if (witch != null && GameUtils.isPlayerAliveAndSurvival(witch)) {
                if (now % 40 == 0) {
                    witch.addEffect(new MobEffectInstance(ModEffects.INFINITE_STAMINA, 80, 0, false, false, false));
                    witch.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 1, false, false, false));
                }
                SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(witch);
                if (mood != null) {
                    mood.setMood(mood.getMoodMax() * 0.05F);
                }
            }
        }
    }

    private static void snapshot(MinecraftServer server, ServerLevel level, SREGameWorldComponent game) {
        snapshotted = true;
        SNAPS.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            // 2.8.27：只记录"本局有职业的参与者"——旁观者 / 中途加入的观众 / 管理员
            // 不属于本局，回溯时不该被传送、更不该被还原背包与金币。
            if (game.getRole(p) == null) {
                continue;
            }
            List<ItemStack> inv = new ArrayList<>();
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                inv.add(p.getInventory().getItem(i).copy());
            }
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(p);
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
            WorldModifierComponent mods = WorldModifierComponent.KEY.get(level);
            SNAPS.put(p.getUUID(), new Snap(p.position(), p.getYRot(), p.getXRot(), inv,
                    shop == null ? 0 : shop.balance,
                    mood == null ? 0.0F : mood.getMood(),
                    mods == null ? Set.of() : Set.copyOf(mods.getModifiers(p)),
                    GameUtils.isPlayerAliveAndSurvival(p),
                    p.gameMode.getGameModeForPlayer()));
        }
        openCount = SNAPS.size();   // 2.8.27：分母只算本局参与者
    }

    // ==================== 长按 ====================

    public static void beginChannel(ServerPlayer player) {
        if (triggered || !NikaidoHiroRole.ID.equals(roleId(player))) {
            return;
        }
        player.displayClientMessage(Component.translatable("message.mozzarella.hiro.channel_start")
                .withStyle(ChatFormatting.GRAY), true);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new com.mozzarella.network.HiroChannelFlashPayload(
                        Math.max(1, MozzarellaConfig.get().hiroAscensionChannelSeconds) * 20));
    }

    public static void onChannelFinished(ServerPlayer player) {
        if (triggered || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (!NikaidoHiroRole.ID.equals(roleId(player))) {
            return;
        }
        if (!hasCeiling(player, level, MozzarellaConfig.get().hiroAscensionCeilingBlocks)) {
            player.displayClientMessage(Component.translatable("message.mozzarella.hiro.no_ceiling"), true);
            return;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game == null || lastCivilianHiro(player.server, game) != player) {
            player.displayClientMessage(Component.translatable("message.mozzarella.hiro.not_last"), true);
            return;
        }
        trigger(player, level, game);
    }

    /** 「不露天」：从眼睛位置向上 N 格内存在任意非空气方块（玻璃/半砖/树叶都算）。 */
    private static boolean hasCeiling(ServerPlayer player, ServerLevel level, int blocks) {
        BlockPos eye = BlockPos.containing(player.getEyePosition());
        for (int dy = 1; dy <= Math.max(1, blocks); dy++) {
            if (!level.getBlockState(eye.above(dy)).isAir()) {
                return true;
            }
        }
        return false;
    }

    // ==================== 触发 ====================

    private static void trigger(ServerPlayer hiro, ServerLevel level, SREGameWorldComponent game) {
        triggered = true;
        MozzarellaMod.LOGGER.info("HiroAscension: triggered by {}", hiro.getGameProfile().getName());
        for (ServerPlayer p : level.players()) {
            p.displayClientMessage(Component.translatable("message.mozzarella.hiro.announce")
                    .withStyle(ChatFormatting.DARK_RED), false);
        }
        level.playSound(null, hiro.getX(), hiro.getY(), hiro.getZ(),
                SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, hiro.getX(), hiro.getY(), hiro.getZ(),
                SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.5F, 0.8F);
        playMusic(level);

        // 全屏白光
        for (ServerPlayer p : level.players()) {
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p,
                    new com.mozzarella.network.HiroFlashPayload());
        }
        rewind(level, game);
        transform(hiro, level);
        // 职业播报（照赌徒变职业时的欢迎/职业播报）
        try {
            int killers = 0;
            for (ServerPlayer p : level.players()) {
                SRERole r = game.getRole(p);
                if (r != null && r.isKiller()) {
                    killers++;
                }
            }
            net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(hiro,
                    new io.wifi.starrailexpress.network.original.AnnounceWelcomePayload(
                            WitchHiroRole.ID.getPath(), killers, 0));
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("HiroAscension: announce payload failed: {}", t.toString());
        }
    }

    /** 回滚：全员复活/回位、背包/金币/理智/修饰符还原、尸体清除、计时回到 10 分钟。 */
    private static void rewind(ServerLevel level, SREGameWorldComponent game) {
        // 玩家状态：先复活（需要尸体还在），再统一清尸体
        for (Map.Entry<UUID, Snap> e : SNAPS.entrySet()) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p == null) {
                continue;
            }
            Snap s = e.getValue();
            if (!s.alive()) {
                // 2.8.25：复活后还原成"开局时的模式"（本包默认冒险模式，不能写死生存）
                p.setGameMode(s.gameMode());
                p.setHealth(p.getMaxHealth());
                p.getFoodData().setFoodLevel(20);
                p.getFoodData().setSaturation(5.0F);
                p.removeAllEffects();
                // 2.8.26：光改游戏模式不会离开"死者语音频道"——宿主把死人塞进隐藏的
                // Train Spectators 分组（TrainVoicePlugin.addPlayer），复活时必须显式 resetPlayer。
                try {
                    io.wifi.starrailexpress.compat.TrainVoicePlugin.resetPlayer(p.getUUID());
                } catch (Throwable t) {
                    MozzarellaMod.LOGGER.warn("HiroAscension: voice reset failed for {}: {}",
                            p.getGameProfile().getName(), t.toString());
                }
            }
            p.teleportTo(s.pos().x, s.pos().y, s.pos().z);
            p.setYRot(s.yaw());
            p.setXRot(s.pitch());
            p.getInventory().clearContent();
            for (int i = 0; i < s.inv().size(); i++) {
                p.getInventory().setItem(i, s.inv().get(i).copy());
            }
            SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(p);
            if (shop != null) {
                shop.setBalance(s.coins());
            }
            SREPlayerMoodComponent mood = SREPlayerMoodComponent.KEY.get(p);
            if (mood != null) {
                mood.setMood(s.mood());
            }
            WorldModifierComponent mods = WorldModifierComponent.KEY.get(level);
            if (mods != null) {
                mods.setModifiers(e.getKey(), s.mods());
            }
        }
        // 尸体（复活完成后再清）
        for (PlayerBodyEntity body : level.getEntities(TMMEntities.PLAYER_BODY,
                new AABB(-30000, -30000, -30000, 30000, 30000, 30000), e -> true)) {
            body.discard();
        }
        // 计时回到 10 分钟
        SREGameTimeComponent clock = SREGameTimeComponent.KEY.get(level);
        if (clock != null) {
            clock.setTime(600 * 20);
            clock.sync();
        }
        // 自有职业私有状态（方案 A）
        try {
            com.mozzarella.role.ema.EmaRuntime.reset();
        } catch (Throwable ignored) {
        }
        try {
            com.mozzarella.role.sherii.SheriiRuntime.reset();
        } catch (Throwable ignored) {
        }
        try {
            com.mozzarella.role.meruru.MeruruFakeDeath.reset();
        } catch (Throwable ignored) {
        }
    }

    private static void transform(ServerPlayer hiro, ServerLevel level) {
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        if (game != null && witchRole != null) {
            game.addRole(hiro, witchRole);
            MozzarellaMod.LOGGER.info("HiroAscension: witch role applied to {}", hiro.getGameProfile().getName());
        } else {
            MozzarellaMod.LOGGER.warn("HiroAscension: witch role missing (registered={})", witchRole != null);
        }
        // 2.8.24：清空背包，只留仪礼剑
        hiro.getInventory().clearContent();
        hiro.getInventory().add(ModItems.RITUAL_SWORD.getDefaultInstance());
        hiro.addEffect(new MobEffectInstance(ModEffects.INFINITE_STAMINA, 20 * 60 * 30, 0, false, false, false));
        hiro.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 20 * 60 * 30, 1, false, false, false));
        SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(hiro);
        if (armor != null) {
            armor.addArmor(1);
        }
        applyParanoid(hiro, level);
        witchId = hiro.getUUID();
        civilianKills = 0;
        hiro.displayClientMessage(Component.translatable("message.mozzarella.hiro.awakened")
                .withStyle(ChatFormatting.DARK_RED), false);
    }

    private static void applyParanoid(ServerPlayer player, ServerLevel level) {
        try {
            SREModifier paranoid = HMLModifiers.getModifier(
                    ResourceLocation.fromNamespaceAndPath("stupid_express", "paranoid"));
            WorldModifierComponent mods = WorldModifierComponent.KEY.get(level);
            if (paranoid != null && mods != null) {
                mods.addModifier(player, paranoid);
            }
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("HiroAscension: apply paranoid failed: {}", t.toString());
        }
    }

    // ==================== 胜负 ====================

    private static void onDeath(net.minecraft.world.entity.player.Player victim,
            net.minecraft.world.entity.player.Player killer, ResourceLocation reason, PlayerBodyEntity body) {
        if (!(victim instanceof ServerPlayer victimPlayer) || witchId == null) {
            return;
        }
        if (witchId.equals(victimPlayer.getUUID())) {
            killersWin(victimPlayer);
            return;
        }
        if (killer instanceof ServerPlayer k && witchId.equals(k.getUUID())) {
            SRERole vr = roleOf(victimPlayer);
            if (vr != null && (vr.isInnocent() || vr.isVigilanteTeam())) {
                civilianKills++;
                int need = Math.max(1, (openCount + 1) / 2);
                if (civilianKills >= need) {
                    killersWin(victimPlayer);
                }
            }
        }
    }

    private static void killersWin(ServerPlayer any) {
        if (!(any.level() instanceof ServerLevel level)) {
            return;
        }
        try {
            List<ServerPlayer> list = new ArrayList<>();
            if (witchId != null) {
                ServerPlayer w = level.getServer().getPlayerList().getPlayer(witchId);
                if (w != null) {
                    list.add(w);
                }
            }
            SREGameRoundEndComponent end = SREGameRoundEndComponent.KEY.get(level);
            if (end != null && !list.isEmpty()) {
                end.setRoundEndData(list, GameUtils.WinStatus.KILLERS);
                end.sync();
            }
            GameUtils.stopGame(level);
        } catch (Throwable t) {
            MozzarellaMod.LOGGER.warn("HiroAscension: killers win failed: {}", t.toString());
        }
    }

    // ==================== 工具 ====================

    private static void playMusic(ServerLevel level) {
        float vol = Math.max(0, Math.min(100, MozzarellaConfig.get().hiroAscensionMusicVolumePercent)) / 100.0F;
        if (vol <= 0.0F) {
            return;
        }
        for (ServerPlayer p : level.players()) {
            level.playSound(null, p.getX(), p.getY(), p.getZ(),
                    ModSounds.ASCENSION_THEME, SoundSource.PLAYERS, vol, 1.0F);
        }
    }

    private static ServerPlayer lastCivilianHiro(MinecraftServer server, SREGameWorldComponent game) {
        if (server == null) {
            return null;
        }
        List<ServerPlayer> civilians = new ArrayList<>();
        ServerPlayer hiro = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            SRERole r = game.getRole(p);
            if (r == null) {
                continue;
            }
            if (NikaidoHiroRole.ID.equals(r.identifier())) {
                hiro = p;
            }
            if (r.isInnocent() || r.isVigilanteTeam()) {
                civilians.add(p);
            }
        }
        return civilians.size() == 1 && civilians.get(0) == hiro ? hiro : null;
    }

    private static ResourceLocation roleId(ServerPlayer p) {
        SRERole r = roleOf(p);
        return r == null ? null : r.identifier();
    }

    private static SRERole roleOf(ServerPlayer p) {
        if (!(p.level() instanceof ServerLevel level)) {
            return null;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(level);
        return game == null ? null : game.getRole(p);
    }

    /** 供 {@code SakurabaEmaRole} 之类外部查询用。 */
    public static boolean isTriggered() {
        return triggered;
    }
}
