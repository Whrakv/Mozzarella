package com.mozzarella.client;

import com.mozzarella.game.BlockHideAndSeekMode;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.disguise.EntityDisguise;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 2.8.0.13：方块躲猫猫里，自然精灵<b>一变身就切第三人称</b>。
 *
 * <p>用户口径：变身后玩家需要能看清自己"变成了什么"，第一人称看不到自己，所以变身期间强制第三人称；
 * 变身结束后（解除变身或死亡）自动切回原来的视角。</p>
 *
 * <p>只动<b>本机玩家</b>的相机类型，不影响他人；且只在方块躲猫猫模式内、且当前角色是自然精灵时生效。</p>
 */
public final class NatureSpiritThirdPerson {

    /** 是不是我们自己切过去的（切回时才恢复，避免覆盖玩家手动选择）。 */
    private static boolean forced = false;
    /** 玩家自己原来的视角（切回时用）。 */
    private static CameraType previous = CameraType.FIRST_PERSON;

    private NatureSpiritThirdPerson() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(NatureSpiritThirdPerson::tick);
    }

    private static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) {
            return;
        }
        boolean shouldForce;
        try {
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(mc.level);
            var role = game == null ? null : game.getRole(player);
            shouldForce = BlockHideAndSeekMode.isActive(game)
                    && role != null
                    && ModRoles.NATURE_SPIRIT_ID.equals(role.identifier())
                    && EntityDisguise.isDisguised(player);
        } catch (Throwable ignored) {
            shouldForce = false;
        }

        if (shouldForce) {
            if (!forced) {
                previous = mc.options.getCameraType();
                forced = true;
            }
            if (mc.options.getCameraType() == CameraType.FIRST_PERSON) {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
        } else if (forced) {
            forced = false;
            mc.options.setCameraType(previous);
        }
    }
}
