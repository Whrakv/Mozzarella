package com.mozzarella.modifier;

import java.awt.Color;
import java.util.HashSet;

import com.mozzarella.MozzarellaMod;
import io.wifi.starrailexpress.api.SRERole;
import net.minecraft.resources.ResourceLocation;
import org.agmas.harpymodloader.modifiers.HMLModifiers;
import org.agmas.harpymodloader.modifiers.SREModifier;

/**
 * 修饰符注册表。修饰符是独立于角色之外、可叠加在任意玩家身上的额外效果，
 * 注册后即可通过 HarpyModLoader 自带的 /forcemodifier 等指令手动指派测试。
 *
 * <p>【倒吊人 / 倒立】{@link #UPSIDE_DOWN}：玩家模型上下颠倒（第一人称手臂/视角不受影响），
 * 复用原版 Dinnerbone/Grumm 彩蛋的渲染分支实现（见 {@code UpsideDownModifierMixin}）。
 * 整合自 Whrakv's Extra Roles，效果不变。</p>
 */
public final class ModModifiers {

    public static final ResourceLocation UPSIDE_DOWN_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "upside_down");

    /** 倒立：每局最多 1 人随机获得，走引擎自带的开局随机修饰符分配。 */
    public static final SREModifier UPSIDE_DOWN = HMLModifiers.registerModifier(
            new SREModifier(
                    UPSIDE_DOWN_ID,
                    new Color(150, 90, 220).getRGB(),
                    new HashSet<SRERole>(),
                    new HashSet<SRERole>(),
                    false,
                    false))
            .setDefaultMax(1);

    public static final ResourceLocation WEI_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "wei");

    /**
     * 【卫！】：给玩家脸上戴一张表情包面具。面具随状态切换（客户端渲染，见 {@code WeiMaskFeatureRenderer}）：
     * 平常时奔跑/普通/蹲下 = 1/2/3，有人疯魔或关灯时 = 4/5/6，死亡时 = 7。每局最多 1 人随机获得。
     */
    public static final SREModifier WEI = HMLModifiers.registerModifier(
            new SREModifier(
                    WEI_ID,
                    new Color(120, 220, 200).getRGB(),
                    new HashSet<SRERole>(),
                    new HashSet<SRERole>(),
                    false,
                    false))
            .setDefaultMax(1);

    public static final ResourceLocation WORM_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "worm");

    /**
     * 【区】（游戏内显示名，描述「！？区区？！」）：带着这个修饰符的玩家一死，就在死亡处留下一只
     * 顶着他脑袋的虫子，并由他本人操控（见 {@link WormControlManager}）。
     * 他仍然是<b>死人</b>——不参与胜负、不参与结算，只是还能在场上爬两下。
     * 生物本体移植自 Koishi 的《细雨无声定格》。每局最多 1 人随机获得。
     *
     * <p>注册 id 仍是 {@code worm}：显示名走 lang，改名不必动注册表，
     * 也免得已有存档里的修饰符对不上号。</p>
     */
    public static final SREModifier WORM = HMLModifiers.registerModifier(
            new SREModifier(
                    WORM_ID,
                    new Color(150, 200, 60).getRGB(),
                    new HashSet<SRERole>(),
                    new HashSet<SRERole>(),
                    false,
                    false))
            .setDefaultMax(1);

    public static final ResourceLocation TRAIN_WINE_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "train_wine");

    /**
     * 【列车的酒】：短时间内连喝两杯酒水（任何能完成口渴任务的饮品）就上头——
     * 对周围几格放一段 bgm，自己变成果冻上下弹（见 {@link TrainWineManager} 与客户端 {@code TrainWineClient}）。
     * 每局最多 1 人随机获得。
     */
    public static final SREModifier TRAIN_WINE = HMLModifiers.registerModifier(
            new SREModifier(
                    TRAIN_WINE_ID,
                    new Color(200, 60, 90).getRGB(),
                    new HashSet<SRERole>(),
                    new HashSet<SRERole>(),
                    false,
                    false))
            .setDefaultMax(1);

    private ModModifiers() {
    }

    /** 触发本类静态初始化，确保修饰符在 mod 初始化早期完成注册。 */
    public static void init() {
    }
}
