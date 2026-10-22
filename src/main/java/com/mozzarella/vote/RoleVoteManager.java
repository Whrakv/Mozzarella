package com.mozzarella.vote;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.OpenVoteScreenPayload;
import com.mozzarella.network.SubmitVotePayload;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.agmas.harpymodloader.Harpymodloader;
import org.agmas.harpymodloader.SREDisableManager;
import org.agmas.harpymodloader.config.HarpyModLoaderConfig;

/**
 * 角色投票的服务端逻辑（会话 + 结算 + 权重写入）。见 {@code docs/投票系统.md}。
 *
 * <p>一次会话：OP 发起 → 给全体在线玩家发窗口 → 收集提交 → 全员提交 / 超时 / OP 手动结束时结算：
 * 把所有正常可刷角色权重归零到基线、被投中的角色 +固定增量（不叠加）、写回 {@link HarpyModLoaderConfig} 并保存。</p>
 */
public final class RoleVoteManager {

    private static boolean active;
    private static final Set<UUID> pending = new HashSet<>();
    private static final Map<UUID, List<String>> submissions = new HashMap<>();
    private static long deadlineTick = -1;

    private RoleVoteManager() {
    }

    /** 通用初始化：注册收发包类型、服务端接收器、超时 tick。 */
    public static void registerServer() {
        PayloadTypeRegistry.playS2C().register(OpenVoteScreenPayload.TYPE, OpenVoteScreenPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(SubmitVotePayload.TYPE, SubmitVotePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SubmitVotePayload.TYPE, (payload, context) ->
                submit(context.player(), payload.roleIds()));

        ServerTickEvents.END_SERVER_TICK.register(RoleVoteManager::tick);
    }

    public static boolean isActive() {
        return active;
    }

    // ==================== 会话 ====================

    /** OP 发起：给全体在线玩家弹窗。返回 false 表示已有进行中的会话。 */
    public static boolean start(MinecraftServer server) {
        if (active) {
            return false;
        }
        active = true;
        pending.clear();
        submissions.clear();

        OpenVoteScreenPayload payload = new OpenVoteScreenPayload(buildOptions());
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            pending.add(p.getUUID());
            ServerPlayNetworking.send(p, payload);
        }

        int timeout = MozzarellaConfig.get().voteTimeoutSeconds;
        deadlineTick = timeout > 0 ? server.getTickCount() + (long) timeout * 20L : -1;

        server.getPlayerList().broadcastSystemMessage(
                Component.translatable("message.mozzarella.vote.started").withStyle(ChatFormatting.GOLD), false);
        return true;
    }

    /** 收到一名玩家的提交。 */
    public static void submit(ServerPlayer player, List<String> roleIds) {
        if (!active) {
            return;
        }
        submissions.put(player.getUUID(), sanitize(roleIds));
        pending.remove(player.getUUID());
        player.displayClientMessage(
                Component.translatable("message.mozzarella.vote.submitted").withStyle(ChatFormatting.GREEN), false);
        if (pending.isEmpty()) {
            finalizeVote(player.getServer());
        }
    }

    /** OP 手动结束。 */
    public static void end(MinecraftServer server) {
        if (active) {
            finalizeVote(server);
        }
    }

    private static void tick(MinecraftServer server) {
        if (active && deadlineTick >= 0 && server.getTickCount() >= deadlineTick) {
            finalizeVote(server);
        }
    }

    private static void finalizeVote(MinecraftServer server) {
        active = false;
        deadlineTick = -1;

        Set<String> voted = new HashSet<>();
        for (List<String> ids : submissions.values()) {
            voted.addAll(ids);
        }
        int voters = submissions.size();
        int boosted = applyWeights(voted);

        pending.clear();
        submissions.clear();

        if (server != null) {
            server.getPlayerList().broadcastSystemMessage(
                    Component.translatable("message.mozzarella.vote.finished", voters, boosted)
                            .withStyle(ChatFormatting.GOLD), false);
        }
    }

    // ==================== 权重写入 ====================

    /** 归零重算：所有可刷角色回基线，被投中的 +增量（不叠加）。返回被提权的角色数。 */
    private static int applyWeights(Set<String> votedDistinct) {
        HarpyModLoaderConfig cfg = HarpyModLoaderConfig.instance();
        cfg.useCustomRoleWeights = true;

        float base = MozzarellaConfig.get().voteBaselineWeightPercent / 100f;
        float delta = MozzarellaConfig.get().voteWeightDeltaPercent / 100f;

        // 1) 归零：所有正常可刷角色回到基线（避免开启自定义权重后把没投的角色清成 0）
        for (SRERole role : spawnableRoles()) {
            cfg.roleWeights.put(role.identifier().toString(), base);
        }
        // 2) 被投中的角色 = 基线 + 增量（put 覆盖，天然不叠加、与票数无关）
        int boosted = 0;
        for (String id : votedDistinct) {
            if (cfg.roleWeights.containsKey(id)) {
                cfg.roleWeights.put(id, base + delta);
                boosted++;
            }
        }
        HarpyModLoaderConfig.HANDLER.save();
        return boosted;
    }

    // ==================== 权重查看 ====================

    /**
     * {@code /mzrl:vote weight}：把所有可投职业的<b>有效权重</b>打给指令执行者。
     * 有效权重按宿主 {@code ModdedWeights.getRoleWeight} 的语义计算：表里有且 &gt;0 用表值，
     * 否则按默认 1.0。金色★ = 高于投票基线（即被投票提权的职业）。
     */
    public static int printWeights(net.minecraft.commands.CommandSourceStack source) {
        HarpyModLoaderConfig cfg = HarpyModLoaderConfig.instance();
        float base = MozzarellaConfig.get().voteBaselineWeightPercent / 100f;
        source.sendSuccess(() -> Component.translatable("commands.mozzarella.vote.weight.header",
                cfg.useCustomRoleWeights
                        ? Component.translatable("commands.mozzarella.vote.weight.on")
                        : Component.translatable("commands.mozzarella.vote.weight.off"),
                String.format("%.0f%%", base * 100)).withStyle(ChatFormatting.GOLD), false);

        int boosted = 0;
        List<SRERole> roles = spawnableRoles();
        for (SRERole role : roles) {
            Float custom = cfg.roleWeights.get(role.identifier().toString());
            float weight = (custom != null && custom > 0) ? custom : 1.0f;
            boolean isBoosted = weight > base + 1e-4f;
            if (isBoosted) {
                boosted++;
            }
            Component line = Component.literal(isBoosted ? "★ " : "  ")
                    .append(role.getName().copy())
                    .append(Component.literal(" §8(" + role.identifier() + ")§r "))
                    .append(Component.literal(String.format("%.0f%%", weight * 100)))
                    .withStyle(isBoosted ? ChatFormatting.GOLD : ChatFormatting.GRAY);
            source.sendSystemMessage(line);
        }
        int boostedFinal = boosted;
        source.sendSystemMessage(Component.translatable("commands.mozzarella.vote.weight.footer",
                roles.size(), boostedFinal).withStyle(ChatFormatting.GOLD));
        return 1;
    }

    // ==================== 角色枚举 / 分类 ====================

    /**
     * 所有可投的"谋杀模式"角色，过滤条件对齐宿主职业池（LightningDraftState / RoleAssignmentPool）：
     * 排除基础职业（{@code VANNILA_ROLES}：杀手/警/平民/发现平民/亡命徒，单独发放不进随机池）、
     * 特殊模式职业（{@code isOtherModeRole()}：躲猫猫寻找者/自选占位/超级亡命徒/土块等）、
     * 抢修模式职业（{@code RepairRole}）、服务器禁用的（{@code SREDisableManager}，含 disabled
     * 清单与职业名册）、以及本模组只经开局覆盖出现的集群。
     *
     * <p><b>1.7.x 前的错误</b>：曾用 {@code Harpymodloader.ROLE_MAX == 0} 排除——但宿主
     * {@code InitModRolesMax} 把里昂/愚者这类"按概率+人数出现"的特殊警、以及东方职业（如比那名居天子）
     * 的基线 max 都设为 0、每局开局才按概率临时调成 1，导致这些谋杀模式职业全部从投票里消失；
     * 而躲猫猫/轮盘赌等特殊模式职业没进这张表，反而漏进了投票列表。</p>
     */
    private static List<SRERole> spawnableRoles() {
        List<SRERole> result = new ArrayList<>();
        for (SRERole role : TMMRoles.ROLES.values()) {
            if (isSpawnable(role)) {
                result.add(role);
            }
        }
        // 固定按 id 排序：TMMRoles.ROLES 是 HashMap，不排序的话每次列表顺序都被哈希打乱、没法找人
        result.sort(java.util.Comparator.comparing(r -> r.identifier().toString()));
        return result;
    }

    private static boolean isSpawnable(SRERole role) {
        if (role.identifier().toString().equals(com.mozzarella.role.ClusterRole.ID.toString())) {
            return false;
        }
        if (Harpymodloader.VANNILA_ROLES.contains(role)) {
            return false;
        }
        if (role.isOtherModeRole() || role instanceof net.exmo.sre.repair.role.RepairRole) {
            return false;
        }
        return !SREDisableManager.isRoleDisabled(role);
    }

    /** 构建四栏可投角色列表。 */
    private static List<OpenVoteScreenPayload.Entry> buildOptions() {
        List<OpenVoteScreenPayload.Entry> options = new ArrayList<>();
        for (SRERole role : spawnableRoles()) {
            VoteCategory cat = VoteCategory.classify(role);
            if (cat != null) {
                options.add(new OpenVoteScreenPayload.Entry(cat.ordinal(), role.identifier().toString()));
            }
        }
        return options;
    }

    /** 净化提交：只保留可投角色 id，按栏目去重并限制每栏数量，防伪造客户端刷权重。 */
    private static List<String> sanitize(List<String> submitted) {
        Map<VoteCategory, List<String>> byCat = new EnumMap<>(VoteCategory.class);
        for (String idStr : submitted) {
            ResourceLocation id = ResourceLocation.tryParse(idStr);
            if (id == null) {
                continue;
            }
            SRERole role = TMMRoles.ROLES.get(id);
            if (role == null || !isSpawnable(role)) {
                continue;
            }
            VoteCategory cat = VoteCategory.classify(role);
            if (cat == null) {
                continue;
            }
            List<String> bucket = byCat.computeIfAbsent(cat, k -> new ArrayList<>());
            if (!bucket.contains(idStr) && bucket.size() < cat.required) {
                bucket.add(idStr);
            }
        }
        List<String> result = new ArrayList<>();
        for (List<String> bucket : byCat.values()) {
            result.addAll(bucket);
        }
        return result;
    }
}
