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
 * 维蕾塔能看见<b>床上（蝎子）的下毒痕迹</b>——与马桶那一档逐字同款，只是判据换成 {@code hasScorpion()}。
 *
 * <p>宿主原实现：{@code TrimmedBedBlockEntity#clientTick} 开头 {@code if (!SREClient.isKiller()) return;}，
 * 只有杀手看得见粒子。这里在 HEAD 给维蕾塔补撒 {@code TMMParticles.POISON}（同款同位置），
 * <b>不 cancel</b>：原版判据随后会因"她不是杀手"而 return，不重复撒、也不影响杀手。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.content.block_entity.TrimmedBedBlockEntity", remap = false)
public abstract class ViletaBedPoisonMixin {

    @Inject(method = "clientTick", at = @At("HEAD"), require = 0)
    private static void mozzarella$viletaSeesBedPoison(Level world, BlockPos pos, BlockState state,
            BlockEntity entity, CallbackInfo ci) {
        if (world == null || !world.isClientSide || entity == null) {
            return;
        }
        if (!hasScorpion(entity) || !ViletaClient.localPlayerIsVileta()) {
            return;
        }
        if (world.getRandom().nextIntBetweenInclusive(0, 20) < 17) {
            return;
        }
        world.addParticle(TMMParticles.POISON,
                pos.getX() + 0.5f, pos.getY() + 0.5f, pos.getZ() + 0.5f, 0f, 0.05f, 0f);
    }

    /** 反射读 {@code hasScorpion()}：宿主改名时不至于把编译期依赖绑死。 */
    private static boolean hasScorpion(BlockEntity entity) {
        try {
            Object value = entity.getClass().getMethod("hasScorpion").invoke(entity);
            return value instanceof Boolean poisoned && poisoned;
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
}
