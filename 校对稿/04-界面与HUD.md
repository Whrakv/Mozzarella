# 校对稿 · 04-界面与HUD

> 给人通读的版本：`＄{配置项}` 已换成**默认值**、`＄{key:…}` 已换成**按键名**、`§` 色码已去掉，
> 所以读起来就是游戏里的样子；`%s`／`%1＄s` 这类运行时参数保留。
> **颜色与配置联动没有变**——只是这份稿子不显示它们。要在稿子上改文字就照常改，
> 我负责把占位符与 `§` 色码按原样补回去（改「配置相关段落」时保留 `＄{…}` 更省事）。

> 本文件 209 条。

---

### gui.mozzarella.meituan.accept

接单

### gui.mozzarella.meituan.reject

拒单

### gui.mozzarella.news.close

关闭

### hud.mozzarella.athlete_milestone

达到目标，获得 50 金币

### hud.mozzarella.athlete_sprint

奔跑进度：%1$s / %2$s 米

### hud.mozzarella.cluster.lives

集群生命：%s

### hud.mozzarella.coco.gaze

千里眼：%s 人

### hud.mozzarella.coco.gaze_entry

%1$s（%2$s 格）

### hud.mozzarella.faker.free_charges

免费次数：枪 × %s · 食物 × %s

### hud.mozzarella.faker.skin_picked

下位伪造玩家：%s 的皮肤

### hud.mozzarella.faker.skin_random

未指定 · 伪造玩家随机穿戴皮肤

### hud.mozzarella.fanny.donate_awakened

麻烦制造者 · 觉醒

### hud.mozzarella.fanny.donate_none

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.fanny.donate_progress

觉醒进度：%1$s / %2$s

### hud.mozzarella.fanny.donate_to

转账对象：%1$s（每任务 %2$s 金币）

### hud.mozzarella.fog2.fear_right

恐惧值：%1$s / %2$s

### hud.mozzarella.fog2.idle

恐惧 %1$s / %2$s · 蔓延剩余 %3$s 次

### hud.mozzarella.fog2.manifest

显形 %1$s 秒 · 恐惧 %2$s / %3$s

### hud.mozzarella.fog2.manifest_actionbar

显形中：剩余 %1$s 秒

### hud.mozzarella.fog2.manifest_right

显形中 · 恐惧 %1$s / %2$s

### hud.mozzarella.fog2.spread_right

蔓延剩余：%1$s 次

### hud.mozzarella.fog_shadow.idle

恐惧 %1$s / %2$s · 完成任务后可显形

### hud.mozzarella.fog_shadow.manifest

显形 %1$s 秒 · 恐惧 %2$s / %3$s · 被 %4$s 人注视

### hud.mozzarella.fog_shadow.window

可显形 %1$s 秒 · 恐惧 %2$s / %3$s

### hud.mozzarella.haiqing.transfer_none

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.haiqing.transfer_none_eligible

无可转账的杀手阵营玩家

### hud.mozzarella.haiqing.transfer_progress

转账进度：%s / %s 次（满即补发「命运的指引」）

### hud.mozzarella.haiqing.transfer_to

转账对象：%s（每任务 %s 金币）

### hud.mozzarella.haiqing.trauma_banner

<命运创伤>

### hud.mozzarella.heart_racing_food

饮食不健康，身体不适

### hud.mozzarella.heart_racing_sprint

持续奔跑，身体不适

### hud.mozzarella.houshou_margo.mana

魔力：%s / %s

### hud.mozzarella.houshou_margo.mana_regen

魔力：%s / %s（%s 秒后回复 1 点）

### hud.mozzarella.koishi.boredom

恋恋逐渐睡着：%s 秒

### hud.mozzarella.koishi.boredom_warn

你逐渐感到疲惫

### hud.mozzarella.meituan.anonymous_customer

匿名顾客

### hud.mozzarella.meituan.awaiting_pickup

待取货

### hud.mozzarella.meituan.order_line

%s · %s · %s · %s 秒

### hud.mozzarella.meituan.order_line_dist

%s · %s · %s · %s 秒 · %s

### hud.mozzarella.meituan.ready

已备货

### hud.mozzarella.meituan.top_customer

最佳顾客：%s（%s 金币）

### hud.mozzarella.meituan.unknown_goods

未知货物

### hud.mozzarella.mood_freeze

你感到神清气爽

### hud.mozzarella.nikaido_hiro.cd_active

冷却中 %s 秒

### hud.mozzarella.nikaido_hiro.cd_active_now

生效中

### hud.mozzarella.nikaido_hiro.cd_ready

就绪

### hud.mozzarella.nikaido_hiro.deja_vu_name

既视感

### hud.mozzarella.nikaido_hiro.mood

内心状态：%s

### hud.mozzarella.nikaido_hiro.mood_label

内心状态：

### hud.mozzarella.nikaido_hiro.mood_none

无

### hud.mozzarella.nikaido_hiro.mood_relax_progress

放松（ %s / %s 秒）

### hud.mozzarella.nikaido_hiro.mood_tense

紧张

### hud.mozzarella.nikaido_hiro.mood_uneasy

不安

### hud.mozzarella.nikaido_hiro.state_triggered

已触发

### hud.mozzarella.oil_can_apples.feed_progress

喂食进度：%s / %s

### hud.mozzarella.oil_can_apples.satiety_ready

饱腹感已就绪

### hud.mozzarella.rc_car.controlling

■ 遥控中 ■

### hud.mozzarella.rc_car.film

相纸：%s

### hud.mozzarella.rc_car.hint

[W] / [S] 前进后退 · [A] / [D] 转向 · [左键] 拍照 · [右键] 销毁 · 滚轮变焦 · [Shift] 退出

### hud.mozzarella.rc_car.zoom

焦距：× %s

### hud.mozzarella.rien.charge_ready

蓄力完成 · 松手出镰

### hud.mozzarella.rien.charging

镰刀蓄力中

### hud.mozzarella.rien.five

解放Ⅲ

### hud.mozzarella.rien.four

解放Ⅱ

### hud.mozzarella.rien.spoon_charging

叉勺蓄力中 · 提前松手取消

### hud.mozzarella.rien.spoon_ready

蓄力完成 · 松手自杀

### hud.mozzarella.rien.status

业：%s / 20 · %s

### hud.mozzarella.rien.two

解放Ⅰ

### hud.mozzarella.sansi.sixth_sense

第六感

### hud.mozzarella.sansi.sixth_sense_ready

就绪

### hud.mozzarella.sansi.sixth_sense_triggered

已触发

### hud.mozzarella.sansi.sixth_sense_used

已触发

### hud.mozzarella.worm.controlling

控制中：区

### hud.mozzarella.worm.hint

[W] 前进 · [A] / [D] 转向 · [空格] 跳跃 · [Shift] 停止当区

### hud.sre.tip.gamemode.loose_koishi

恋恋的无限心跳大冒险

### hud.sre.tip.gamemode.loose_soyokokoda

凑so狙狙狙

### screen.mozzarella.coco.gaze_empty

现在没有人在看你的照片或直播

### screen.mozzarella.coco.gaze_title

选择要凝视的人

### screen.mozzarella.fanny.choice

麻烦制造者·潜能激发

### screen.mozzarella.fanny.choice_hint

选择要触发的事件，%s 秒后自动选择

### screen.mozzarella.fanny.donate

慷慨解囊

### screen.mozzarella.fanny.donate_nobody

场上没有可转账的目标

### screen.mozzarella.fanny.donate_pending

剩余 %s 次

### screen.mozzarella.fanny.donate_skip

放弃

### screen.mozzarella.fanny.donate_sub

剩余 %1$s 次｜累计转账 %2$s / %3$s

### screen.mozzarella.fanny.donate_title

选择转账对象，每次任务转出 %s 金币

### screen.mozzarella.haiqing.guidance_select

选择 1 名杀手同伙

### screen.mozzarella.hiro_phone.back_hint

点击任意处返回

### screen.mozzarella.hiro_phone.detail_title

个人信息

### screen.mozzarella.hiro_phone.empty

还没有记录

### screen.mozzarella.hiro_phone.hint

点击头像查看具体信息（按房间号排序）

### screen.mozzarella.hiro_phone.modifier_unknown

未知

### screen.mozzarella.hiro_phone.modifiers

修饰符：

### screen.mozzarella.hiro_phone.none

无

### screen.mozzarella.hiro_phone.role

职业：%s

### screen.mozzarella.hiro_phone.role_label

职业：

### screen.mozzarella.hiro_phone.room

房间 %s

### screen.mozzarella.hiro_phone.room_label

房间号：

### screen.mozzarella.hiro_phone.title

玩家信息记录

### screen.mozzarella.meituan.active_empty

手上没有进行中的订单

### screen.mozzarella.meituan.active_header

已接取（%s）

### screen.mozzarella.meituan.customer

顾客：%s

### screen.mozzarella.meituan.goods_unknown

待取货

### screen.mozzarella.meituan.kind

种类：%s

### screen.mozzarella.meituan.order_board

接单机

### screen.mozzarella.meituan.order_request

新订单请求

### screen.mozzarella.meituan.pending_empty

暂无可接的订单

### screen.mozzarella.meituan.pending_header

待接取（%s）

### screen.mozzarella.meituan.pending_line

%1$s · %2$s · %3$s 金币 · 剩余%4$s 秒

### screen.mozzarella.meituan.price

金额：%s 金币

### screen.mozzarella.natsume.aim_actor

选择转向者

### screen.mozzarella.natsume.aim_target

选择朝向目标

### screen.mozzarella.natsume.switch_player

选择要让其切换物品栏的玩家

### screen.mozzarella.natsume.switch_slot

选择要让其切换到的快捷栏序号，0~8

### screen.mozzarella.natsume.title

洗脑

### screen.mozzarella.natsume.use_item

选择要让其使用物品的玩家

### screen.mozzarella.news.hint

滚轮 / ↑ ↓ / PgUp · PgDn 滚动，Home / End 到顶到底

### screen.mozzarella.news.title

更新公告

### screen.mozzarella.order_machine

订单机

### screen.mozzarella.order_machine.empty

没有可下单的物品

### screen.mozzarella.painting.clear

清空

### screen.mozzarella.painting.done

绘画完毕

### screen.mozzarella.painting.hint

左键拖动上色，右键擦除；把 16×16 的格子半数填满以完成

### screen.mozzarella.painting.progress

已填满 %s / %s

### screen.mozzarella.painting.title

画板

### screen.mozzarella.poll.admin

投票管理员

### screen.mozzarella.poll.cannot.admin

投票管理员不参与投票，只能查看结果与结束投票

### screen.mozzarella.poll.cannot.confirmed

你已经确认过这轮投票了，票数不能再改

### screen.mozzarella.poll.cannot.ended

本轮投票已经结束，不能再改票

### screen.mozzarella.poll.confirm.message

确认后立即计入统计，并且不能再改票

### screen.mozzarella.poll.confirm.ok

确认并计票

### screen.mozzarella.poll.confirm.title

确认投票？

### screen.mozzarella.poll.detail

详情

### screen.mozzarella.poll.ended

投票已结束

### screen.mozzarella.poll.faction.all

全部

### screen.mozzarella.poll.faction.bound

绑定职业

### screen.mozzarella.poll.faction.bound.short

绑定

### screen.mozzarella.poll.faction.innocent

平民

### screen.mozzarella.poll.faction.innocent.short

平民

### screen.mozzarella.poll.faction.killer

杀手

### screen.mozzarella.poll.faction.killer.short

杀手

### screen.mozzarella.poll.faction.killer_neutral

杀手方中立

### screen.mozzarella.poll.faction.killer_neutral.short

杀中

### screen.mozzarella.poll.faction.neutral

中立

### screen.mozzarella.poll.faction.neutral.short

中立

### screen.mozzarella.poll.faction.sheriff

警长

### screen.mozzarella.poll.faction.sheriff.short

警长

### screen.mozzarella.poll.field.bound

绑定职业

### screen.mozzarella.poll.field.coins

初始金币

### screen.mozzarella.poll.field.description

职业描述

### screen.mozzarella.poll.field.exclusive

互斥职业

### screen.mozzarella.poll.field.goal

职业目标

### screen.mozzarella.poll.field.income

被动收入

### screen.mozzarella.poll.field.maps

限定地图

### screen.mozzarella.poll.field.max_spawn

最大刷新数量

### screen.mozzarella.poll.field.min_players

最小玩家门槛

### screen.mozzarella.poll.field.mood

心情类型

### screen.mozzarella.poll.field.new_items

新增物品

### screen.mozzarella.poll.field.pool

占用阵营池数量

### screen.mozzarella.poll.field.shop

商店物品

### screen.mozzarella.poll.field.stamina

体力

### screen.mozzarella.poll.field.start_items

初始物品

### screen.mozzarella.poll.field.story

职业故事

### screen.mozzarella.poll.field.transformable

是否被其他职业变换

### screen.mozzarella.poll.hint

左键投票／再点取消 · 右键或点「详情」看投稿全文 · 关窗只存草稿，点「提交投票」并确认后才计票

### screen.mozzarella.poll.no_match

没有符合条件的投稿

### screen.mozzarella.poll.no_votes_left

每人只有 %s 票，需先取消一票再投

### screen.mozzarella.poll.picked

已投

### screen.mozzarella.poll.result

结果

### screen.mozzarella.poll.result.empty

还没有已确认的票。

### screen.mozzarella.poll.result.hidden

本轮结果暂不可见：先确认自己的票，或等投票管理员结束投票

### screen.mozzarella.poll.result.no_voters

每个选项是谁投的，只有投票管理员能看到

### screen.mozzarella.poll.result.subtitle

已确认 %1$s 人 · 每人 %2$s 票

### screen.mozzarella.poll.result.title

投票结果

### screen.mozzarella.poll.search

搜索…

### screen.mozzarella.poll.sort.name

按名称排序

### screen.mozzarella.poll.sort.votes

按票数排序

### screen.mozzarella.poll.submit

已保存

### screen.mozzarella.poll.submit_dirty

提交投票

### screen.mozzarella.poll.submitted

已确认

### screen.mozzarella.poll.subtitle

共 %1$s 份投稿 · %2$s 人已投票

### screen.mozzarella.poll.subtitle_hidden

共 %s 份投稿 · 投票期间不公开票数

### screen.mozzarella.poll.tag.admin

投票管理员

### screen.mozzarella.poll.tag.confirmed

已确认

### screen.mozzarella.poll.tag.ended

投票已结束

### screen.mozzarella.poll.title

职业投票

### screen.mozzarella.poll.unit

票

### screen.mozzarella.poll.unvote

取消这一票

### screen.mozzarella.poll.vote

投这一票

### screen.mozzarella.poll.votes_left

剩余 %s 票

### screen.mozzarella.vote.category.civilian

【平民】已选：%s/%s

### screen.mozzarella.vote.category.killer

【狼】已选：%s/%s

### screen.mozzarella.vote.category.neutral

【中立】已选：%s/%s

### screen.mozzarella.vote.category.police

【警】已选：%s/%s

### screen.mozzarella.vote.confirm

确认投票

### screen.mozzarella.vote.hint

每栏上限：狼×1　警×1　中立×1　平民×3，可不选满

### screen.mozzarella.vote.title

角色投票

### screen.roleintroduce.category.mozzarella

花菜

### title.mozzarella.coco.rewind

时 间 回 溯

### title.mozzarella.coco.rewind.subtitle

魔女倒下了，%s 人被拉回魔女化之前

### title.mozzarella.coco.rewind.subtitle_none

魔女倒下了，一切回到魔女化之前

### toast.mozzarella.version.desc

你的版本 %1$s / 服务器版本 %2$s

### toast.mozzarella.version.title

Mozzarella 的版本不一致！

### widget.mozzarella.faker.deselect

取消指定，改为随机皮肤

### widget.mozzarella.faker.select

让伪造玩家穿戴 %s 的皮肤

### widget.mozzarella.fanny.deselect

不再转给 %s

### widget.mozzarella.fanny.select

转给 %1$s（每次任务 %2$s 金币）

### widget.mozzarella.haiqing.transfer_deselect

取消转账给 %s

### widget.mozzarella.haiqing.transfer_select

选 %s 为转账对象（每次任务 %s 金币）
