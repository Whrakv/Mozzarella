package com.mozzarella.client.mixin;

import com.mozzarella.client.RcCarClientControl;
import com.mozzarella.client.WormClientControl;

import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 遥控“镜头”小车期间冻结本体的移动输入（W/S/A/D/跳跃/潜行全部清零），
 * 让按键只驱动车、本体原地站桩——参考宿主操纵者的 ManipulatorControllerInputMixin 思路。
 * Shift 的"退出遥控"判定在 {@link RcCarClientControl} 里直接读 keyShift 按键状态，不受这里清零影响。
 */
@Mixin(KeyboardInput.class)
public abstract class RcCarInputMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void mozzarella$freezeWhileRemoteControlling(boolean sneaking, float sneakSpeed, CallbackInfo ci) {
        // 操控【蛆】时同样要冻结：操控者是旁观者，不冻的话按键会同时驱动蛆和自己那具飞着的身体。
        if (!RcCarClientControl.isRemoteControlling() && !WormClientControl.isControlling()) {
            return;
        }
        Input self = (Input) (Object) this;
        self.up = false;
        self.down = false;
        self.left = false;
        self.right = false;
        self.jumping = false;
        self.shiftKeyDown = false;
        self.forwardImpulse = 0.0f;
        self.leftImpulse = 0.0f;
    }
}
