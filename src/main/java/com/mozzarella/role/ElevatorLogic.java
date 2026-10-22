package com.mozzarella.role;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.block.ElevatorBlockEntity;
import com.mozzarella.block.ModBlocks;

import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;

/**
 * 电梯（1.13 计划第八/九节）服务端逻辑：绑定状态机 + 站内传送。
 *
 * <ul>
 *   <li><b>绑定</b>：绑定工具右键进入/加入组（{@link #onBindUse}），左键完成（{@link #completeBind}）；
 *       成员表写入每个成员的 {@link ElevatorBlockEntity}（NBT 持久化，重启不丢）。</li>
 *   <li><b>传送</b>：站在电梯间内按<b>跳跃</b> → 同组按高度排序的<b>上一层</b>；
 *       按<b>潜行</b>（按下瞬间）→ <b>下一层</b>。每玩家 5 秒冷却（各人独立）。</li>
 * </ul>
 */
public final class ElevatorLogic {

    /** 传送冷却（tick）来自配置 {@code elevatorCooldownSeconds}（Bug 修复 165，默认 1 秒）。 */
    private static long cooldownTicks() {
        return Math.max(0, com.mozzarella.config.MozzarellaConfig.get().elevatorCooldownSeconds) * 20L;
    }

    /** 玩家 UUID → 绑定模式中的组成员（含锚点）。 */
    private static final Map<UUID, List<BlockPos>> BINDING = new HashMap<>();

    /** 玩家 UUID → 上次传送的游戏刻（Bug 修复 164：只按<b>玩家</b>独立，各电梯间不再单独计时）。 */
    private static final Map<UUID, Long> LAST_TELEPORT = new HashMap<>();

    /** 玩家 UUID → 上一 tick 的潜行状态（边沿检测用）。 */
    private static final Map<UUID, Boolean> PREV_SNEAK = new HashMap<>();

    private ElevatorLogic() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(ElevatorLogic::serverTick);
        // 1.13.1.9：SRE 每局重置地图会用原始模板重建区域方块——电梯方块连同方块实体一起被换成
        // 模板里的空壳，玩家绑好的成员表随之丢失（"重置后电梯失绑"）。宿主在重置完成时触发
        // OnTrainAreaHaveReseted，我们在这里把 mod 侧持久化的组表按坐标<b>重新写回</b>方块实体。
        io.wifi.starrailexpress.event.OnTrainAreaHaveReseted.EVENT.register(ElevatorLogic::reapplyBindings);
        // 绑定模式下左键（攻击任意方块）→ 完成绑定并拦截破坏
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> {
            if (world.isClientSide || !(player instanceof ServerPlayer sp)) {
                return InteractionResult.PASS;
            }
            if (sp.getMainHandItem().is(ModBlocks.ELEVATOR_BINDING_TOOL) && isBinding(sp)) {
                completeBind(sp);
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    // ==================== 绑定 ====================

    /** 绑定工具右键电梯间：未在绑定模式 → 进入并锚定；已绑定 → 加入组（去重）。 */
    public static void onBindUse(ServerPlayer player, BlockPos pos) {
        List<BlockPos> group = BINDING.computeIfAbsent(player.getUUID(), k -> new ArrayList<>());
        ServerLevel level = player.serverLevel();
        if (group.isEmpty()) {
            group.add(pos);
            writeGroup(level, group);
            actionbar(player, "message.mozzarella.elevator.binding_start");
        } else if (!group.contains(pos)) {
            group.add(pos);
            writeGroup(level, group);
            actionbar(player, "message.mozzarella.elevator.binding_added", group.size());
        } else {
            actionbar(player, "message.mozzarella.elevator.binding_duplicate");
        }
    }

    /** 左键完成绑定：写入全部成员并退出绑定模式。 */
    public static void completeBind(ServerPlayer player) {
        List<BlockPos> group = BINDING.remove(player.getUUID());
        if (group == null || group.isEmpty()) {
            return;
        }
        writeGroup(player.serverLevel(), group);
        actionbar(player, "message.mozzarella.elevator.binding_done", group.size());
    }

    public static boolean isBinding(ServerPlayer player) {
        List<BlockPos> group = BINDING.get(player.getUUID());
        return group != null && !group.isEmpty();
    }

    /** 把当前组成员表写入组内<b>每一个</b>成员的方块实体，并同步进 mod 侧持久化表。 */
    private static void writeGroup(ServerLevel level, List<BlockPos> group) {
        for (BlockPos p : group) {
            if (level.getBlockEntity(p) instanceof ElevatorBlockEntity be) {
                be.setMembers(group);
            }
        }
        // 1.13.1.9：同一份组表也存进 SavedData——地图重置会把方块实体里的那份冲掉，
        // 模块侧这份不参与地图区域重建，重置后用来把成员表写回去。
        MinecraftServer server = level.getServer();
        if (server != null) {
            com.mozzarella.block.ElevatorBindings.get(server).record(group);
        }
    }

    /**
     * 1.13.1.9：地图重置（模板重建区域）完成后，按持久化组表把成员表写回各电梯方块实体。
     * 坐标对不上的（换了地图布局）自然找不到电梯方块，跳过即可，不会造成副作用。
     */
    public static void reapplyBindings(ServerLevel level) {
        if (level == null) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return;
        }
        int changed = 0;
        for (List<BlockPos> group : com.mozzarella.block.ElevatorBindings.get(server).groups()) {
            for (BlockPos p : group) {
                if (level.getBlockEntity(p) instanceof ElevatorBlockEntity be
                        && !be.members().equals(group)) {
                    be.setMembers(group);
                    changed++;
                }
            }
        }
        if (changed > 0) {
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "[ElevatorDBG] 已恢复电梯绑定：{} 个电梯间（地图重置/方块实体被覆盖后自动回写）", changed);
        }
    }

    /**
     * 取该电梯方块实体所属的组：方块实体里那份优先；若它是空的/不含自己（典型：地图刚重置完、
     * 或方块被其它机制换过），则回退到 mod 侧持久化表，并用它把方块实体补上（顺带自愈）。
     */
    private static List<BlockPos> membersAt(ServerLevel level, BlockPos pos, ElevatorBlockEntity be) {
        List<BlockPos> local = be.members();
        if (local.size() >= 2 && local.contains(pos)) {
            return local;
        }
        MinecraftServer server = level.getServer();
        if (server == null) {
            return local;
        }
        List<BlockPos> stored = com.mozzarella.block.ElevatorBindings.get(server).groupOf(pos);
        if (stored.size() >= 2) {
            be.setMembers(stored); // 自愈：把手里的空壳补成持久化表里的那份
            return stored;
        }
        return local;
    }

    // ==================== 传送 ====================

    /**
     * Bug 修复 132（客户端起跳包）：站在电梯间上按跳跃 → 客户端发 {@code ElevatorJumpPayload}，
     * 服务端收到后校验脚下是电梯间并传送到上一层。
     *
     * <p>为什么不沿用服务端起跳帧检测（onGround && deltaMovement.y>0）——玩家移动是客户端驱动，
     * 服务端那份 deltaMovement 反映的是"客户端报告的位置差"，跳跃那一帧经常读不到向上的速度，
     * 于是向上传送时灵时不灵（107/132 复现的根因）。跳跃意图只有客户端知道，直接发包最可靠。</p>
     */
    public static void onJumpRequest(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = player.getBlockPosBelowThatAffectsMyMovement();
        if (!level.getBlockState(pos).is(ModBlocks.ELEVATOR)) {
            return;
        }
        if (!(level.getBlockEntity(pos) instanceof ElevatorBlockEntity be)) {
            return;
        }
        List<BlockPos> members = membersAt(level, pos, be);
        if (members.size() < 2) {
            return;
        }
        long now = level.getGameTime();
        UUID uuid = player.getUUID();
        Long last = LAST_TELEPORT.get(uuid);
        if (last != null && now - last < cooldownTicks()) {
            // Bug 修复 132：冷却期间使用电梯 → 提示「电梯正在冷却」
            actionbar(player, "message.mozzarella.elevator.cooldown");
            PREV_SNEAK.put(uuid, player.isShiftKeyDown());
            return;
        }
        BlockPos target = neighbor(members, pos, true);
        if (target == null) {
            actionbar(player, "message.mozzarella.elevator.no_upper");
            PREV_SNEAK.put(uuid, player.isShiftKeyDown());
            return;
        }
        teleport(player, target);
        LAST_TELEPORT.put(uuid, now);
        PREV_SNEAK.put(uuid, player.isShiftKeyDown());
    }

    public static void serverTick(MinecraftServer server) {
        // 1.13.1.9 保险：每秒一次按持久化组表校验各电梯方块实体，被覆盖/清空的立即回写。
        // 地图重置在宿主的 OnTrainAreaHaveReseted 里已经处理过一次，这条兜住"重置发生在别处/
        // 其它机制又换过方块"的情况（组表很小，遍历成本可忽略）。
        if (server.getTickCount() % 20 == 0) {
            for (ServerLevel lvl : server.getAllLevels()) {
                reapplyBindings(lvl);
            }
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            // Bug 修复 56：判定"脚底下的方块"是电梯间（完整碰撞方块站不进去，站在上面操作）
            BlockPos pos = player.getBlockPosBelowThatAffectsMyMovement();
            if (!level.getBlockState(pos).is(ModBlocks.ELEVATOR)) {
                rememberInput(player);
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof ElevatorBlockEntity be)) {
                rememberInput(player);
                continue;
            }
            List<BlockPos> members = membersAt(level, pos, be);
            if (members.size() < 2) {
                rememberInput(player);
                continue;
            }
            long now = level.getGameTime();
            UUID uuid = player.getUUID();
            Long last = LAST_TELEPORT.get(uuid);

            // 潜行按下瞬间 → 下层（边沿检测服务端可行：潜行是持续状态键，能同步）
            boolean sneak = player.isShiftKeyDown();
            Boolean prev = PREV_SNEAK.get(uuid);
            if (prev != null && !prev && sneak) {
                if (last != null && now - last < cooldownTicks()) {
                    // Bug 修复 132：冷却期间使用电梯 → 提示「电梯正在冷却」
                    actionbar(player, "message.mozzarella.elevator.cooldown");
                } else {
                    BlockPos target = neighbor(members, pos, false);
                    if (target != null) {
                        teleport(player, target);
                        LAST_TELEPORT.put(uuid, now);
                    } else {
                        actionbar(player, "message.mozzarella.elevator.no_lower");
                    }
                }
            }
            PREV_SNEAK.put(uuid, sneak);
        }
    }

    /** 记录本 tick 的潜行输入状态（不在电梯间内时也要推进边沿状态）。 */
    private static void rememberInput(ServerPlayer player) {
        PREV_SNEAK.put(player.getUUID(), player.isShiftKeyDown());
    }

    /** 同组按 Y 排序后取当前层相邻的一层；没有则返回 null。 */
    private static BlockPos neighbor(List<BlockPos> members, BlockPos current, boolean up) {
        List<BlockPos> sorted = members.stream()
                .sorted(Comparator.comparingInt(BlockPos::getY))
                .toList();
        int idx = sorted.indexOf(current);
        if (idx < 0) {
            return null;
        }
        int target = up ? idx + 1 : idx - 1;
        if (target < 0 || target >= sorted.size()) {
            return null;
        }
        return sorted.get(target);
    }

    /**
     * 传送到目标电梯间<b>顶面</b>（Bug 修复 108）：脚底 = {@code target.getY() + 1.0}，
     * 玩家站在方块上而不是被传进方块内部卡住。若目标顶面被实体方块挡住，向上找一格空位。
     */
    private static void teleport(ServerPlayer player, BlockPos target) {
        ServerLevel level = player.serverLevel();
        double y = target.getY() + 1.0;
        // 目标顶面被堵（如电梯紧贴天花板）：往上找第一个空位
        BlockPos stand = target.above();
        int guard = 0;
        while (!level.getBlockState(stand).isAir() && !level.getBlockState(stand).canBeReplaced()
                && guard++ < 8) {
            stand = stand.above();
        }
        y = stand.getY();
        player.teleportTo(level,
                target.getX() + 0.5, y, target.getZ() + 0.5,
                player.getYRot(), player.getXRot());
        // Bug 修复 178：上行（跳）与下行（潜行）共用同一个 teleport()，传送音效参数
        // 保持完全一致；改为定点广播（旧位/新位各一次，照 SaekiMiriaSwap 等传送的先例），
        // 附近玩家也能听到，不再只有传送者自己听见。
        // Bug 修复 185：音效从末影人传送换成钟声（minecraft:block.note_block.bell，
        // SoundEvents.NOTE_BLOCK_BELL），参数维持 1.0/1.0。
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.playSound(null, target.getX() + 0.5, stand.getY(), target.getZ() + 0.5,
                SoundEvents.NOTE_BLOCK_BELL, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void actionbar(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }
}
