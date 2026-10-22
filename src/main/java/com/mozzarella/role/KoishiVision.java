package com.mozzarella.role;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 古明地恋"是否被看见"的判定工具——服务端暴露标记（{@link KoishiRole#serverTick}）与客户端直觉着色
 * （{@code MozzarellaClient#koishiInstinctColor}）共用同一套口径。
 *
 * <p>此前两端各写一份实现，导致判定口径静默分叉：服务端用<b>水平距离</b>判被动无效半径、客户端却用
 * 三维距离，垂直高差大时（楼上楼下）恋恋会看到"安全"的淡绿而实际已进入可暴露范围。统一到这里后
 * 改一处即两端生效。</p>
 *
 * <p>放在 {@code com.mozzarella.role}（而非 mixin 包）——mixins.json 声明的包禁止被普通类加载引用。</p>
 */
public final class KoishiVision {

    /** 视野锥的点积阈值：{@code > 0.3} ≈ 前方 145° 锥内视为"朝向"。 */
    public static final double FACING_DOT = 0.3;

    private KoishiVision() {
    }

    /**
     * 两者的<b>水平</b>距离（只算 X/Z）是否在 {@code range} 内。被动无效半径统一按水平距离判定，
     * 用平方比较避免开方。
     */
    public static boolean withinHorizontalRange(Entity a, Entity b, double range) {
        double dx = a.getX() - b.getX();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz <= range * range;
    }

    /** {@code observer} 是否正朝向 {@code koishi}（前半球 145° 锥内）。<b>不含</b>遮挡判定。 */
    public static boolean isFacing(Entity observer, Entity koishi) {
        Vec3 toKoishi = new Vec3(
                koishi.getX() - observer.getX(),
                koishi.getEyeY() - observer.getEyeY(),
                koishi.getZ() - observer.getZ()).normalize();
        return observer.getViewVector(1.0F).dot(toKoishi) > FACING_DOT;
    }

    /** 视觉射线——透明方块（玻璃等）不阻挡视线。 */
    public static boolean hasVisualLineOfSight(Entity viewer, Entity target) {
        ClipContext ctx = new ClipContext(viewer.getEyePosition(), target.getEyePosition(),
                ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, viewer);
        return viewer.level().clip(ctx).getType() == HitResult.Type.MISS;
    }

    /**
     * {@code observer} 此刻是否"看见"了 {@code koishi}：朝向 + 无遮挡。
     *
     * <p>调用方应<b>先</b>做距离预筛再调本方法——射线检测（{@code level.clip}）开销随距离线性增长，
     * 不预筛会对全场玩家拉长射线。</p>
     */
    public static boolean canSee(Entity observer, Entity koishi) {
        return isFacing(observer, koishi) && hasVisualLineOfSight(observer, koishi);
    }
}
