package com.mozzarella.block;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import io.wifi.starrailexpress.content.block.BarrierPanelBlock;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 【禁止镶板】（第 172 项，用户 2026/9/30）：玩家一碰到就被送去<b>最近的合法位置</b>。
 *
 * <p>做法照宿主那块【击杀镶板】（{@code noellesroles:kill_block_panel}）：同样是
 * {@link BarrierPanelBlock} 的薄片、同样不可见（{@code getRenderShape} 恒为 INVISIBLE，
 * 只有手持它时显示屏障粒子），区别只在 {@code entityInside} 里做什么——
 * 那边直接处死，这边把人挪走。</p>
 *
 * <h3>"最近的合法位置"的判定</h3>
 * <ul>
 *   <li>从镶板所在格向外一圈圈找（半径 1~8 格，按距离近→远）；</li>
 *   <li>该处与它上面一格都必须没有碰撞体积（站得下人）；</li>
 *   <li>它下面一格必须有碰撞体积（站在地面上，不会掉进虚空）；</li>
 *   <li>该处本身不能是屏障 / 屏障镶板 / 击杀镶板 / 禁止镶板（否则等于没挪走）。</li>
 * </ul>
 * <p>⚠️ 口径里的"非游戏区域外"目前用"脚下有地面、不落虚空"近似——宿主的区域（areas）边界
 * 还没找到稳定的服务端读取口，等你指出用哪个组件我再补精确判定。</p>
 */
public class ForbiddenPanelBlock extends BarrierPanelBlock {

    /** 传送后给同一名玩家的防抖（刻）：避免在镶板边上反复被推。 */
    private static final int PUSH_COOLDOWN_TICKS = 10;

    /** 搜索半径（格）。 */
    private static final int SEARCH_RADIUS = 8;

    /** 玩家 → 上次被推走的时间（游戏刻）。 */
    private static final Map<UUID, Long> PUSHED_AT = new HashMap<>();

    /**
     * 第 206 项（用户 10/1）：客户端"现在要不要画方块粒子"。
     *
     * <p>"创造模式 + 手上拿着禁止镶板"这件事只有客户端知道，而 {@link #animateTick} 在<b>主源码集</b>里
     * （方块类不能引用 {@code Minecraft}），所以这里留一个由客户端在初始化时接上的钩子。
     * 画法与宿主 {@code TrainLightBlock} 一致：{@code ParticleTypes.BLOCK_MARKER} +
     * {@code addAlwaysVisibleParticle}，于是隔着墙也看得见那一片镶板在哪。</p>
     */
    private static java.util.function.BooleanSupplier markerVisible;

    /** 客户端初始化时接上（见 {@code MozzarellaClient}）。 */
    public static void setMarkerVisible(java.util.function.BooleanSupplier supplier) {
        markerVisible = supplier;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!level.isClientSide() || markerVisible == null || !markerVisible.getAsBoolean()) {
            return;
        }
        level.addAlwaysVisibleParticle(
                new net.minecraft.core.particles.BlockParticleOption(
                        net.minecraft.core.particles.ParticleTypes.BLOCK_MARKER, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
    }

    public ForbiddenPanelBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player
                && GameUtils.isPlayerAliveAndSurvival(player)) {
            long now = level.getGameTime();
            Long last = PUSHED_AT.get(player.getUUID());
            if (last == null || now - last >= PUSH_COOLDOWN_TICKS) {
                BlockPos safe = findSafeSpot(level, pos);
                if (safe != null) {
                    PUSHED_AT.put(player.getUUID(), now);
                    player.teleportTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5);
                    player.displayClientMessage(
                            Component.translatable("message.mozzarella.forbidden_panel.pushed")
                                    .withStyle(ChatFormatting.GRAY),
                            true);
                }
            }
        }
        super.entityInside(state, level, pos, entity);
    }

    /** 最近的合法落脚点；实在找不到就返回 null（这一下就不动他）。 */
    private static BlockPos findSafeSpot(Level level, BlockPos center) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -SEARCH_RADIUS; dx <= SEARCH_RADIUS; dx++) {
            for (int dz = -SEARCH_RADIUS; dz <= SEARCH_RADIUS; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    BlockPos candidate = center.offset(dx, dy, dz);
                    double dist = dx * dx + dy * dy * 4 + dz * dz;
                    if (dist >= bestDist || !isLegal(level, candidate)) {
                        continue;
                    }
                    bestDist = dist;
                    best = candidate;
                }
            }
        }
        return best;
    }

    private static boolean isLegal(Level level, BlockPos pos) {
        if (pos.getY() <= level.getMinBuildHeight() + 1) {
            return false;
        }
        BlockPos below = pos.below();
        // 脚下要有地面
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        // 站人处与头顶都要是空的
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) {
            return false;
        }
        // 不能又落在任何镶板上（含我们自己）
        return !isPanelLike(level.getBlockState(pos).getBlock())
                && !isPanelLike(level.getBlockState(below).getBlock());
    }

    private static boolean isPanelLike(net.minecraft.world.level.block.Block block) {
        if (block instanceof BarrierPanelBlock) {
            return true;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
        return id.equals("trainmurdermystery:barrier")
                || id.equals("trainmurdermystery:barrier_panel")
                || id.equals("noellesroles:kill_block")
                || id.equals("noellesroles:kill_block_panel");
    }

    /** 开局 / 结算清理防抖表（由 {@code ModBlocks} 挂钩调用）。 */
    public static void clearPushed() {
        PUSHED_AT.clear();
    }
}
