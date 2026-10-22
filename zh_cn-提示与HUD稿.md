# zh_cn.json 提示与 HUD 稿（快捷栏、动作栏、界面小字）

> 从 `zh_cn.json` 里单独抽出来的**提示类文本**：`hud.*`（屏幕角落 / 快捷栏上方的状态行）、
> `widget.*`（列表与头像上的按钮文字）、`toast.*`（弹窗）、`title.*`、`gui.*`。
> 格式与游玩文本稿一致：**`### 键名` 后面跟着的文字就是这个键的值**；`｜` 后面是用途备注（给我看的）。
> ⚠️ 本稿里的 `＄` 就是半角美元符号（避免 Markdown 把它当公式开头）；`＄{配置项名}`、`%1＄s` 这类占位符**原样保留**。
> 改完交回，我重新生成这份稿子再回写 `zh_cn.json`。

> 本稿共 **87** 个键（`zh_cn.json` 里一共 1751 个，这里是其中一类）。

### hud.mozzarella.athlete_milestone ｜ HUD / 快捷栏文字

达到目标，获得 50 金币

### hud.mozzarella.athlete_sprint ｜ HUD / 快捷栏文字

奔跑进度：%1＄s / %2＄s 米

### hud.mozzarella.cluster.lives ｜ HUD / 快捷栏文字

集群生命：%s

### hud.mozzarella.coco.gaze ｜ HUD / 快捷栏文字

千里眼：%s 人

### hud.mozzarella.coco.gaze_entry ｜ HUD / 快捷栏文字

%1＄s（%2＄s 格）

### hud.mozzarella.faker.free_charges ｜ HUD / 快捷栏文字

免费次数：枪 × %s · 食物 × %s

### hud.mozzarella.faker.skin_picked ｜ HUD / 快捷栏文字

下位伪造玩家：%s 的皮肤

### hud.mozzarella.faker.skin_random ｜ HUD / 快捷栏文字

未指定 · 伪造玩家随机穿戴皮肤

### hud.mozzarella.fanny.donate_awakened ｜ HUD / 快捷栏文字

麻烦制造者 · 觉醒

### hud.mozzarella.fanny.donate_none ｜ HUD / 快捷栏文字

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.fanny.donate_progress ｜ HUD / 快捷栏文字

觉醒进度：%1＄s / %2＄s

### hud.mozzarella.fanny.donate_to ｜ HUD / 快捷栏文字

转账对象：%1＄s（每任务 %2＄s 金币）

### hud.mozzarella.fog2.fear_right ｜ HUD / 快捷栏文字

恐惧值：%1＄s / %2＄s

### hud.mozzarella.fog2.idle ｜ HUD / 快捷栏文字

恐惧 %1＄s / %2＄s · 蔓延剩余 %3＄s 次

### hud.mozzarella.fog2.manifest ｜ HUD / 快捷栏文字

显形 %1＄s 秒 · 恐惧 %2＄s / %3＄s

### hud.mozzarella.fog2.manifest_actionbar ｜ HUD / 快捷栏文字

显形中：剩余 %1＄s 秒

### hud.mozzarella.fog2.manifest_right ｜ HUD / 快捷栏文字

显形中 · 恐惧 %1＄s / %2＄s

### hud.mozzarella.fog2.spread_right ｜ HUD / 快捷栏文字

蔓延剩余：%1＄s 次

### hud.mozzarella.fog_shadow.idle ｜ HUD / 快捷栏文字

恐惧 %1＄s / %2＄s · 完成任务后可显形

### hud.mozzarella.fog_shadow.manifest ｜ HUD / 快捷栏文字

显形 %1＄s 秒 · 恐惧 %2＄s / %3＄s · 被 %4＄s 人注视

### hud.mozzarella.fog_shadow.window ｜ HUD / 快捷栏文字

可显形 %1＄s 秒 · 恐惧 %2＄s / %3＄s

### hud.mozzarella.haiqing.transfer_none ｜ HUD / 快捷栏文字

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.haiqing.transfer_none_eligible ｜ HUD / 快捷栏文字

无可转账的杀手阵营玩家

### hud.mozzarella.haiqing.transfer_progress ｜ HUD / 快捷栏文字

转账进度：%s / %s 次（满即补发§b「命运的指引」§r）

### hud.mozzarella.haiqing.transfer_to ｜ HUD / 快捷栏文字

转账对象：%s（每任务 %s 金币）

### hud.mozzarella.haiqing.trauma_banner ｜ HUD / 快捷栏文字

§b<命运创伤>§r

### hud.mozzarella.heart_racing_food ｜ HUD / 快捷栏文字

饮食不健康，身体不适

### hud.mozzarella.heart_racing_sprint ｜ HUD / 快捷栏文字

持续奔跑，身体不适

### hud.mozzarella.houshou_margo.mana ｜ HUD / 快捷栏文字

魔力：%s / %s

### hud.mozzarella.houshou_margo.mana_regen ｜ HUD / 快捷栏文字

魔力：%s / %s（%s 秒后回复 1 点）

### hud.mozzarella.koishi.boredom ｜ HUD / 快捷栏文字

恋恋逐渐睡着：%s 秒

### hud.mozzarella.koishi.boredom_warn ｜ HUD / 快捷栏文字

你逐渐感到疲惫

### hud.mozzarella.meituan.anonymous_customer ｜ HUD / 快捷栏文字

匿名顾客

### hud.mozzarella.meituan.awaiting_pickup ｜ HUD / 快捷栏文字

待取货

### hud.mozzarella.meituan.order_line ｜ HUD / 快捷栏文字

%s · %s · %s · %s 秒

### hud.mozzarella.meituan.order_line_dist ｜ HUD / 快捷栏文字

%s · %s · %s · %s 秒 · %s

### hud.mozzarella.meituan.ready ｜ HUD / 快捷栏文字

已备货

### hud.mozzarella.meituan.top_customer ｜ HUD / 快捷栏文字

最佳顾客：%s（%s 金币）

### hud.mozzarella.meituan.unknown_goods ｜ HUD / 快捷栏文字

未知货物

### hud.mozzarella.mood_freeze ｜ HUD / 快捷栏文字

你感到神清气爽

### hud.mozzarella.nikaido_hiro.cd_active ｜ HUD / 快捷栏文字

冷却中 %s 秒

### hud.mozzarella.nikaido_hiro.cd_active_now ｜ HUD / 快捷栏文字

生效中

### hud.mozzarella.nikaido_hiro.cd_ready ｜ HUD / 快捷栏文字

就绪

### hud.mozzarella.nikaido_hiro.deja_vu_name ｜ HUD / 快捷栏文字

既视感

### hud.mozzarella.nikaido_hiro.mood ｜ HUD / 快捷栏文字

内心状态：%s

### hud.mozzarella.nikaido_hiro.mood_label ｜ HUD / 快捷栏文字

内心状态：

### hud.mozzarella.nikaido_hiro.mood_none ｜ HUD / 快捷栏文字

无

### hud.mozzarella.nikaido_hiro.mood_relax_progress ｜ HUD / 快捷栏文字

放松（ %s / %s 秒）

### hud.mozzarella.nikaido_hiro.mood_tense ｜ HUD / 快捷栏文字

紧张

### hud.mozzarella.nikaido_hiro.mood_uneasy ｜ HUD / 快捷栏文字

不安

### hud.mozzarella.nikaido_hiro.state_triggered ｜ HUD / 快捷栏文字

已触发

### hud.mozzarella.oil_can_apples.feed_progress ｜ HUD / 快捷栏文字

喂食进度：%s / %s

### hud.mozzarella.oil_can_apples.satiety_ready ｜ HUD / 快捷栏文字

饱腹感已就绪

### hud.mozzarella.rc_car.controlling ｜ HUD / 快捷栏文字

■ 遥控中 ■

### hud.mozzarella.rc_car.film ｜ HUD / 快捷栏文字

相纸：%s

### hud.mozzarella.rc_car.hint ｜ HUD / 快捷栏文字

[＄{key:forward}] / [＄{key:back}] 前进后退 · [＄{key:left}] / [＄{key:right}] 转向 · [＄{key:attack}] 拍照 · [＄{key:use}] 销毁 · 滚轮变焦 · [＄{key:sneak}] 退出

### hud.mozzarella.rc_car.zoom ｜ HUD / 快捷栏文字

焦距：× %s

### hud.mozzarella.rien.charge_ready ｜ HUD / 快捷栏文字

蓄力完成 · 松手出镰

### hud.mozzarella.rien.charging ｜ HUD / 快捷栏文字

镰刀蓄力中

### hud.mozzarella.rien.five ｜ HUD / 快捷栏文字

解放Ⅲ

### hud.mozzarella.rien.four ｜ HUD / 快捷栏文字

解放Ⅱ

### hud.mozzarella.rien.spoon_charging ｜ HUD / 快捷栏文字

叉勺蓄力中 · 提前松手取消

### hud.mozzarella.rien.spoon_ready ｜ HUD / 快捷栏文字

蓄力完成 · 松手自杀

### hud.mozzarella.rien.status ｜ HUD / 快捷栏文字

业：%s / 20 · %s

### hud.mozzarella.rien.two ｜ HUD / 快捷栏文字

解放Ⅰ

### hud.mozzarella.sansi.sixth_sense ｜ HUD / 快捷栏文字

第六感

### hud.mozzarella.sansi.sixth_sense_ready ｜ HUD / 快捷栏文字

就绪

### hud.mozzarella.sansi.sixth_sense_triggered ｜ HUD / 快捷栏文字

已触发

### hud.mozzarella.sansi.sixth_sense_used ｜ HUD / 快捷栏文字

已触发

### hud.mozzarella.worm.controlling ｜ HUD / 快捷栏文字

控制中：区

### hud.mozzarella.worm.hint ｜ HUD / 快捷栏文字

[＄{key:forward}] 前进 · [＄{key:left}] / [＄{key:right}] 转向 · [＄{key:jump}] 跳跃 · [＄{key:sneak}] 停止当区

### hud.sre.tip.gamemode.loose_koishi ｜ HUD / 快捷栏文字

恋恋的无限心跳大冒险

### hud.sre.tip.gamemode.loose_soyokokoda ｜ HUD / 快捷栏文字

凑so狙狙狙

### widget.mozzarella.faker.deselect ｜ 交互提示（列表/头像上的按钮文字）

取消指定，改为随机皮肤

### widget.mozzarella.faker.select ｜ 交互提示（列表/头像上的按钮文字）

让伪造玩家穿戴 %s 的皮肤

### widget.mozzarella.fanny.deselect ｜ 交互提示（列表/头像上的按钮文字）

不再转给 %s

### widget.mozzarella.fanny.select ｜ 交互提示（列表/头像上的按钮文字）

转给 %1＄s（每次任务 %2＄s 金币）

### widget.mozzarella.haiqing.transfer_deselect ｜ 交互提示（列表/头像上的按钮文字）

取消转账给 %s

### widget.mozzarella.haiqing.transfer_select ｜ 交互提示（列表/头像上的按钮文字）

选 %s 为转账对象（每次任务 %s 金币）

### title.mozzarella.coco.rewind ｜ 标题文字

时 间 回 溯

### title.mozzarella.coco.rewind.subtitle ｜ 标题文字

魔女倒下了，%s 人被拉回魔女化之前

### title.mozzarella.coco.rewind.subtitle_none ｜ 标题文字

魔女倒下了，一切回到魔女化之前

### gui.mozzarella.meituan.accept ｜ 界面文字（原版界面）

接单

### gui.mozzarella.meituan.reject ｜ 界面文字（原版界面）

拒单

### gui.mozzarella.news.close ｜ 界面文字（原版界面）

关闭

### toast.mozzarella.version.desc ｜ 弹窗提示

你的版本 %1＄s / 服务器版本 %2＄s

### toast.mozzarella.version.title ｜ 弹窗提示

§cMozzarella 的版本不一致！
