package com.mozzarella.item;

import java.util.List;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mozzarella.MozzarellaMod;

import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/**
 * 本模组自己的物品数据组件。
 */
public final class ModDataComponents {

    /**
     * 【伪造食物】伪装成了哪个物品。有这个组件 = 已经塞进某人背包的赝品
     * （显示成原物品、咬一口只有嗤笑）；没有 = 商店里刚买、还没用出去的空白赝品。
     */
    public static final DataComponentType<ResourceLocation> DISGUISED_ITEM = register("disguised_item",
            DataComponentType.<ResourceLocation>builder()
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC)
                    .build());

    /**
     * 【凑so】狙击枪里已装填那几发的<b>种类</b>，按装填顺序（见 {@link SniperAmmo}）。
     *
     * <p>宿主的狙击枪只记发数不记种类，所以另挂一个组件。挂在 ItemStack 上意味着
     * 客户端也拿得到——穿墙弹要在客户端改射线，靠的就是这一点。</p>
     */
    public static final DataComponentType<List<Integer>> SNIPER_AMMO = register("sniper_ammo",
            DataComponentType.<List<Integer>>builder()
                    .persistent(Codec.INT.listOf())
                    .networkSynchronized(ByteBufCodecs.INT.apply(ByteBufCodecs.list()))
                    .build());

    /**
     * 「虚假物品」标记（宝生玛格【欺骗】）：谁的赝品 + 到哪个游戏刻消失。
     *
     * <p>赝品本体就是<b>真物品</b>（消防斧 / 望远镜 / 存折），只是挂着这一条组件——
     * 所以外观、名字、叠放规则与真货一模一样，肉眼分不出。</p>
     */
    public static final DataComponentType<FakeItem> FAKE_ITEM = register("fake_item",
            DataComponentType.<FakeItem>builder()
                    .persistent(RecordCodecBuilder.create(instance -> instance.group(
                            UUIDUtil.CODEC.fieldOf("owner").forGetter(FakeItem::owner),
                            Codec.LONG.fieldOf("expire").forGetter(FakeItem::expireTick))
                            .apply(instance, FakeItem::new)))
                    .networkSynchronized(StreamCodec.composite(
                            UUIDUtil.STREAM_CODEC, FakeItem::owner,
                            ByteBufCodecs.VAR_LONG, FakeItem::expireTick,
                            FakeItem::new))
                    .build());

    /**
     * 一件「虚假物品」的身份：主人与到期时刻（绝对游戏刻）。
     *
     * @param owner      买下它的宝生玛格
     * @param expireTick 到这个游戏刻就消失（判定用主世界 tick，全维度同一个计数）
     */
    public record FakeItem(UUID owner, long expireTick) {
    }

    private ModDataComponents() {
    }

    private static <T> DataComponentType<T> register(String name, DataComponentType<T> type) {
        return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, name), type);
    }

    /** 触发静态初始化。 */
    public static void init() {
    }
}
