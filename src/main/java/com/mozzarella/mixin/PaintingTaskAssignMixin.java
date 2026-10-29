package com.mozzarella.mixin;

import java.util.List;

import com.mozzarella.minigame.PaintingQuest;

import io.wifi.starrailexpress.cca.SREPlayerTaskComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 第 248 项（用户 10/1 最终口径）：让绘画任务<b>作为普通一员参与宿主自己的任务抽签</b>。
 *
 * <p>用户原话："绘画任务自动发放不用做成概率，让 SRE 自己接好，表现起来和其他任务一样就行。"
 * 所以本类只做两件事，都不掺任何我们自己的概率或规则：</p>
 *
 * <ol>
 *   <li><b>把 {@code Task.CUSTOM} 加进这次抽签的候选池</b>：{@code @Redirect} 掉
 *       {@code generateTaskInternal()} 里那句 {@code Task.getAvailableTasksList()}。
 *       之后权重（{@code 1 / timesGotten}）、情绪加权、职业 {@code canRefreshTask}、
 *       "手上已有就不再抽"——全是宿主自己的代码在跑。
 *       2.2.7 起绘画任务是<b>场景任务</b>：只有地图的场景任务启用名单里有 {@code PAINTING} 才会加进池子
 *       （判定在 {@link PaintingQuest#taskPoolWithPainting}）。之所以仍挂在常规任务这一轮而不是宿主的
 *       场景任务那一轮：那一轮按 {@code task.name()} 查启用名单，我们这条在宿主眼里叫 {@code CUSTOM}，
 *       放进去会被筛掉。</li>
 *   <li><b>抽中 {@code CUSTOM} 时产出我们的任务实例</b>：{@code @Inject} 到
 *       {@code createTaskInstance(Task)} 的 HEAD。宿主抽到类型后调的是这个方法（一个 switch 表达式），
 *       而 {@code CUSTOM} 在那里落到 {@code default -> null}——它<b>不用</b>枚举里的
 *       {@code setFunction} 工厂（所以"换工厂"那条路在这里根本走不通），不接住的话这次就什么都发不出来。</li>
 * </ol>
 *
 * <h3>为什么不去改 {@code Task#getAvailableTasksList()} 本身</h3>
 * <p>那份静态列表还有第二个消费者：宿主 {@code EntityInteractionBlockEntity#generateRandomTask}
 * （实体交互方块随机发任务，用 {@code task.setFunction.apply(new CompoundTag())} 造实例）。
 * 全局往列表里塞 {@code CUSTOM}，那个方块就会发给玩家一条<b>空名字</b>的自定义任务
 * （{@code CustomTask("", "")}，既不是我们的也不是任何人的）。只改抽签那一处的入参，
 * 影响面就限死在"任务刷新"上。</p>
 *
 * <p>纯服务端：{@code generateTaskInternal}/{@code createTaskInstance} 只在服务端组件 tick 里跑，
 * 这里仍按惯例把玩家取出来交给 {@link PaintingQuest#paintingTaskFor} 处理。</p>
 */
@Mixin(value = SREPlayerTaskComponent.class, remap = false)
public class PaintingTaskAssignMixin {

    /**
     * 抽签候选池：有画板的地图上多带一个 {@code Task.CUSTOM}。
     *
     * <p>被重定向的是<b>静态</b>方法调用（{@code Task.getAvailableTasksList()}），
     * 所以回调只收原调用的参数（这里没有参数），不带接收者。</p>
     */
    @Redirect(method = "generateTaskInternal", at = @At(value = "INVOKE",
            target = "Lio/wifi/starrailexpress/cca/SREPlayerTaskComponent$Task;"
                    + "getAvailableTasksList()Ljava/util/List;"),
            remap = false)
    private List<SREPlayerTaskComponent.Task> mozzarella$poolWithPainting() {
        return PaintingQuest.taskPoolWithPainting(
                SREPlayerTaskComponent.Task.getAvailableTasksList());
    }

    /**
     * 宿主抽中 {@code CUSTOM} 时换成我们那条绘画任务（否则宿主的 switch 会给 {@code null}，
     * 这一次刷新就白费了）。
     */
    @Inject(method = "createTaskInstance", at = @At("HEAD"), cancellable = true, remap = false)
    private void mozzarella$paintingInstance(SREPlayerTaskComponent.Task type,
            CallbackInfoReturnable<SREPlayerTaskComponent.TrainTask> cir) {
        if (type != SREPlayerTaskComponent.Task.CUSTOM) {
            return; // 其它任务照旧走宿主自己的 switch
        }
        SREPlayerTaskComponent self = (SREPlayerTaskComponent) (Object) this;
        cir.setReturnValue(PaintingQuest.paintingTaskFor(
                self.getPlayer() instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null));
    }
}
