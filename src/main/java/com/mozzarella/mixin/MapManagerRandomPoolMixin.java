package com.mozzarella.mixin;

import com.mozzarella.map.RandomMapPool;
import io.wifi.starrailexpress.game.MapManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 随机换图只从 {@code /mzrl:mappool} 勾选的地图里抽（见 {@link RandomMapPool}）。
 *
 * <p>只换 {@code loadRandomMap} 开头取到的候选名单；宿主后面那段 removeIf（canSelect、人数上下限、
 * 配置外的地图）照常执行，所以返回值必须是可修改的列表。</p>
 */
@Mixin(value = MapManager.class, remap = false)
public abstract class MapManagerRandomPoolMixin {

    @Redirect(method = "loadRandomMap",
            at = @At(value = "INVOKE",
                    target = "Lio/wifi/starrailexpress/game/MapManager;getAvailableMaps(Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;"))
    private static List<String> mozzarella$randomPool(ServerLevel level) {
        return new ArrayList<>(RandomMapPool.filter(level, MapManager.getAvailableMaps(level)));
    }
}
