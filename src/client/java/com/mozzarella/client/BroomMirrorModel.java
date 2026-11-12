package com.mozzarella.client;

import com.mozzarella.item.ModItems;

import net.fabricmc.fabric.api.client.model.loading.v1.FabricBakedModelManager;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * 2.5.2：【扫帚】在<b>别人眼里左右翻转</b>，在自己眼里保持素材原样。
 *
 * <p>用户口径：手持手感照原版剑/斧/镐（模型直接继承 {@code minecraft:item/handheld}），
 * 且"他人看来左右翻转、上下不翻转，本人视角仍是原朝向"。</p>
 *
 * <p>这件事<b>没法用模型自身的 display 变换实现</b>：{@code thirdperson_righthand} 这一档
 * 对"我"和"别人"是同一个变换，模型不知道这一帧在画谁的胳膊。所以照
 * {@link ShadowBayonetHeldModel} 的现成套路——额外烤两个"镜像贴图"的模型，
 * 真正在渲染<b>别人的手</b>时才换成它们（见 {@code client.mixin.BroomMirrorMixin}）。</p>
 *
 * <p>镜像只做水平方向（左右翻转、上下不动），所以是另存一张 <b>x 轴镜像</b>的贴图，
 * 而不是把模型转 180°（那样会把竖直方向也翻过去，或者看到背面）。</p>
 */
public final class BroomMirrorModel {

    /** 别人眼里看到的扫帚模型（水平镜像贴图）。 */
    public static final ResourceLocation BROOM_OTHER =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "item/broom_other");
    /** 别人眼里看到的魔法扫帚模型。 */
    public static final ResourceLocation MAGIC_BROOM_OTHER =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "item/magic_broom_other");

    private BroomMirrorModel() {
    }

    /** 客户端初始化时调一次：让这两个"只在别人视角用"的模型也进烘焙流程。 */
    public static void register() {
        ModelLoadingPlugin.register(ctx -> ctx.addModels(BROOM_OTHER, MAGIC_BROOM_OTHER));
    }

    /**
     * 这件物品在"别人视角"该用哪个模型；不是扫帚/魔法扫帚或模型还没烤出来则返回 {@code null}。
     */
    public static BakedModel mirroredFor(ItemStack stack) {
        ResourceLocation id;
        if (stack.is(ModItems.BROOM)) {
            id = BROOM_OTHER;
        } else if (stack.is(ModItems.MAGIC_BROOM)) {
            id = MAGIC_BROOM_OTHER;
        } else {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        ModelManager manager = mc.getModelManager();
        if (manager == null) {
            return null;
        }
        BakedModel model = ((FabricBakedModelManager) manager).getModel(id);
        if (model == null || model == manager.getMissingModel()) {
            return null;
        }
        return model;
    }
}
