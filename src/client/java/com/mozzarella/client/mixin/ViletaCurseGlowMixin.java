package com.mozzarella.client.mixin;

import com.mozzarella.client.ViletaClient;
import com.mozzarella.config.MozzarellaConfig;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 受厄运者的<b>深紫轮廓</b>：所有人（不论直觉开关）在 {@code viletaAuraRadius} 格内都看得见，
 * 默认还要求这段距离里<b>真的看得见</b>（隔着玻璃、水这类不挡视线的方块算看得见）；
 * 想让轮廓穿墙显示就把配置里的「深紫高亮可穿墙」打开。
 *
 * <p>做法抄宿主自家的 {@code NurseBodyGlowMixin} / {@code BackworldOutlineGlowMixin}：
 * 客户端拦 {@code Entity#isCurrentlyGlowing()} 让原版描边后处理接管，
 * 再用 {@code Entity#getTeamColor()} 指定颜色（宿主渲染时把它喂给 outline 后处理；
 * 返回 0xFFFFFF 才会退回原版白色发光描边，所以这里给 24 位的紫）。
 * 服务端<b>不再</b>打发光标记——那样等于让所有人无限远都看得见白色轮廓。</p>
 *
 * <p>两处按用户口径排除：维蕾塔本人永不高亮；观察者自己不做自我描边。</p>
 */
@Mixin(Entity.class)
public abstract class ViletaCurseGlowMixin {

    /** 职业色深紫（= {@code ViletaRole} 的职业颜色）。 */
    private static final int MOZZARELLA$CURSE_GLOW_COLOR = 0x7633CD;

    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void mozzarella$viletaCurseGlow(CallbackInfoReturnable<Boolean> cir) {
        if (shouldGlowPurple((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void mozzarella$viletaCurseGlowColor(CallbackInfoReturnable<Integer> cir) {
        if (shouldGlowPurple((Entity) (Object) this)) {
            cir.setReturnValue(MOZZARELLA$CURSE_GLOW_COLOR);
        }
    }

    private static boolean shouldGlowPurple(Entity self) {
        if (!(self instanceof Player cursed) || !self.level().isClientSide()) {
            return false;
        }
        Minecraft client = Minecraft.getInstance();
        Player viewer = client.player;
        if (viewer == null || viewer == self) {
            return false;
        }
        if (ViletaClient.isVileta(cursed)) {
            return false;
        }
        if (!ViletaClient.isCursed(self.getUUID())) {
            return false;
        }
        if (viewer.distanceTo(self) > MozzarellaConfig.get().viletaAuraRadius) {
            return false;
        }
        // 默认要真的看得见（隔着玻璃、水这类不挡视线的方块也算看得见）；配置开了才穿墙。
        return MozzarellaConfig.get().viletaCurseGlowThroughWalls || hasClearView(viewer, self);
    }

    /** 可见性结果的每刻缓存：{@code isCurrentlyGlowing} / {@code getTeamColor} 一帧里会被问好几次。 */
    private static long MOZZARELLA$cacheTick = Long.MIN_VALUE;
    private static final Map<Integer, Boolean> MOZZARELLA$VISIBLE_CACHE = new HashMap<>();

    private static boolean hasClearView(Player viewer, Entity self) {
        long tick = viewer.level().getGameTime();
        if (tick != MOZZARELLA$cacheTick) {
            MOZZARELLA$VISIBLE_CACHE.clear();
            MOZZARELLA$cacheTick = tick;
        }
        return MOZZARELLA$VISIBLE_CACHE.computeIfAbsent(self.getId(), id -> raycastClear(viewer, self));
    }

    /**
     * 从观察者眼睛到目标眼睛拉一条线，只被"会挡住视线"的方块截断。
     *
     * <p>判据是 {@code BlockState#isViewBlocking}：玻璃、水、冰这类不挡视线的方块为 false
     * （原版 {@code TransparentBlock} 干脆把它写死成 false），石头这类实心方块为 true——
     * 正是用户口径里的"透过玻璃等透明方块也是可视"。</p>
     */
    private static boolean raycastClear(Player viewer, Entity self) {
        Level level = viewer.level();
        Vec3 from = viewer.getEyePosition();
        Vec3 delta = self.getEyePosition().subtract(from);
        double dist = delta.length();
        if (dist < 0.5) {
            return true;
        }
        Vec3 dir = delta.scale(1.0 / dist);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (double step = 0.25; step < dist; step += 0.25) {
            Vec3 point = from.add(dir.scale(step));
            pos.set(point.x, point.y, point.z);
            BlockState state = level.getBlockState(pos);
            if (state.isViewBlocking(level, pos)) {
                return false;
            }
            // 宿主的隐私玻璃是 TransparentBlock 一族（isViewBlocking 恒为 false），但它有"不透明"档，
            // 那一档该挡视线——否则受厄运者躲在磨砂玻璃后面还会被轮廓透出来。
            if (state.getBlock() instanceof io.wifi.starrailexpress.content.block.PrivacyBlock
                    && state.getValue(io.wifi.starrailexpress.content.block.PrivacyBlock.OPAQUE)) {
                return false;
            }
        }
        return true;
    }
}
