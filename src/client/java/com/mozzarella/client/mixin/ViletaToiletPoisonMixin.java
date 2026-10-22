package com.mozzarella.client.mixin;

import com.mozzarella.client.ViletaClient;

import io.wifi.starrailexpress.index.TMMParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 维蕾塔能看见<b>马桶上的下毒痕迹</b>。
 *
 * <p>宿主原实现：{@code ToiletBlockEntity#clientTick} 开头写着 {@code if (!SREClient.isKiller()) return;}，
 * 也就是"只有杀手看得见那点毒药粒子"。这里在 HEAD 处给维蕾塔补撒同一款粒子
 * （{@code TMMParticles.POISON}，与宿主同款同位置），<b>不 cancel</b>——
 * 之后原版那句判据会因为"维蕾塔不是杀手"而 return，所以不会重复撒、也不会影响杀手原有的可见性。</p>
 *
 * <p>纯客户端：判据读 {@code SREClient.gameComponent} 里已同步的职业，不发包。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.content.block_entity.ToiletBlockEntity", remap = false)
public abstract class ViletaToiletPoisonMixin {

    @Inject(method = "clientTick", at = @At("HEAD"), require = 0)
    private static void mozzarella$viletaSeesToiletPoison(Level world, BlockPos pos, BlockState state,
            BlockEntity entity, CallbackInfo ci) {
        if (world == null || !world.isClientSide || entity == null) {
            return;
        }
        if (!hasPoison(entity) || !ViletaClient.localPlayerIsVileta()) {
            return;
        }
        if (world.getRandom().nextIntBetweenInclusive(0, 20) < 17) {
            return;
        }
        world.addParticle(TMMParticles.POISON,
                pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f, 0f, 0.05f, 0f);
    }

    /** 反射读 {@code hasPoison()}——它是 public，但类型在宿主里，直接调用会把编译期依赖绑死。 */
    private static boolean hasPoison(BlockEntity entity) {
        try {
            Object value = entity.getClass().getMethod("hasPoison").invoke(entity);
            return value instanceof Boolean poisoned && poisoned;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
}
