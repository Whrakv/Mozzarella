package com.mozzarella.mixin;

import com.mojang.brigadier.context.CommandContext;
import com.mozzarella.role.HaiqingConversionGate;

import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bug 修复 75：宿主的 {@code /changeRole} 命令在执行期间打开命运少女转化门闩。
 *
 * <p>命令本身调 {@code RoleUtils.changeRole}，会被 {@code HaiqingConversionImmuneMixin}
 * 的"目标职业 = 命运少女 → 改判普通杀手"闸门拦下。命令是<b>管理员显式指令</b>，与
 * 秃鹫/赌徒那类随机机制转化不同，应当在窗口期内放行：{@code execute} 一进来就开闸，
 * 方法正常返回（含被 catch 后返回）时关闸。命令执行中的 changeRole 由此放行；
 * 命令之外的一切转化路径仍被原闸门挡住。</p>
 */
@Mixin(targets = "org.agmas.harpymodloader.commands.ChangeRoleCommand", remap = false)
public class ChangeRoleCommandMixin {

    @Inject(method = "execute(Lcom/mojang/brigadier/context/CommandContext;ZZZ)I",
            at = @At("HEAD"))
    private static void mozzarella$openHaiqingGate(CommandContext<CommandSourceStack> context,
            boolean record, boolean addStats, boolean clearOldItems,
            CallbackInfoReturnable<Integer> cir) {
        HaiqingConversionGate.setAllowConvertToHaiqing(true);
    }

    @Inject(method = "execute(Lcom/mojang/brigadier/context/CommandContext;ZZZ)I",
            at = @At("RETURN"))
    private static void mozzarella$closeHaiqingGate(CommandContext<CommandSourceStack> context,
            boolean record, boolean addStats, boolean clearOldItems,
            CallbackInfoReturnable<Integer> cir) {
        HaiqingConversionGate.setAllowConvertToHaiqing(false);
    }
}
