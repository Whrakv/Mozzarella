package com.mozzarella.client;

import com.mozzarella.item.ModItems;

import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 【暗仪刺刀】握在手上时换一张贴图。
 *
 * <p>背包格子里要的是一把竖着的刀，看得清楚；拿到手上则要一把斜着的刀，才摆得进握持的姿势。
 * 一张贴图满足不了两边，所以干脆准备两个模型：
 * {@code mozzarella:item/shadow_bayonet}（背包，不动）与
 * {@code mozzarella:item/shadow_bayonet_held}（手持）。</p>
 *
 * <p>手持那个模型 1.9.17.0 起<b>直接继承 {@code wathe:item/template_knife}</b>——也就是宿主
 * 那把刀用的同一套 display 变换（{@code starrailexpress:item/knife} 里也只有一句
 * {@code parent: wathe:item/knife}），于是刺刀的握法与刀<b>逐像素一致</b>：反握、刃朝后。
 * 此前用的是 {@code minecraft:item/handheld}，那是原版剑的正握。
 * 跨模组引一个模型是安全的：wathe 是宿主自己的依赖，它不在场的话这局游戏连刀都没有。</p>
 *
 * <p>后者不是任何物品的默认模型，原版不会去烤它，得用 Fabric 的 {@link ModelLoadingPlugin}
 * 把它登记为额外模型，再用 {@link FabricBakedModelManager} 取回来。真正的调包在
 * {@code client.mixin.ShadowBayonetHeldModelMixin}。</p>
 */
public final class ShadowBayonetHeldModel {

    /** 手持模型的资源 id（对应 assets/mozzarella/models/item/shadow_bayonet_held.json）。 */
    public static final ResourceLocation HELD_MODEL_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "item/shadow_bayonet_held");

    private ShadowBayonetHeldModel() {
    }

    /** 客户端初始化时调一次：让额外那个手持模型也进烘焙流程。 */
    public static void register() {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(HELD_MODEL_ID));
    }

    /**
     * 该不该换模型。不该换（不是暗仪刺刀、不在手上、或模型没烤出来）则返回 null。
     *
     * <p>只拦四个「手」的显示位：背包格子、掉在地上、展示框、顶头上都继续用原来那张。</p>
     */
    public static BakedModel heldModelFor(ItemStack stack, ItemDisplayContext context) {
        if (!stack.is(ModItems.SHADOW_BAYONET) || !isInHand(context)) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        ModelManager manager = mc.getModelManager();
        if (manager == null) {
            return null;
        }
        BakedModel model = ((FabricBakedModelManager) manager).getModel(HELD_MODEL_ID);
        if (model == null || model == manager.getMissingModel()) {
            return null;
        }
        return model;
    }

    private static boolean isInHand(ItemDisplayContext context) {
        return context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND;
    }
}
