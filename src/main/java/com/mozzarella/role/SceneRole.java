package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 稀音（Scene）——平民阵营摄影师，围绕【“镜头”小车】的侦察型角色。
 * 投稿：小雨；设计定稿见 {@code docs/roles/稀音.md}（八处与摄影车的交互冲突均已作者确认）。
 *
 * <ul>
 *   <li><b>特质</b>：未骑乘摄影车时缓慢（可配）+ 奔跑耐久更低（默认 5 秒，平民 10 秒）；
 *       开局自带摄影车 ×1（1.6.19.0 起遥控器改为商店购买）；</li>
 *   <li><b>被动</b>：san 掉落更缓慢（挂宿主 MOOD_DRAIN_REDUCTION 效果）；小车被破坏时收到通知
 *       （在 {@code RcCarEntity.destroyCar} 里对所有主人生效）；</li>
 *   <li><b>主动【回收】</b>：远程收回一辆自己的摄影车，CD 可配（默认 30s），回收后有再部署冷却
 *       （默认 15s，走物品冷却）。见 {@link SceneLogic}。</li>
 * </ul>
 *
 * <p>商店：摄影车（默认 100）+ 遥控器（默认 50）+ 拍立得彩色相纸（默认 25），价格可配。初始 0 金币、0 被动收入
 * （平民默认）。真心情。</p>
 */
public class SceneRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "scene");

    /** 稀音色 #CAF24E（黄绿）。 */
    public static final int COLOR = 0xCAF24E;

    /** 拍立得彩色相纸（摄影车的"胶卷"，作者确认沿用该物品而非新增）。 */
    private static final ResourceLocation COLOR_SLIDE_ID =
            ResourceLocation.fromNamespaceAndPath("exposure_polaroid", "instant_color_slide");

    public SceneRole(int maxSprintTime) {
        super(
                ID,
                COLOR,
                true,             // isInnocent = 平民阵营
                false,            // canUseKiller = 无杀手能力
                MoodType.REAL,    // 真心情（被动只是减缓衰减）
                maxSprintTime,
                false             // 不可见局内时间（平民默认）
        );
    }

    /** 开局自带：摄影车 ×1（1.6.19.0 起遥控器改为商店购买）。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(ModItems.RC_CAR.getDefaultInstance());
    }

    @Override
    public List<ShopEntry> getShopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(new ShopEntry(ModItems.RC_CAR.getDefaultInstance(), cfg.sceneCarPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(ModItems.RC_REMOTE.getDefaultInstance(), cfg.sceneRemotePrice, ShopEntry.Type.TOOL));
        Item slide = BuiltInRegistries.ITEM.get(COLOR_SLIDE_ID);
        entries.add(new ShopEntry(new ItemStack(slide, cfg.sceneFilmPerPurchase),
                cfg.sceneFilmPrice, ShopEntry.Type.TOOL));
        return entries;
    }
}
