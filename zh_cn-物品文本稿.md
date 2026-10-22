# zh_cn.json 物品文本稿（物品名与说明）

> 从 `zh_cn.json` 里单独抽出来的**物品文本**：物品名、`.desc`（背包里光标悬停时的一行）、`.@Tooltip`（详细说明），
> 以及创造模式物品栏分类名与通用 tooltip。
> 格式与游玩文本稿一致：**`### 键名` 后面跟着的文字就是这个键的值**；`｜` 后面是用途备注（给我看的）。
> ⚠️ 本稿里的 `＄` 就是半角美元符号（Markdown 会把半角美元符号当公式开头，把后面的字渲染成怪字体）；
> `＄{配置项名}`、`%1＄s` 这类占位符**原样保留、数量顺序别动**。
> 改完交回，我重新生成这份稿子再回写 `zh_cn.json`。

> 本稿共 **111** 个键（`zh_cn.json` 里一共 1751 个，这里是其中一类）。

### item.mozzarella.birthright ｜ 物品名

长子名分

### item.mozzarella.birthright.desc ｜ 物品提示（背包里光标悬停）

持有即生效：接触范围更大、2层标记即致死、遁影结束留下黑烟。

### item.mozzarella.broom ｜ 物品名

扫帚

### item.mozzarella.broom.desc ｜ 物品提示（背包里光标悬停）

手持时飘浮更省体力（×1.25）。

### item.mozzarella.broom.enchant ｜ 物品名

为扫帚附魔

### item.mozzarella.coco_photo ｜ 物品名

自拍照

### item.mozzarella.coco_photo.desc ｜ 物品提示（背包里光标悬停）

右键使用，可以贴在任何地方。

### item.mozzarella.deception ｜ 物品名

欺诈

### item.mozzarella.deception.desc ｜ 物品提示（背包里光标悬停）

伪造家开局自带的一次性道具，商店不卖。
右键与场上的伪造玩家互换位置与皮肤 15 秒；场上没有伪造玩家时只给一句提示，道具不消耗。

### item.mozzarella.desperate_magnum ｜ 物品名

亡命马格南

### item.mozzarella.desperate_magnum.desc ｜ 物品提示（背包里光标悬停）

贯穿人数无上限，可击杀同一条枪线上的所有玩家，但无法贯穿墙体。

### item.mozzarella.earth_whip ｜ 物品名

大地之鞭

### item.mozzarella.earth_whip.desc.left ｜ 物品名

左键可以击杀那个。

### item.mozzarella.earth_whip.desc.right ｜ 物品名

右键蓄力将目标转化为那个

### item.mozzarella.elevator_binding_tool ｜ 物品名

电梯绑定工具

### item.mozzarella.elevator_binding_tool.desc ｜ 物品提示（背包里光标悬停）

右键电梯间进入绑定模式，该间成为组首成员。绑定模式下右键其他电梯间加入组，左键完成绑定。同一电梯组的电梯间按高度排序上下层。

### item.mozzarella.explosive_magnum ｜ 物品名

爆破马格南

### item.mozzarella.explosive_magnum.desc ｜ 物品提示（背包里光标悬停）

命中墙体或玩家后爆炸，爆炸效果与手榴弹相同。

### item.mozzarella.fake_food ｜ 物品名

伪造食物

### item.mozzarella.fake_food.desc ｜ 物品提示（背包里光标悬停）

外观与原版毒马铃薯一致。
手持右键一名玩家，从他背包里把一份食物或饮品掉包成一模一样的赝品；对方吃下只会听见一声嗤笑、眼前一黑，并大量掉理智。

### item.mozzarella.fake_gun ｜ 物品名

伪造枪

### item.mozzarella.fake_gun.desc ｜ 物品提示（背包里光标悬停）

右键只发出枪声与枪口火焰，随后消耗。
开火后数秒内，其他玩家眼中你仍举着左轮。

### item.mozzarella.fake_gun.desc2 ｜ 物品名

可以丢弃，且只有伪造家本人能够拾取。

### item.mozzarella.fake_revolver ｜ 物品名

伪装左轮手枪

### item.mozzarella.fake_revolver.desc ｜ 物品提示（背包里光标悬停）

“利用它，见证同类残杀发生的瞬间。”

### item.mozzarella.fake_revolver.desc2 ｜ 物品名

可丢弃，丢弃后无法被任何玩家拾取。

### item.mozzarella.faker.free_food_count ｜ 物品名

伪造食物（免费 × %s）

### item.mozzarella.fate_guidance ｜ 物品名

命运的指引

### item.mozzarella.fate_guidance.desc ｜ 物品提示（背包里光标悬停）

右键选择一名杀手同伙，向其发出互换邀请。杀手同伙指杀手阵营与杀手方中立阵营的玩家。
对方接受后，双方互换身份、物品与金币，无视距离；你获得互换奖励金币，且【宿命回响】使用次数增加1次。
不再于商店出售：由【你有我有】的累计转账补发，或在【宿命回响】者死亡时补发。

### item.mozzarella.fate_guidance_invite ｜ 物品名

命运的指引？

### item.mozzarella.fate_guidance_invite.desc ｜ 物品提示（背包里光标悬停）

命运少女赠予了你互换命运的邀请函。
手持右键接受，与她互换身份、物品与金币，无视距离。

### item.mozzarella.grapple_hook ｜ 物品名

钩索

### item.mozzarella.grapple_hook.desc ｜ 物品提示（背包里光标悬停）

右键向前射出钩索，射程10格。
命中方块或玩家后，获得水平面上的力，将自身拉向目标点。
冷却15秒。

### item.mozzarella.greatsword ｜ 物品名

大剑

### item.mozzarella.greatsword.desc ｜ 物品提示（背包里光标悬停）

近战武器，长按右键蓄力，松开挥剑。
攻击距离随蓄力时间增加，初始2格，上限6格，蓄力1.6秒时达到上限。
蓄力时间达到0.8秒后，才能击杀目标。
蓄力时间至多4.6秒，超过后因疲惫放下大剑，不进行攻击。
击杀冷却20秒。

### item.mozzarella.hamburger ｜ 物品名

汉堡

### item.mozzarella.hamburger.desc ｜ 物品提示（背包里光标悬停）

普通食物，没有任何附加效果。
吃下可完成「吃点东西」任务；古怪神探的【天降之物】发的就是它。

### item.mozzarella.hiro_phone ｜ 物品名

希罗的手机

### item.mozzarella.hiro_phone.desc ｜ 物品提示（背包里光标悬停）

二阶堂希罗的道具。
右键查看本局开局时记录下来的名字、修饰符与住宿房间号；只有希罗本人能看。

### item.mozzarella.houshou_margo.fake_fire_axe ｜ 物品名

虚假消防斧

### item.mozzarella.houshou_margo.fake_passbook ｜ 物品名

虚假存折

### item.mozzarella.houshou_margo.fake_spyglass ｜ 物品名

虚假望远镜

### item.mozzarella.houshou_margo.trace ｜ 物品名

模仿·痕迹

### item.mozzarella.magic_broom ｜ 物品名

魔法扫帚

### item.mozzarella.magic_broom.desc ｜ 物品提示（背包里光标悬停）

手持时飘浮最省体力（×0.75），并可把身边最近的一名玩家一起抬起来。

### item.mozzarella.magnum.reload_hint ｜ 物品名

手持狙击枪时按R装填，优先装填副手栏的弹药。

### item.mozzarella.meituan.drink ｜ 物品名

饮品

### item.mozzarella.meituan.food ｜ 物品名

食物

### item.mozzarella.meituan.shop ｜ 物品名

常规商品

### item.mozzarella.meituan.suit ｜ 物品名

外卖员服装

### item.mozzarella.meituan_goods ｜ 物品名

货物

### item.mozzarella.meituan_goods.desc ｜ 物品提示（背包里光标悬停）

外卖员正在配送的货物，交付对应订单后消失。

### item.mozzarella.motorcycle ｜ 物品名

外卖摩托

### item.mozzarella.motorcycle.desc ｜ 物品提示（背包里光标悬停）

右键放置一辆摩托，移速高于玩家疾跑，默认只有外卖员能够骑乘。

### item.mozzarella.nowhere_to_run ｜ 物品名

无处可逃

### item.mozzarella.nowhere_to_run.desc ｜ 物品提示（背包里光标悬停）

购买后无视显形窗口限制，立刻显形。

### item.mozzarella.oil_can_apples.old_fashioned ｜ 物品名

古典鸡尾酒

### item.mozzarella.oil_can_apples.red_fuji ｜ 物品名

红富士

### item.mozzarella.order_acceptor ｜ 物品名

接单机

### item.mozzarella.order_acceptor.desc ｜ 物品提示（背包里光标悬停）

外卖员自己的订单看板。
手持右键打开接单机，待接取与已接取的订单都在里面。

### item.mozzarella.order_machine ｜ 物品名

订单机

### item.mozzarella.order_machine.desc ｜ 物品提示（背包里光标悬停）

右键打开订单界面，以折扣价购买职业商店内的物品，或下单食物与饮品。

### item.mozzarella.penetrating_magnum ｜ 物品名

贯穿马格南

### item.mozzarella.penetrating_magnum.desc ｜ 物品提示（背包里光标悬停）

可贯穿1位目标，至多同时击杀2位玩家。

### item.mozzarella.piercing_magnum ｜ 物品名

穿墙马格南

### item.mozzarella.piercing_magnum.desc ｜ 物品提示（背包里光标悬停）

无视墙体，击杀枪线上的所有玩家，射击后高亮时间延长。

### item.mozzarella.pig_head ｜ 物品名

猪的头颅

### item.mozzarella.qiaolezi ｜ 物品名

巧乐兹

### item.mozzarella.qiaolezi.desc1 ｜ 物品名

“美好青春力，一起巧乐兹。”

### item.mozzarella.qiaolezi.desc2 ｜ 物品名

可以完成“吃点东西”任务。

### item.mozzarella.rc_car ｜ 物品名

“镜头”

### item.mozzarella.rc_car.desc ｜ 物品提示（背包里光标悬停）

右键部署，可被破坏。
对摄影车右键骑乘，累计骑乘60秒后销毁。
潜行时对摄影车右键取出照片。

### item.mozzarella.rc_remote ｜ 物品名

遥控器

### item.mozzarella.rc_remote.desc ｜ 物品提示（背包里光标悬停）

右键遥控最近的摄影车，范围32格。
遥控方式：
W前进、S后退、AD转向。
左键消耗彩色相纸摄影，右键销毁。

### item.mozzarella.rien_furioso ｜ 物品名

Furioso

### item.mozzarella.rien_furioso.tooltip1 ｜ 物品名

重现那颗激愤之心。

### item.mozzarella.rien_furioso.tooltip2 ｜ 物品名

购买后立即开启，持续40秒；武器无冷却且不增加业。

### item.mozzarella.rien_furioso.tooltip3 ｜ 物品名

期间不获得完成指令的额外50金币。

### item.mozzarella.rien_furioso.tooltip4 ｜ 物品名

开启获得一层临时护盾，结束时移除剩余护盾。

### item.mozzarella.rien_furioso.tooltip5 ｜ 物品名

永久进入解放Ⅲ，解锁镰刀；结束后重抽指令。

### item.mozzarella.rien_furioso.tooltip6 ｜ 物品名

变为里恩外观，全场播放专属音乐；结束后保留外观。

### item.mozzarella.rien_furioso.tooltip7 ｜ 物品名

购买冷却与疯狂模式相同，生效期间无法重复购买。

### item.mozzarella.rien_grenade ｜ 物品名

神谕终端·双蛇杖·手榴弹

### item.mozzarella.rien_grenade.tooltip ｜ 物品名

右键蓄力后松手投掷，蓄力越久投得越远；碰撞爆炸，未命中玩家则消失。

### item.mozzarella.rien_knife ｜ 物品名

神谕终端·双蛇杖·刀

### item.mozzarella.rien_knife.tooltip ｜ 物品名

左键击退；右键蓄力后松手刺击。

### item.mozzarella.rien_revolver ｜ 物品名

神谕终端·双蛇杖·左轮手枪

### item.mozzarella.rien_revolver.tooltip ｜ 物品名

右键立即开火；命中后变形，不掉枪。

### item.mozzarella.rien_scythe ｜ 物品名

神谕终端·双蛇杖·镰刀

### item.mozzarella.rien_scythe.tooltip ｜ 物品名

右键蓄力至少%s 秒，松手冲刺10格，最多攻击两人。

### item.mozzarella.rien_shotgun ｜ 物品名

神谕终端·双蛇杖·霰弹枪

### item.mozzarella.rien_shotgun.tooltip ｜ 物品名

右键蓄力后松手射击；未命中则消失。

### item.mozzarella.rien_spoon ｜ 物品名

神谕终端·双蛇杖·叉勺

### item.mozzarella.rien_spoon.tooltip ｜ 物品名

右键蓄力至少2秒后松手自杀；提前松手取消。

### item.mozzarella.rien_staff ｜ 物品名

神谕终端·双蛇杖

### item.mozzarella.rien_staff.foreign ｜ 物品名

其他职业持有时固定变为叉勺，只能用于自杀。

### item.mozzarella.rien_staff.tooltip ｜ 物品名

神谕终端·双蛇杖随指令变形；命中后重新抽取指令武器。

### item.mozzarella.shadow_bayonet ｜ 物品名

暗仪刺刀

### item.mozzarella.shadow_bayonet.desc ｜ 物品提示（背包里光标悬停）

长按右键遁入暗影。
期间穿过其他玩家可施加暗影标记。

### item.mozzarella.shadow_bayonet.uses ｜ 物品名

§8还能遁影%s/%s 次

### item.mozzarella.silenced_magnum ｜ 物品名

消音马格南

### item.mozzarella.silenced_magnum.desc ｜ 物品提示（背包里光标悬停）

枪声只在小范围内可闻，射击后不会高亮。

### item.mozzarella.sprite.desc1 ｜ 物品名

“透心凉，心飞扬。”

### item.mozzarella.sprite.desc2 ｜ 物品名

可以完成“喝点东西”任务。

### item.mozzarella.sprite.effect.empty ｜ 物品名

雪碧

### item.mozzarella.trace_marker ｜ 物品名

模仿·痕迹

### item.mozzarella.trace_marker.desc ｜ 物品提示（背包里光标悬停）

宝生玛格商店的图标物品，买下即模仿目标玩家的痕迹。
不发道具、不占背包，只作为购买冷却的键。

### item.mozzarella.trauma_excite ｜ 物品名

创伤激发

### item.mozzarella.trauma_excite.desc ｜ 物品提示（背包里光标悬停）

命运少女商店的图标物品，买下即立刻激发场上全部现存命运创伤。
不发道具、不占背包，只作为购买冷却的键。

### tooltip.mozzarella.forbidden_panel ｜ 通用 tooltip

触碰到该镶板的玩家会被送往最近的合法位置

### itemGroup.mozzarella.main ｜ 创造模式物品栏分类名

Mozzarella
