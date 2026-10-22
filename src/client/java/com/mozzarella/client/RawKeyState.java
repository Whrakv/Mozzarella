package com.mozzarella.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mozzarella.client.mixin.KeyMappingAccessor;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/**
 * Bug 194：读键的<b>物理状态</b>（GLFW 直查），绕开原版两处会撒谎的封装：
 * <ul>
 *   <li>{@code KeyMapping.isDown()} 是事件驱动的缓存字段——它只在按键/松键事件里更新，
 *       其他键的事件碰不到它，但宿主/原版的一些路径会改写它（窗口失焦 releaseAll、
 *       键位重绑 resetMapping 等），缓存与物理状态可能不同步；</li>
 *   <li>鼠标右键按住时再按第二个鼠标键，原版 {@code MouseHandler} 的内部状态会跟着第二个键走，
 *       凡是从 MouseHandler 取右键状态的地方都可能误判右键已松开。</li>
 * </ul>
 *
 * <p>遁影的右键蓄力判断全部以物理按键为准：右键物理上还按着 = 蓄力继续，任何
 * 「清除使用状态 / release」都视为外来打断，吞掉并恢复。</p>
 */
public final class RawKeyState {

    private RawKeyState() {
    }

    /** 该键位对应的物理键此刻是否真的按着（鼠标键查 GLFW 鼠标状态，键盘键查 GLFW 键盘状态）。 */
    public static boolean isDown(KeyMapping mapping) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return mapping.isDown();
        }
        InputConstants.Key key = ((KeyMappingAccessor) mapping).mozzarella$getKey();
        if (key == null || key.getValue() == InputConstants.UNKNOWN.getValue()) {
            return false;
        }
        long window = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
    }
}
