package com.mozzarella.client.mixin;

import com.mozzarella.client.PlayerIdClientCache;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 队伍样式的那道总闸（用户 2026/10/2）：<b>有 ID 记录的玩家，名字上不再套队伍样式</b>。
 *
 * <p>"我们的样式要覆盖队伍样式，而不是合在一起"——原来只在 Tab 一处挡住了，但原版凡是
 * "别人的名字"要显示的地方都会过 {@code PlayerTeam.formatNameForTeam(team, 名字)} 这一道：
 * 记分板侧边栏就是典型（我们塞进去的那份显示名还会被它再包一层队伍前缀），
 * 还有 SRE 死后进的旁观者队伍（队名前缀是 {@code [Spectator]}）之类。</p>
 *
 * <p>所以这里在<b>总闸</b>上挡：只要这段文字里出现"有 ID 记录的玩家名"，就把队伍那层丢掉、
 * 原样返回。（用包含判断是因为这一趟拿到的可能是**我们已经装饰过**的名字——
 * 前缀 + 名字 + 后缀；队伍前缀/后缀都不长，不会造成误伤。）</p>
 *
 * <p>没有 ID 记录的玩家不受影响：队伍色、队伍前后缀照旧由原版渲染。</p>
 *
 * <p>⚠️ <b>2026/10/3 崩溃教训（beta.4 全版启动即崩）</b>：目标方法与回调签名都写错了。
 * 宿主 1.21.1 里这个方法的真身是</p>
 * <pre>public static MutableComponent formatNameForTeam(net.minecraft.world.scores.Team, Component)</pre>
 * <p>——它在 {@code PlayerTeam} 里声明（所以 {@code @Mixin(PlayerTeam.class)} 是对的，
 * 写 {@code Team} 会得到 Loom 的 {@code Cannot remap formatNameForTeam} 警告），
 * 但它的<b>第一个参数类型是父类 {@code Team}（不是 {@code PlayerTeam}）</b>。
 * Mixin 对回调签名是逐字符严格比对的，写 {@code PlayerTeam} 就直接
 * {@code InvalidInjectionException: … Expected (class_270, …) but found (class_268, …)}，
 * 而且**不是"注入失效"，是 APPLY 阶段抛异常、启动即崩**（崩在 {@code EntityType.<clinit>} 那一层，
 * 看起来跟本模组毫无关系）。核验办法：`javap -p` 打开发版 Minecraft jar 里的
 * {@code net.minecraft.world.scores.PlayerTeam}，把那行签名**原样抄下来**——
 * 别只核方法名在不在（`mixin_target_audit.py` 只核存在性，核不出签名错）。</p>
 */
@Mixin(PlayerTeam.class)
public class PlayerIdTeamFormatMixin {

    @Inject(method = "formatNameForTeam", at = @At("HEAD"), cancellable = true)
    private static void mozzarella$skipTeamStyle(Team team, Component name,
            CallbackInfoReturnable<MutableComponent> cir) {
        if (team == null || name == null) {
            return;                                  // 没队伍：原版本来就直接返回名字
        }
        if (!PlayerIdClientCache.mentionsStyledPlayer(name.getString())) {
            return;                                  // 这一行不归我们管：队伍样式照旧
        }
        cir.setReturnValue(name.copy());             // 队伍色 / 队伍前后缀整段丢掉
    }
}
