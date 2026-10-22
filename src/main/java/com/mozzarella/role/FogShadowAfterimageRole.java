package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * 雾影残像（fog_shadow_afterimage）——【蔓延】从尸体里捞回来的人。
 *
 * <p><b>不进随机池</b>：这个职业只能由 {@link FogShadow2Role} 的【蔓延】产生，
 * 开局绝不会分配到（注册后调 {@code Harpymodloader.setRoleMaximum(ID, 0)}），
 * 也不接受任何转化。</p>
 *
 * <ul>
 *   <li>除了雾影与其它残像，<b>谁也看不见你</b>。</li>
 *   <li>雾影对某人显露本相时，<b>你也一并显形</b>——那一下你们是一起吓人的。</li>
 *   <li>你身边 {@code 5} 格内的人，理智掉得比平时快得多（与雾影的显形<b>叠加</b>）。</li>
 *   <li>你的透视只照得见<b>雾影自己</b>在哪。</li>
 *   <li>雾影死后 {@code 5} 秒内摸到他的尸体，你就能<b>接班成为新的雾影</b>
 *       （这么来的雾影用不了【蔓延】）；场上超过 {@code 5} 秒没有雾影，你也跟着散了。</li>
 *   <li>跳车摔不死你，只会把你送回出生房间。</li>
 * </ul>
 *
 * <p>全部行为在 {@link FogShadow2Logic}。</p>
 */
public class FogShadowAfterimageRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
            "fog_shadow_afterimage");

    /** 与雾影同色。 */
    public static final int COLOR = 0x070707;

    public FogShadowAfterimageRole() {
        super(
                ID,
                COLOR,
                false,
                false,
                MoodType.FAKE,
                Integer.MAX_VALUE,
                true
        );
        setNeutrals(true);
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        // 残像不该被杀手透视照出来。但**雾影自己要能看见自己的残像**——
        // 第 166 项（用户 9/30 实测）：原来的 NONE/NONE 把雾影也一起挡了，开直觉照不出轮廓。
        // 现在照 {@link FogShadow2Role} 的同款写法分流：只有"观察者是雾影"这一格放行，
        // 颜色用残像专属的深灰（第 167 项那个配置项）。
        setBeSeenInstinctType(InstinctType.NONE,
                InstinctType.customWithFunction((self, target, selfRole, targetRole) -> {
                    if (selfRole != null && FogShadow2Role.isFogShadow2(selfRole)) {
                        return InstinctType.custom(
                                0xFF000000 | (MozzarellaConfig.get().fog2AfterimageInstinctColor & 0xFFFFFF));
                    }
                    return InstinctType.NONE;
                }));
        // 「你拥有残像透视，能够看到雾影的位置」：只照雾影一个人，别人一律不画。
        setCanUseInstinctAndNightVision(true);
        setToggledOnInstinctType(InstinctType.customWithFunction((self, target, selfRole, targetRole) -> {
            if (targetRole != null && FogShadow2Role.ID.equals(targetRole.identifier())) {
                return InstinctType.custom(0xFF000000 | (MozzarellaConfig.get().fog2InstinctColor & 0xFFFFFF));
            }
            return InstinctType.NONE;
        }));
        // 只能由【蔓延】产生：不进随机池，也不被别的机制变出来。
        setCanBeRandomedByOtherRoles(false);
        setOccupiedRoleCount(0);
        // Bug 修复 124：不进随机池。1.14.0.0-alpha.5 起 0 只是**默认值**（不再豁免 config json）——
        // 用 setDefaultMax(0) 同时写默认值与 spawnInfo；改成 >0 会让残像被随机抽中，
        // 所以除非明确知道后果，别在 /tmm:config spawn_info 里调它（家族侍卫 JANITOR 同款做法）。
        setDefaultMax(0);
    }

    /** 残像没有商店。 */
    @Override
    public List<ShopEntry> getShopEntries() {
        return List.of();
    }

    // ==================== 便捷判定 ====================

    public static boolean isAfterimage(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isAfterimage(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isAfterimage(game.getRole(player));
    }
}
