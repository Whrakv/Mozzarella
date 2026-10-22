package com.mozzarella.client.mixin;

import com.mozzarella.client.RcCarClientControl;
import com.mozzarella.entity.RcCarEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 遥控“镜头”小车时让玩家能看见自己的本体。
 *
 * <p>原版 {@code LevelRenderer#renderLevel} 的实体循环里有一条硬规则：{@code LocalPlayer}
 * 只在「相机实体 == 自己」时才渲染（字节码 896–913：{@code entity instanceof LocalPlayer
 * && camera.getEntity() != entity → 跳过}）。遥控时相机实体是小车，本体因此凭空消失。
 * 这里用 {@code ordinal = 3} 精准替换该检查里的那一次 {@code Camera.getEntity()}
 * （renderLevel 内第 4 处调用，前三处分别是「实体==相机实体跳过」与睡觉特判，1.21.1 实测），
 * 遥控小车期间返回本地玩家让检查通过；其余场景（含旁观他人）原样返回，行为不变。</p>
 */
@Mixin(LevelRenderer.class)
public abstract class RcCarSelfRenderMixin {

    @Redirect(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getEntity()Lnet/minecraft/world/entity/Entity;",
            ordinal = 3))
    private Entity mozzarella$renderSelfWhileRemoteControlling(Camera camera) {
        Entity real = camera.getEntity();
        if (real instanceof RcCarEntity && RcCarClientControl.isRemoteControlling()) {
            var player = Minecraft.getInstance().player;
            if (player != null) {
                return player;
            }
        }
        return real;
    }
}
