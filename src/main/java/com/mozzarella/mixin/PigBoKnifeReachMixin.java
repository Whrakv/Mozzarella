package com.mozzarella.mixin;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import io.wifi.starrailexpress.content.item.KnifeItem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** 宿主刀的客户端选目标范围只对大地之鞭换成配置值。 */
@Mixin(value = KnifeItem.class, remap = false)
public class PigBoKnifeReachMixin {
    // ⚠️ 这个常量在宿主里 double / float 来回改过两次，换宿主时必须重新 javap 核对：
    //   4.4.5：`ldc2_w double 4.0d` → `4f`（float）；4.5.0：又改回 `ldc2_w double 4.0d`（见下）。
    // @ModifyConstant 按"常量类型 + 值"匹配，类型不对就**静默失效**（这里没写 require，
    // defaultRequire = 0），表现为"大地之鞭右键范围配置悄悄不再起作用"。
    // 现状（4.5.0）：宿主是 double ⇒ 用 doubleValue，回调收发 double。
    @ModifyConstant(method = "getKnifeTarget", constant = @Constant(doubleValue = 4.0), remap = false)
    private static double mozzarella$rightReach(double original, Player user) {
        return user.getMainHandItem().is(ModItems.EARTH_WHIP)
                ? Math.max(1, MozzarellaConfig.get().pigBoWhipRightRange) : original;
    }
}
