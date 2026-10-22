package com.mozzarella.client.mixin;

import com.mozzarella.MozzarellaMod;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 用<b>数字键</b>切快捷栏时，槽位当场生效——修「秒切狙击枪打不出来」。
 * （用户 2026/10/3 报：秒狙有点难打出来，用别的物品秒切都很顺手。）
 *
 * <h3>为什么会这样（1.21.1 实测字节码）</h3>
 * <ul>
 *   <li><b>滚轮</b>换栏是在 {@code MouseHandler#onScroll} 那个 GLFW 回调里<b>直接改</b>
 *       {@code Inventory#swapPaint}（{@code method_7373}）——当场生效。</li>
 *   <li><b>数字键</b>换栏只是 {@code KeyboardHandler#keyPress} 末尾那句
 *       {@code KeyMapping.click(key)}（{@code method_1420}）把 {@code clickCount} +1；
 *       真正写 {@code Inventory#selected} 的是 {@code Minecraft#tick()} 里的
 *       {@code handleKeybinds()}（{@code class_310.method_1508}，由 {@code method_1574} 调用）。
 *       所以从按键到槽位真的换过去，最长要等<b>一整刻（50 ms）</b>。</li>
 *   <li>而 {@code Minecraft#runTick} 的次序是"先 tick、后 {@code Window#updateDisplay}
 *       → {@code RenderSystem.flipFrame} 轮询 GLFW 事件"，也就是说 GLFW 回调总是在
 *       <b>本帧 tick 之后、下一帧 tick 之前</b>跑。</li>
 * </ul>
 *
 * <p>于是：数字键刚按下就点左键，那次鼠标回调里 {@code getMainHandItem()} 还是<b>上一样东西</b>。
 * 原版自己的动作（左键攻击、右键使用）都是在 tick 里读 {@code keyAttack}/{@code keyUse} 的，
 * 那时 {@code handleKeybinds} 已经把槽位换好了，所以<b>别的物品秒切毫无问题</b>；
 * 唯独狙击枪的开火被宿主写在 {@code MouseHandler#onPress} 的 HEAD 上（{@code class_312.method_1601}，
 * 原始 GLFW 回调），它第一句就是</p>
 * <pre>{@code
 * if (!mainHandStack.is(TMMItems.SNIPER_RIFLE)) return;   // 静默丢弃，连声音都没有
 * }</pre>
 * <p>枪没响、弹没扣、也没有任何提示——玩家只会觉得"这一枪没打出来"。
 * （反方向也一样：想切走却先点了左键，会凭空打出一发狙击枪。）</p>
 *
 * <h3>为什么挂在 {@code KeyboardHandler#keyPress} 而不是 {@code KeyMapping#click}</h3>
 * <p>第一版挂的是 {@code KeyMapping.click} 的返回处（顺手把那次点击 {@code consumeClick()} 掉）。
 * 用户客户端上那一版**一次都没生效**：整局日志里那条一次性证明行（见下）从未出现。
 * 原因就是"挂在太下游了"——整合包里 {@code multi-key-bindings} 同时改了
 * {@code KeyMapping} 的 {@code click}/{@code consumeClick}/{@code matches}，
 * {@code Sus_InstantSwap} 甚至在 {@code KeyboardHandler#keyPress} 的 HEAD 上
 * {@code ci.cancel()}（"按住背包键换栏"那条功能）。挂在它们的下游，随时会被绕过或掐断。</p>
 * <p>现在改成挂在<b>最上游的键盘回调</b>上：{@code KeyboardHandler#keyPress} 的 HEAD
 * （{@code priority = 1500}，尽量排在别的模组那些 HEAD 之前）。它只做一件事——把这次按下的
 * 数字键对应的槽位<b>立刻</b>写进 {@code Inventory#selected}；<b>不消费、不 cancel</b>，
 * 原版该做的（{@code KeyMapping.click}、下一刻 {@code handleKeybinds} 再写一遍同一个值）
 * 一切照旧，所以不会和任何模组抢东西。用 {@code KeyMapping#matches(key, scancode)} 比对，
 * 于是 {@code multi-key-bindings} 给快捷栏加的<b>额外键位</b>也照样认。</p>
 *
 * <p>少数例外不碰：开着界面（{@code screen != null}，此时数字键归界面）、旁观者（原版走旁观者菜单）、
 * 以及<b>正按着背包键</b>的时候（{@code Sus_InstantSwap} 的"按住背包键把背包里的东西换到该快捷栏格"
 * 就是靠数字键选格子，那种场合不该动手上拿哪一格）。</p>
 */
@Mixin(value = KeyboardHandler.class, priority = 1500)
public class InstantHotbarSelectMixin {

    /** 一次性日志：确认这个钩子真的挂上了（挂钩没跑到时是静默的，见 AGENTS）。 */
    @Unique
    private static boolean mozzarella$hotbarSelectLogged;

    @Inject(method = "keyPress(JIIII)V", at = @At("HEAD"))
    private void mozzarella$selectHotbarSlotAtOnce(long window, int key, int scancode, int action,
            int modifiers, CallbackInfo ci) {
        if (action != GLFW.GLFW_PRESS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.screen != null) {
            return;
        }
        if (mc.player.isSpectator()) {
            return;
        }
        // 按着背包键（默认 E）时是"换物品到快捷栏"那类功能的场合，别动手上拿哪一格
        if (mc.options.keyInventory.isDown()) {
            return;
        }
        KeyMapping[] slots = mc.options.keyHotbarSlots;
        for (int i = 0; i < slots.length; i++) {
            KeyMapping mapping = slots[i];
            if (mapping == null || !mapping.matches(key, scancode)) {
                continue;
            }
            int previous = mc.player.getInventory().selected;
            if (previous == i) {
                return; // 已经在这一格，什么都不用做
            }
            mc.player.getInventory().selected = i;
            if (!mozzarella$hotbarSelectLogged) {
                mozzarella$hotbarSelectLogged = true;
                MozzarellaMod.LOGGER.info("[Hotbar] 数字键切栏改为当场生效（快速切枪不再晚一刻）");
            }
            // 诊断开着时把"哪一刻按了哪个槽"也记下来：和 CLICK 行的 t= 一比，就知道这一枪是
            // 点早了还是按错了槽（见 client/SniperDiag）。关着时一行都不写。
            if (com.mozzarella.client.SniperDiag.enabled()) {
                MozzarellaMod.LOGGER.info("[SniperDiag] KEY slot={} t={} (was {})", i + 1,
                        mc.player.level() == null ? -1L : mc.player.level().getGameTime(), previous + 1);
            }
            return;
        }
    }
}
