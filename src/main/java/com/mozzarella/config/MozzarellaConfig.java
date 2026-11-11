package com.mozzarella.config;

import io.wifi.ConfigCompact.ConfigClassHandler;
import io.wifi.ConfigCompact.annotation.ConfigSync;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry;

/**
 * Mozzarella Cheese Mod 的图形化职业配置。
 *
 * <p>完全沿用宿主的配置做法（cloth-config 的 AutoConfig + 宿主的 {@link ConfigClassHandler} 包装，
 * 参见 {@code org.agmas.noellesroles.config.NoellesRolesConfig}）。界面由 AutoConfig 自动生成，
 * 与截图里"服务端职业生成选项"那种带标签页/搜索框/滑条的界面一致。</p>
 *
 * <p>配置文件落在 {@code config/mozzarella.json}。权重字段由服务端在
 * {@code com.mozzarella.skill.MischiefMakerSkills} 每次抽取时读取，因此单机 / 集成服修改后即时生效。</p>
 */
@Config(name = "mozzarella")
public class MozzarellaConfig implements ConfigData {
    // ==================== 食指·神谕代行者 ====================

    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 30)
    public int rienScytheChargeSeconds = 1;

    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienWrongTargetKarma = 7;

    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienWrongWeaponKarma = 7;

    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienBothWrongKarma = 10;

    /** 双蛇杖价格。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10000)
    public int rienStaffPrice = 130;

    /** Furioso 价格。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10000)
    public int rienFuriosoPrice = 500;

    /** 双技能共享冷却（秒）。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int rienSkillCooldownSeconds = 30;

    /** 重抽目标增加的业。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienTargetKarma = 2;

    /** 重抽武器增加的业。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienWeaponKarma = 2;

    /** 补发双蛇杖额外增加的业。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int rienMissingStaffKarma = 3;

    /** 未解放：刀基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienBaseKnife = 55;

    /** 未解放：左轮基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienBaseRevolver = 45;

    /** 未解放：每层业的刀权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienBaseKnifeKarma = 1;

    /** 未解放：每层业的左轮权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienBaseRevolverKarma = -1;

    /** 解放后：刀基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienLiberatedKnife = 20;

    /** 解放后：左轮基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienLiberatedRevolver = 30;

    /** 解放后：霰弹枪基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienLiberatedShotgun = 30;

    /** 解放后：手榴弹基础权重。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int rienLiberatedGrenade = 20;

    /** 解放后：每层业的刀权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienLiberatedKnifeKarma = 1;

    /** 解放后：每层业的左轮权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienLiberatedRevolverKarma = 1;

    /** 解放后：每层业的霰弹枪权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienLiberatedShotgunKarma = -1;

    /** 解放后：每层业的手榴弹权重增量。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienLiberatedGrenadeKarma = -1;

    /** 首次 Furioso 后：镰刀基础概率（%）。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int rienScythe = 30;

    /** 每层业的镰刀概率增量（百分点）。 */
    @ConfigEntry.Category("rien")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -100, max = 100)
    public int rienScytheKarma = -1;


    /** 大地之鞭右键蓄力命中后的冷却（秒），默认与普通刀相同。0 表示无冷却。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int pigBoWhipCooldownSeconds = 30;

    /** 大地之鞭左键处决被转化者的最远距离（格）。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int pigBoWhipLeftRange = 6;

    /** 大地之鞭右键蓄力命中的最远距离（格）。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int pigBoWhipRightRange = 6;

    /** 大地之鞭右键成功转化的可用次数；0 表示不损耗。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int pigBoWhipDurability = 3;

    /** 周围有被大地之鞭转化的玩家时，平民和警长只能击杀被转化者。三维距离，不检查墙。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 128)
    public int pigBoRestrictedKillRange = 15;

    /** 科比主题皮肤彩蛋的每次转化概率：1/N。0 关闭，1 必定出现，默认 24。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int pigBoKobeSkinOneIn = 24;

    /**
     * <b>那个：死亡仍计赏金</b>。被转化的玩家（那个）死亡时，是否照普通玩家计入各类与
     * 「死亡 / 击杀」挂钩的金币奖励。
     *
     * <p>关（默认）：命运少女【宿命回响】的标记连锁、堕化犹大的盟友击杀奖励都会跳过他们。
     * 开：照常计入，这些奖励照发。</p>
     */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean pigBoConvertedDeathRewards = false;

    /**
     * <b>那个：击杀返还冷却</b>。用大地之鞭击杀「那个」后，按当时武器剩余冷却的百分比返还
     * （0 = 不返还，100 = 直接清掉冷却）。
     *
     * <p>口径照小骑士三四【第六感】那套（{@code sansiSixthSenseCooldownReturnPct}）：不能在击杀
     * 那一刻返——宿主 {@code killPlayer} 是在那之后才给武器上冷却的，当场读到的剩余冷却恒为 0；
     * 所以记进延迟队列，下一 tick 冷却就位后再按剩余比例返还。</p>
     */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int pigBoConvertedKillCooldownReturnPct = 0;

    /**
     * 【辘轳首·伸长】头最多能伸出去多远（格）。实际长度还会被视线方向上的第一堵墙截短。
     * 默认 30 格——宿主相机接管与实体渲染距离都远大于此，不用担心伸出视野。
     */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public int pigBoNeckMaxLength = 30;

    /** 【辘轳首·伸长】伸出与收回的速度（格/秒），两个方向同速。默认 15 格/秒，即伸满 30 格约 2 秒。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 100)
    public int pigBoNeckSpeed = 15;

    /** 【辘轳首·伸长】冷却（秒），从头完全收回时开始算。修改后即时生效。 */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int pigBoNeckCooldownSeconds = 20;

    /**
     * 【辘轳首·伸长】伸着头时能不能用道具。默认不能（挂宿主的 {@code USED_BANED}）。
     * 允许时道具仍从身体那里发出（开枪、捅刀的视线起点是身体的眼睛，不是头），修改后即时生效。
     */
    @ConfigEntry.Category("pig_bo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean pigBoNeckAllowItems = false;

    // ==================== 古怪神探【麻烦制造者】 ====================

    /** 【麻烦制造者】冷却（秒）。修改后即时生效（进度条比例需重进世界才完全对齐）。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int fannyMischiefCooldownSeconds = 60;

    // ---- 慷慨解囊 / 觉醒 ----

    /**
     * 【慷慨解囊】：每做完一个任务能转给别人多少钱。默认 5。0 = 整套转账机制关闭。
     *
     * <p>钱是从古怪神探自己兜里出的。平民做完一个任务进账 {@code civilianTaskReward}
     * （宿主默认 50），所以默认这条相当于抽一成税。</p>
     */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int fannyDonatePerTask = 5;

    /**
     * 【觉醒】：累计转出多少钱后【麻烦制造者】觉醒。默认 50（= 默认转账额下的 10 个任务）。
     * 0 = 一开局就是觉醒态。
     *
     * <p>觉醒<b>前技能照样能用</b>，只是和原来一样随机抽一个；觉醒后才变成二选一。</p>
     */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int fannyAwakenThreshold = 50;

    /**
     * 觉醒后的二选一窗口，多少秒不选就由服务端替他掷一个。默认 10。
     *
     * <p>不能不设：冷却在弹窗那一刻就已经烧掉了，人要是掉线 / 挂机，
     * 这次发动不能一直悬在半空。</p>
     */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fannyChoiceTimeoutSeconds = 10;

    /** 收款人是否看得到是谁转的钱。默认 {@code false}——免得这机制变成古怪神探的自曝开关。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyDonateRevealSender = false;

    // ---- 技能池权重 ----
    // 每一项是被抽中的相对权重：0 = 该效果不会被抽到；数值越大越容易抽到。
    // 所有技能默认权重均为 1（等概率）。

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightNoisemaker = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightStar = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightGhost = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightHoanMeirin = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightAthlete = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightClockmaker = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightMaidSakuya = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightSpellbreaker = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightTrapper = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightWindYaose = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightExampler = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightLightning = 1;

    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fannyWeightHeavenlyGift = 1;

    /** 【天降之物】给每个人发多少金币。默认 30（1.13 上调）。汉堡是固定一个，不受这条影响。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int fannyHeavenlyGiftMoney = 30;

    /** 「大嗓门」全局生效：每名玩家都触发——全场语音传播范围提升+移除变声效果，且每人都被径向震退+眩晕。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalNoisemaker = true;

    /** 「明星」全局生效：全场玩家视角被吸引（各自看向自身10格内的最近玩家）并每人 +10 金币。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalStar = true;

    /** 「小透明」全局生效：全场存活玩家一起隐身。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalGhost = true;

    /** 「气功（红美铃）」全局生效：全场存活玩家一起漂浮。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalHoanMeirin = true;

    /** 「运动员」全局生效：全场存活玩家一起获得速度。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalAthlete = true;

    /** 「设陷者」延迟到引爆（tick）。默认 100 = 5 秒。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 600)
    public int fannySnareDelayTicks = 100;

    /** 「设陷者」禁锢时长（tick）。默认 60 = 3 秒。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 200)
    public int fannySnareDurationTicks = 60;

    /** 「设陷者」激活后持续时长（秒）。默认 60。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 300)
    public int fannySnareActiveSeconds = 60;

    /** 「破法者」沉默时长（秒）。默认 30。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fannySilenceDurationSeconds = 30;

    /** 「设陷者」全局生效：全场每名存活玩家均放置地雷。默认开（现在强制全员放置，关闭时仅自身放置）。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalTrapper = true;

    /** 「晴天霹雳」全局生效：全场每名存活玩家各劈一道（纯特效+着火 5 秒，无伤害）。默认开。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fannyGlobalLightning = true;

    /** 「红美铃」漂浮时长（tick）。默认 20 = 1 秒。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 200)
    public int fannyHoanMeirinDurationTicks = 20;

    /** 「小透明」隐身时长（秒）。默认 8。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fannyGhostDurationSeconds = 8;

    /** 「运动员」加速时长（秒）。默认 20。 */
    @ConfigEntry.Category("fanny")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fannyAthleteDurationSeconds = 20;

    // ==================== 命运少女（haiqing） ====================

    /**
     * 【命运创伤】处死阈值：命运少女在场但<b>没有</b>击杀能力队友时，创伤者累计该秒数后死亡；
     * 期间一旦出现击杀能力队友则<b>暂停并重置</b>计时。默认 30（1.13 计划）。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int haiqingTraumaDeathSeconds = 30;

    /**
     * 【命运创伤】在杀手直觉中的高亮颜色。默认 = 命运少女职业淡蓝（#A0CBF5）加深一档
     * （SteelBlue #4682B4，1.13 计划）。改完即时生效。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.ColorPicker
    public int haiqingTraumaColor = 0x4682B4;

    /** 【命运的指引】长按互换所需的持续交互时长（秒）。默认 6。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 30)
    public int haiqingSwapHoldSeconds = 6;

    /** 【命运的指引】互换成功音效的作用半径（格）。默认 0 = 仅互换双方可闻（1.13 计划）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int haiqingSwapSoundRadius = 0;

    /**
     * <b>【你有我有】</b>命运少女的初始金币（默认 <b>120</b>）。只在开局真正分配时发放，
     * 中途换职 / 变换不会重置余额（与外卖员同一套"开局才发"口径）。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingStartCoins = 120;

    /** 【你有我有】每次成功转账时，所选队友实际收到的金币（默认 10）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 500)
    public int haiqingTransferCoins = 10;

    /** 【你有我有】成功转账后命运少女本次任务的净收入（默认 0；可为负）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = -500, max = 500)
    public int haiqingTransferNetIncome = 0;

    /**
     * <b>【命运的指引】</b>通过「你有我有」累计转账多少次后，若背包里没有【命运的指引】就补发一张
     * （默认 <b>5</b>）。设 0 = 关闭这条来源。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int haiqingGuidanceFromTransfers = 5;

    /** <b>【命运的指引】</b>互换成功后命运少女额外获得的金币（默认 <b>60</b>）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingGuidanceSwapReward = 60;

    /** 【幸运点】每个"6"节点奖励的随机下限（默认 20）。与上限之间按 5 的倍数取值。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingLuckyCoinMin = 20;

    /** 【幸运点】每个"6"节点奖励的随机上限（默认 60）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingLuckyCoinMax = 60;

    /** 【命运流转】创伤者获得创伤多少秒后收到那条提示（默认 15）。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int haiqingTraumaNotifySeconds = 15;

    /**
     * 【命运流转】商店物品【创伤激发】的售价（默认 20）。0 = 不上架。
     *
     * <p>买下<b>即立刻激发</b>场上全部现存的命运创伤（不发道具、不消耗、不占背包），
     * 随后这条目进 60 秒冷却。</p>
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingTraumaExcitePrice = 20;

    /** 【创伤激发】两次购买之间的冷却（秒）。默认 60。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int haiqingTraumaExciteCooldownSeconds = 60;

    /** 【创伤激发】激发后"身上物品进入冷却"的时长（秒）。默认 10。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int haiqingTraumaExciteItemCooldownSeconds = 10;

    /** 【创伤激发】激发后"无法发言"与理智锁定的持续时长（秒）。默认 20。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 300)
    public int haiqingTraumaExciteSeconds = 20;

    /** 【创伤激发】激发期间理智被锁到的百分比。默认 25。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int haiqingTraumaExciteSanityPercent = 25;

    /** 【无队友自动激发】身上物品进入冷却的时长（秒）。默认 30。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int haiqingTraumaAutoItemCooldownSeconds = 30;

    /**
     * 【命运流转】创伤<b>无队友自动激发</b>期间，创伤者的理智被永久锁定的百分比（默认 <b>10</b>）。
     * 场上不存在命运少女以外的杀手时自动激发（不用买【创伤激发】）；场上没有命运少女时解除、理智恢复。
     * 买【创伤激发】那一档用的是 {@link #haiqingTraumaExciteSanityPercent}（默认 25）。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int haiqingTraumaSanityPercent = 10;

    /**
     * 【命运流转】是否沿用旧的「创伤累计到时处死」机制。默认<b>关</b>——
     * 1.13.2 起创伤改为"理智锁定 + 提示"，不再直接处死；把它打开则两套效果同时生效
     * （阈值仍用 {@link #haiqingTraumaDeathSeconds}）。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean haiqingTraumaExecuteEnabled = false;

    /**
     * 命运少女商店：【停电】（关灯）售价（金币）。默认 110（1.13.2.10 新增）。
     *
     * <p>买下即全场漆黑、不发道具——走宿主的 {@code SREPlayerShopComponent.useBlackout}，
     * 与宿主及其它职业商店里那件停电完全同一条路（同一张 {@code TMMItems.BLACKOUT} 图标）。</p>
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingBlackoutPrice = 110;

    /**
     * 命运少女商店：【假左轮手枪】售价（金币）。默认 80（2.2.8 新增，用户 10/29），0 = 不上架。
     *
     * <p>卖的是宿主自己的 {@code noellesroles:fake_revolver}（外观像真枪、能开五枪、杀不了人；
     * 小丑开局自带的那把），与宿主魔术师、灵梦等商店里那件同一个物品，不是本模组的「伪装左轮」。</p>
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingFakeRevolverPrice = 80;

    /**
     * 【命运的指引】互换时是否连金币一起交换。默认关（只换职业与整包物品，金币各自保留，为 1.6.28.0 之前的既有行为）。
     * 开启后双方的余额也对调——互换即完整接手对方的处境。
     */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean haiqingSwapBalance = false;

    /** 【命运的指引】互换成功后，双方多少秒内无法使用任何道具（给双方全部道具施加该冷却，不缩短已有更长冷却）。默认 5，0 = 不锁定。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int haiqingSwapItemLockSeconds = 5;

    /** 【宿命回响】标记后，被标记玩家多久后得知自己被标记（秒）。默认 66。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int haiqingMarkRevealSeconds = 66;

    /** 【宿命回响】每有一名被标记玩家连锁死亡，命运少女获得的金币。默认 30。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingChainKillCoin = 30;

    /** 【幸运点】与"6"有关事件（剩余6分钟 / 死亡6人）给予的金币。默认 60。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int haiqingLuckyCoin = 60;

    /** 【幸运点】"存活剩6人"后解锁的无护盾疯魔模式，所有命运少女共享的冷却（秒）。默认 120，即时生效。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int haiqingFrenzyCooldownSeconds = 120;

    /** 【幸运点】无护盾疯魔模式的持续时间（秒）。默认 30。 */
    @ConfigEntry.Category("haiqing")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int haiqingFrenzyDurationSeconds = 30;

    // ==================== 古明地恋（koishi） ====================

    /** 被动无效距离（格）：未暴露的玩家需在此距离内看见古明地恋才会首次暴露。默认 4。 */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int koishiPassiveRadius = 4;

    /** 被动无效时间（秒）：已暴露玩家持续多久没看见古明地恋后，能力对其恢复。默认 60。 */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 180)
    public int koishiExposureTimeout = 60;

    /**
     * 开局刀的初始冷却倍率，以<b>普通刀的冷却时间</b>（宿主 {@code SREConfig.knifeCooldown}）为基准的
     * 百分比——<b>不是安全时间的百分比</b>（旧注释写错，实际实现用的是刀冷却）。
     * 默认 200（= 普通刀冷却的 2 倍）；100 = 与普通刀冷却等长；0 = 不额外施加。
     * 结果不会短于安全时间冷却（安全时间由宿主 {@code addItemCooldowns} 先行施加，覆盖成更短会削弱它）。
     * 仅在开局发放身份时生效，中途经互换成为古明地恋不重新施加。
     */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int koishiInitialKnifeCooldownPct = 200;

    /** 刀冷却缩减（%）：每用刀命中 1 名目标（左键普攻不计入），刀的当前冷却按此百分比缩减。0 = 不缩减。默认 20。 */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int koishiKnifeCooldownReductionPct = 20;

    /** 无聊时间（秒）：多久没有用刀命中目标则因无聊而"睡去"（他人死亡不重置计时）。0 = 禁用无聊机制。默认 240。 */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int koishiBoredomTimeout = 240;

    /** 纵火犯残局无聊时间（秒）：场上仅剩自己与纵火犯时，无聊计时上限压缩到此值。0 = 立即睡去。默认 90。 */
    @ConfigEntry.Category("koishi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int koishiArsonBoredomTimeout = 90;

    // ==================== 电梯 ====================

    /** Bug 修复 165：电梯传送冷却（秒）。0 = 无冷却。默认 1。 */
    @ConfigEntry.Category("elevator")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int elevatorCooldownSeconds = 1;

    // ==================== soyokokoda（警方·狙击手） ====================

    /** 开局携带的马格南子弹总数。超过单组上限会自动拆成多组。默认 64。 */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 256)
    public int soyokokodaBulletCount = 64;

    /** 【免疫】技能花费的金币。默认 343。 */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5000)
    public int soyokokodaImmunityCost = 340;

    /** 【免疫】技能冷却（秒）。0 = 无冷却（仅受金币限制）。修改后即时生效。默认 30。 */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int soyokokodaImmunityCooldownSeconds = 30;

    /** 【免疫】一次免疫持续的时长（秒）。默认 5。 */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int soyokokodaImmunityDurationSeconds = 5;

    /** 举狙击枪时施加的失明/黑暗/缓慢的效果等级（游戏内显示等级，从 1 起算）。默认 2（即二级）。 */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int soyokokodaHeldDebuffLevel = 2;

    /**
     * Bug 修复 131：「持枪惩罚」是否延迟消失。默认关 = 放下狙击枪（或【专注】免疫中）的
     * 瞬间立刻清除惩罚三件套，不再残留最长约 1 秒；开 = 保留旧行为，让效果自然走完剩余时长。
     */
    @ConfigEntry.Category("soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean soyokokodaPenaltyLinger = false;

    // ==================== 三四（警方·小骑士） ====================

    /** 【钩锁】冷却（秒）。默认 15。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int sansiGrappleCooldownSeconds = 15;

    /** 【大剑】蓄满时的最大攻击距离（格）；蓄力不足按比例递减，下限固定 2 格。默认 6。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 2, max = 16)
    public int sansiGreatswordMaxRange = 6;

    /** 【大剑】蓄满所需时间（tick，20 tick = 1 秒）。蓄力过半即可秒杀。默认 32（即 1.6 秒）。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 4, max = 200)
    public int sansiGreatswordChargeTicks = 32;

    /** 【大剑】击杀后的冷却（秒）。默认 20。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int sansiGreatswordCooldownSeconds = 20;

    /** 【第六感】触发免死时是否强制转头面向攻击者。关闭则只做反向击退、不转身。默认开。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean sansiSixthSenseTurnHead = true;

    /** 【第六感】触发免死时，返还攻击者武器剩余冷却的百分比（Bug 修复 31/32）。默认 75。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int sansiSixthSenseCooldownReturnPct = 75;

    /** 【黑月大剑】商店价格。默认 450（用户口径 400~500）。 */
    @ConfigEntry.Category("sansi")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int sansiDarkMoonPrice = 450;

    /** 【附着黑夜气息】冷却（秒）。默认 60。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int sansiDarkMoonInfuseCooldownSeconds = 60;

    /** 附着黑夜气息的持续时间（秒），到时没用掉就消散；0 = 不限时（用户 2026/10/24 定 30 秒）。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int sansiDarkMoonInfuseDurationSeconds = 30;

    /** 【附着黑夜气息】下一次攻击蓄力速度加快的百分比。默认 40（用户口径 25~50）。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int sansiDarkMoonChargeSpeedPct = 40;

    /** 【附着黑夜气息】满蓄攻击放出的剑气最远飞多远（格）。默认 24。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 2, max = 64)
    public int sansiDarkMoonWaveRange = 24;

    /** 【附着黑夜气息】剑气飞行速度（格/秒）。默认 30。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 5, max = 120)
    public int sansiDarkMoonWaveSpeed = 30;

    /** 买下黑月大剑后，职业名换成「不得其名」（彩蛋，只改显示）。默认开。 */
    @ConfigSync
    @ConfigEntry.Category("sansi")
    @ConfigEntry.Gui.Tooltip
    public boolean sansiDarkMoonNameless = true;

    // ==================== 集群（cluster） ====================

    // 1.14.0.0-alpha.6 起集群的"这局有没有集群"由 ClusterSpawnControl 的闸门决定（掷骰 + 临时改写
    // 权重/ROLE_MAX，分发后恢复），出现率改由宿主的 spawn_info（enable_chance / min_player）
    // 与宿主权重表里 mozzarella:cluster 的自定义权重控制。
    // 更早的"开局强制覆盖全体杀手"用的 clusterMinKillers / clusterChancePct 两项已废弃删除。

    /** 传导致死 / 冷却重置 / 孤立判定共用的半径（格）。默认 8。 */
    @ConfigEntry.Category("cluster")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int clusterProximityBlocks = 8;

    /** 孤立（与最近的其他集群 > 半径）时，物品冷却时长的倍率（%）。默认 300（即 3 倍）。 */
    @ConfigEntry.Category("cluster")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 100, max = 1000)
    public int clusterIsolatedCooldownPct = 300;

    /** 【集群作战】共享冷却（秒）。修改后即时生效。默认 120。 */
    @ConfigEntry.Category("cluster")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int clusterRallyCooldownSeconds = 120;

    /**
     * 第 140 项（用户 2026/9/30）：<b>集群之间的无视距离语音</b>（Simple Voice Chat 分组）。
     *
     * <p>组内互相无视距离、组外照旧按正常距离判定；只放"当前持有集群职业且存活"的人，
     * 死亡 / 退场 / 换职业即离开频道。没有装 SVC 时本项无效（整段静默跳过）。</p>
     */
    @ConfigEntry.Category("cluster")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean clusterVoiceChannelEnabled = true;

    // ==================== 投票（vote） ====================
    // 这个分类里其实是两套互不相干的投票，别混：
    //   · 局外【职业投票】（poll*）——纯统计，对局内没有任何影响；
    //   · 对局内【角色投票】（vote*）——真的会改角色刷新权重。
    // Cloth Config 按字段声明顺序排 GUI，所以局外那两项摆在最前面。

    // -------- 局外职业投票（纯统计） --------

    /**
     * 局外职业投票：界面上是否显示投稿的制作人。默认显示；关掉就只看投稿本身，避免按人投票。
     *
     * <p>制作人写在客户端的投稿表里，这项只是<b>不画出来</b>——它是观感开关，不是保密手段。</p>
     */
    @ConfigEntry.Category("vote")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean pollShowAuthor = true;

    /**
     * 局外职业投票：是否对所有人公开票数。默认关闭——投票时看到票数容易跟风。
     * OP 不受此项限制，永远能看到。
     */
    @ConfigEntry.Category("vote")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean pollShowCountsToAll = false;

    // -------- 对局内角色投票（改刷新权重） --------

    /** 被投中角色的权重增量（%）。默认 5（=0.05）。1.6.20.0 起由‰改为百分数。 */
    @ConfigEntry.Category("vote")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int voteWeightDeltaPercent = 5;

    /** 所有正常可刷角色的基线权重（%）。默认 100（=1.0）。1.6.20.0 起由‰改为百分数。 */
    @ConfigEntry.Category("vote")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 200)
    public int voteBaselineWeightPercent = 100;

    /** 发起投票后多久强制结算（秒）。0 = 不超时，仅靠全员提交或 OP 手动结束。默认 60。 */
    @ConfigEntry.Category("vote")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int voteTimeoutSeconds = 60;

    // ==================== 稀音（Scene，摄影师）====================
    // 1.6.15.0 起“镜头”小车的配置并入本分类（字段名不变，旧配置文件里的值照常读取），见文件下方。

    /** 稀音商店：摄影车售价（金币）。默认 200。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 1000)
    public int sceneCarPrice = 200;

    /** 稀音商店：彩色相纸售价（金币），每次购买获得 {@link #sceneFilmPerPurchase} 张。默认 50。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 500)
    public int sceneFilmPrice = 50;

    /** 稀音商店：彩色相纸每次购买获得的张数。默认 2。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 16)
    public int sceneFilmPerPurchase = 2;

    /** 稀音商店：遥控器售价（金币）。默认 50。1.6.19.0 起遥控器改为商店购买、不再开局发放。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 500)
    public int sceneRemotePrice = 50;

    /** 稀音奔跑耐久（秒）：平民默认 10，稀音特质更低。默认 5。改动需重启生效（注册期读取）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int sceneSprintSeconds = 5;

    /** 稀音未骑乘小车时的缓慢等级（0 = 关闭特质）。默认 1（缓慢 I）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 4)
    public int sceneSlownessLevel = 1;

    /** 稀音被动：san 掉落减缓等级（0 = 关闭；1 = -30%，2 = -60%，3 = -90%，走宿主 MOOD_DRAIN_REDUCTION）。默认 1。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 3)
    public int sceneMoodDrainReductionLevel = 1;

    /** 稀音主动【回收】冷却（秒）。修改后即时生效。默认 30。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int sceneRecallCooldownSeconds = 30;

    /** 回收后的小车再部署冷却（秒）：期间该玩家不能再放置小车。默认 15。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int sceneRedeployCooldownSeconds = 15;

    // -------------------- 夏目安安（洗脑技能） --------------------

    /** 夏目安安【洗脑】冷却（秒）：三态各自独立计时，共用此值。修改后即时生效。默认 5。 */
    @ConfigEntry.Category("natsume")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int natsumeBrainwashCooldownSeconds = 5;

    /** 夏目安安【洗脑】每次使用消耗的金币。默认 100。 */
    @ConfigEntry.Category("natsume")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int natsumeBrainwashCost = 100;

    /** 夏目安安【洗脑】选人射线最大距离（格）。默认 16。 */
    @ConfigEntry.Category("natsume")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 4, max = 64)
    public int natsumeBrainwashRangeBlocks = 16;

    /** 【魔法失控】的<b>基础</b>触发概率（%）。默认 5。设为 0 且递增也为 0 = 永不失控。 */
    @ConfigEntry.Category("natsume")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int natsumeMagicBaseChance = 5;

    /** 没触发【魔法失控】时下一次的概率增量（%）。默认 5，即 5→10→15…，触发后回到基础值。 */
    @ConfigEntry.Category("natsume")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int natsumeMagicPityStep = 5;

    // -------------------- “镜头”小车（1.6.15.0 起并入稀音分类） --------------------

    /** 遥控距离上限（格）：超过自动断开遥控；遥控器也只能连这个范围内自己的车。默认 36（1.6.24.0 由 24 调整）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 8, max = 128)
    public int rcCarControlRangeBlocks = 36;

    /** 自爆击杀半径（格）。默认 3。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 8)
    public int rcCarDetonateRadiusBlocks = 3;

    /** 相纸仓容量：一台车最多装几张彩色相纸（一张拍一次）。默认 2（稀音投稿设定）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public int rcCarFilmCapacity = 2;

    /** 车速百分比：100 = 基准速度（约 4.4 格/秒）。默认 100。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 300)
    public int rcCarSpeedPct = 100;

    /** 每人同时最多部署几台摄影车。默认 2。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 8)
    public int rcCarMaxPerPlayer = 2;

    /** 骑乘后小车是否进入销毁计时（稀音投稿：骑乘是一次性机动）。1.6.19.0 起只累计有人骑乘的时间。默认开。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean rcCarRideDespawn = true;

    /** 骑乘销毁计时时长（秒，累计骑乘时间）。默认 60（1.6.24.0 由 30 调整）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 5, max = 600)
    public int rcCarRideDespawnSeconds = 60;

    /** 是否允许稀音以外的职业骑乘摄影车。默认允许。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean rcCarAllowNonSceneRide = true;

    /** 自爆是否能击杀玩家（关闭则只有爆炸声光，不杀人）。默认关（1.6.19.0 起右键为纯销毁）。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean rcCarDetonateLethal = false;

    /** 是否允许稀音以外的职业从摄影车取出照片（Shift+右键）。默认关。 */
    @ConfigEntry.Category("scene")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean rcCarAllowOthersRetrievePhoto = false;

    // -------------------- 泽渡可可 --------------------

    /** 可可分配所需的最小玩家数（投稿表 U 列）。默认 8。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public int cocoMinPlayers = 8;

    /** 可可的初始金币。默认 100。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int cocoStartCoins = 100;

    /** 可可被动收入的间隔（秒）。默认 120。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 600)
    public int cocoIncomeSeconds = 120;

    /** 可可被动收入每次的金币量。默认 5。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int cocoIncomeAmount = 5;

    /** 自拍照售价。默认 100。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int cocoPhotoPrice = 100;

    /** 【嘴臭】触发所需的连续相处时长（秒）。默认 60。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 300)
    public int cocoSocialSeconds = 60;

    /** 【捉迷藏创伤综合征】触发所需的连续独处时长（秒）。默认 30。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 300)
    public int cocoAloneSeconds = 30;

    /** 两条被动触发时 san 额外掉落的百分比（50 = 在自然速度上再快 50%）。默认 50。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 400)
    public int cocoMoodDrainExtraPercent = 50;

    /** 魔女化的限时（秒），期间须杀光全场。默认 180。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 900)
    public int cocoWitchSeconds = 180;

    /** 魔女化碎盾后恢复所需的时间（秒）。默认 30。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int cocoShieldRegenSeconds = 30;

    /** 魔女爪对同一目标累计几下致死。默认 3。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int cocoClawHitsToKill = 3;

    /** 魔女爪的击退等级。默认 2。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5)
    public int cocoClawKnockback = 2;

    /** 【直播】冷却（秒）。默认 120。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int cocoStreamCooldownSeconds = 120;

    /** 【直播】每次开播消耗的金币。默认 100。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int cocoStreamCost = 100;

    /** 直播设备的存在时长（秒），到时自动下播。默认 60。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 600)
    public int cocoStreamSeconds = 60;

    /** 每有一名玩家进入直播间，主播获得的金币。默认 10。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int cocoStreamViewerBonus = 10;

    /** 魔女化期间可可死亡时是否发动【时间回溯】（全场拨回魔女化之前）。默认开。 */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean cocoRewindEnabled = true;

    /**
     * 魔女化<b>超时</b>倒下时算不算触发回溯。关掉则只有"被别人杀死"才回溯，
     * 她自己撑不住的那种死法不给回溯，期间被她杀掉的人就真死了。默认开。
     */
    @ConfigEntry.Category("coco")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean cocoRewindOnTimeout = true;

    // -------------------- 堕化犹大 --------------------

    /** 暗仪刺刀售价。默认 130。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int judasBayonetPrice = 130;

    /**
     * 暗仪刺刀的<b>耐久</b> = 还能遁影几次。默认 4，用完当场断在手里。0 = 不损耗。
     *
     * <p>改完即时生效：物品注册时那点耐久只是让它"天生可损耗"，实际点数是商店发货时
     * 照这一项盖上去的（{@code ShadowBayonetItem.freshStack}）——所以调这一项<b>只影响之后买的</b>，
     * 已经在背包里的那把还是老数值。</p>
     *
     * <p>扣耐久的时机是<b>一次遁影收尾</b>（松手或蓄满都算一次），所以"点一下就松"和
     * "按满五秒"一样是一点。被安全时间之类挡下来、压根没进暗影的那次不收费。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int judasBayonetDurability = 4;

    /**
     * 暗仪刺刀<b>第二把起</b>减免的百分比。默认 50（半价），与宿主的刀一致。0 = 不打折。
     *
     * <p>走宿主自带的 {@code DynamicShopComponent}：首次买成之后给这件物品挂一条折扣，
     * 之后商店的标价与扣钱都自动按新价走。宿主的刀是 50、强盗的飞斧是 70。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int judasBayonetRepurchaseDiscountPercent = 50;

    /** 长子名分售价。默认 300。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int judasBirthrightPrice = 300;

    /** 犹大商店中停电的价格（投稿指定 200，与宿主默认不同故单列）。默认 200。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int judasBlackoutPrice = 200;

    /**
     * 堕化犹大商店【开锁器】的价格。默认 50。
     *
     * <p>1.9.14.0 之前这一项跟着宿主的 {@code SREConfig.lockpickPrice} 走，改不动。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int judasLockpickPrice = 50;

    /** 暗仪刺刀冷却（秒）。默认 45。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int judasBayonetCooldownSeconds = 45;

    /** 暗仪刺刀的最长蓄力时长，也就是一次遁影能持续几秒。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 30)
    public int judasBayonetChargeSeconds = 5;

    /**
     * 遁影期间每穿过 1 名新玩家，最大持续时间追加多少 <b>tick</b>。默认 10（= 0.5 秒）。0 = 不追加。
     *
     * <p>单位是 tick 不是秒，因为投稿要的就是半秒这种带小数的量。同一个人只算一次
     *（判定与"染上暗影标记"同一处），所以在人堆里穿来穿去不会无限续命。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int judasBayonetChargeBonusTicks = 10;

    /**
     * 蓄力结束时糊在被穿过者脸上的是<b>黑暗</b>（开，默认）还是<b>失明</b>（关，投稿原文）。
     *
     * <p>失明是一层硬糊上去的黑雾，几秒里整个人等于被摘掉了眼睛；黑暗是一阵一阵地压下来，
     * 看得见轮廓但看不清人。另外原版的失明<b>还会禁止疾跑</b>，黑暗没有这一条——
     * 也就是说换成黑暗之后，被穿过的人是跑得掉的。时长两项配置对两者通用。
     * Bug 修复 114：失明与黑暗拆成<b>两个独立开关</b>，可同时开启（都开则两个效果都加）。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasBlindEnabled = false;

    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasDarknessEnabled = true;

    /**
     * Bug 1.12.2.21（调试用）：遁影中渲染犹大的<b>受击判定箱</b>（贴地爬行箱）轮廓，
     * 默认关。仅客户端表现，供确认"判定箱贴地、只有眼睛站着"这类调试。
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowHitboxDebug = false;

    /**
     * 蓄力结束时，被穿过的人看不见多久（秒）的<b>基础值</b>。
     * 实际时长 = 基础值 + 每人追加 × 被穿过的人数（投稿原文是"人数 + 1 秒"）。默认 1。
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasBlindBaseSeconds = 1;

    /** 蓄力结束时，每多穿过一个人给所有被穿过者<b>追加</b>几秒失明。默认 1。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasBlindPerVictimSeconds = 1;

    /** 遁影时的接触判定半径（0.1 格为单位；5 = 0.5 格）。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 50)
    public int judasTouchRadius = 5;

    /** 持有长子名分时，接触判定半径的额外增量（0.1 格为单位）。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 50)
    public int judasBirthrightTouchBonus = 5;

    /** 噬影致死所需层数。默认 3。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int judasMarksToKill = 3;

    /** 暗仪刺刀左键的击退等级。默认 1。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5)
    public int judasBayonetKnockback = 1;

    /** 被标记者被<b>其他杀手</b>击杀时，堕化犹大获得的金币。默认 50，设为 0 关闭。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 500)
    public int judasAllyKillCoin = 50;

    /**
     * 遁影期间给的速度<b>等级</b>：0 = 不加速，1~10 = 速度 I~X。默认 2。
     *
     * <p>1.8.2.0~1.9.7.0 这里是"百分比"，走属性修饰符，实测调了没感觉；
     * 1.9.8.0 改回原版速度效果，效果栏里能直接看见图标确认。粒子是关掉的（遁影要藏人）。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int judasShadowSpeedLevel = 2;

    /**
     * 【暗仪刺刀】三个事件音（开始蓄力 / 标记到人 / 结束蓄力）的音量，百分比。
     * 默认 100，设为 0 完全关掉。这三声等于把遁影的起止暴露给附近的人，直接影响这套潜行能力的强度。
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int judasBayonetSoundVolume = 100;

    /**
     * 遁影期间是否给犹大<b>自己</b>的屏幕四边镶一圈暗影边框。默认开。
     *
     * <p>只画给他自己看，不会泄露给任何人。剩余时间编码在浓度上：刚遁进去最浓，
     * 越接近强制现形越淡，最后一秒开始闪。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowBorderEnabled = true;

    /**
     * 遁影期间是否<b>强制疾跑</b>。默认开。
     *
     * <p>原版把"正在使用物品"和"疾跑"当成互斥的两件事，而遁影是靠一直按住右键蓄力
     * 撑起来的，于是他永远起不了跑。开着这项就直接把疾跑按上去：有前进输入时跑，
     * 站着不动时照常收回。（同一条规则里“移动输入乘 0.2”那半边，宿主已经在对局中
     * 给全场拆掉了，不需要我们再动。）</p>
     *
     * <p>与 {@link #judasShadowSpeedLevel} 是叠加关系——那一项加的是速度属性，
     * 这一项管的是"能不能跑"，两边互不替代。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowForceSprint = true;

    /** 遁影边框的厚度（像素，1080p 屏上的观感基准）。默认 14。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 80)
    public int judasShadowBorderThickness = 14;

    // ---------- 2.4.0 噬影者改版（堕化犹大 → 噬影者）----------

    /**
     * 遁影状态下的<b>视角高度</b>，按站姿 eyeHeight 的百分比算。默认 75（＝降到原来的四分之三）。
     *
     * <p>只动眼睛高度，<b>判定箱照旧贴地 0.6 高</b>——"能被打中的那块"不跟着变，
     * 见 {@code JudasPoseMixin} 与 {@code JudasEyeHeightMixin} 的注释。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 100)
    public int judasShadowEyeHeightPercent = 75;

    /**
     * 刺刀三个事件音（起手 / 噬影到人 / 收尾）的<b>传播半径</b>，单位格。默认 8 格。
     *
     * <p>原版"可变范围音效"的传播半径等于 {@code 16 × 音量}，所以缩小范围只能靠降音量实现
     * ——"范围变小但一样响"在原版声音系统里做不到（详见 {@code JudasShadow#playBayonetSound}）。</p>
     *
     * <p>这一项再乘上 {@link #judasBayonetSoundVolume} 的百分比，两者是串联关系。</p>
     */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int judasSoundRangeBlocks = 8;

    /** 遁影收尾的冷却是否按"本次噬影人数 / 场上杀手数"动态浮动。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasCooldownDynamicEnabled = true;

    /** 动态冷却：本次噬影人数<b>少于</b>该值时减冷却。默认 3。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int judasCooldownFewThreshold = 3;

    /** 动态冷却：人数过少时<b>减</b>多少秒。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasCooldownFewVictimsSeconds = 5;

    /** 动态冷却：本次噬影人数<b>多于</b>该值时加冷却。默认 4。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int judasCooldownManyThreshold = 4;

    /** 动态冷却：人数过多时<b>加</b>多少秒。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasCooldownManyVictimsSeconds = 5;

    /** 动态冷却：场上没有其他杀手时<b>减</b>多少秒。默认 5。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasCooldownSoloKillerSeconds = 5;

    /** 噬影层数是否施加永久缓慢。默认开（1 层缓慢 I、2 层缓慢 II）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasMarkSlowEnabled = true;

    /** 每 1 层噬影削减的体力上限百分比。默认 20（1 层 −20%、2 层 −40%）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 50)
    public int judasMarkStaminaPenaltyPercentPerMark = 20;

    /** 体力上限削减的上限百分比（防止配置叠出 0 上限）。默认 40。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int judasMarkMaxStaminaPenaltyPercent = 40;

    /** 被禁锢的玩家脚下是否持续冒黑色粒子。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasCaptiveParticlesEnabled = true;

    /** 被禁锢的玩家脚下每刻撒几颗黑色粒子。默认 2，0 = 不冒。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 8)
    public int judasCaptiveParticleRate = 2;

    /** 被禁锢的玩家是否无法发送聊天消息。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasCaptiveBlockChat = true;

    /** 被禁锢的玩家是否无法使用物品 / 攻击。默认开（同时套上宿主的失语与禁物品效果）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasCaptiveBlockItems = true;

    /** 持有长子名分时，遁影期间是否给自身附近的玩家施加失明。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasBirthrightBlindEnabled = true;

    /** 长子名分失明光环的半径（格）。默认 15。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 32)
    public int judasBirthrightBlindRadius = 15;

    /** 长子名分失明光环每次刷新的时长（秒）。默认 2（每刻续期，所以是"持续失明"）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int judasBirthrightBlindSeconds = 2;

    /** 长子名分失明光环是否也糊住杀手阵营（默认否：自己人不盲）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasBirthrightBlindIncludeKillerTeam = false;

    /** 持有长子名分时，每噬影 1 名玩家追加的对局时间（秒）。默认 10。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int judasBirthrightMarkTimeBonusSeconds = 10;

    /** 手持暗仪刺刀时是否把皮肤换成「里犹大」。默认开（只对噬影者本人生效）。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasSkinReplacementEnabled = true;

    /** 遁影期间是否画拖尾。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowTrailEnabled = true;

    /** 拖尾的每刻采样点数。默认 4，越大越浓。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 12)
    public int judasShadowTrailDensity = 4;

    /** 遁影的影子是否被墙挡住（关掉 = 回到"隔墙可见"，仅调试用）。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowOccludedByWalls = true;

    // ==================== 伪造家（faker）====================

    /** 伪造家商店【刀】的价格。默认 130（投稿表 L 列）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerKnifePrice = 130;

    /** 伪造家商店【伪造枪】的价格。默认 100（投稿表 L 列）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerGunPrice = 100;

    /**
     * 伪造家商店【伪造食物】的价格。默认 25（Bug 修复 142：10 → 25 上调，作为主要限频手段）。
     *
     * <p>投稿表 L 列原本写的是 50，1.9.13.0 降到 10 并配上购买冷却；142 起恢复以价格为杠杆，
     * 冷却改为使用后触发（{@link #fakerFoodUseCooldownSeconds}），购买本身不再被冷却拦截。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerFoodPrice = 25;

    /**
     * 【伪造食物】<b>使用后</b>的冷却（秒）。0 = 不限。默认 30（Bug 修复 142）。
     *
     * <p>142 起把"购买冷却"改成"使用冷却"：购买（含免费）不再触发冷却、可连续买入，
     * 掉包（对玩家右键换口粮）成功后才进入冷却——宿主物品冷却同时挡购买与使用，
     * 故冷却期内的购买会被宿主 tryBuy 拒绝，等价于"用完等 30 秒才能再补货/再换"。
     * 冷却<b>挡不了已到手的那份</b>：手上那份照样能立刻掉包，跟此前购买冷却语义一致。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int fakerFoodUseCooldownSeconds = 30;

    /** 伪造家商店【左轮手枪】的价格。默认 400（投稿表 L 列，比杀手默认的 285 贵）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerRevolverPrice = 400;

    /** 伪造家商店【开锁器】的价格。默认 80（投稿表 L 列）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerLockpickPrice = 80;

    /** 伪造家商店【停电】的价格。默认 80（投稿表 L 列）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fakerBlackoutPrice = 80;

    /** 【伪造】技能冷却（秒）。注意冷却只在<b>第二段</b>（生成假玩家）之后才开始走。默认 20。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 300)
    public int fakerSkillCooldownSeconds = 20;

    /**
     * 伪造家能不能<b>事先在背包界面里挑</b>假人顶谁的皮肤。默认开。
     * 关掉则一律随机一名存活玩家（背包里挑过的也不作数）。
     *
     * <p>1.11.8.0 以前这个开关管的是"要不要弹选脸窗口"，弹窗已经换成背包界面了。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fakerSkinPickerEnabled = true;

    /** 假玩家的存活时长（秒），到点自然消散。默认 15。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fakerDummyLifetimeSeconds = 15;

    /** 假玩家挨打后戴上嗤笑面具、直到消散的延迟（刻）。默认 30（1.5 秒）。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 200)
    public int fakerDummyDeathDelayTicks = 30;

    /** 假玩家的移动速度，按玩家步行速度的百分比。默认 100。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 300)
    public int fakerDummySpeedPercent = 100;

    /**
     * 【冲刺蓄力刀】那一档的假玩家，发起冲锋的触发半径（格）。追出这个半径的一倍半就放弃。默认 10。
     *
     * <p>下面三项都只作用于这一档。要不要冲不靠开关，靠伪造家选哪个手持物。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 2, max = 48)
    public int fakerDummyChargeRadius = 10;

    /** 【冲刺蓄力刀】冲锋时的移动速度，按假玩家自身速度的百分比。默认 160。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 400)
    public int fakerDummyChargeSpeedPercent = 160;

    /** 【冲刺蓄力刀】两次冲锋之间的间隔（秒）。0 = 冲完立刻能再冲。默认 4。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fakerDummyChargeIntervalSeconds = 4;

    /**
     * 假玩家能不能顶<b>伪造家自己</b>的脸。默认开。
     *
     * <p>开着时伪造家自己会出现在选脸窗口里，随机那一路也会把他算进去。
     * 放一个自己出去是有用的：别人看见"他"站在那边，就不会去别处找他。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fakerDummySelfSkinEnabled = true;

    /**
     * 同一个人累计打碎多少具假玩家之后<b>被活活吓死</b>。0 = 关掉这条。默认 3。
     *
     * <p>次数是跨假人累计的，一局一清；死在那具假人消散的同一刻，
     * 也就是他被锁着视线盯完那张脸之后。死因是"恐惧"，<b>不记在伪造家头上</b>——
     * 验尸查不到人，不然这条规则本身就成了指认他的证据。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fakerDummyFearKillHits = 3;

    /** 打了假玩家的人被施加的黑暗效果时长（秒）。0 = 不上。默认 5。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fakerDummyDarknessSeconds = 5;

    /** 打了假玩家的人被锁视角期间的视野缩放（百分比，200 = 拉近到 2 倍）。默认 200。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 100, max = 800)
    public int fakerStareZoomPercent = 200;

    /** 【伪造枪】开火后，在他人眼中继续显示为左轮的时长（秒）。默认 3。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int fakerGunDisguiseSeconds = 3;

    /** 吃到【伪造食物】时扣除的心情值比例（占<b>总心情值</b>的百分比，满值为 1f）。默认 80。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int fakerFoodMoodLossPercent = 80;

    /**
     * 咬到【伪造食物】的人被施加的黑暗效果时长（秒）。0 = 不上。默认 5。
     *
     * <p>与假玩家那条 {@link #fakerDummyDarknessSeconds} 是同一味药：吃到假货的那一刻
     * 眼前一黑，这几秒既是惩罚，也正好是伪造家从他身边走开的时间。</p>
     */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fakerFoodDarknessSeconds = 5;

    /** 【欺诈】交换皮肤后，皮肤切回来所需的时间（秒）。默认 15。 */
    @ConfigEntry.Category("faker")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fakerDeceptionSkinSeconds = 15;

    // ==================== 雾影（fog_shadow）====================

    /** 【显形】持续时长（秒）。默认 5（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int fogShadowManifestSeconds = 5;

    /** 完成任务后，可以发动【显形】的窗口时长（秒）。默认 5（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int fogShadowManifestWindowSeconds = 5;

    /** 【显形】冷却（秒）。默认 0——投稿原文没有冷却，节奏由"必须刚完成任务"限制。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int fogShadowSkillCooldownSeconds = 0;

    /** 「注视」的判定距离（格）。同时也是显形时强制转头的作用范围。默认 6。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public int fogShadowGazeRange = 6;

    /** 「注视」的视角阈值，视线向量点积 ×100。默认 30（≈ 正前方 145° 锥，与古明地恋一致）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int fogShadowGazeDotPercent = 30;

    /** 「注视」是否需要没有方块遮挡。关掉则隔墙也算注视。默认开。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fogShadowGazeOcclusionCheck = true;

    /** 每名注视者每秒为雾影提供的恐惧值。默认 1（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fogShadowFearPerPlayerPerSecond = 1;

    /** 非显形状态下每秒自然积累的恐惧值。默认 0 = 关闭（投稿原文没有这条，实测嫌慢再开）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public int fogShadowIdleFearPerSecond = 0;

    /** 开局每有一名玩家，获胜所需恐惧值 +N。默认 10（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 200)
    public int fogShadowWinFearPerPlayer = 10;

    /** 注视者的理智衰落倍率。默认 5（投稿原文）。与宿主自然衰减不同，这份不看目标手上有没有任务。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 50)
    public int fogShadowSanDrainMultiplier = 5;

    /** 显形时强制他人转头看向你的时长（秒）。默认 5 = 整个显形期间；设 0 则只在显形瞬间强制转一次。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fogShadowForceStareSeconds = 5;

    /** 【精神错乱】打乱物品栏的作用半径（格）。默认 15（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int fogShadowChaosRange = 15;

    /** 雾影因致死伤害消失时，使周围玩家物品进入冷却的半径（格）。默认 15（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int fogShadowHitCooldownRange = 15;

    /** 雾影因致死伤害消失时，周围玩家的物品冷却时长（秒）。默认 5（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fogShadowHitCooldownSeconds = 5;

    /** 商店【无处可逃】的价格。默认 200（投稿原文）。买下即立刻显形，不进背包。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fogShadowNowhereToRunPrice = 200;

    /** 商店【开锁器】的价格。默认 100（宿主各职业里开锁器普遍 80–100）。设为 0 = 不上架。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fogShadowLockpickPrice = 100;

    /** 非显形时是否消去脚步声与疾跑粒子。投稿原文没写，但看不见却听得见会很出戏。默认开。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fogShadowFootstepVanish = true;

    /** 被雾影"抓住"强制转头时的视野拉近倍率（%）。100 = 不拉近。默认 200 = 2 倍。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 100, max = 500)
    public int fogShadowStareZoomPercent = 200;

    /** 隐匿状态下挨了一下时，自己身上的缓慢 IV 持续秒数。默认 30（半分钟）。0 = 不上。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int fogShadowHiddenHitSlownessSeconds = 30;

    /** 显形时黑烟的浓度（%）。100 = 默认量。嫌糊就调小，嫌不够吓人就调大。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 400)
    public int fogShadowSmokeDensityPercent = 100;

    /**
     * 隐匿（没显形）时雾影自己<b>说不出话</b>。默认开。
     *
     * <p>投稿原文只写了显形期间"你的声音可以被他人听见"，反过来就是平时听不见。
     * 实现照搬宿主<b>静语者</b>那套：{@code VOICE_SILENCE}（语音聊天直接被
     * {@code NoellesrolesVoiceChatPlugin} 掐掉）+ {@code CHAT_BAN}（打字也发不出去），
     * 两个都是隐匿态每秒续期、一显形立刻摘掉。</p>
     */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fogShadowMuteWhileHidden = true;

    /**
     * 雾影自己开透视时的<b>最大距离</b>（格）。默认 10，与宿主强盗一致；0 = 不限距离。
     *
     * <p>宿主强盗就是这么写的（"杀手直觉只能透视半径10格内的玩家"），实现在
     * {@code InstinctManager.getDefaultKillerAliveInstinct} 里一句距离判断。我方走
     * {@code InstinctType.customWithFunction}：超距就返回 {@code NONE}，宿主看到 NONE
     * 直接不画高亮。</p>
     */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int fogShadowInstinctRange = 10;

    /**
     * 雾影眼里其他玩家的皮肤是否<b>整个换位</b>（A 顶着 B 的脸，谁都不是自己）。默认开。
     *
     * <p>观感照"理智见底"来：人还是人，只是对不上号。<b>显形期间不打乱</b>——那几秒他现出身形，
     * 也就看清了；隐回去时重新洗一次牌。只影响雾影自己那一块屏幕，别人看到的还是正常皮肤，
     * 名字牌也不动——要认人还得凑近了看名字。</p>
     */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fogShadowScrambleSkins = true;

    /**
     * 显形期间，落进雾影视野的人理智值<b>归零</b>，显形结束时原样还回去。默认开。
     *
     * <p>和【恐惧】那条按倍率慢慢掉的不是一回事：这条是一眼看见就见底，属于"被吓傻了"，
     * 人走了神智就回来。归还的是<b>撞见那一刻</b>的值，中途因注视掉的那部分照扣不误
     * （记在待归还的那份里），所以不会出现"显形一结束反而回血"。</p>
     */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fogShadowManifestSanZero = true;

    /**
     * 雾影自己开透视时，其他玩家的高亮颜色。<b>默认纯黑</b>——这是用户定的观感，
     * 与他一身黑雾是一套的。
     *
     * <p>之所以要单开一个配置项而不是直接沿用宿主小丑那套"按旁观者职业色"
     * （{@code OBSERVER_ROLE_COLOR}）：那取的是<b>雾影自己</b>的职业色 070707，
     * 而我方角色的 COLOR 都是 24 位写法、alpha 为 0，当 ARGB 用会变成全透明。
     * 也不能改用"按目标职业色"：那等于把全场职业白送给他。</p>
     */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.ColorPicker
    public int fogShadowInstinctColor = 0x000000;

    /** 显形时抽到彩蛋皮肤的<b>基础</b>概率（%）。默认 5。设为 0 且增量也为 0 = 彻底关掉彩蛋。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int fogShadowEggChance = 5;

    /** 没抽中彩蛋时，下一次概率的增量（%）。默认 5，即 5→10→15…，抽中后归零。 */
    @ConfigEntry.Category("fog_shadow")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int fogShadowEggPityStep = 5;

    // ==================== 凑so（bad_soyokokoda） ====================

    /** 凑so 的体力（秒）——最多能连续跑多久。投稿表 I 列填 10。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int badSoyokokodaSprintSeconds = 10;

    /**
     * 开局白送几发普通马格南。默认 <b>0</b>（按投稿：初始物品只有狙击枪和倍镜）。
     *
     * <p>注意这意味着他<b>开场打不出任何一枪</b>：一发子弹 125，开局只有 100 金币、
     * 被动收入 60 秒 5 块。前期是纯潜伏。觉得太苦就调成 1（与宿主特警一致）或 2（打满弹仓）。</p>
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 16)
    public int badSoyokokodaStartingBullets = 0;

    /** 手持狙击枪时给自己的缓慢<b>等级</b>（游戏内显示的那个数）。0 = 不上。默认 1。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5)
    public int badSoyokokodaHeldSlownessLevel = 1;

    /** 用狙击枪击杀之后，枪要冷却多久（秒）。默认 60。0 = 不额外冷却（只剩宿主那 4 秒）。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int badSoyokokodaKillCooldownSeconds = 60;

    /** 普通马格南开火后自身高亮几秒（全场穿墙可见）。默认 3。0 = 不高亮。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int badSoyokokodaShotHighlightSeconds = 3;

    /**
     * <b>穿墙</b>马格南开火后自身高亮几秒。默认 8。
     *
     * <p>投稿里这个数写了两遍且不一致（职业描述 8 秒、新增物品 6 秒），用户裁定按 8 秒。</p>
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int badSoyokokodaPiercingHighlightSeconds = 8;

    /**
     * 普通 / 穿墙枪声的音量。默认 20 —— 客户端的可听半径约等于 16 × 音量，
     * 也就是 320 格，任何一张列车图上都是"全图听得见"。
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int badSoyokokodaShotSoundVolume = 20;

    /** 消音马格南的枪声传多远（格）。默认 6。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 64)
    public int badSoyokokodaSilencedRadius = 6;

    /** 命中多远以外的人会无视其护盾（格）。默认 50，与宿主狙击枪一致。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int badSoyokokodaShieldBypassRange = 50;

    /** 【隐匿行踪】的冷却（秒）。默认 120。改完即时生效。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int badSoyokokodaSkillCooldownSeconds = 120;

    /** 【隐匿行踪】平时的隐身时长（秒）。默认 10。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int badSoyokokodaVanishSeconds = 10;

    /** 【隐匿行踪】在<b>高亮期间</b>按下时的隐身时长（秒）。默认 5。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int badSoyokokodaShortVanishSeconds = 5;

    /** 【隐匿行踪】脱身时附带的加速持续秒数。默认 3。0 = 不给。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int badSoyokokodaEscapeSpeedSeconds = 3;

    /** 【隐匿行踪】脱身时那段加速的<b>等级</b>（游戏内显示的那个数）。默认 2。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 5)
    public int badSoyokokodaEscapeSpeedLevel = 2;

    /**
     * 【隐匿行踪·急行】脱身时<b>返还击杀冷却</b>的百分比（第 270 项，用户 2026/10/2）。默认 50。
     *
     * <p>口径原文："击杀后的【隐匿行踪·急行】新增效果，返还击杀冷却的 50%，可配置。"
     * ——杀完人之后那把狙击枪会进 {@code badSoyokokodaKillCooldownSeconds}（默认 60 秒）的冷却，
     * 而这期间自己正被高亮照着、技能栏显示的就是【隐匿行踪·急行】；此时按技能脱身，
     * 除了原有的短隐身 + 加速，再把那份冷却的<b>剩余时间</b>按这个百分比抹掉。</p>
     *
     * <p>写法与【化身…】的 {@code pigBoConvertedKillCooldownReturnPct}、小骑士三四的
     * {@code sansiSixthSenseCooldownReturnPct} 完全一致（都是"剩余刻数 × 百分比"）：
     * {@code 100} = 直接把击杀冷却清干净，{@code 0} = 关掉这条效果。
     * 亡命凑so 击杀后本来就没有冷却，所以这条对它天然无影响。</p>
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int badSoyokokodaHasteKillCooldownReturnPct = 50;

    /**
     * 【隐匿行踪·代偿】（第 134 项）：上一次射击<b>没打死任何人</b>时，下一次使用技能给出的
     * 马格南子弹数。默认 1。
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 8)
    public int badSoyokokodaCompensationBullets = 1;

    /**
     * 【隐匿行踪·代偿】：隐身与"抹掉高亮"的持续时长（<b>刻</b>）。默认 50 = 2.5 秒。
     *
     * <p>这里用刻而不是秒，是因为口径点名的就是 2.5 秒这个半秒值。
     * 这 50 刻过去之后，原来的高亮会<b>按剩余时间接着走完</b>。</p>
     */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int badSoyokokodaCompensationVanishTicks = 50;

    /** 【隐匿行踪·代偿】用掉之后技能进入的冷却（秒）。默认 60（常规是 120）。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int badSoyokokodaCompensationCooldownSeconds = 60;

    /** 商店：普通马格南子弹的价格。默认 90（用户裁定，投稿表 L 列原为 125）。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int badSoyokokodaMagnumPrice = 90;

    /** 商店：消音马格南的价格。默认 175。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int badSoyokokodaSilencedMagnumPrice = 175;

    /** 商店：穿墙马格南的价格。默认 340。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int badSoyokokodaPiercingMagnumPrice = 340;

    /** 商店：贯穿马格南的价格。默认 125。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int badSoyokokodaPenetratingMagnumPrice = 125;

    /** 开贯穿马格南后自身高亮几秒。默认 6。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int badSoyokokodaPenetratingHighlightSeconds = 6;

    /** 商店：开锁器的价格。默认 80。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int badSoyokokodaLockpickPrice = 80;

    /** 商店：撬棍的价格。默认 35。 */
    @ConfigEntry.Category("bad_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int badSoyokokodaCrowbarPrice = 35;

    // ==================== 亡命凑so（loose_soyokokoda，Bug 修复 187） ====================
    // 独立配置原则（用户定稿 1）：亡命凑so 与恋跳恋的配置独立成类目，
    // 不被原型职业（凑so）的配置影响；恋跳·古明地恋按此预留（本轮无新字段则不设空类目）。

    /**
     * 亡命凑so【隐匿行踪】<b>平时</b>路径"不被直觉透视"的时长（秒）。默认 10。
     *
     * <p>Bug 修复 172 起亡命凑so 的平时路径就不再隐身、改为不被直觉透视；其时长此前
     * 读的是凑so 的 {@code badSoyokokodaVanishSeconds}，Bug 修复 187 起改读本字段。</p>
     */
    @ConfigEntry.Category("loose_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int looseSoyokokodaVanishSeconds = 10;

    /** 亡命凑so 开枪后【隐匿行踪·急行】的窗口时长（秒），窗口内按技能 = 加速。默认 5。 */
    @ConfigEntry.Category("loose_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 30)
    public int looseSoyokokodaHasteWindowSeconds = 5;

    /** 窗口内按技能附带的加速持续秒数。默认 5。0 = 不给。 */
    @ConfigEntry.Category("loose_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int looseSoyokokodaHasteSpeedSeconds = 5;

    /** 窗口内按技能那段加速的<b>等级</b>（游戏内显示的那个数）。默认 1。 */
    @ConfigEntry.Category("loose_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 5)
    public int looseSoyokokodaHasteSpeedLevel = 1;

    /** 亡命凑so【隐匿行踪】的冷却（秒）。默认 30——独立于凑so 的冷却配置（Bug 187，1.12.2.25 下调）。 */
    @ConfigEntry.Category("loose_soyokokoda")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int looseSoyokokodaSkillCooldownSeconds = 30;

    // ==================== 雾影·改（fog_shadow_v2） ====================

    /** 【显形】的价钱。默认 100（投稿原文）。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fog2ManifestCost = 100;

    /** 【显形】持续几秒。默认 6。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int fog2ManifestSeconds = 6;

    /** 【显形】冷却。默认 30 秒。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int fog2ManifestCooldownSeconds = 30;

    /**
     * 被显形盯住的人，理智掉得比自然衰减快多少<b>倍</b>。默认 2，可填小数，有效范围 0~20。
     *
     * <p>宿主的自然衰减是"满理智 6 分钟掉完"，所以默认的 2 + 2 + 2 = 6 倍
     *（雾影 + 两个贴身残像）约合<b>一分钟清空</b>一个满理智的人。
     * 投稿原文要的是 6 秒（总倍率 60），实测太快，按用户裁定压到这个量级。</p>
     *
     * <p><b>是 double 不是 int</b>：用户要能调小数。AutoConfig 对浮点字段只给纯输入框，
     * {@code @ConfigEntry.BoundedDiscrete} 只认整数类型，所以上限不由界面把关——
     * 读取处统一走 {@link com.mozzarella.role.FogShadow2Logic} 的钳制。</p>
     */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public double fog2ManifestDrainMultiplier = 2.0;

    /** 每个身边的残像再往上叠多少倍理智衰减。默认 2，可填小数，有效范围 0~20，与上一项配套。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 20)
    public double fog2AfterimageDrainMultiplier = 2.0;

    /**
     * 身边有多个残像时，上一项<b>叠不叠加</b>。默认关（不叠加）。
     *
     * <p>关：站在三个残像中间也只按一份算。开：几个残像就乘几倍——这是 1.11.14.x 之前的行为，
     * 投稿原本要的"雾影 + 双残像"正是靠叠加凑出来的。</p>
     */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fog2AfterimageDrainStacks = false;

    /** 残像的理智光环半径（格）。默认 5。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 32)
    public int fog2AfterimageAuraRange = 5;

    /** 【恐惧】：显形结束后，目标还有几秒用不了任何东西。默认 3。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int fog2ItemBanAfterSeconds = 3;

    /** 【散形】：显形后带几秒的临时护盾。默认 15。0 = 不给盾（散形也就不会触发）。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int fog2ShieldSeconds = 15;

    /** 【散形】被打破后隐身几秒。默认 10。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int fog2ScatterInvisibleSeconds = 10;

    /** 【蔓延】的价钱。默认 75。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fog2SpreadCost = 75;

    /** 【蔓延】两次<b>右键尸体</b>之间的间隔（1.11.16.0 起蔓延不是技能了）。默认 60 秒。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int fog2SpreadCooldownSeconds = 60;

    /** 【蔓延】一局至多用几次。默认 2。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int fog2SpreadMaxUses = 2;

    /** 【蔓延】要求尸体凉了多少秒。默认 60。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int fog2SpreadCorpseAgeSeconds = 60;

    /** 【替形】的商店标价（1.11.14.0 起是商店条目，不再是技能）。默认 50。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fog2SwapCost = 50;

    /** 【替形】两次<b>购买</b>之间的间隔。默认 30 秒（投稿没写，取个与显形同级的数）。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int fog2SwapCooldownSeconds = 30;

    /** 【替形】过几秒再对调回来——下限。默认 9。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fog2SwapBackMinSeconds = 9;

    /** 【替形】过几秒再对调回来——上限。默认 12。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int fog2SwapBackMaxSeconds = 12;

    /**
     * 每几名玩家让获胜所需恐惧值 +1。默认 4（投稿原文）。
     *
     * <p>恐惧值只有一种来源：<b>在显形期间被你把理智打到 0 的人</b>，每人只算一次。
     * 所以 12 人局需要 3 个人在你面前崩掉。</p>
     */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 20)
    public int fog2PlayersPerFear = 4;

    /** 雾影死后，残像还有几秒能摸尸接班；也是"场上没有雾影"后残像消散的倒计时。默认 5。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int fog2SuccessionSeconds = 5;

    /** 商店：开锁器的价格。默认 80（投稿表 L 列）。0 = 不上架。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int fog2LockpickPrice = 80;

    /** 雾影 / 残像开透视时，别人身上的高亮颜色。默认纯黑，与旧雾影一致。 */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.ColorPicker
    public int fog2InstinctColor = 0x000000;

    /**
     * 第 137 项（用户 2026/9/30）：<b>雾影残像</b>在雾影自己的直觉里用的高亮色。默认深灰（#404040）。
     *
     * <p>雾影的直觉把所有人画成同一个颜色（默认纯黑），残像混在里面根本认不出来；
     * 这一条只改"目标是残像"的那一格，于是雾影一眼能看出"那具影子是自己人"。</p>
     */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    // 第 167 项（用户 9/30 实测）：颜色项要走取色器，而不是让人填数字——与其它颜色配置一致
    @ConfigEntry.ColorPicker
    // 第 191 项（用户 10/1）：默认色从深灰 #404040 改成浅灰，免得和"黑"（不是自己人）分不清
    // 第 223 项（用户 10/1 复查）：浅灰再压深一档到标准中灰 #808080
    public int fog2AfterimageInstinctColor = 0x808080;

    /**
     * 第 137 项（用户 2026/9/30）：<b>雾影阵营</b>的独立语音频道（Simple Voice Chat 分组）。
     *
     * <p>组内互相无视距离；只放"当前持有雾影（或雾影残像）职业且存活"的人，
     * 死亡 / 退场 / 换职业即离开频道。没有装 SVC 时本项无效（整段静默跳过）。</p>
     */
    @ConfigEntry.Category("fog_shadow2")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean fog2VoiceChannelEnabled = true;


    // ==================== 蛆（修饰符） ====================

    /** 【蛆】的爬行速度（占原作基础速度 0.3 的百分比）。默认 60——原速在第一人称下太快了。 */
    @ConfigEntry.Category("worm")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 10, max = 200)
    public int wormSpeedPercent = 60;

    /** 【蛆】头顶是否显示死者的名字。默认开——它本来就顶着人家的脑袋，藏名字没意义。 */
    @ConfigEntry.Category("worm")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean wormShowName = true;

    /**
     * 【蛆】区状态下是否保留<b>旁观者透视</b>。默认<b>关</b>。
     *
     * <p>开 = 操控区期间照常看得见直觉轮廓（等同普通旁观者的观战工具）；
     * 关（默认）= 只要玩家正维持着"区"的状态，就<b>屏蔽</b>他自己的直觉透视轮廓；
     * 一旦停止当区（Shift 松手 / 区被打死消失 / 掉线），透视立刻恢复。
     * 与是否处于旁观者模式无关，只看"此刻是不是在当区"。</p>
     */
    @ConfigEntry.Category("worm")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean wormSpectatorXray = false;

    // ==================== 【列车的酒】修饰符 ====================

    /** 【列车的酒】bgm 能被听见的范围（格）：这个距离内满音量，往外 1.5 格内淡出，再远就听不见。默认 3。 */
    @ConfigEntry.Category("train_wine")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int trainWineRadius = 3;

    /** 【列车的酒】上头持续多久（秒）：bgm 与果冻弹跳一起持续这么久。bgm 每段 24 拍（约 11 秒），更长时按拍循环。默认 7（用户 2026/10/24）。 */
    @ConfigEntry.Category("train_wine")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int trainWineDurationSeconds = 7;

    /** 【列车的酒】上头期间每再喝一杯，延长多少秒（0 = 不延长）。默认 3（用户 2026/10/24）。 */
    @ConfigEntry.Category("train_wine")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int trainWineExtendSeconds = 3;

    /** 【列车的酒】一次上头最多能延长几次：0 = 不限（默认），1~10 = 次数（用户 2026/10/24）。 */
    @ConfigEntry.Category("train_wine")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int trainWineMaxExtends = 0;

    /** 【列车的酒】两杯之间最多隔多久（秒）算"连喝"。默认 5（投稿原文"五秒内喝下两杯"）。 */
    @ConfigEntry.Category("train_wine")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int trainWineWindowSeconds = 5;

    /** 遁影结束时是否自动打开半径内的列车门（1.13.0.5）。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowOpenDoors = true;

    /** 遁影结束时自动开门的半径（格，列车门 SmallDoor）。默认 3。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 32)
    public int judasShadowOpenDoorRadius = 3;

    /** 遁影结束后的"无碰撞体积"是否延迟消失（1.13.0.5）。默认开。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean judasShadowNoCollideLinger = true;

    /** 遁影结束后"无碰撞体积"再多保留几秒。默认 3。 */
    @ConfigEntry.Category("judas")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int judasShadowNoCollideLingerSeconds = 3;

    // ==================== 佐伯米莉亚 ====================
    /** 【魔法·互换】：技能键要按住多少秒才成。默认 10（1.13.0.5 由 5 上调，避免"立刻判定不可互换"泄露目标身份）。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 30)
    public int saekiMiriaChargeSeconds = 10;

    /** 【魔法·互换】：一次互换持续多少秒，到点强制换回。默认 90（投稿点名要可配的就是这个）。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 5, max = 600)
    public int saekiMiriaSwapSeconds = 90;

    /** 【魔法·互换】：能对多远的人用（格）。隔着墙也算数。默认 4（投稿）。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int saekiMiriaRange = 4;

    /** 【魔法·互换】：一次互换结束后隔多少秒才能再用。默认 0——投稿没提冷却。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int saekiMiriaCooldownSeconds = 0;

    /**
     * 【魔法·互换】：使用一次【互换】花费多少金币（互换<b>成立</b>时扣除）。默认 200；0 = 免费。
     *
     * <p>按下技能键（开始蓄力）时就会检查余额：不够则当场提示且不进入施法；蓄力期间若余额被花掉，
     * 蓄满那刻再查一次，不够则作废（退冷却）且不互换——绝不会出现"换了人却没扣钱"。</p>
     */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int saekiMiriaSkillCost = 200;

    /**
     * 【魔法·互换】：连整包物品一起换吗。默认<b>开</b>（1.13 计划：互换含物品与金币）。
     *
     * <p>开着更接近"换了个人"：凶器随职业走。关着则新米莉亚顶着平民职业却还拿着自己那把刀，
     * 而米莉亚接过来的杀手职业不附带凶器。</p>
     */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean saekiMiriaSwapItems = true;

    /** 【魔法·互换】：连金币一起换吗。默认<b>开</b>（1.13 计划）。与"是否连物品一起换"各管各的。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean saekiMiriaSwapBalance = false;

    /**
     * 【互换】一旦成立，双方有多少秒"说不出话"（禁打字 + 禁语音，与宿主静语者同套效果）。
     * 默认 10；0 = 不静音。
     *
     * <p>互换把职业与皮肤都送了出去，若双方当场开麦/打字对上口径，"瞒天过海"就白换了——
     * 这 10 秒是留给身份落地的。</p>
     */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int saekiMiriaSwapMuteSeconds = 10;

    /** 【互换·未完成的心愿】：本局累计死亡多少人之后才可用。默认 6；0 = 一开始就能用。 */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 30)
    public int saekiMiriaWishDeaths = 6;

    /**
     * 【互换·未完成的心愿】：被带回来的人<b>是否保留自己的身份</b>。默认<b>关</b>。
     *
     * <p>关：照【互换】那套办——被复活者承接米莉亚的职业、修饰符、皮肤与位置（物品与金币
     * 另看上面两个开关），米莉亚本人死亡。开：只是"把人拉回来"——保留原职业、原物品、
     * 原金币，在尸体处回到对局。</p>
     */
    @ConfigEntry.Category("saeki_miria")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean saekiMiriaWishInheritIdentity = false;

    // ==================== 富士犯（oil_can_apples） ====================

    /**
     * 富士犯商店【开锁器】的价格。默认 100（与宿主给纵火犯的那条同价）。
     * 设为 0 = 不上架（富士犯的商店就只有这一条，等于没有商店）。
     */
    @ConfigEntry.Category("oil_can_apples")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int oilCanApplesLockpickPrice = 100;

    /**
     * 富士犯手里那件"红富士"（汽油桶的替身模型）在<b>手持时</b>的放大倍数。默认 2.0。
     *
     * <p>用户 2026/10/3："富士犯的苹果太小了，给手持的那个苹果放大 2 倍"——
     * 随后改成可配置项，并把上限放宽到 {@code 16}（用户原话："想看点神秘的"）。
     * 只有"汽油桶 → 苹果"这一路的手持模型会乘这个倍数（第一/第三人称左右手），
     * GUI 图标、掉落物、展示框、头上都不变；地图上真正的苹果（"苹果 → 汽油桶"那一路）也不受影响。</p>
     *
     * <p>{@code 1.0} = 原版苹果大小。**位置与角度完全照汽油桶那份**（用户 2026/10/3 口径），
     * 所以这一件"苹果"举在手里的姿势与纵火犯举汽油桶一模一样。</p>
     *
     * <h3>顺带影响喂食距离（用户 2026/10/3）</h3>
     * <p>"调大苹果的大小也会增加苹果的接触距离，每放大 1 倍，增加 1 格"——
     * 倍率 2.0 时喂食距离 4 格、3.0 时 5 格。实现走原版的
     * {@code Attributes.ENTITY_INTERACTION_RANGE}（客户端准星与服务端两道校验都读它），
     * 加成 = 倍率 − 1，只在他<b>手里拿着红富士</b>时挂着（见 {@code OilCanApplesLogic#syncReach}）。</p>
     */
    @ConfigEntry.Category("oil_can_apples")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 16)
    public double oilCanApplesHeldAppleScale = 2.0;

    // ==================== 维蕾塔（vileta） ====================
    // 机制与口径见 docs/roles/维蕾塔.md；下面每个字段都对应那边的一处数值。

    /**
     * 维蕾塔是否<b>开放使用</b>（用户 2026/10/16："默认禁用维蕾塔，当前未测试完毕，不开放使用"）。
     *
     * <p>默认 <b>false</b>：角色<b>根本不注册</b>，于是随机分配 / 轮选 / 志愿者 / 自定义职业
     * 任何一条路都拿不到她；要测试就把这项改成 true <b>并重启游戏</b>（角色注册发生在模组初始化，
     * 改完当场不生效）。</p>
     */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean viletaEnabled = false;

    /** 「迷魇水晶」售价（金币）。默认 400。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5000)
    public int viletaCrystalPrice = 400;

    /** 水晶使用后的冷却（秒）。默认 60。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int viletaCrystalCooldownSeconds = 60;

    /** {@code <厄运缭绕>} 持续（秒）。默认 20。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 600)
    public int viletaCurseSeconds = 20;

    /** 同一名玩家单局内至多被指定的次数。默认 2。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 20)
    public int viletaDesignationMax = 2;

    /** 光环半径（格）：其余玩家在这个范围内才会被雷劈。默认 5。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public double viletaAuraRadius = 5.0;

    /** 光环触发需要的持续时长（秒）。默认 3。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int viletaAuraTriggerSeconds = 3;

    /** 雷劈后的发光时长（秒）。默认 5。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int viletaGlowSeconds = 5;

    /**
     * 受厄运者的深紫轮廓要不要<b>穿墙显示</b>。默认 false = 需要真的看得见（隔着玻璃、水这类
     * 不挡视线的方块也算看得见），关掉的是"隔墙看轮廓"。
     */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    public boolean viletaCurseGlowThroughWalls = false;

    /** {@code <厄运缭绕>} 结束时给受影响者物品加的冷却（秒）。默认 20。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int viletaCurseEndItemCooldownSeconds = 20;

    /** {@code <厄运缭绕>} 结束时扣的金币。默认 50。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int viletaCurseEndCoinPenalty = 50;

    /** 受厄运者的移速惩罚（百分比，20 = −20%）。默认 20。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 90)
    public int viletaCurseMoveSpeedPercent = 20;

    /** 受厄运者的可视距离倍率（百分比，50 = −50%）。默认 50。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 10, max = 100)
    public int viletaCurseViewDistancePercent = 50;

    /** 【沉沦迷魇】花费（金币）。默认 300。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 5000)
    public int viletaSkillCost = 300;

    /** 【沉沦迷魇】冷却（秒）。默认 30。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int viletaSkillCooldownSeconds = 30;

    /** 【沉沦迷魇】透视时长（秒）。默认 5。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 60)
    public int viletaXraySeconds = 5;

    /** 【沉沦迷魇】透视半径（格）。默认 5。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public double viletaXrayRadius = 5.0;

    /** 【靡咒失地】冷却（秒）。默认 60。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int viletaFieldCooldownSeconds = 60;

    /** 【靡咒失地】半径（格）。默认 10。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public double viletaFieldRadius = 10.0;

    /** 【靡咒失地】触发所需的范围内玩家人数。默认 4。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int viletaFieldMinPlayers = 4;

    /** 【靡咒失地】扣的理智（百分比，按上限）。默认 25。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int viletaFieldMoodPercent = 25;

    /** 【靡咒失地】扣的金币。默认 25。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int viletaFieldCoinLoss = 25;

    /** 【靡咒失地】维蕾塔获得的金币。默认 50。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1000)
    public int viletaFieldCoinGain = 50;

    /** 【靡咒失地】是否把维蕾塔自己也算进"范围内的玩家"。默认关（待用户确认）。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    public boolean viletaFieldIncludesSelf = false;

    /** 【迷魇之主】：好人阵营存活人数大于这个值时不能使用/拾取左轮手枪。默认 2。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 32)
    public int viletaRevolverInnocentThreshold = 2;

    /** 【迷魇缚茧】：凶手被施加的 {@code <厄运缭绕>} 时长（秒）。默认 10。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 600)
    public int viletaKillerCurseSeconds = 10;

    /** 【迷魇缚茧】：好人凶手掉落的左轮不可拾取时长（秒）。默认 60。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int viletaGunLockSeconds = 60;

    /** 【晦夜囚魇】：受厄运者能看见维蕾塔的距离（格）。默认 16。 */
    @ConfigEntry.Category("vileta")
    @ConfigSync
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public double viletaCursedSeesViletaRadius = 16.0;

    // ==================== 绝境信徒（第 170 项） ====================

    /** 是否启用"绝境信徒"的主动发放（好人方人数 + 剩余时间 + 仅剩一名杀手）。默认开。 */
    @ConfigEntry.Category("desperate_faith")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean desperateFaithGrantEnabled = true;

    /** 触发所需的<b>好人方存活人数</b>下限。默认 8。 */
    @ConfigEntry.Category("desperate_faith")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 40)
    public int desperateFaithGoodThreshold = 8;

    /**
     * 触发所需的<b>剩余时间</b>上限（秒）。默认 300（剩余 5 分钟以内）。
     *
     * <p>第 255 项（用户 10/2 复核后更正）：判据就是"<b>剩不到 5 分钟</b>"——
     * 用户原话"的确是剩不到 5 分钟，原本是对的"。读宿主 {@code SREGameTimeComponent#getTime()}
     * （**剩余**刻数）。一度按"已进行时间"实现过，现已回退；字段名也随之回到
     * {@code desperateFaithMaxRemainingSeconds}（这样老 {@code config/mozzarella.json} 里的值继续有效）。</p>
     */
    @ConfigEntry.Category("desperate_faith")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1800)
    public int desperateFaithMaxRemainingSeconds = 300;

    // 第 194 项（用户 10/1）：`desperateFaithGrantNotice`（是否给发放提示）已删除——
    // 宿主在修饰符真正生效时会自己提示持有者，我们不再自己发一条。

    // ==================== 外卖员（meituan） ====================

    /**
     * 外卖员商店里【接单机】的售价（默认 50）。0 = 不上架。
     *
     * <p>接单机开局自带一把，这里是给弄丢的人补一把的价。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int meituanOrderAcceptorPrice = 50;

    /** 【超时】送单时间的基础秒数（死线 = 进行中订单数 × 每单秒数 + 基础秒数）。默认 20。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int meituanOrderBaseSeconds = 20;

    /** 【超时】进行中订单数（X）每单增加的秒数。默认 10。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int meituanOrderPerOrderSeconds = 10;

    /** 【超时】食物/饮品取货单额外增加 X×该秒数。默认 10。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 60)
    public int meituanPickupExtraPerOrderSeconds = 10;

    /**
     * 【超时】外卖员<b>自己的各笔订单是否独立计时</b>。默认<b>关</b>。
     *
     * <p>开 = 每笔订单各自从<b>接单时刻</b>起算固定工期，互不影响（例：A 单 40 秒，配送 5 秒后接到 B 单，
     * 此时 A 剩 35 秒、B 有 40 秒）。</p>
     * <p>关（默认）= 沿用现状：同一名外卖员的<b>所有订单共享一份</b>配送时间，接新单会在现有到期时刻上
     * 追加本单增量，并把名下旧单一起顺延（几名外卖员之间本来就是各算各的）。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanIndependentDeliveryTime = false;

    /** 【折扣券】订单机价格 = 商店价 × (100 - 该值) / 100，向下取整。默认 25 = 商店价的 75%（1.13 计划）。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int meituanDiscountPercent = 25;

    /**
     * <b>【报酬百分比】</b>外卖员交付后实际入账 = 订单金额 × 该百分比 / 100（向下取整）。
     * 默认 <b>25</b>（顾客实付金额不变，外卖员只拿四分之一；1.13.2.12 由"全额入账"改为此口径）。
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int meituanRewardPercent = 25;

    /** 【超时】超时后每秒扣除的金币（默认多单同时超时只扣一份）。默认 1。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int meituanOvertimePenaltyCoins = 1;

    /**
     * 【超时】超时扣款是否<b>按超时订单数叠加</b>。默认<b>关</b>。
     *
     * <p>开 = 每秒扣款 = {@link #meituanOvertimePenaltyCoins} × 当下超时的订单数（多单同时超时按份数累加）；
     * 关（默认）= 无论同时超时几笔，每秒只扣一份。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanOvertimePenaltyStacks = false;

    /**
     * <b>【超时扣款递增】</b>连续超时下，每次扣款比上次多扣这么多金币。默认 <b>1</b>
     * （即 1、2、3、4、5…），设 0 = 关闭递增，回到每次都扣固定值。
     *
     * <p>递增只在该外卖员<b>连续超时</b>时生效：他名下不再有超时订单（订单完成/作废）就归零，
     * 下次超时重新从「基础扣款」起算。与「超时扣款叠加」互不影响：叠加决定<b>基数</b>，
     * 本项决定<b>基数之上的累加</b>。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int meituanOvertimePenaltyEscalation = 1;

    /**
     * <b>【拒单门槛】</b>当「最佳顾客」的完成订单总价达到该金额（金币）后，外卖员获得
     * <b>拒绝最佳顾客以外订单</b>的权利。默认 <b>500</b>；设 0 = 关闭拒单（任何情况都得接单）。
     *
     * <p>拒单会让外卖员<b>失去职业操守</b>：此后不再免疫致死，被击杀还会被送回出生房间，
     * 并且不再接凶手所属阵容的订单（见 {@code MeituanOrders} / {@code MeituanDelivery}）。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100000)
    public int meituanRejectOrderMinAmount = 500;

    /**
     * <b>【直觉高亮】</b>外卖员在<b>杀手直觉</b>中显示为自身职业色高亮（黄绿 {@code #E1E347}），
     * 相当于对外暴露自己的位置。默认<b>关</b>（关掉时杀手直觉里不给外卖员任何特殊高亮）。
     *
     * <p>实现见 {@code MeituanInstinctHighlightMixin}：在宿主 {@code InstinctManager#getInstinctHighlight}
     * 的 HEAD 上，对外卖员这个目标直接给出职业色。死亡 / 旁观状态不干预，仍走宿主自己的分支。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanInstinctHighlight = false;

    /** 【保密发货】是否得知下单玩家。关掉后透视轮廓照旧，只是 HUD 不显示顾客名。默认关。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanKnowCustomer = false;

    /**
     * <b>【隐藏货物信息】</b>：外卖员的右侧订单 HUD 与交付提示都不显示<b>普通订单</b>送的到底是什么，
     * 默认<b>开</b>。取货订单（食物 / 饮料）不受影响，照旧显示货物与「已取货：X」。
     *
     * <p>实现是<b>服务端不下发</b>：普通订单同步给外卖员的那份快照里连货物栈都不带
     * （只留一个 {@code goodsHidden} 标记），所以客户端是真的无从得知，而不是"发下来了但不画"。
     * 服务端自身的交付、被窃判定、作废回收全部照旧使用订单里的真实货物，逻辑不受影响。</p>
     */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanHideGoodsInfo = true;

    /** 无人下单时的胜利判定。默认 false = 不胜；true = 跟随平民阵营获胜。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanWinWithNoOrders = false;

    /** 订单作废时退给顾客的实付百分比。默认 0 = 不退款。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int meituanRefundPercent = 0;

    /** 外卖摩托是否允许其他职业骑乘。默认 false = 仅外卖员。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanMotorcycleOthersCanRide = false;

    /** 每名外卖员场上最多能放几辆摩托。默认 1。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 3)
    public int meituanMotorcycleMaxCount = 1;

    /** 送单（身负进行中订单）时是否可被击杀。默认 false = 免死（掉车/挂机除外）。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanKillableWhileDelivering = false;

    /** 订单机「食物」售价（未打折）。默认 40。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int meituanFoodPrice = 80;

    /** 订单机「饮品」售价（未打折）。默认 40。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int meituanDrinkPrice = 80;

    /** 外卖员商店里「外卖摩托」的售价。默认 250。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 500)
    public int meituanMotorcyclePrice = 250;

    /** 订单列表是否显示与雇主的实时距离（单位米，向下取整）。默认开。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanShowDeliveryDistance = true;

    /** 雇主已下单后还能不能再下一单。默认关——一笔未完成订单期间订单机不可用。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanAllowRepeatOrders = false;

    /** 订单完成后的订单机冷却（秒）。0 = 无冷却。默认 60。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 300)
    public int meituanOrderMachineCooldownSeconds = 60;

    /** 订单作废（超时/顾客死/外卖员死/对局结束）时是否也进入订单机冷却。默认关。 */
    @ConfigEntry.Category("meituan")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean meituanVoidOrderCooldown = false;

    // ==================== 远野汉娜（tono_hanna） ====================

    // 体力时长不再做成配置项（1.14.0.0-alpha.22 第 78 项）：
    // 汉娜的体力就用普通平民的标准值（TMMRoles.CIVILIAN_MAX_SPRINT_TICKS = 10 秒）。
    // 想调手感请调下面三条"消耗倍率"。

    /** 【飘浮】空手时的体力消耗倍率（百分比）。默认 150 ＝ ×1.5。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 25, max = 500)
    public int tonoHannaDrainPctNoBroom = 150;

    /** 【飘浮】手持（主手或副手）普通扫帚时的体力消耗倍率（百分比）。默认 125 ＝ ×1.25。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 25, max = 500)
    public int tonoHannaDrainPctBroom = 125;

    /** 【飘浮】手持魔法扫帚时的体力消耗倍率（百分比）。默认 75 ＝ ×0.75。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 25, max = 500)
    public int tonoHannaDrainPctMagicBroom = 75;

    /**
     * 【飘浮】的水平速度（百分比，100 ＝ 原版"飞行速度"那一档）。默认 100。
     *
     * <p>飘浮时人在空中，原版给的横向加速度就是 {@code Abilities#getFlyingSpeed}（默认 0.05，
     * 与创造模式飞行同一档）；这里按百分比缩放它。按原版移动公式估算：
     * 100 ＝ 约 11 格/秒，而疾跑（SRE 的 0.1 加速度、地面摩擦）约 4.4 格/秒，
     * 也就是<b>默认速度大约是疾跑的 2.5 倍</b>。想更贴地就把这个值调小（例如 45 ≈ 疾跑）。</p>
     */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 25, max = 300)
    public int tonoHannaFloatSpeedPct = 100;

    /**
     * 【飘浮】的冷却（秒）。默认 10。
     *
     * <p>口径（1.14.0.0-alpha.21 第 67 项起）：开关技能本身<b>不</b>进冷却，技能栏一直显示就绪；
     * 只有体力耗尽被强制中断时才上这条冷却。</p>
     */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 600)
    public int tonoHannaFloatCooldownSeconds = 10;

    /** 商店里【扫帚】的价格。默认 100。0 = 不上架。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int tonoHannaBroomPrice = 100;

    /**
     * 商店里【为扫帚附魔】的价格。默认 250。0 = 不上架。
     *
     * <p>这条买的是"把背包里已有的一把扫帚变成魔法扫帚"：卖出去的不是新物品，
     * 而是消耗掉那把扫帚、再给一把魔法扫帚。</p>
     */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int tonoHannaBroomEnchantPrice = 250;

    /** 持魔法扫帚飘浮时，能把多少格内最近的一名玩家一起抬起来。默认 2。0 = 关掉连带。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 8)
    public int tonoHannaEscortRadiusBlocks = 2;

    /** 飘浮期间是否对<b>所有</b>玩家的直觉（杀手透视）隐形。默认开。 */
    @ConfigEntry.Category("tono_hanna")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean tonoHannaInstinctImmunityWhileFloating = true;

    // ==================== 宝生玛格（houshou_margo） ====================

    /**
     * 【魔力】上限。默认 2。
     *
     * <p>投稿表里两位主动技能各消耗 1 点、至多存 2 点，所以默认就是 2。</p>
     */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int houshouMargoMaxMana = 2;

    /** 【魔力】恢复 1 点所需的时间（秒）。默认 60。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 5, max = 600)
    public int houshouMargoManaRegenSeconds = 60;

    /**
     * 开局【魔力】点数。默认 1。
     *
     * <p>1.14.0.0-alpha.27 第 103 项：原先开局直接给满（2 点），用户要求改成 1 点并做成配置项。</p>
     */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int houshouMargoStartMana = 1;

    /**
     * 【模仿·伪声】播放音效的传播半径（格）。默认 18。
     *
     * <p>原版音效包的传播范围 = 音量 × 16 格，所以这里按 {@code 半径 / 16f} 当音量发，
     * 正好让半径内的玩家收到包、半径外的收不到。</p>
     */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 64)
    public int houshouMargoMimicRadiusBlocks = 18;

    /** 商店里【模仿·痕迹】的价格（金币）。默认 100。0 = 不上架。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int houshouMargoTracePrice = 100;

    /** 【模仿·痕迹】留下的假玩家存续时长（秒）。默认 60。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 5, max = 600)
    public int houshouMargoTraceLifetimeSeconds = 60;

    /** 【模仿·痕迹】两次购买之间的冷却（秒）。默认 180。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 1200)
    public int houshouMargoTraceCooldownSeconds = 180;

    /** 商店里每件「虚假物品」的价格（金币）。默认 100。0 = 不上架。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2000)
    public int houshouMargoFakeItemPrice = 100;

    /** 「虚假物品」购买后存续时长（秒）。默认 10。 */
    @ConfigEntry.Category("houshou_margo")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int houshouMargoFakeItemLifetimeSeconds = 10;

    // ==================== 二阶堂希罗（nikaido_hiro） ====================

    /** 【死亡回溯·既视感】的窗口时长（秒），从开局算起。默认 240（4 分钟）。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 30, max = 900)
    public int hiroDejaVuWindowSeconds = 240;

    /** 【死亡回溯·既视感】的警告半径（格）。默认 12。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int hiroDejaVuWarnRadiusBlocks = 12;

    /** 半径内"除自己以外至多几名玩家"才触发警告。默认 2。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int hiroDejaVuMaxOthers = 2;

    /**
     * 半径内"至少几名玩家"才算"附近有人"。默认 1。
     *
     * <p>第 115 项口径：<b>完全没人（0 人）不算"附近有人"</b>，不提示；想吃满投稿表
     * "至多 2 位玩家"的字面（含 0 人）就把这项调成 0。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 10)
    public int hiroDejaVuMinOthers = 1;

    /**
     * 触发冷却（秒）。默认 5。
     *
     * <p>第 116 项：从"附近有人"退化到"仅落单"时进入这段冷却，期间不再触发，
     * 免得贴着人数门槛来回走就反复报警。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int hiroDejaVuCooldownSeconds = 5;

    /** 增强警告的半径（格）：警告期间这个圈里隔着墙还有玩家就进一步增强。默认 5。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int hiroDejaVuStrongRadiusBlocks = 5;

    /**
     * 「希罗的手机」显示"上一局"情报的彩蛋概率（%）。默认 5。
     *
     * <p>第 118 项：手机正常显示的是<b>本局</b>情报；只有这个概率命中、且确实存着上一局的记录时，
     * 才会显示上一局的那一份，并额外多显示一列职业。0 = 关掉彩蛋。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int hiroPhoneEasterEggPercent = 5;

    /**
     * 第 180 项（用户 9/30）：手机上**显示修饰符的玩家比例**（%，默认 50）。
     *
     * <p>开局记录情报时按这个比例挑人（人数向下取整），没被挑中的人手机上显示淡灰的「未知」。
     * 只有特殊阵营才拿得到的修饰符（如【绝境信徒】）所在的人**必定**落在"不显示"那一半。
     * 可用范围 25~75。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 25, max = 75)
    public int hiroPhoneModifierRevealPercent = 50;

    /**
     * 既视感：触发前"落单且附近有人"需要持续多久（刻）。默认 50（2.5 秒）。
     *
     * <p>第 122 项：避免往人群里走的那一瞬间就报警。<b>墙后既视感不吃这一条</b>
     * （它是"附近有人"的升级状态，立刻触发）。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 200)
    public int hiroDejaVuSustainTicks = 30;

    /** 既视感：回到人群中算"重置"所需的人数（半径内**视线内**的其他玩家）。默认 3。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 10)
    public int hiroDejaVuResetCount = 3;

    /** 既视感：回到人群中需要持续多久才算重置（秒）。默认 10。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 120)
    public int hiroDejaVuResetSeconds = 10;

    /**
     * 既视感：判定等级（第 127 项）。默认 1（标准）。
     *
     * <ul>
     *   <li><b>0 宽容</b>：即旧行为——触发后脱离只进固定冷却
     *       （整段既视感共用 {@link #hiroDejaVuCooldownSeconds} 一次冷却）；</li>
     *   <li><b>1 标准</b>：触发后脱离 → 被动被禁用，直到"回到人群中"
     *       （{@link #hiroDejaVuCrowdRadiusBlocks} 格内、{@link #hiroDejaVuResetCount} 人、
     *       累计 {@link #hiroDejaVuResetSeconds} 秒）才恢复；</li>
     *   <li><b>2 严苛</b>：既视感与警告各自**单局只能触发一次**。</li>
     * </ul>
     *
     * <p>另外：切换等级后，其它等级的配置项在配置界面里会被禁用（不再产生作用）。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 2)
    public int hiroDejaVuMode = 1;

    // 第 145 项（用户 9/30）：`hiroDejaVuWarningCooldownSeconds` 已删除——
    // 口径改成"整段既视感（含升级成警告）回到「无」才进一次冷却"，警告不再单独计时。

    /** 既视感：是否在右下角显示一行"就绪 / 冷却中 / 生效中"的冷却行（仅"宽容"等级）。第 202 项起默认开。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean hiroDejaVuShowCooldown = true;

    /** 既视感：**人群判定半径**（格，"标准"等级的恢复条件）。默认 12。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 32)
    public int hiroDejaVuCrowdRadiusBlocks = 12;

    /** 既视感：恢复时"人群"是否必须在**视野内**（视线不被挡）。默认开。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean hiroDejaVuCrowdRequireSight = true;

    /**
     * 第 260 项（用户 2026/10/2）：既视感各半径判定的<b>竖直容差</b>（格）。默认 2。
     *
     * <p>三个半径（提醒 / 增强 / 人群）的判定改成"<b>水平距离</b>照旧用半径 + <b>竖直方向</b>只允许
     * ±这条数值"，用来避免楼上／楼下被算成"附近有人"。参考的是古明地恋那条纯水平的
     * {@code KoishiVision#withinHorizontalRange}，额外加了这层高度限制。</p>
     *
     * <p>默认 2：同层走动、上下半砖、跳一下都在范围内；而正常楼层间距 ≥3 格，所以隔一层楼不会被算进来。
     * 填 0 = 只认同一水平面（哪怕站上一层台阶也不算）。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 16)
    public int hiroDejaVuVerticalToleranceBlocks = 2;

    // ---------- 2.4.1：手机存活状况查询 / 钢笔 / 正确的行动 ----------

    /**
     * 2.4.1【正确的行动】：二阶堂希罗每完成一个任务额外获得多少金币。默认 10。
     *
     * <p>宿主的平民任务奖励照发，这一笔是<b>额外</b>加上去的（见 {@code NikaidoHiroRole#onFinishQuest}）。
     * 0 = 关闭这条被动。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 0, max = 100)
    public int hiroQuestCoinBonus = 10;

    /** 2.4.1【希罗的钢笔】：每隔多少秒报一次"最近的存活玩家有多远"。默认 15。 */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 120)
    public int hiroPenIntervalSeconds = 15;

    /**
     * 2.4.1【存活状况查询】：算"目击"的最大距离（格）。默认 16。
     *
     * <p>客户端据此判定"我看见了一具尸体 / 看见某个人还活着"：距离内 + 落在视线正前方约 30° 的
     * 锥形里 + 中间没有方块遮挡，三条同时成立才算。</p>
     */
    @ConfigEntry.Category("nikaido_hiro")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    @ConfigEntry.BoundedDiscrete(min = 1, max = 48)
    public int hiroSkullSightRange = 16;

    /**
     * 第 145 项（用户 9/30）：`hiroDejaVuWarningIndependent` 已删除——
     * 口径改成"警告永久为提醒的升级，不再独立触发"，这个开关没有意义了。
     */

    // 第 155 项（用户 9/30）：`hiroDejaVuLegacyMode` 已删除——它是一颗<b>死配置</b>
    //（全代码库没有任何读取点），而且"旧行为"现在等价于把判定等级设成 0（宽容）。

    // 第 248 项（用户 10/1，第二次改口径）：`paintingQuestChancePercent` 与 `painting` 分类已删除——
    // 绘画任务不再由我们掷骰决定发不发，而是把 `Task.CUSTOM` 直接加进宿主自己的任务抽签候选池
    // （见 `PaintingQuest#taskPoolWithPainting` 与 `mixin/PaintingTaskAssignMixin`），
    // 频率、权重、次数递减、地图禁用名单全部交给宿主那套逻辑。

    // ==================== 调试 ====================

    /**
     * 狙击枪诊断（用户 2026/10/3：秒狙分不清"是操作没出来还是游戏有问题"）。
     *
     * <p>开着时，<b>每一次左键开火尝试</b>都会在快捷栏标题（actionbar）上当场给出判定：
     * 「已打出」或者「没打出来 + 原因」（手上不是狙击枪（还拿着什么）/ 还在冷却（剩几秒）/
     * 膛里没有子弹 / 旁观者 / 客户端放行了却没发包）。同时对客户端与服务端两侧各写一行
     * {@code [SniperDiag]} 日志，用 {@code tools/sniper_diag_report.py} 可以把两边对起来看。</p>
     *
     * <p>默认关（开着每次左键都会刷一行字，测试完记得关）。</p>
     */
    @ConfigEntry.Category("debug")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean sniperDiagnostics = false;

    /**
     * 食指·神谕代行者的击杀结算诊断（用户 2026/10/16 报"击杀正确目标后业依然会增加"时加的）。
     *
     * <p>打开后，<b>每一次击杀结算</b>都会在服务端日志写一行 {@code [RienDiag]}：受害者、击杀者、
     * 走的是哪条判定（{@code batch} = 攻击批次内 / {@code late(Nt)} = 死亡晚于攻击结算、
     * 沿用发射时快照 / {@code foreign} = 没用双蛇杖），以及 correctTarget / correctWeapon / 本次加的业，
     * 末尾还带上"批次目标 / 批次形态 / 快照目标 / 快照形态 / 当前指令目标 / 当前指令形态"。</p>
     *
     * <p>默认关（每局每次击杀一行日志）。</p>
     */
    @ConfigEntry.Category("debug")
    @ConfigSync
    @ConfigEntry.Gui.Tooltip
    public boolean rienDiagnostics = false;

    // ==================== 句柄 / 访问 ====================
    public static final ConfigClassHandler<MozzarellaConfig> HANDLER =
            new ConfigClassHandler<>(MozzarellaConfig.class);

    /** 当前生效的配置实例（服务端 / 单机读取的都是本地文件的这一份）。 */
    public static MozzarellaConfig get() {
        return HANDLER.instance();
    }

    /** 在 {@code onInitialize} 中调用一次，确保配置被注册并从磁盘加载。 */
    public static void init() {
        HANDLER.nothing();
    }
}
