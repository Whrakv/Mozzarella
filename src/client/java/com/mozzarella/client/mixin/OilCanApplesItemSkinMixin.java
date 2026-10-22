package com.mozzarella.client.mixin;

import com.mozzarella.client.OilCanApplesClient;

import java.util.List;

import net.minecraft.client.renderer.ItemModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 富士犯在场时，把"苹果/古典鸡尾酒"与"汽油桶/打火机"这两对物品的材质<b>互相替换</b>
 * （1.14.0.0-alpha.22 第 69 项；用户口径：<b>两边都换</b>）。
 *
 * <table>
 *   <tr><th>物品本体</th><th>画出来的模型</th></tr>
 *   <tr><td>汽油桶 {@code stupid_express:jerry_can}（富士犯手里那件）</td><td>原版苹果</td></tr>
 *   <tr><td>打火机 {@code stupid_express:lighter}（富士犯手里那件）</td><td>古典鸡尾酒</td></tr>
 *   <tr><td>苹果 {@code minecraft:apple}（地图上任何人的）</td><td>汽油桶</td></tr>
 *   <tr><td>古典鸡尾酒 {@code trainmurdermystery:old_fashioned}</td><td>打火机</td></tr>
 * </table>
 *
 * <p>于是"富士犯手里的苹果／鸡尾酒"与"地图上别处的汽油桶／打火机"是同一批图；
 * 富士犯与纵火犯由宿主自己的 `opposingRoles` 互斥（见 {@code OilCanApplesLogic#linkMutualExclusion}），
 * 同一局不会出现第二个拿这两件工具的人。</p>
 *
 * <p>实现仍选在 {@code ItemModelShaper#getItemModel(ItemStack)}：它是物品模型的总入口，
 * 背包/GUI/手持/掉落物全都走这里，一次注入即可全覆盖，而且不碰物品注册与数据。
 * 判定条件：本局存在富士犯（{@link OilCanApplesClient#isPresent()}）。</p>
 *
 * <p>替换表是<b>成对</b>的（两个方向都有），所以取替身模型的那次 {@code getItemModel} 调用
 * <b>必须绕开本注入</b>，否则会 A→B→A→B 无限递归、直接 `StackOverflowError` 崩客户端
 * （alpha.22/23 的实测崩溃就是这条）。做法是一个 {@link ThreadLocal} 重入标记：
 * 解析替身模型期间置位，内层调用看到标记就放行给原版查表。</p>
 *
 * <p>只换模型、不换名字：富士犯那两件的名字由服务端在发物品时写进
 * {@code DataComponents.ITEM_NAME}（红富士／古典鸡尾酒），见 {@code OilCanApplesLogic#disguised}。</p>
 */
@Mixin(ItemModelShaper.class)
public class OilCanApplesItemSkinMixin {

    /** 正在解析替身模型（防双向替换自我递归）。 */
    @Unique
    private static final ThreadLocal<Boolean> MOZZARELLA$RESOLVING =
            ThreadLocal.withInitial(() -> Boolean.FALSE);

    @Inject(method = "getItemModel(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/client/resources/model/BakedModel;",
            at = @At("HEAD"), cancellable = true)
    private void mozzarella$swapOilCanApplesSkin(ItemStack stack, CallbackInfoReturnable<BakedModel> cir) {
        if (stack == null || stack.isEmpty() || !OilCanApplesClient.isPresent()
                || Boolean.TRUE.equals(MOZZARELLA$RESOLVING.get())) {
            return;
        }
        Item replaced = swapped(stack.getItem());
        if (replaced == null) {
            return;
        }
        ItemModelShaper self = (ItemModelShaper) (Object) this;
        MOZZARELLA$RESOLVING.set(Boolean.TRUE);
        try {
            // 内层这一次会命中本注入的 HEAD，但重入标记让它直接走原版查表
            BakedModel model = self.getItemModel(new ItemStack(replaced));
            // 用户 2026/10/3：富士犯手里那个"苹果"太小了 —— 手持时放大（倍率见配置项
            // oilCanApplesHeldAppleScale，默认 2.0；1.0 = 原版大小，等于不放大）。
            // 并且**位置、角度等变换完全照汽油桶那一份**（用户同一天的后续口径）：
            // 贴图/形状还是苹果，但"举在手里的姿势"与纵火犯举汽油桶一模一样。
            // 只在"汽油桶伪装成苹果"这个方向上这样处理（地图上真正的苹果换成汽油桶模型那一路不动）。
            if (stack.getItem() == pro.fazeclan.river.stupid_express.constants.SEItems.JERRY_CAN) {
                double scale = com.mozzarella.config.MozzarellaConfig.get().oilCanApplesHeldAppleScale;
                // 汽油桶自己的模型：只要它的 ItemTransforms（这一次调用被重入标记放行，不会绕回来）
                ItemTransforms canTransforms = self.getItemModel(
                        new ItemStack(pro.fazeclan.river.stupid_express.constants.SEItems.JERRY_CAN))
                        .getTransforms();
                model = new HandScaledModel(model, canTransforms, (float) scale);
            }
            cir.setReturnValue(model);
        } finally {
            MOZZARELLA$RESOLVING.set(Boolean.FALSE);
        }
    }

    /**
     * 只在<b>手持</b>时改变换的模型包装：贴图/形状用 {@code source}（苹果），
     * 变换用 {@code transforms}（汽油桶那一份），并把四个"手持"上下文的 {@code scale}
     * 乘上倍率；其余（GUI 图标、掉落物、展示框、头上）原样不动。
     *
     * <p>为什么不改自己的模型 JSON：这一路的模型是"借"原版苹果的（{@code getItemModel(苹果)} 查出来的），
     * 换 JSON 就得自己维护一份 {@code display} 变换、还得跟原版同步；包装一层只换变换来源与倍率，
     * 视觉上就是"按汽油桶的姿势举着一个更大的苹果"。</p>
     */
    @Unique
    private static final class HandScaledModel implements BakedModel {

        private final BakedModel delegate;
        private final ItemTransforms transforms;

        private HandScaledModel(BakedModel delegate, ItemTransforms transforms, float factor) {
            this.delegate = delegate;
            ItemTransforms src = transforms == null ? delegate.getTransforms() : transforms;
            this.transforms = new ItemTransforms(
                    scaled(src.thirdPersonLeftHand, factor),
                    scaled(src.thirdPersonRightHand, factor),
                    scaled(src.firstPersonLeftHand, factor),
                    scaled(src.firstPersonRightHand, factor),
                    src.head, src.gui, src.ground, src.fixed);
        }

        private static ItemTransform scaled(ItemTransform transform, float factor) {
            if (transform == null) {
                return null;
            }
            return new ItemTransform(transform.rotation, transform.translation,
                    new org.joml.Vector3f(transform.scale).mul(factor));
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction direction, RandomSource random) {
            return delegate.getQuads(state, direction, random);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return delegate.useAmbientOcclusion();
        }

        @Override
        public boolean isGui3d() {
            return delegate.isGui3d();
        }

        @Override
        public boolean usesBlockLight() {
            return delegate.usesBlockLight();
        }

        @Override
        public boolean isCustomRenderer() {
            return delegate.isCustomRenderer();
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return delegate.getParticleIcon();
        }

        @Override
        public ItemTransforms getTransforms() {
            return transforms;
        }

        @Override
        public ItemOverrides getOverrides() {
            return delegate.getOverrides();
        }
    }

    /** 这件物品该画成谁的模型；不在替换表里返回 null。 */
    private static Item swapped(Item item) {
        // 富士犯手里的那两件 → 苹果／古典鸡尾酒
        if (item == pro.fazeclan.river.stupid_express.constants.SEItems.JERRY_CAN) {
            return Items.APPLE;
        }
        if (item == pro.fazeclan.river.stupid_express.constants.SEItems.LIGHTER) {
            return io.wifi.starrailexpress.index.TMMItems.OLD_FASHIONED;
        }
        // 地图上的那两件 → 汽油桶／打火机（与 alpha.18~20 同一方向）
        if (item == Items.APPLE) {
            return pro.fazeclan.river.stupid_express.constants.SEItems.JERRY_CAN;
        }
        if (item == io.wifi.starrailexpress.index.TMMItems.OLD_FASHIONED) {
            return pro.fazeclan.river.stupid_express.constants.SEItems.LIGHTER;
        }
        return null;
    }
}
