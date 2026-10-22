package com.mozzarella.client.mixin;

import com.mozzarella.minigame.PaintingQuest;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 第 208 项（用户 10/1）：宿主的任务 HUD 对 {@code Task.CUSTOM} 走的是
 * {@code Component.literal(present.getName())}——**不经过翻译键**，而我们能给出的
 * {@code CustomTask} 名字只有服务端那门语言的那一份文本。
 *
 * <p>所以两边各让一步：服务端存一个 ASCII 兜底名（{@link PaintingQuest#NAME_FALLBACK}），
 * 客户端在这里把这个名字换成 {@code task.mozzarella.painting} 的翻译键，
 * 于是"绘画"与其他任务一样按本机语言显示，中文文案也照旧由 lang 文件说了算。</p>
 *
 * <p>宿主这个 {@code tick} 方法里 {@code Component.literal(String)} 只被 CUSTOM 那一支用到，
 * 所以直接按"文本 == 我们的兜底名"来认，最省事也最不容易误伤。</p>
 */
@Mixin(targets = "io.wifi.starrailexpress.client.gui.HudMoodRenderer$TaskRenderer", remap = false)
public class PaintingTaskNameMixin {

    @Redirect(method = "tick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/chat/Component;literal(Ljava/lang/String;)"
                            + "Lnet/minecraft/network/chat/MutableComponent;"),
            remap = false)
    private MutableComponent mozzarella$paintingTaskName(String text) {
        if (PaintingQuest.NAME_FALLBACK.equals(text)) {
            return Component.translatable("task.mozzarella.painting");
        }
        return Component.literal(text);
    }
}
