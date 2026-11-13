package com.mozzarella.client;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.role.JudasRole;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.client.SREClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * 2.4.0：「噬影者」手持【暗仪刺刀】时，皮肤换成「里犹大」。
 *
 * <p>判据全部在客户端本地，<b>不需要任何网络包</b>：职业由宿主同步（{@code SREClient.gameComponent}），
 * 手持物走实体装备同步，渲染线程每次取皮肤现算即可。这也保证"别人看你"和"你自己看自己"
 * 是同一个结果——皮肤替换本质是<b>每个观察者各自</b>的渲染表现。</p>
 *
 * <p>只对噬影者本人生效（用户口径）：其它职业即便拿到刺刀（例如外卖员代购）也不换皮，
 * 与简介里"噬影者将被暗影裹身"一致。</p>
 *
 * <p>遁影期间玩家模型整体被 {@code JudasPlayerRenderMixin} 取消，所以换皮只在"没遁影时"看得见，
 * 这正是设计要的；第一人称手部走 {@code ItemInHandRenderer}，不受影响。</p>
 */
public final class JudasSkin {

    /** 里犹大的皮肤贴图（64×64，宽臂）。素材见 {@code assets/mozzarella/textures/entity/tainted_judas/lil_judas.png}。 */
    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                    "textures/entity/tainted_judas/lil_judas.png");

    private JudasSkin() {
    }

    /** 该玩家此刻该不该显示成里犹大；不该则返回 null（调用方原样放行）。 */
    public static PlayerSkin skinFor(AbstractClientPlayer player) {
        if (!MozzarellaConfig.get().judasSkinReplacementEnabled) {
            return null;
        }
        if (SREClient.gameComponent == null || !SREClient.gameComponent.isRunning()) {
            return null;
        }
        SRERole role = SREClient.gameComponent.getRole(player);
        if (role == null || !JudasRole.ID.equals(role.identifier())) {
            return null;
        }
        boolean holdsBayonet = player.getMainHandItem().is(ModItems.SHADOW_BAYONET)
                || player.getOffhandItem().is(ModItems.SHADOW_BAYONET);
        if (!holdsBayonet) {
            return null;
        }
        return new PlayerSkin(TEXTURE, null, null, null, PlayerSkin.Model.WIDE, true);
    }
}
