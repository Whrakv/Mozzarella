package com.mozzarella;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * 模组音效注册。
 *
 * <ul>
 *   <li>{@code natsume_magic}——夏目安安【魔法失控】背景音（约 23 秒）；</li>
 *   <li>{@code judas_charge_start} / {@code judas_mark} / {@code judas_charge_end}
 *       ——堕化犹大【暗仪刺刀】的开始蓄力 / 标记到人 / 结束蓄力；</li>
 * </ul>
 *
 * <p>全部是<b>单声道</b> ogg。这三个是定点事件音，立体声在 Minecraft 里不带方位、
 * 会全世界等音量播放，那样蓄力声就完全失去了"听声辨位"的意义（投稿源文件是 mp3 立体声，
 * 已转成单声道 ogg——mp3 本身 Minecraft 也读不了）。</p>
 */
public final class ModSounds {

    public static final ResourceLocation NATSUME_MAGIC_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "natsume_magic");
    public static final ResourceLocation JUDAS_CHARGE_START_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_charge_start");
    public static final ResourceLocation JUDAS_MARK_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_mark");
    public static final ResourceLocation JUDAS_CHARGE_END_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "judas_charge_end");
    public static final ResourceLocation FAKER_SNEER_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_sneer");
    public static final ResourceLocation FAKER_DECEPTION_USE_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_deception_use");
    public static final ResourceLocation FAKER_DECEPTION_VANISH_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_deception_vanish");
    public static final ResourceLocation FAKER_DECEPTION_HIT_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "faker_deception_hit");
    public static final ResourceLocation MEITUAN_NEW_ORDER_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_new_order");
    /** Bug 176：外卖摩托行驶中的引擎音（定点循环播放，见 {@code MotorcycleEntity#tick}）。 */
    public static final ResourceLocation MEITUAN_MOTORCYCLE_MOVE_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "meituan_motorcycle_move");
    public static final ResourceLocation DARK_MOON_WAVE_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "dark_moon_wave");
    /** 2.8.21：二阶堂希罗「死亡回溯时刻」的全场配乐（用户提供，约 4 分钟）。 */
    public static final ResourceLocation ASCENSION_THEME_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "ascension_theme");

    public static final SoundEvent NATSUME_MAGIC = SoundEvent.createVariableRangeEvent(NATSUME_MAGIC_ID);
    /** 【暗仪刺刀】开始蓄力（遁入暗影的那一刻），在犹大脚下播放。 */
    public static final SoundEvent JUDAS_CHARGE_START = SoundEvent.createVariableRangeEvent(JUDAS_CHARGE_START_ID);
    /** 影子每穿过一个新的人时播放一次，在<b>被标记者</b>身上播放。 */
    public static final SoundEvent JUDAS_MARK = SoundEvent.createVariableRangeEvent(JUDAS_MARK_ID);
    /** 蓄力结束（现身）时在犹大脚下播放。 */
    public static final SoundEvent JUDAS_CHARGE_END = SoundEvent.createVariableRangeEvent(JUDAS_CHARGE_END_ID);
    /** 雾影抽到彩蛋皮肤时的整段配乐（约 4.7 秒，正好盖住 5 秒的显形）。 */

    /**
     * 伪造家的那声嗤笑：<b>咬到伪造食物</b>、以及<b>打到假玩家</b>时都是它。
     * sounds.json 里挂了两条素材，原版会等概率抽一条——同一个人一局里多半会听见两次，
     * 两次不一样才不像是"又是那个音效"。
     */
    public static final SoundEvent FAKER_SNEER = SoundEvent.createVariableRangeEvent(FAKER_SNEER_ID);
    /** 【欺诈】按下去的那一声。<b>只发给伪造家自己</b>，见 {@code DeceptionItem}。 */
    public static final SoundEvent FAKER_DECEPTION_USE = SoundEvent.createVariableRangeEvent(FAKER_DECEPTION_USE_ID);
    /** 用过【欺诈】之后那具假人自然消散时的声音，四条随机。 */
    public static final SoundEvent FAKER_DECEPTION_VANISH =
            SoundEvent.createVariableRangeEvent(FAKER_DECEPTION_VANISH_ID);
    /** 用过【欺诈】之后那具假人挨打时的声音（约 7.4 秒），顶替平时那声嗤笑。 */
    public static final SoundEvent FAKER_DECEPTION_HIT = SoundEvent.createVariableRangeEvent(FAKER_DECEPTION_HIT_ID);
    /** 外卖员接到新订单的提示音（下单时在外卖员身边播放）。 */
    public static final SoundEvent MEITUAN_NEW_ORDER = SoundEvent.createVariableRangeEvent(MEITUAN_NEW_ORDER_ID);
    /** Bug 176：外卖摩托行驶中的引擎音（替代移动时误触发的脚步类声音）。 */
    public static final SoundEvent MEITUAN_MOTORCYCLE_MOVE =
            SoundEvent.createVariableRangeEvent(MEITUAN_MOTORCYCLE_MOVE_ID);
    /** 【黑月大剑】满蓄放出剑气的那一声（约 1.7 秒，截自用户给的示范视频）。 */
    public static final SoundEvent DARK_MOON_WAVE = SoundEvent.createVariableRangeEvent(DARK_MOON_WAVE_ID);
    /** 2.8.21：希罗「死亡回溯时刻」的全场配乐。 */
    public static final SoundEvent ASCENSION_THEME = SoundEvent.createVariableRangeEvent(ASCENSION_THEME_ID);

    private ModSounds() {
    }

    public static void register() {
        Registry.register(BuiltInRegistries.SOUND_EVENT, NATSUME_MAGIC_ID, NATSUME_MAGIC);
        Registry.register(BuiltInRegistries.SOUND_EVENT, JUDAS_CHARGE_START_ID, JUDAS_CHARGE_START);
        Registry.register(BuiltInRegistries.SOUND_EVENT, JUDAS_MARK_ID, JUDAS_MARK);
        Registry.register(BuiltInRegistries.SOUND_EVENT, JUDAS_CHARGE_END_ID, JUDAS_CHARGE_END);
        Registry.register(BuiltInRegistries.SOUND_EVENT, FAKER_SNEER_ID, FAKER_SNEER);
        Registry.register(BuiltInRegistries.SOUND_EVENT, FAKER_DECEPTION_USE_ID, FAKER_DECEPTION_USE);
        Registry.register(BuiltInRegistries.SOUND_EVENT, FAKER_DECEPTION_VANISH_ID, FAKER_DECEPTION_VANISH);
        Registry.register(BuiltInRegistries.SOUND_EVENT, FAKER_DECEPTION_HIT_ID, FAKER_DECEPTION_HIT);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MEITUAN_NEW_ORDER_ID, MEITUAN_NEW_ORDER);
        Registry.register(BuiltInRegistries.SOUND_EVENT, MEITUAN_MOTORCYCLE_MOVE_ID, MEITUAN_MOTORCYCLE_MOVE);
        Registry.register(BuiltInRegistries.SOUND_EVENT, DARK_MOON_WAVE_ID, DARK_MOON_WAVE);
        Registry.register(BuiltInRegistries.SOUND_EVENT, ASCENSION_THEME_ID, ASCENSION_THEME);
    }
}
