package com.mozzarella.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 读 {@code KeyMapping.key}（当前绑定的键）——原版没有公开 getter，遁影守卫要用它去查
 * GLFW 的<b>物理按键状态</b>（见 {@code RawKeyState}），绕开 {@code KeyMapping.isDown()}
 * 的缓存字段（Bug 194：鼠标右键按住时再按另一个鼠标键，缓存的右键状态会被搞丢/失真）。
 */
@Mixin(net.minecraft.client.KeyMapping.class)
public interface KeyMappingAccessor {

    @Accessor("key")
    InputConstants.Key mozzarella$getKey();
}
