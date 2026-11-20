package com.mozzarella.item;

import com.mozzarella.MozzarellaMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;

public class ModItems {
    /** 超级无敌牛福波奇大帝的武器。 */
    public static final Item EARTH_WHIP = register("earth_whip",
            new EarthWhipItem(new Item.Properties().durability(EarthWhipItem.DEFAULT_DURABILITY)));
    /** 命运少女的核心道具【命运的指引】：右键挑一名杀手同伙，向他发出互换邀请。 */
    public static final Item FATE_GUIDANCE = register("fate_guidance",
            new FateGuidanceItem(new Item.Properties().stacksTo(1)));

    /** 【命运的指引？】：被邀请的杀手收到的那张邀请函，右键即接受互换（见 com.mozzarella.role.HaiqingInvite）。 */
    public static final Item FATE_GUIDANCE_INVITE = register("fate_guidance_invite",
            new FateGuidanceInviteItem(new Item.Properties().stacksTo(1)));

    // ==================== 古明地恋 / 运动员改造相关物品（整合自 Koishi 附属模组）====================

    /** 【伪装左轮手枪】——外观同左轮但无功能，仇杀客商店售卖（见 ShopInitMixin）。 */
    public static final Item FAKE_REVOLVER = register(FakeRevolverItem.NAME, new FakeRevolverItem());

    /** 【雪碧】——可饮用，完成"喝点东西"任务；运动员商店售卖（见 AthleteShopMixin）。 */
    public static final Item SPRITE = register("sprite",
            new SpriteItem(new Item.Properties().stacksTo(1)));

    /** 【巧乐兹】——可食用，完成"吃点东西"任务；运动员商店售卖（见 AthleteShopMixin）。 */
    public static final Item QIAOLEZI = register("qiaolezi",
            new QiaoleziItem(new Item.Properties().stacksTo(1)
                    .food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.3f).build())));

    /**
     * 【汉堡】——普通食物，没有任何附加效果，吃完可完成"吃点东西"任务
     *（食物属性交给原版 {@code Item} 处理，与巧乐兹同理）。
     * 古怪神探的技能事件【天降之物】发的就是它。
     */
    public static final Item HAMBURGER = register("hamburger",
            new DescItem(new Item.Properties().stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.6f).build()),
                    "item.mozzarella.hamburger.desc"));

    /**
     * 2.4.8【马苏里拉奶酪包】——饱食度与饱和度<b>与面包完全相同</b>（面包 = nutrition 5 / saturationModifier 0.6，
     * 即 5 点饱食、6.0 饱和度），吃完照常完成"吃点东西"任务（任务判定走宿主对"吃"这一动作的统计，
     * 与【汉堡】、【巧乐兹】同一条路，所以本物品不需要额外代码）。
     */
    public static final Item MOZZARELLA_BUN = register("mozzarella_bun",
            new DescItem(new Item.Properties().stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(5).saturationModifier(0.6f).build()),
                    "item.mozzarella.mozzarella_bun.desc"));

    // ==================== 三四（小骑士）的开局武器（整合自 Whrakv's Extra Roles）====================

    /** 【钩锁】——右键抛钩，命中后把自己拉过去；三四开局携带。 */
    public static final Item GRAPPLE_HOOK = register("grapple_hook",
            new GrappleHookItem(new Item.Properties().stacksTo(1)));

    /** 【大剑】——蓄力近战武器，蓄满可秒杀正前方玩家；三四开局携带。 */
    public static final Item GREATSWORD = register("greatsword",
            new GreatswordItem(new Item.Properties().stacksTo(1)));

    /** 【黑月大剑】——三四商店购买，替换大剑；可附着黑夜气息，满蓄放剑气。 */
    public static final Item DARK_MOON_GREATSWORD = register("dark_moon_greatsword",
            new DarkMoonGreatswordItem(new Item.Properties().stacksTo(1)));

    // ==================== “镜头”小车 ====================

    /** 【“镜头”小车】——放置可遥控/骑乘的四轮侦察机器人（一人一台）。 */
    public static final Item RC_CAR = register("rc_car",
            new RcCarItem(new Item.Properties().stacksTo(1)));

    /** 【摄影车遥控器】——遥控自己最近的摄影车：第一人称驾驶、拍照、自爆。 */
    public static final Item RC_REMOTE = register("rc_remote",
            new RcRemoteItem(new Item.Properties().stacksTo(1)));

    // ==================== 泽渡可可 ====================

    /** 【泽渡可可的照片】——右键贴在任何地方的自拍照；可可商店售卖。 */

    // ==================== 堕化犹大 ====================

    // ==================== 凑so（bad_soyokokoda） ====================

    /** 【消音马格南】——这一枪只在六格内听得见，也不会让自己高亮。 */
    public static final Item SILENCED_MAGNUM = register("silenced_magnum",
            new SniperAmmoItem(new Item.Properties(), "item.mozzarella.silenced_magnum.desc"));

    /** 【穿墙马格南】——射线完全无视地形，代价是高亮时间翻好几倍。 */
    public static final Item PIERCING_MAGNUM = register("piercing_magnum",
            new SniperAmmoItem(new Item.Properties(), "item.mozzarella.piercing_magnum.desc"));

    /** 【贯穿马格南】——子弹穿过第一个人继续飞，把站在同一条枪线上的第二个人一起带走。 */
    public static final Item PENETRATING_MAGNUM = register("penetrating_magnum",
            new SniperAmmoItem(new Item.Properties(), "item.mozzarella.penetrating_magnum.desc"));

    /**
     * 【亡命马格南】（Bug 修复 186）——亡命凑so 的开局弹药：贯穿人数<b>无上限</b>
     * （同一条枪线上的人一路串到底，由场上人数天然封顶），但<b>不能穿墙</b>。
     * 只有亡命凑so 模式开局发放，不进任何商店。
     */
    public static final Item DESPERADO_MAGNUM = register("desperate_magnum",
            new SniperAmmoItem(new Item.Properties(), "item.mozzarella.desperate_magnum.desc"));

    /**
     * 【爆破马格南】（第 271 项，用户原话："商店新增爆破马格南，射击命中墙体或玩家后爆炸，
     * 其价格与手榴弹一致，爆炸效果也与手榴弹一致。爆破马格南的外观为灰色的马格南子弹。"）
     *
     * <p>与其它高级马格南一样，物品本身没有任何行为——真正的分叉在开火那一刻（见
     * {@code BadSoyokokodaLogic#handleShoot} 与 {@code BadSoyokokodaExplosion}）。
     * 只有凑so 的杀手商店卖它，价格现读宿主的 {@code SREConfig.grenadePrice}。</p>
     *
     * <p>外观是<b>自己的贴图</b>（{@code textures/item/explosive_magnum.png}）：宿主那张
     * {@code starrailexpress:item/magnum_bullet} 整体去色得到的灰色马格南，
     * 模型 {@code models/item/explosive_magnum.json} 与其它三种弹同款。
     * 走物品自带的模型/贴图而不是客户端着色，联机时别人看到的也是同一个灰。</p>
     */
    public static final Item EXPLOSIVE_MAGNUM = register("explosive_magnum",
            new SniperAmmoItem(new Item.Properties(), "item.mozzarella.explosive_magnum.desc"));

    // ==================== 堕化犹大 ====================

    /** 【暗仪刺刀】——右键蓄力即遁入暗影，穿过他人给予暗影标记。 */
    public static final Item SHADOW_BAYONET = register("shadow_bayonet",
            new ShadowBayonetItem(new Item.Properties().stacksTo(1)
                    .durability(ShadowBayonetItem.DEFAULT_DURABILITY)));

    /** 【长子名分】——纯被动强化：接触范围更大、2 层标记即死、蓄力结束留黑烟。 */
    public static final Item BIRTHRIGHT = register("birthright",
            new BirthrightItem(new Item.Properties().stacksTo(1)));

    // ==================== 伪造家 ====================

    /** 【伪造枪】——只有枪声和枪口火焰的空包弹；开火后 3 秒别人眼里他还举着左轮。 */
    public static final Item FAKE_GUN = register("fake_gun", new FakeGunItem());

    /** 【伪造食物】——毒马铃薯外观；右键别人把他的口粮掉包成一模一样的赝品。 */
    public static final Item FAKE_FOOD = register("fake_food",
            new FakeFoodItem(new Item.Properties().stacksTo(16)));

    /** 【欺诈】——开局白送的一次性道具：和场上的假玩家换位置、换皮肤。 */
    public static final Item DECEPTION = register("deception",
            new DeceptionItem(new Item.Properties().stacksTo(1)));

    // ==================== 雾影 ====================

    /**
     * 【无处可逃】——雾影商店里唯一的商品，**只是个图标**。
     *
     * <p>买下即立刻显形，物品本身永远不会进背包（{@code FogShadowRole#getShopEntries} 里覆盖了
     * {@code onBuy}，做完效果直接返回 true）。之所以还是要注册一个物品：宿主的 {@code ShopEntry}
     * 必须有非空的展示 {@code ItemStack}，而且会拿它的 Item 查冷却。</p>
     */
    public static final Item NOWHERE_TO_RUN = register("nowhere_to_run",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.nowhere_to_run.desc"));

    /**
     * 【创伤激发】——命运少女商店里那件"买下即激发全部现存命运创伤"的图标物品（默认 20 金币）。
     *
     * <p>与 {@link #NOWHERE_TO_RUN} 同一套：条目走 {@code ModShopEntries.instantAction}，
     * 买下直接做事、真品永远不进任何人的背包，注册这件物品只是为了
     * ① 宿主的 {@code ShopEntry} 需要一份非空的展示栈；② 拿它当购买冷却的键。</p>
     */
    public static final Item TRAUMA_EXCITE = register("trauma_excite",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.trauma_excite.desc"));

    // ==================== 外卖员 ====================

    /** 【订单机】——其他玩家开局人手一个，半价下单（含食物/饮品取货单）。 */
    public static final Item ORDER_MACHINE = register("order_machine",
            new OrderMachineItem(new Item.Properties().stacksTo(1)));

    /**
     * 【接单机】（第 136 项）——<b>外卖员自己的</b>订单看板：开局自带一把，商店另售一份备用，
     * 手持右键打开「接单机」窗口（待接取 + 已接取的订单都在里面）。
     *
     * <p>贴图<b>复用订单机</b>（用户口径）——模型文件指同一张 {@code item/order_machine} 贴图，
     * 不再单独出图。</p>
     */
    public static final Item ORDER_ACCEPTOR = register("order_acceptor",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.order_acceptor.desc"));

    /** 【外卖摩托】——右键放置可骑乘摩托，外卖员商店售卖。 */
    public static final Item MOTORCYCLE = register("motorcycle",
            new MotorcycleItem(new Item.Properties().stacksTo(1)));

    /** 【货物】——外卖员接到非取货订单时的随身货物箱（箱子图标），交付对应订单时消失一件。 */
    public static final Item MEITUAN_GOODS = register("meituan_goods",
            new MeituanGoodsItem(new Item.Properties().stacksTo(64)));

    // ==================== 远野汉娜 ====================

    /**
     * 【扫帚】——汉娜商店 100 金币一把（价格可配）。
     *
     * <p><b>只有拿在手上（主手或副手）才算数</b>：拿着它飘浮，体力消耗倍率从空手的 ×1.5 降到 ×1.25。
     * 放背包里不生效。材质现在是占位（原版木棍），等美术素材到位再换。</p>
     */
    public static final Item BROOM = register("broom",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.broom.desc"));

    /**
     * 【魔法扫帚】——在汉娜的商店里花 250 金币把<b>已有的一把扫帚附魔</b>而来
     * （商店条目自己吃掉背包里那把扫帚，不直接卖这把成品，见
     * {@code TonoHannaRole#getShopEntries}）。
     *
     * <p>拿着它飘浮：体力消耗倍率降到 ×0.75，并且可以把 2 格内最近的一名玩家一起抬起来
     * （见 {@code TonoHannaFloat}）。材质同样是占位（原版烈焰棒）。</p>
     */
    public static final Item MAGIC_BROOM = register("magic_broom",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.magic_broom.desc") {
                /**
                 * 【魔法扫帚】常驻附魔光效（1.14.0.0-alpha.34 第 125 项）。
                 *
                 * <p>用户要求"记得加附魔光效，不需要实际有附魔"——所以直接覆写 {@code isFoil}
                 * 返回 true：视觉上就是原版那层紫色附魔光泽，物品本身不带任何附魔数据
                 * （不影响附魔台、村民交易、铁砧那一套判定）。</p>
                 */
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    /**
     * 【希罗的手机】（二阶堂希罗，B4）：右键查看本局开局记录下来的名字 / 修饰符 / 住宿房间号。
     *
     * <p>贴图**暂时**借宿主的电话机（{@code noellesroles:item/telephone}）：用户还在抠
     * {@code Rescources/二阶堂希罗/希罗的手机64x.png}，抠好之后换成我们自己的贴图。
     * 情报的采集与翻页见 {@code HiroIntel}。</p>
     */
    public static final Item HIRO_PHONE = register("hiro_phone",
            new HiroPhoneItem(new Item.Properties().stacksTo(1)));

    /**
     * 【希罗的钢笔】（二阶堂希罗，2.4.1）：放在物品栏里就生效，每 15 秒报一次"最近的存活玩家有多远"。
     *
     * <p>与手机一样<b>对其他人不可见</b>——走宿主的 {@code TMMItems.INVISIBLE_ITEMS} 静态表
     * （2.4.4 起，见 {@link #init()}），不再自带客户端注入。
     * 计时与播报在 {@code NikaidoHiroLogic#tickPen}，数值走配置 {@code hiroPenIntervalSeconds}。</p>
     */
    public static final Item HIRO_PEN = register("hiro_pen",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.hiro_pen.desc") {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                        java.util.List<net.minecraft.network.chat.Component> tooltip,
                        net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    ModTooltips.addInvisibleTip(tooltip);
                }
            });

    /**
     * 【模仿·痕迹】的商店图标（宝生玛格）：只当图标——商店条目是"买下即生效、不发道具"，
     * 所以这件东西永远进不了任何人的背包（它同时充当购买冷却键）。
     * 贴图 {@code Rescources/宝生玛格/玛格·痕迹模仿改良.png}。
     */
    public static final Item TRACE_MARKER = register("trace_marker",
            new DescItem(new Item.Properties().stacksTo(1), "item.mozzarella.trace_marker.desc"));

    /** 2.8.21：希罗「超凡升天」（原投稿名"上吊绳"），不可掉落，长按 5 秒触发死亡回溯。 */
    public static final Item ASCENSION_ROPE = register("ascension_rope",
            new com.mozzarella.item.AscensionRopeItem(new Item.Properties().stacksTo(1)));

    /** 2.8.21：「仪礼剑」，与球棒同款。 */
    public static final Item RITUAL_SWORD = register("ritual_sword",
            new com.mozzarella.item.RitualSwordItem(new Item.Properties().stacksTo(1)));
    private static Item register(String name, Item item) {
        return Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, name), item);
    }

    public static void init() {
        // 触发本类静态初始化以完成物品注册

        // 1.13.2 第二批：【命运的指引】与【命运的指引？】"手持时其他玩家不可见"。
        // 宿主把这件事做成了开关式列表（TMMItems.INVISIBLE_ITEMS，便签/信纸/防御药水都在里面）：
        // 入表后，手部渲染的两条路径（ItemInHandLayer 的 getMainHandItem/getOffhandItem、
        // PlayerRenderer 的 getArmPose）命中即画成 ItemStack.EMPTY；自己第一人称照常可见，
        // 物品本体、拾取、交互、箱子里的显示都不受影响——正是我们要的"手持时别人看不见"。
        for (Item item : new Item[] { FATE_GUIDANCE, FATE_GUIDANCE_INVITE }) {
            if (!io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.contains(item)) {
                io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.add(item);
            }
        }

        // 2.4.4：希罗的手机 / 钢笔沿用同一套宿主机制（用户指出：应当照「防御药剂」那类物品的做法）。
        // 之前我给它们单独写了客户端 ItemInHandLayer 注入，那是绕远路——宿主早就把这件事做成了
        // 一张静态表，防御药剂、便签、水晶球、游记、记录笔记都在里面，表现完全一致：
        // 手部渲染命中即画成 EMPTY，物品本体/拾取/交互/箱子里的显示都不受影响。
        // ⚠️ 别再把这两件物品塞回自带 mixin（那只管看着的人，管不了"谁看"的语义，还多一条注入要维护）。
        for (Item item : new Item[] { HIRO_PHONE, HIRO_PEN }) {
            if (!io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.contains(item)) {
                io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.add(item);
            }
        }

        // 2.4.7：伪造家的初始道具【欺诈】同样"手持时他人不可见"（用户点名，和防御药剂那批一致）。
        if (!io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.contains(DECEPTION)) {
            io.wifi.starrailexpress.index.TMMItems.INVISIBLE_ITEMS.add(DECEPTION);
        }

        // 大地之鞭的蓄力视觉：宿主用 ChargeableItemRegistry 决定"哪些物品有蓄力条"，
        // 命中后 StaminaRenderer 会画蓄力进度条，蓄满那一刻还会把屏幕边缘红色提示点亮
        // （各 StaminaXxxRenderer 在 chargePercentage >= 1 时置 screenRedEffectStartTime）。
        // 鞭子复用的就是刀那套蓄力（EarthWhipItem extends KnifeItem），所以直接挂刀的实现，
        // 进度条、满蓄闪烁与红框提示与刀完全一致。
        io.wifi.starrailexpress.api.ChargeableItemRegistry.register(EARTH_WHIP,
                new io.wifi.starrailexpress.api.impl.KnifeChargeableItem());
    }
}
