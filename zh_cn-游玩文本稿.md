# zh_cn.json 游玩文本稿（玩家游玩时看得见的部分）

> 这是从 `zh_cn-编辑稿.md` 里**切出来的"玩家看得见"的文本**：职业名、职业目标、职业描述、技能名、
> 物品名与提示、HUD / 快捷栏文字、界面文字、游戏内提示、死因、字幕等。
> **技术性的 873 个键不在这份稿里**（`text.autoconfig.*` 配置项名与说明、`commands.mozzarella.*` 指令反馈、
> `config.mozzarella.*` 配置界面），按你的口径这轮不动——它们原样留在 json 里。

## 怎么写

1. **一行 `### 键名` 后面跟着的文字就是这个键的值**：真实换行＝游戏里的换行，可以多行、可以有空行。
   键名**不要改、不要删**（顺序随便，我按键名认）；`｜` 后面那句备注是给你看的、我不会读进去。
2. **直接写纯文本**，颜色码与按键写法我来补。需要我转换时，在值的**第一行**写一句要求
   （例如「（职业介绍，第一行阵营色大字）」「（按键写成 {key:技能键}）」），那行批注我会删掉。
   `§` 开头的色码留着 / 删掉 / 改写都行，我按上下文补齐。
3. ⚠️ **本稿里的 `＄` 就是那个半角美元符号**——Markdown 会把半角美元符号当公式开头，
   把后面的字渲染成怪字体，所以这份稿子统一换成了全角。下面两种东西**原样保留、数量与顺序别动**：
   - `＄{配置项名}`：配置值占位符（游戏里会显示成当前配置的数字 / 开关）；
   - `%1＄s`、`%2＄s`、`%s`：运行时填进去的参数（玩家名、金币数等）。
4. 职业描述末尾那段 `§7相关配置：` 属技术内容，**整段不用管**，留着就行。
5. 不确定某个键显示在游戏里的什么位置 → 留空不填，或直接问我。

## 这份稿里有什么、怎么找

在编辑器里搜下面的前缀就能跳到对应的一类（顺序就是这个顺序）：

| 搜索 | 是什么 | 键数 | 状态 |
| --- | --- | --- | --- |
| `### announcement.star.role.` / `.goals.` / `.win.` / `.lose.` | 职业公布时的**职业名 / 职业目标 / 胜负播报** | 72 | 改过 5 条 |
| `### info.screen.roleid.` | **职业描述**（不带 `.simple`＝完整版，带＝简介） | 50 | ✅ 全部已按新笔法重写 |
| `### info.screen.modifier.` / `### info.screen.mozzarella.` | 修饰符介绍 / 希罗判定等级三档说明 | 6 | ✅ 已重写 |
| `### star.story.` | 角色登场剧情小传 | 7 | 你说不用改 |
| `### skill.mozzarella.` | **技能栏上的技能名**（含古怪神探技能池 13 个事件名） | 47 | 待改 |
| `### item.mozzarella.` / `### itemGroup.` | 物品名与说明（另有单独一份 `zh_cn-物品文本稿.md`） | 111 | 你说你来改 |
| `### hud.` / `### widget.` | HUD、快捷栏文字、交互按钮（另有单独一份 `zh_cn-提示与HUD稿.md`） | 87 | 你说你来改 |
| `### message.mozzarella.` | **游戏内提示**（动作栏／聊天栏那句："金币不足，无法使用【专注】。"） | 301 | 待改 |
| `### screen.mozzarella.` | **自研界面里的字**（订单机、希罗的手机、转账选择、画板、投稿投票…） | 121 | 待改 |
| `### death_reason.` / `### subtitles.` / `### directive.` / 其它 | 死因 / 音效字幕 / 里恩指令文本 / 预览、阵营名、实体名等 | 89 | 待改 |

## 改完怎么交回

保存后跟我说一声即可。我会先跑 `python -X utf8 tools/playtext.py check` 把"你改了哪些键、新旧对照"
列出来给你过目，再 `apply` 写回 `zh_cn.json`，然后照常出版本。

> 如果同时有好几份稿（本稿 / 物品稿 / 提示与HUD稿），改了哪份就说一声；同一个键出现在两份稿里时，
> 我会以你改过的那份为准（两边都改过会报警，不会静默覆盖）。

> 本稿共 **878** 个键（`zh_cn.json` 里一共 1751 个）。

### announcement.star.role.bad_soyokokoda ｜ 职业公布 · 职业名

凑so

### announcement.star.role.cluster ｜ 职业公布 · 职业名

集群

### announcement.star.role.coco ｜ 职业公布 · 职业名

泽渡可可

### announcement.star.role.faker ｜ 职业公布 · 职业名

伪造家

### announcement.star.role.fanny ｜ 职业公布 · 职业名

古怪神探

### announcement.star.role.fog_shadow ｜ 职业公布 · 职业名

过往的雾影

### announcement.star.role.fog_shadow_afterimage ｜ 职业公布 · 职业名

雾影残像

### announcement.star.role.fog_shadow_v2 ｜ 职业公布 · 职业名

雾影

### announcement.star.role.haiqing ｜ 职业公布 · 职业名

命运少女

### announcement.star.role.houshou_margo ｜ 职业公布 · 职业名

宝生玛格

### announcement.star.role.koishi ｜ 职业公布 · 职业名

古明地恋

### announcement.star.role.loose_koishi ｜ 职业公布 · 职业名

恋跳·恋

### announcement.star.role.loose_soyokokoda ｜ 职业公布 · 职业名

亡命凑so

### announcement.star.role.meituan ｜ 职业公布 · 职业名

外卖员

### announcement.star.role.natsume_anan ｜ 职业公布 · 职业名

夏目安安

### announcement.star.role.nikaido_hiro ｜ 职业公布 · 职业名

二阶堂希罗

### announcement.star.role.oil_can_apples ｜ 职业公布 · 职业名

富士犯

### announcement.star.role.pig_bo ｜ 职业公布 · 职业名

超级无敌牛福波奇大帝

### announcement.star.role.rien ｜ 职业公布 · 职业名

食指·神谕代行者

### announcement.star.role.saeki_miria ｜ 职业公布 · 职业名

佐伯米莉亚

### announcement.star.role.sansi ｜ 职业公布 · 职业名

小骑士三四

### announcement.star.role.scene ｜ 职业公布 · 职业名

稀音

### announcement.star.role.soyokokoda ｜ 职业公布 · 职业名

soyokokoda

### announcement.star.role.tainted_judas ｜ 职业公布 · 职业名

堕化犹大

### announcement.star.role.tono_hanna ｜ 职业公布 · 职业名

远野汉娜

### announcement.star.goals.bad_soyokokoda ｜ 职业公布 · 职业目标（凑so）

静待时机，一击毙命

### announcement.star.goals.cluster ｜ 职业公布 · 职业目标（集群）

我们，一同，一起，一并

### announcement.star.goals.coco ｜ 职业公布 · 职业目标（泽渡可可）

孤独的实况博主

### announcement.star.goals.faker ｜ 职业公布 · 职业目标（伪造家）

有时候，请别太相信你的眼睛......

### announcement.star.goals.fanny ｜ 职业公布 · 职业目标（古怪神探）

搜查，分析，解明！

### announcement.star.goals.fog_shadow ｜ 职业公布 · 职业目标（过往的雾影）

将恐慌刻进他们的眼睛

### announcement.star.goals.fog_shadow_afterimage ｜ 职业公布 · 职业目标（雾影残像）

恐慌不曾停歇

### announcement.star.goals.fog_shadow_v2 ｜ 职业公布 · 职业目标（雾影）

恐慌蔓延

### announcement.star.goals.haiqing ｜ 职业公布 · 职业目标（命运少女）

追寻命运的指引

### announcement.star.goals.houshou_margo ｜ 职业公布 · 职业目标（宝生玛格）

为达目的，欺诈他人

### announcement.star.goals.koishi ｜ 职业公布 · 职业目标（古明地恋）

紧闭的恋之瞳

### announcement.star.goals.loose_koishi ｜ 职业公布 · 职业目标（恋跳·恋）

恋恋的无限心跳大冒险专属职业

### announcement.star.goals.loose_soyokokoda ｜ 职业公布 · 职业目标（亡命凑so）

凑so狙狙狙专属职业

### announcement.star.goals.meituan ｜ 职业公布 · 职业目标（外卖员）

你好，你的外卖

### announcement.star.goals.natsume_anan ｜ 职业公布 · 职业目标（夏目安安）

暗中操纵他人，隐匿于人群

### announcement.star.goals.nikaido_hiro ｜ 职业公布 · 职业目标（二阶堂希罗）

这是...回溯了吗？

### announcement.star.goals.oil_can_apples ｜ 职业公布 · 职业目标（富士犯）

喂所有人吃苹果，然后灌入他们

### announcement.star.goals.pig_bo ｜ 职业公布 · 职业目标（超级无敌牛福波奇大帝）

建立超级无敌牛福波奇大帝国

### announcement.star.goals.rien ｜ 职业公布 · 职业目标（食指·神谕代行者）

无我梦中，阿鼻叫唤，支离灭裂

### announcement.star.goals.saeki_miria ｜ 职业公布 · 职业目标（佐伯米莉亚）

交换身份，瞒天过海

### announcement.star.goals.sansi ｜ 职业公布 · 职业目标（小骑士三四）

运用强大的追踪与近战能力击溃敌人

### announcement.star.goals.scene ｜ 职业公布 · 职业目标（稀音）

使用“镜头”记录场上的一切！

### announcement.star.goals.soyokokoda ｜ 职业公布 · 职业目标（soyokokoda）

使用帅气的秒狙，瞬杀敌人

### announcement.star.goals.tainted_judas ｜ 职业公布 · 职业目标（堕化犹大）

一个背叛者，一个噬影杀手

### announcement.star.goals.tono_hanna ｜ 职业公布 · 职业目标（远野汉娜）

这就是本小姐的魔法desuwa！

### announcement.star.win.fog_shadow ｜ 职业公布 · 胜利播报（过往的雾影）

雾影胜利！

### announcement.star.win.fog_shadow_v2 ｜ 职业公布 · 胜利播报（雾影）

雾影胜利！

### announcement.star.win.koishi ｜ 职业公布 · 胜利播报（古明地恋）

乘客获胜！

### announcement.star.win.loose_end ｜ 职业公布 · 胜利播报

结局已定！

### announcement.star.win.loose_ends ｜ 职业公布 · 胜利播报

结局已定！

### announcement.star.win.meituan ｜ 职业公布 · 胜利播报（外卖员）

外卖员跟随他的大客户一并获胜！

### announcement.star.lose.koishi ｜ 职业公布 · 失败播报（古明地恋）

乘客获胜！

### announcement.star.loose_ends.goal ｜ 职业公布 · 其它播报

激烈的战斗最终迎来胜者！

### announcement.star.loose_ends.winner ｜ 职业公布 · 其它播报

亡命者 %s 获胜！

### announcement.star.modifier.upside_down ｜ 职业公布 · 其它播报

倒吊人

### announcement.star.modifier.wei ｜ 职业公布 · 其它播报

卫！

### announcement.star.modifier.worm ｜ 职业公布 · 其它播报

区

### announcement.mozzarella.loose_end.win_message ｜ 本模组播报

激烈的战斗最终迎来胜者！

### announcement.mozzarella.loose_end.win_title ｜ 本模组播报

结局已定！

### announcement.mozzarella.loose_koishi.goal ｜ 本模组播报

活到最后

### announcement.mozzarella.loose_koishi.premise ｜ 本模组播报

本场模式为：恋恋的无限心跳大冒险

### announcement.mozzarella.loose_koishi.welcome ｜ 本模组播报

欢迎登车——恋跳·恋

### announcement.mozzarella.loose_koishi.winner ｜ 本模组播报

恋跳·恋 %s 获胜！

### announcement.mozzarella.loose_soyokokoda.goal ｜ 本模组播报

活到最后

### announcement.mozzarella.loose_soyokokoda.premise ｜ 本模组播报

本场模式为：凑so狙狙狙

### announcement.mozzarella.loose_soyokokoda.welcome ｜ 本模组播报

欢迎登车——亡命凑so

### announcement.mozzarella.loose_soyokokoda.winner ｜ 本模组播报

亡命凑so %s 获胜！

### star.story.role.coco ｜ 剧情文本（泽渡可可）

泽渡可可，一个人开着直播的实况博主。她受不了独处太久——那会把她拽回捉迷藏里再没被找到的那个下午；可她也待不住人堆，超过一会儿就忍不住开口伤人。于是她只能在两种难受之间反复横跳，直到有一天什么都撑不住了。

### star.story.role.faker ｜ 剧情文本（伪造家）

“哈哈哈，哈哈哈哈哈哈哈哈......”
“你们生下来便带着一副副假面，可却为何还要指责我？”

虚伪，善变，这是他最常听到的词汇。
人人纷纷指责他，仅仅是因为一场火灾，还是一个孩子的他漏出了笑容。
§b「都这种情况还笑得出来？」「你个反社会人格的***」§r

“啊......是吗？你们都这样认为啊......”
“既然如此，哈哈哈， 我就遵循你们的说法，做给你们看吧！”

荒芜的大地上，自相残杀的人们堆成了一个个§b「艺术品」§r
“反正，那场大火，的确是我放的......”

### star.story.role.meituan ｜ 剧情文本（外卖员）

马苏里拉外卖，使命必达！！

### star.story.role.natsume_anan ｜ 剧情文本（夏目安安）

夏目安安，看似柔弱的少女，却掌握着以言语与暗示操纵人心的魔法。她总能让人在不知不觉间照着她的意思行动——只是这份力量并不总是听话，一旦失控，连她自己也会被卷入那场喧闹的派对。

### star.story.role.scene ｜ 剧情文本（稀音）

摄影师稀音，行动较为缓慢，擅长通过“镜头”小车来勘察战场，传达图像信息。不善言辞，喜欢雨天，最近受邀前来为魔女岛等地提供地形考察与战场侦察等服务。

在魔女岛生活期间，她似乎对擅长画画的诺亚格外关注。

### star.story.role.soyokokoda ｜ 剧情文本（soyokokoda）

soyo招招招。

### star.story.role.tainted_judas ｜ 剧情文本（堕化犹大）

“除酵节，又叫逾越节，近了。祭司长和文士在想法子怎样杀害耶稣，因他们惧怕百姓。这时，撒但入了那称为加略人犹大的心。他本是十二使徒里的一个。”

—— 《路加福音》第22章第1~3节

### info.screen.modifier.upside_down ｜ 修饰符介绍

啊~~~倒吊人！！！

你的模型上下颠倒。

### info.screen.modifier.wei ｜ 修饰符介绍

想卫了……

你佩戴卫戍协议中的表情面具，面具在黑暗中可被看见。

### info.screen.modifier.worm ｜ 修饰符介绍

！？区区？！

死亡后，会在死亡地点留下只顶着你脑袋的§b「区」§r，你可以操控它。
操控方式：[W] 前进、[A] / [D] 转向、[空格] 跳跃、[Shift] 停止当§b「区」§r。

§b「区」§r受到攻击后将死亡。

停止当§b「区」§r或玩家离开游戏后，§b「区」§r消失。
§b「区」§r状态下，仍被视作死亡状态。

### info.screen.mozzarella.nikaido_hiro.deja_vu.0 ｜ 别处引用的说明段

 · §e【既视感】§r触发并离开触发范围后，将进入 ＄{hiroDejaVuCooldownSeconds} 秒冷却。

### info.screen.mozzarella.nikaido_hiro.deja_vu.1 ｜ 别处引用的说明段

 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 ＄{hiroDejaVuCrowdRadiusBlocks} 格中至少存在 ＄{hiroDejaVuResetCount} 名其他玩家，累计 ＄{hiroDejaVuResetSeconds} 秒，使其恢复。

### info.screen.mozzarella.nikaido_hiro.deja_vu.2 ｜ 别处引用的说明段

 · §e【既视感】§r每场对局仅能触发 1 次。

### info.screen.roleid.bad_soyokokoda ｜ 职业描述（完整，含末尾「相关配置」段）（凑so）

§c§l杀手阵营§r

初始携带§b「狙击枪」§r与§b「倍镜」§r。
无法在商店中购买除§b「马格南」§r以外的任何杀人物品。

§b「狙击枪」§r
 · 命中 ＄{badSoyokokodaShieldBypassRange} 格以外的玩家时，无视其护盾。
 · 手持§b「狙击枪」§r时，移动速度降低。
 · 使用§b「狙击枪」§r击杀玩家后，进入 ＄{badSoyokokodaKillCooldownSeconds} 秒冷却。
 · 开枪时，将发出全图可闻的枪声，并根据弹药类型令自身发光。

§b「马格南」§r
 · 手持§b「狙击枪」§r，按 [R] 装填，优先装填副手栏的§b「马格南」§r，其次按快捷栏顺序装填。
 · §b「马格南子弹」§r（售价：＄{badSoyokokodaMagnumPrice} 金币 | 发光：＄{badSoyokokodaShotHighlightSeconds} 秒）：普通子弹。
 · §b「贯穿马格南」§r（售价： ＄{badSoyokokodaPenetratingMagnumPrice} 金币 | 发光：＄{badSoyokokodaPenetratingHighlightSeconds} 秒）：可贯穿玩家，至多贯穿 1 次，无法贯穿墙体。
 · §b「消音马格南」§r（售价：＄{badSoyokokodaSilencedMagnumPrice} 金币 | 发光： 0 秒）：枪声仅传播至半径 ＄{badSoyokokodaSilencedRadius} 格内。
 · §b「爆破马格南」§r（售价：330 金币 | 发光：＄{badSoyokokodaPiercingHighlightSeconds} 秒）：命中墙体或玩家后爆炸。
 · §b「穿墙马格南」§r（售价：＄{badSoyokokodaPiercingMagnumPrice} 金币 | 发光：＄{badSoyokokodaPiercingHighlightSeconds} 秒）：完全无视墙体，击杀弹道上的所有玩家。

§6主动技能【隐匿行踪】§r§2（冷却：＄{badSoyokokodaSkillCooldownSeconds} 秒）§r
 · 获得持续 ＄{badSoyokokodaVanishSeconds} 秒的隐身，隐身期间不隐藏手持物。
 · 隐身期间射击会立刻结束隐身。
§6【隐匿行踪·急行】§r
 · 在发光期间使用，则会立刻解除发光，获得 ＄{badSoyokokodaShortVanishSeconds} 秒隐身、＄{badSoyokokodaEscapeSpeedSeconds} 秒速度，并返还 50% 击杀冷却。
§6【隐匿行踪·代偿】§r
 · 若上次射击未命中玩家，则使用§6【隐匿行踪】§r将获得 ＄{badSoyokokodaCompensationBullets} 颗§b「马格南子弹」§r，且解除发光与隐身时间降低至 2.5 秒，不再获得速度，也不返还击杀冷却。结束后，按发光剩余时间 - 2.5 秒恢复发光。

——
职业设计：soyokokoda

### info.screen.roleid.bad_soyokokoda.simple ｜ 职业描述（简介，一两句）（凑so）

§c§l杀手阵营§r
初始携带§b「狙击枪」§r与§b「倍镜」§r。
命中 ＄{badSoyokokodaShieldBypassRange} 格以外的玩家时无视护盾，手持§b「狙击枪」§r时移速降低，射击后枪声全图可闻，并令自身发光。§b「狙击枪」§r击杀冷却 ＄{badSoyokokodaKillCooldownSeconds} 秒。
使用§b「马格南」§r作为弹药，各种§b「马格南」§r的效果不同，射击后的发光时间也不同。
§6主动技能§6【隐匿行踪】§r§r§2（冷却：＄{badSoyokokodaSkillCooldownSeconds} 秒）§r：
 · 隐身 ＄{badSoyokokodaVanishSeconds} 秒，不隐藏手持物。
 · 若在未空枪后发光期间使用，解除发光，获得 ＄{badSoyokokodaShortVanishSeconds} 秒隐身、＄{badSoyokokodaEscapeSpeedSeconds} 秒速度，返还击杀冷却 50% 。
 · 若空枪后使用，则获得§b「马格南子弹」§r，隐身时间降低至 2.5 秒，发光在隐身结束后恢复。

### info.screen.roleid.cluster ｜ 职业描述（完整，含末尾「相关配置」段）（集群）

§c§l杀手阵营§r

职业抽取时，若杀手阵营存在集群，则所有杀手阵营的玩家均被分配为集群。

§e【集群效应】§r
 · 所有集群共享生命，无视距离语音交流。
 · 若场上存在 X 名集群，则所有集群需累计受到致死伤害 X 次后一同死亡。
 · 集群的任意物品进入冷却后，使 ＄{clusterProximityBlocks} 格内的其他集群重置物品冷却。
 · 若某集群受到致死伤害，则 8 格内的其他集群受到同样的致死伤害。
§e【孤立效应】§r
 · 集群距离其他集群 8 格以上时，物品冷却时长增加至 ＄{clusterIsolatedCooldownPct}% 。

§6主动技能【集群作战】§r§2（冷却：＄{clusterRallyCooldownSeconds} 秒）§r
 · 将所有集群传送至自身。
 · 所有集群共享冷却。

——
职业设计：恋恋

### info.screen.roleid.cluster.simple ｜ 职业描述（简介，一两句）（集群）

§c§l杀手阵营§r
所有集群无视距离语音交流。
X 名集群需累计被攻击 X 次后死亡。
＄{clusterProximityBlocks} 格内存在其他集群时，互相重置物品冷却，且一并受到攻击。
＄{clusterProximityBlocks} 格内无其他集群时，物品冷却时长增加至 ＄{clusterIsolatedCooldownPct}% 。
§6主动技能【集群作战】§r§2（冷却：＄{clusterRallyCooldownSeconds} 秒）§r
 · 将所有集群传送至自身，所有集群共享冷却。

### info.screen.roleid.coco ｜ 职业描述（完整，含末尾「相关配置」段）（泽渡可可）

§e§l中立阵营§r

§6主动技能【直播】§r§2（花费：＄{cocoStreamCost} 金币 | 冷却：＄{cocoStreamCooldownSeconds} 秒）§r
 · 在前方摆下§b「直播设备」§r，任何玩家按 [右键] 即可进入直播间，视角切换至§b「直播设备」§r上，再次按 [右键] 或点按 [Shift] 退出。
 · 每有名玩家首次进入直播间，泽渡可可获得 ＄{cocoStreamViewerBonus} 金币。
 · 泽渡可可使用§b「直播设备」§r可切换出镜，出镜时观众将可被§e【千里眼】§r观察。
 · 直播持续 ＄{cocoStreamSeconds} 秒后，自动下播。
 · §b「直播设备」§r可被破坏。
 · 手持§b「自拍照」§r对§b「直播设备」§r按 [右键] 可代为出镜，无需自身在场。

§e【千里眼】§r
 · 若有玩家在观察§b「自拍照」§r或正在观看泽渡可可出镜的直播时，屏幕右侧将列出观众。
 · 同时按 [Shift] + [G] 可从观众中选择 1 名，切换至第三人称视角观察，按 [Shift] 退出观察。若观察对象距离过远，则画面显示为空白。

§e【嘴臭】§r
 · 与玩家相处 ＄{cocoSocialSeconds} 秒后会辱骂对方，理智下降速度增加 ＄{cocoMoodDrainExtraPercent}% 。
§e【捉迷藏创伤综合征】§r
 · 独处超过 ＄{cocoAloneSeconds} 秒，理智下降速度加快 50% 。

§e【魔女化】§r
 · 若理智归零，立刻进入§e【魔女化】§r状态。
 · 此状态下，全场玩家接收到 ＄{cocoWitchSeconds} 秒倒计时。泽渡可可需在限时内杀死所有玩家。
 · 攻击玩家造成击退，对同一玩家攻击 ＄{cocoClawHitsToKill} 次后致死。
 · 空手按 [右键] 门可直接撬开，摧毁门锁。
 · 获得 1 层护盾，被破坏 ＄{cocoShieldRegenSeconds} 秒后恢复。
 · 所有玩家均变为§e【千里眼】§r的观众。
 · 180 秒后，若未杀死所有玩家，则死亡。
 · 若§e【魔女化】§r期间被杀死，或超时结束，则对局恢复至§e【魔女化】§r开始前一刻。

胜利条件：
1. 未进入§e【魔女化】§r，存活到最后即可获胜，不影响其他阵营。
2. 进入§e【魔女化】§r，则需杀死所有玩家以获胜。

——
职业设计：典狱长&可可

### info.screen.roleid.coco.simple ｜ 职业描述（简介，一两句）（泽渡可可）

§e§l中立阵营§r
玩家观看自拍照或直播时，会变为观众，在屏幕右侧列出。泽渡可可能够通过观众视角以第三人称进行观察。
若与玩家相处 ＄{cocoSocialSeconds} 秒或独处超过 ＄{cocoAloneSeconds} 秒，理智下降速度增加 ＄{cocoMoodDrainExtraPercent}% 。
理智归零将§e【魔女化】§r：＄{cocoWitchSeconds} 秒内杀死所有玩家以获胜，攻击玩家 ＄{cocoClawHitsToKill} 次以致死，空手可撬门，全场玩家变为观众，自带被破坏后经过 30 秒即可恢复的护盾。
§e【魔女化】§r期间若死亡或超时则对局回溯至§e【魔女化】§r开始前一刻，但自身死亡。
未§e【魔女化】§r时存活到最后以获胜；§e【魔女化】§r后杀死所有玩家以获胜。

### info.screen.roleid.faker ｜ 职业描述（完整，含末尾「相关配置」段）（伪造家）

§c§l杀手阵营§r

§6主动技能【伪造】§r§2（冷却：＄{fakerSkillCooldownSeconds} 秒）§r
 · 按 [＄{key:ability}] 留下仅自身可见的标记，再次按 [＄{key:ability}] 在标记处召唤§b「伪造玩家」§r。
 · 同时按 [＄{key:sneak}] + [＄{key:ability}] 切换§b「伪造玩家」§r的状态，释放后无法切换。
 · §b「伪造玩家」§r消失后，进入冷却。
§b「伪造玩家」§r
 · 通过背包选择§b「伪造玩家」§r的皮肤，再次点击取消选择。若选择目标已不在场，则变为随机玩家的皮肤。
 · 释放后，持续存在 ＄{fakerDummyLifetimeSeconds} 秒。
 · §b「伪造玩家」§r受击后，戴上嗤笑面具，令攻击者视野放大，视角锁定于§b「伪造玩家」§r，持续 1.5 秒，结束后，§b「伪造玩家」§r消失。
 · 攻击§b「伪造玩家」§r不会消耗或冷却物品，累计攻击§b「伪造玩家」§r＄{fakerDummyFearKillHits} 次的攻击者将死亡。
§b「伪造玩家·状态」§r
 · 空手：无手持物，释放后四处张望，不移动。
 · 刀：手持刀，释放后四处游荡。
 · 枪：手持左轮手枪，释放后四处游荡。
 · 刀·蓄力：手持刀并蓄力，释放后四处游荡。
 · 刀·冲锋：手持刀并蓄力，释放后向附近 ＄{fakerDummyChargeRadius} 格内的可视玩家冲刺，间隔 ＄{fakerDummyChargeIntervalSeconds} 秒。

§b「欺诈」§r
 · 初始物品，使用后消耗，无法购买。
 · 使用后，与场上的§b「伪造玩家」§r交换位置与皮肤，＄{fakerDeceptionSkinSeconds} 秒后换回。

§b「伪造枪」§r§2（售价：100 金币）§r
 · 造型与左轮手枪无异。
 · 可射击，但不造成伤害，随后消耗。
 · 射击后 ＄{fakerGunDisguiseSeconds} 秒内，自身在其他玩家的视野中，依然手持§b「伪造枪」§r。
 · 手持物伪装期间，可正常切换与使用物品，但不会隐藏音效。
 · 可丢弃，丢弃后仅伪造家可拾取。
 · 以任意方式击杀玩家后，获得 1 次免费购买次数，不可叠加。

§b「伪造食物」§r§2（售价：25 金币 | 冷却：＄{fakerFoodUseCooldownSeconds} 秒）§r
 · 瞄准玩家按 [右键] ，从目标背包中窃取 1 份随机食物或饮料并替换为赝品，成功替换后进入冷却。
 · 若目标没有携带食物或饮料，则无法使用§b「伪造食物」§r。
 · 食用赝品的玩家无法完成相关任务，而是听见一声嗤笑，并失去理智值的 ＄{fakerFoodMoodLossPercent}% 。
 · §b「伪造玩家」§r受击后，增加 1 次免费购买次数。

——
职业设计：樱河

——
§7相关配置：

「伪造玩家」可指定穿戴皮肤：＄{fakerSkinPickerEnabled}
「伪造玩家」可穿戴伪造家自身皮肤：＄{fakerDummySelfSkinEnabled}§r

### info.screen.roleid.faker.simple ｜ 职业描述（简介，一两句）（伪造家）

§c§l杀手阵营§r
§6主动技能【伪造】§r§2（冷却：＄{fakerSkillCooldownSeconds} 秒）§r
 · 按 [＄{key:ability}] 留下仅自身可见的标记，再次按 [＄{key:ability}] 在标记处召唤§b「伪造玩家」§r，消失后技能进入冷却。
 · §b「伪造玩家」§r的外形在背包中事先指定，未指定则为随机存活玩家；释放后持续存在 ＄{fakerDummyLifetimeSeconds} 秒。
 · 同时按 [＄{key:sneak}] + [＄{key:ability}] 切换§b「伪造玩家」§r的状态：空手 / 刀 / 枪 / 刀·蓄力 / 刀·冲锋。
 · §b「伪造玩家」§r受击后，令攻击者视野放大、视角锁定于§b「伪造玩家」§r1.5 秒，随后消失；累计攻击§b「伪造玩家」§r＄{fakerDummyFearKillHits} 次的攻击者将死亡，且攻击不会消耗或冷却物品。
§b「欺诈」§r：使用后消耗，与§b「伪造玩家」§r互换位置与皮肤 ＄{fakerDeceptionSkinSeconds} 秒，随后换回。
§b「伪造枪」§r（售价：100 金币）：可射击但不造成伤害，随后消耗；＄{fakerGunDisguiseSeconds} 秒内其他玩家眼中伪造家仍手持§b「伪造枪」§r。
§b「伪造食物」§r（售价：25 金币 | 冷却：30 秒）：瞄准玩家按 [右键]，窃取 1 份随机食物或饮料并替换为赝品；食用赝品的玩家无法完成相关任务，并失去理智值的 ＄{fakerFoodMoodLossPercent}% 。

### info.screen.roleid.fanny ｜ 职业描述（完整，含末尾「相关配置」段）（古怪神探）

§a§l平民阵营§r

§e【慷慨解囊】§r
 · 打开背包，在玩家列表中点击选定 1 位收款人，再次点击取消选定。
 · 此后每完成 1 个任务，自动向该玩家匿名转账 ＄{fannyDonatePerTask} 金币；金币不足则跳过，收款人不变。
 · 累计转账 ＄{fannyAwakenThreshold} 金币后，§6【麻烦制造者】§r潜能激发。

§6主动技能【麻烦制造者】§r§2（冷却：＄{fannyMischiefCooldownSeconds} 秒）§r
 · 从技能事件池中随机抽取 1 个触发。
 · 潜能激发后抽取 2 个事件，选择其一触发；＄{fannyChoiceTimeoutSeconds} 秒内未选择则自动选择。

技能事件池
 · §e【震耳欲聋】§r：所有玩家说话传播范围提升，无视变声效果，同时击退正前方 4 格内的玩家。
 · §e【耀眼夺目】§r：所有玩家看向 10 格内距离自身最近的其他玩家。
 · §e【隐匿调查】§r：所有玩家隐身 ＄{fannyGhostDurationSeconds} 秒。
 · §e【疾走】§r：所有玩家获得 ＄{fannyAthleteDurationSeconds} 秒的速度 V 。
 · §e【天降神兵】§r：减少游戏时间 45 秒。
 · §e【气功】§r：所有玩家获得 1 秒的飘浮 I 。
 · §e【幻世§b「The World」§r】§r：时间停止 5 秒。
 · §e【服务器BUG】§r：所有玩家无法使用技能、打开背包，持续 ＄{fannySilenceDurationSeconds} 秒。
 · §e【雷区】§r：所有玩家在原地放置地雷陷阱，5 秒后激活，持续 ＄{fannySnareActiveSeconds} 秒；踩到已激活地雷陷阱的玩家将被禁锢 3 秒。
 · §e【全员内卷】§r：所有玩家开始做题，做错题目将死亡，或消耗 100 金币抵消死亡。
 · §e【噤声】§r：所有玩家语音以外的音量降低至 5% 。
 · §e【天崩地裂】§r：所有玩家遭受雷劈，随后着火 5 秒。
 · §e【天降之物】§r：所有玩家获得 ＄{fannyHeavenlyGiftMoney} 金币和 1 个汉堡。

——
职业设计：流铭

——
§7相关配置：

【慷慨解囊】转账非匿名：＄{fannyDonateRevealSender}

【震耳欲聋】全局生效：＄{fannyGlobalNoisemaker}
【耀眼夺目】全局生效：＄{fannyGlobalStar}
【隐匿调查】全局生效：＄{fannyGlobalGhost}
【疾走】全局生效：＄{fannyGlobalAthlete}
【气功】全局生效：＄{fannyGlobalHoanMeirin}
【雷区】全局生效：＄{fannyGlobalTrapper}
【天崩地裂】全局生效：＄{fannyGlobalLightning}

【震耳欲聋】权重：＄{fannyWeightNoisemaker}
【耀眼夺目】权重：＄{fannyWeightStar}
【隐匿调查】权重：＄{fannyWeightGhost}
【疾走】权重：＄{fannyWeightAthlete}
【天降神兵】权重：＄{fannyWeightClockmaker}
【气功】权重：＄{fannyWeightHoanMeirin}
【幻世「The World」】权重：＄{fannyWeightMaidSakuya}
【服务器BUG】权重：＄{fannyWeightSpellbreaker}
【雷区】权重：＄{fannyWeightTrapper}
【全员内卷】权重：＄{fannyWeightExampler}
【噤声】权重：＄{fannyWeightWindYaose}
【天崩地裂】权重：＄{fannyWeightLightning}
【天降之物】权重：＄{fannyWeightHeavenlyGift}§r

### info.screen.roleid.fanny.simple ｜ 职业描述（简介，一两句）（古怪神探）

§a§l平民阵营§r
§e【慷慨解囊】§r
 · 在背包中点选收款人，再次点击取消；每完成 1 个任务自动匿名转账 ＄{fannyDonatePerTask} 金币。
 · 累计转账 ＄{fannyAwakenThreshold} 金币后，§6【麻烦制造者】§r潜能激发。
§6主动技能【麻烦制造者】§r§2（冷却：＄{fannyMischiefCooldownSeconds} 秒）§r
 · 随机触发技能池中的 1 项，以所有玩家为目标生效。
 · 潜能激发后抽取 2 个事件、选择其一触发；10 秒内未选择则自动选择。
技能池：震耳欲聋、耀眼夺目、隐匿调查、疾走、天降神兵、气功、幻世§b「The World」§r、服务器BUG、雷区、全员内卷、噤声、天崩地裂、天降之物。

### info.screen.roleid.fog_shadow ｜ 职业描述（完整，含末尾「相关配置」段）（过往的雾影）

§e§l中立阵营§r

§e【雾影之相】§r
 · 皮肤变为漆黑人形。
 · 无法被他人看见，也无法被本能透视，无脚步声。
 · 没有碰撞体积。
 · 无法被任何攻击命中与伤害。

§6主动技能【显形】§r
 · 仅在完成任务后的 ＄{fogShadowManifestWindowSeconds} 秒内可使用。
 · 伴随着嘶吼与持续的心跳，现出身形、缠绕浓浓黑烟，头部亮起红光、浮出血红双眼，持续 ＄{fogShadowManifestSeconds} 秒。
 · 显形时，雾影将能够被攻击；＄{fogShadowGazeRange} 格内所有玩家的视线被强制锁向雾影，直到消失。
 · 每次显形会随机抽取神秘皮肤作为外形，另有会改变音效的惊喜皮肤。
§6【显形·恐惧】§r
 · 显形期间，每个注视雾影的平民与警长阵营玩家，理智以 ＄{fogShadowSanDrainMultiplier} 倍速率下降，并为雾影提供每秒 ＄{fogShadowFearPerPlayerPerSecond} 点的恐惧值。
 · 注视判定：6 格以内、朝向雾影、无方块遮挡。
§6【显形·精神错乱】§r
 · 每次发动显形时，半径 ＄{fogShadowChaosRange} 格内位于雾影视野中的玩家，物品栏内的物品顺序被随机调换。
§6【显形·如影随形】§r
 · 受击后不会死亡，立刻取消显形，并失去 {注视雾影的人数 + 1} 点恐惧值。
 · 攻击者恢复 50% 理智，且半径 ＄{fogShadowHitCooldownRange} 格内所有玩家身上的物品进入 ＄{fogShadowHitCooldownSeconds} 秒冷却。
 · 按攻击者的攻击方式给予补偿：
 - 一次性手枪：给予 1 把一次性手枪。
 - 警棍、消防斧、刀：弥补此击的耐久损耗，清除冷却。
 - 弓、十字弩：给予 1 根毒箭。
 - 双节棍、空手：无。

§b「无处可逃」§r§2（售价：＄{fogShadowNowhereToRunPrice} 金币）§r
 · 购买后无视限制立刻显形，可重复购买。

胜利条件：累计 {玩家数 × ＄{fogShadowWinFearPerPlayer}} 的恐惧值，足够后独立获胜。

——
职业设计：三四丶

### info.screen.roleid.fog_shadow.simple ｜ 职业描述（简介，一两句）（过往的雾影）

§e§l中立阵营§r
不可视、不可透视、不可命中、不可碰撞、不可闻脚步声。
§6主动技能§6【显形】§r§r：
 · 仅能在完成任务后的 ＄{fogShadowManifestWindowSeconds} 秒内发动，持续 ＄{fogShadowManifestSeconds} 秒；现出随机外形，＄{fogShadowGazeRange} 格内所有玩家强制看向雾影，此时雾影可被攻击。
 · 显形期间，每个注视雾影的好人方玩家以 ＄{fogShadowSanDrainMultiplier} 倍速率降低理智，并为雾影提供 1 点/秒的恐惧值。
 · 半径 15 格内位于雾影视野中的玩家，物品栏顺序被随机调换。
 · 受击后不死、立刻取消显形，并失去 {注视人数 + 1} 点恐惧值；攻击者恢复 50% 理智，半径 ＄{fogShadowChaosRange} 格内的玩家物品进入 5 秒冷却，并按攻击方式获得补偿。
可花费 200 金币购买§b「无处可逃」§r立刻显形。
胜利条件：累计 {玩家数 × ＄{fogShadowWinFearPerPlayer}} 的恐惧值后独立获胜。

### info.screen.roleid.fog_shadow_afterimage ｜ 职业描述（完整，含末尾「相关配置」段）（雾影残像）

§e§l中立阵营§r

由雾影的§6【蔓延】§r复活，属于雾影阵营。

§e【残像本相】§r
 · 仅雾影阵营的玩家可以看见残像。
 · 拥有雾影直觉，可透视雾影。
 · 其他玩家无法听见残像说话。
 · 半径 ＄{fog2AfterimageAuraRange} 格内的玩家，理智下降速度变为 2 倍。
 · 雾影使用§6【显形】§r时，残像也会一并显形。
 · 在雾影死亡后 ＄{fog2SuccessionSeconds} 秒内，对雾影的尸体按 [＄{key:use}]，成为新的雾影。
 · 由雾影残像转变的雾影，无法使用§6【蔓延】§r。
 · 若场上不存在雾影超过 5 秒，则雾影残像死亡。
 · 受困于此，无法因离开游戏区域死亡，而是会被送回出生房间。

——
职业设计：三四丶

——
§7相关配置：

理智下降光环可叠加：＄{fog2AfterimageDrainStacks}§r

### info.screen.roleid.fog_shadow_afterimage.simple ｜ 职业描述（简介，一两句）（雾影残像）

§e§l中立阵营§r
由雾影的§6【蔓延】§r复活，属于雾影阵营。
§e【残像本相】§r
 · 仅雾影阵营可见，其他玩家听不见残像说话。
 · 拥有雾影直觉，可透视雾影。
 · 半径 ＄{fog2AfterimageAuraRange} 格内的玩家，理智下降速度变为 2 倍。
 · 雾影显形时残像一并显形。
 · 雾影死亡后 ＄{fog2SuccessionSeconds} 秒内对尸体按 [＄{key:use}]，可成为新的雾影（但无法使用§6【蔓延】§r）。
 · 场上不存在雾影超过 5 秒则残像死亡。

### info.screen.roleid.fog_shadow_v2 ｜ 职业描述（完整，含末尾「相关配置」段）（雾影）

§e§l中立阵营§r

§e【雾影本相】§r
 · 默认为普通玩家的模样，发动§6【显形】§r后露出本相，本相仅技能目标可视。
 · 拥有雾影直觉，可看到全图内的玩家，自身不被杀手直觉透视。
 · 受困于此，无法因离开游戏区域死亡，而是会被送回出生房间。

§6主动技能【显形】§r§2（花费：＄{fog2ManifestCost} 金币 | 冷却：＄{fog2ManifestCooldownSeconds} 秒）§r
 · 对准心所指的玩家发动，现出本相。
 · 本相显现时，令自身停止移动，使目标强制看向雾影，且无法移动与使用物品，理智以 2 倍速率下降，持续 ＄{fog2ManifestSeconds} 秒。
 · 其他玩家无法看见本相，眼中的雾影为正常玩家。
§6【显形·恐惧】§r
 · 显形期间，理智降低至 0 的玩家，使雾影增加 1 点恐惧值；同一玩家无法重复使恐惧值增加。
 · 无法使用物品的效果，持续至显形结束后的 ＄{fog2ItemBanAfterSeconds} 秒。
§6【显形·散形】§r
 · 发动§6【显形】§r后的 ＄{fog2ShieldSeconds} 秒内，获得 1 层临时护盾。
 · 护盾被击破后，显形中止，并获得 ＄{fog2ScatterInvisibleSeconds} 秒隐身，且皮肤更替为攻击者的皮肤。

§6主动技能【蔓延】§r§2（花费：＄{fog2SpreadCost} 金币 | 冷却：＄{fog2SpreadCooldownSeconds} 秒 | 使用次数：＄{fog2SpreadMaxUses} 次）§r
 · 对已死亡 ＄{fog2SpreadCorpseAgeSeconds} 秒的尸体按 [＄{key:use}] 使用，令尸体化作黑雾，随后死者被复活为§9<雾影残像>§r（详见职业§b「雾影残像」§r）。
 · 无法使用§6【蔓延】§r时，将开启尸体背包。

§6主动技能【替形】§r§2（售价：＄{fog2SwapCost} 金币 | 冷却：＄{fog2SwapCooldownSeconds} 秒）§r
 · 从商店中购买以使用。
 · 与上位破坏雾影临时护盾的玩家交换位置，＄{fog2SwapBackMinSeconds} ~ ＄{fog2SwapBackMaxSeconds} 秒后再次交换。
 · 若无玩家破坏过雾影的临时护盾，则无法购买使用。

胜利条件：累计 {玩家数 ÷ ＄{fog2PlayersPerFear}}（向下取整）的恐惧值，足够后独立获胜。

——
职业设计：三四丶

### info.screen.roleid.fog_shadow_v2.simple ｜ 职业描述（简介，一两句）（雾影）

§e§l中立阵营§r
全图透视，且不会被透视；离开游戏区域不死，只送回出生房间。
§6主动技能§6【显形】§r§r§2（花费：＄{fog2ManifestCost} 金币 | 冷却：＄{fog2ManifestCooldownSeconds} 秒）§r：
 · 对目标现出本相，令其强制看向雾影、无法移动与使用物品，理智以 2 倍速率下降，持续 ＄{fog2ManifestSeconds} 秒；其他玩家看不见本相。
 · 显形期间理智降低至 0 的玩家为雾影增加 1 点恐惧值，同一玩家不可重复。
 ·显形后 ＄{fog2ShieldSeconds} 秒内获得 1 层临时护盾，护盾被击破则显形中止、获得 ＄{fog2ScatterInvisibleSeconds} 秒隐身并换上攻击者的皮肤。
§6主动技能§6【蔓延】§r§r§2（花费：＄{fog2SpreadCost} 金币 | 冷却：＄{fog2SpreadCooldownSeconds} 秒 | ＄{fog2SpreadMaxUses} 次）§r：
 · 对已死亡 ＄{fog2SpreadCorpseAgeSeconds} 秒的尸体使用，将其复活为§9<雾影残像>§r。
§6主动技能§6【替形】§r§r§2（售价：＄{fog2SwapCost} 金币 | 冷却：＄{fog2SwapCooldownSeconds} 秒）§r：
 · 与破坏护盾的玩家交换位置，9 ~ 12 秒后换回。
胜利条件：累计 {玩家数 ÷ ＄{fog2PlayersPerFear}} 的恐惧值后独立获胜。

### info.screen.roleid.haiqing ｜ 职业描述（完整，含末尾「相关配置」段）（命运少女）

§c§l杀手阵营§r

§6主动技能【宿命回响】§r
 · 标记面前玩家，被标记者在 ＄{haiqingMarkRevealSeconds} 秒后会得知自己被标记。
 · 某被标记者死亡时，其余被标记者一并死亡，且每位死亡的被标记者都会给予命运少女 ＄{haiqingChainKillCoin} 金币。
 · 被标记者在杀手直觉中显示淡蓝色高亮。
 · 仅能使用 1 次，交换身份后使用次数增加 1 次。
 · 同一对局内的所有命运少女共享使用次数。
 · 当杀手阵营仅剩 1 名命运少女时，此技能变为§6【宿命终结】§r。

§b「命运的指引」§r
 · §e【你有我有】§r累计转账 ＄{haiqingGuidanceFromTransfers} 次、或§6【宿命回响】§r者死亡时获得。
 · 手持并 [＄{key:use}] 选择 1 名杀手或杀手方中立阵营的玩家，向其发出互换邀请。
 · 对方收到§b「命运的指引？」§r，手持并 [＄{key:use}] 接受后：双方互换身份、物品与金币，命运少女获得 ＄{haiqingGuidanceSwapReward} 金币，且§6【宿命回响】§r使用次数增加 1 次。
 · §b「命运的指引」§r与§b「命运的指引？」§r手持时其他玩家看不见。
 · 至多同时拥有 1 张§b「命运的指引」§r。

§e【你有我有】§r
 · 开局获得 ＄{haiqingStartCoins} 金币；完成任务按杀手规则获得 5 金币。
 · 打开背包，选择 1 名玩家作为转账对象，转账对象只能是杀手或杀手方中立阵营玩家；此后每完成 1 次任务，向目标转账。
 · 成功转账后自身本次任务净收入 ＄{haiqingTransferNetIncome} 金币，队友实际收到 ＄{haiqingTransferCoins} 金币。
 · 金币不足以转账时跳过，转账对象保留。
 · 转账对象死亡或离线后清空转账对象。

§e【命运流转】§r
 · 场上有具备击杀能力的队友时，命运少女的刀变蓝，进入§9<创伤模式>§r：不击杀、静音，命中施加§9<命运创伤>§r。
 · 场上无具备击杀能力的队友时，命运少女的刀变红，进入§9<击杀模式>§r：无静音，正常命中击杀。
§9<命运创伤>§r
 · 携带§9<命运创伤>§r的玩家在杀手直觉中深蓝色高亮。
 · 被施加§9<命运创伤>§r ＄{haiqingTraumaNotifySeconds} 秒后，玩家会收到提示。
§6主动技能【创伤激发】§r§2（花费：＄{haiqingTraumaExcitePrice} 金币 | 冷却： ＄{haiqingTraumaExciteCooldownSeconds} 秒）§r
 · 立即激发场上全部创伤：物品冷却 ＄{haiqingTraumaExciteItemCooldownSeconds} 秒、无法发言、理智锁至 ＄{haiqingTraumaExciteSanityPercent}% ，持续 ＄{haiqingTraumaExciteSeconds} 秒。
 · 场上不存在命运少女以外的杀手时，无需购买，立刻激发：物品冷却 ＄{haiqingTraumaAutoItemCooldownSeconds} 秒、无法发言、理智永久锁定为 ＄{haiqingTraumaSanityPercent}% 。
 · 场上不存在命运少女时，创伤解除、理智随之恢复。

§e【幸运点】§r
 · 对局中出现与数字 6 相关的节点时，每节点各触发一次，命运少女获得 ＄{haiqingLuckyCoinMin} ~ ＄{haiqingLuckyCoinMax} 金币，取值为 5 的倍数。
 · 节点：游戏时间剩余 6 分钟、游戏时间经过 6 分钟、死亡玩家达到 6 人、存活玩家仅剩 6 人、§9<命运创伤>§r者达到 6 人。

§6主动技能【宿命终结】§r§2（冷却：＄{haiqingFrenzyCooldownSeconds} 秒）§r
 · 开启 1 次没有护盾的疯魔模式，持续 ＄{haiqingFrenzyDurationSeconds} 秒。
 · 同一对局内的所有命运少女共享冷却时间。

——
职业设计：三四丶

——
§7相关配置：

【命运交错】互换金币：＄{haiqingSwapBalance}
【命运流转】创伤累计处死：＄{haiqingTraumaExecuteEnabled}
【命运创伤】高亮颜色：＄{haiqingTraumaColor}§r

### info.screen.roleid.haiqing.simple ｜ 职业描述（简介，一两句）（命运少女）

§c§l杀手阵营§r
§6主动技能【宿命回响】§r
 · 标记面前玩家，仅可使用 1 次，交换身份后使用次数增加 1 次。
 · 被标记者连锁死亡，每名给予 ＄{haiqingChainKillCoin} 金币。
§6主动技能【宿命终结】§r§2（冷却：＄{haiqingFrenzyCooldownSeconds} 秒）§r
 · 杀手阵营仅剩 1 名命运少女时，开启无护盾疯魔模式，持续 30 秒。
§e【命运流转】§r
 · 有具备击杀能力的队友时，刀进入§9<创伤模式>§r：不击杀、静音，命中施加§9<命运创伤>§r。
 · 无此类队友时，刀变红，正常击杀。
§9<命运创伤>§r
 · 命中即施加，并使目标在杀手直觉中深蓝色高亮；此时不静音、物品也不进入冷却。
 · 携带 15 秒后会收到提示。
§6主动技能【创伤激发】§r§2（花费：＄{haiqingTraumaExcitePrice} 金币 | 冷却：＄{haiqingTraumaExciteCooldownSeconds} 秒）§r
 · 立即激发场上全部创伤：物品冷却 ＄{haiqingTraumaExciteItemCooldownSeconds} 秒、无法发言、理智锁至 ＄{haiqingTraumaExciteSanityPercent}% ，持续 ＄{haiqingTraumaExciteSeconds} 秒。
 · 场上不存在命运少女以外的杀手时自动激发：物品冷却 ＄{haiqingTraumaAutoItemCooldownSeconds} 秒、无法发言、理智永久锁定为 ＄{haiqingTraumaSanityPercent}% 。
§e【你有我有】§r
 · 每完成 1 个任务，所选杀手阵营玩家收到 ＄{haiqingTransferCoins} 金币；自身本次任务净收入 ＄{haiqingTransferNetIncome} 金币。
§e【幸运点】§r
 · 对局中出现与数字 6 相关的节点时，每节点各触发一次，获得 20 ~ ＄{haiqingLuckyCoin} 金币。

### info.screen.roleid.houshou_margo ｜ 职业描述（完整，含末尾「相关配置」段）（宝生玛格）

§a§l平民阵营§r

§6主动技能【模仿】§r§2（<魔力>消耗：＄{houshouMargoStartMana} 点）§r
§6【模仿·伪声】§r
 · 点按 [＄{key:ability}]，以自身为中心，令半径 ＄{houshouMargoMimicRadiusBlocks} 格内的玩家听到“虚假音效”。
 · 点按 [＄{key:switch}]，“虚假音效”在§b「左轮手枪：射击」§r、§b「环境：停电」§r、§b「注射器：刺入」§r间切换。
 · 常规类型的“虚假音效”，以自身为中心传播，音量随距离衰减，可分辨声音来源。
 · 环境类型的“虚假音效”，直接给受影响的玩家播放，无法分辨声音来源。
 · 播放§b「环境：停电」§r时，会同时响起灯闸的声音。
 · 每次播放消耗 1 点§9<魔力>§r；§9<魔力>§r不足时进入冷却，直到下一点§9<魔力>§r补充为止。
§6【模仿·痕迹】§r§2（花费：＄{houshouMargoTracePrice} 金币 | 冷却：＄{houshouMargoTraceCooldownSeconds} 秒）§r
 · 通过商店购买使用，于原地生成持续 ＄{houshouMargoTraceLifetimeSeconds} 秒的“虚假玩家”。
 · “虚假玩家”无法移动、无碰撞体积、无法被命中，子弹会穿身而过。
 · “虚假玩家”常态隐身，仅宝生玛格可见；开启直觉的其他玩家看到的是一圈轮廓，颜色与普通平民的直觉轮廓完全一致（旁观 / 创造模式看到的是职业色）。
 · “虚假玩家”在直觉中依然显示轮廓。

§9<魔力>§r
 · 初始 1 点，每 ＄{houshouMargoManaRegenSeconds} 秒恢复 1 点，至多存储 ＄{houshouMargoMaxMana} 点。
 · 右下角显示当前§9<魔力>§r；未满时一并显示回满倒计时。

§e【欺骗】§r§2（花费：＄{houshouMargoFakeItemPrice} 金币）§r
 · 能够在商店购买“虚假物品”，原型包含：§b「消防斧」§r、§b「望远镜」§r、§b「存折」§r。
 · “虚假物品”的外观与原型无异，但无法使用，且会在购买 ＄{houshouMargoFakeItemLifetimeSeconds} 秒后消失。
 · “虚假物品”离开宝生玛格的背包、落入他人的背包 / 容器 / 尸袋，或宝生玛格死亡时，立刻消失。

——
职业设计：三四丶

### info.screen.roleid.houshou_margo.simple ｜ 职业描述（简介，一两句）（宝生玛格）

§a§l平民阵营§r
§6主动技能【模仿】§r§2（<魔力>消耗：1 点）§r
 · 按 [＄{key:ability}] 播放模仿来的“虚假音效”，按 [＄{key:switch}] 在§b「左轮手枪：射击」§r、§b「环境：停电」§r、§b「注射器：刺入」§r间切换。
 · 常规类型的“虚假音效”音量随距离衰减、可分辨来源；环境类型的直接播放、无法分辨来源。
§9<魔力>§r初始 ＄{houshouMargoStartMana} 点，每 ＄{houshouMargoManaRegenSeconds} 秒恢复 1 点，至多 ＄{houshouMargoMaxMana} 点。
§6【模仿·痕迹】§r§2（花费：＄{houshouMargoTracePrice} 金币 | 冷却：＄{houshouMargoTraceCooldownSeconds} 秒）§r
 · 于原地生成持续 ＄{houshouMargoTraceLifetimeSeconds} 秒的“虚假玩家”，无法移动、无碰撞体积、无法被命中。
 · “虚假玩家”仅宝生玛格可见，在直觉中显示为普通平民轮廓。
§e【欺骗】§r§2（花费：＄{houshouMargoFakeItemPrice} 金币）§r
 · 可购买“虚假物品”，原型为§b「消防斧」§r、§b「望远镜」§r、§b「存折」§r。
 · 外观与真货无异，但无法使用，购买 ＄{houshouMargoFakeItemLifetimeSeconds} 秒后消失。

### info.screen.roleid.koishi ｜ 职业描述（完整，含末尾「相关配置」段）（古明地恋）

§c§l杀手阵营§r

§e【无意识】§r
 · 无法被 ＄{koishiPassiveRadius} 格以外的玩家看见，但产生的声音、文字与交互均会被发现。
 · 若有玩家在 4 格内看见了古明地恋，§e【无意识】§r对该玩家失效。
 · 处于失效状态的玩家，若持续 ＄{koishiExposureTimeout} 秒未看见古明地恋，则§e【无意识】§r对其恢复作用。
 · 安全时间内，§e【无意识】§r没有失效范围。

§e【反应「妖怪测谎机」】§r
 · 非杀手、杀手方中立阵营默认显示为淡绿色高亮。
 · 杀手、杀手方中立阵营显示为黑色高亮，且不会变化。
 · 进入§e【无意识】§r失效范围、但没有看见古明地恋的玩家，显示为粉色高亮。
 · 能够看见古明地恋的玩家，显示为红色高亮。

§e【本能「本我的解放」】§r
 · 初始持有刀，刀的冷却时间为普通刀的 ＄{koishiInitialKnifeCooldownPct}% 。
 · 每抬起刀命中目标，刀的冷却减少 ＄{koishiKnifeCooldownReductionPct}% 。

§e【抑制「Super Ego」】§r
 · 若 ＄{koishiBoredomTimeout} 秒内未抬起刀命中目标，将因无聊而深深睡去。

§e【心符「没我之爱」】§r
 · 若场上仅剩古明地恋和纵火犯，或场上存在亡命徒，则无聊限时降低至 ＄{koishiArsonBoredomTimeout} 秒。

——
职业设计：恋恋

### info.screen.roleid.koishi.simple ｜ 职业描述（简介，一两句）（古明地恋）

§c§l杀手阵营§r
§e【无意识】§r
 · 仅能被 ＄{koishiPassiveRadius} 格内的玩家看见。
 · 被发现后，该玩家持续 ＄{koishiExposureTimeout} 秒未看见古明地恋，才会恢复不可视。
§e【反应「妖怪测谎机」】§r
 · 直觉中以 4 色高亮分辨威胁：非杀手阵营为淡绿色、杀手与杀手方中立为黑色、进入失效范围但未看见的为粉色、能够看见的为红色。
§e【本能「本我的解放」】§r
 · 每抬起刀命中目标，刀的冷却减少 ＄{koishiKnifeCooldownReductionPct}% 。
§e【抑制「Super Ego」】§r
 · ＄{koishiBoredomTimeout} 秒内未抬起刀命中目标，则因无聊而深深睡去。
§e【心符「没我之爱」】§r
 · 若场上仅剩古明地恋和纵火犯，或场上存在亡命徒，无聊限时降低至 ＄{koishiArsonBoredomTimeout} 秒。

### info.screen.roleid.loose_koishi ｜ 职业描述（完整，含末尾「相关配置」段）（恋跳·恋）

§e§l中立阵营§r

亡命徒模式的古明地恋变体。

 · 仅 4 格内的玩家可看见自身。
 · 暴露后，发现者持续 5 秒未看见自身，则对其恢复不可视。
 · 隔着墙时，恋跳·古明地恋互相可见轮廓。
 · 刀无击杀冷却。

§9<隔墙轮廓>§r
 · 不可视自身：淡绿色高亮。
 · 进入范围但不可视：粉色高亮。
 · 可视自身：红色高亮。

——
职业设计：恋恋
皮肤绘制：冰冰敢摸屎（B站昵称）

### info.screen.roleid.loose_koishi.simple ｜ 职业描述（简介，一两句）（恋跳·恋）

§e§l中立阵营§r
仅 4 格内的玩家可看见自身；暴露后，发现者持续 5 秒未看见自身，则再次不可视。
 · 刀无击杀冷却。
§9<隔墙轮廓>§r
 · 隔着墙时，恋跳·古明地恋互相可见轮廓：不可视为淡绿色、进入范围但不可视为粉色、可视为红色。

### info.screen.roleid.loose_soyokokoda ｜ 职业描述（完整，含末尾「相关配置」段）（亡命凑so）

§e§l中立阵营§r

亡命徒模式的凑so变体。
初始携带§b「狙击枪」§r、§b「倍镜」§r、§b「撬棍」§r与亡命马格南 ×64，无商店。

 · §b「狙击枪」§r无射击冷却与击杀冷却，装填冷却为 2.5 秒。
 · 体力无限，射击后不发光。
 · 亡命马格南：贯穿人数无上限，无法贯穿墙体。

§6主动技能【隐匿行踪】§r§2（冷却：＄{looseSoyokokodaSkillCooldownSeconds} 秒）§r
 · 令自身 ＄{looseSoyokokodaVanishSeconds} 秒内不被直觉透视；持续期间开枪会使其立刻失效。
 · 射击后 ＄{looseSoyokokodaHasteWindowSeconds} 秒内变为§6【隐匿行踪·急行】§r：额外获得 ＄{looseSoyokokodaHasteSpeedSeconds} 秒加速。

——
原型职业设计：soyokokoda
变体职业设计：恋恋

### info.screen.roleid.loose_soyokokoda.simple ｜ 职业描述（简介，一两句）（亡命凑so）

§e§l中立阵营§r
初始携带§b「狙击枪」§r、§b「倍镜」§r、§b「撬棍」§r与亡命马格南 ×64，无商店。
§b「狙击枪」§r
 · 无射击冷却与击杀冷却，装填冷却 2.5 秒。
 · 体力无限，射击后不发光。
§b「亡命马格南」§r
 · 贯穿人数无上限，无法贯穿墙体。
§6主动技能【隐匿行踪】§r§2（冷却：＄{looseSoyokokodaSkillCooldownSeconds} 秒）§r
 · ＄{looseSoyokokodaVanishSeconds} 秒内不被直觉透视，持续期间开枪会使其立刻失效。
 · 射击后 ＄{looseSoyokokodaHasteWindowSeconds} 秒内变为§6【隐匿行踪·急行】§r，额外获得 ＄{looseSoyokokodaHasteSpeedSeconds} 秒加速。

### info.screen.roleid.meituan ｜ 职业描述（完整，含末尾「相关配置」段）（外卖员）

§e§l中立阵营§r

场上存在外卖员时，其他玩家获得§b「订单机」§r；外卖员本人开局自带一把§b「接单机」§r（商店另售一份备用）。

§b「订单机」§r
 · 使用§b「订单机」§r下单，价格为其职业商店价格的 ＄{meituanDiscountPercent}% ，向下取整后四舍五入到 5 的倍数。
 · 每位玩家都能下单§b「食物」§r与§b「饮品」§r。
 · 玩家已有订单时，无法再次下单。
 · 订单完成后，§b「订单机」§r进入 ＄{meituanOrderMachineCooldownSeconds} 秒冷却。
 · 仅能购买 1 次、购买即生效、已有时无法购买的商品，无法通过§b「订单机」§r下单。

§e【职业操守】§r
 · 有进行中订单时，外卖员无法被击杀；无订单时照常被击杀。
 · 一旦拒绝订单，职业操守就此失去，不再免疫死亡。

§e【拒单】§r
 · 当最佳顾客的完成订单总价达到 ＄{meituanRejectOrderMinAmount} 金币后，可拒绝其以外顾客的订单。
 · 顾客下单后会收到提醒与音效；外卖员手持§b「接单机」§r按 [＄{key:use}] 打开接单机窗口，可在其中接单或拒单（窗口同时列出已接取与未接取；空手不再能接单）。
 · 拒单时按配置退还顾客的金币，但外卖员会失去职业操守。
 · 有职业操守时被攻击，会被送回出生房间，且此后不再接攻击者所属阵营的订单。

§e【保密发货】§r
 · 有顾客下单后，外卖员透视该玩家：未取货为白色轮廓，已取货为黄色轮廓。
 · 常规订单：获得§b「货物」§r，须将§b「货物」§r交付至对应顾客。
 · 食物 / 饮品订单：须自行去托盘取货，并将取到的货交付至对应顾客。
 · 右键点击顾客，§b「货物」§r拆封并进入顾客物品栏最左侧空位；顾客物品栏已满时无法收货。
 · 顾客实付金额 × 报酬百分比（＄{meituanRewardPercent}% ）在交付后进账。

§b「货物」§r
 · 手持§b「货物」§r，对顾客按 [＄{key:use}] 交付。
 · 非外卖员玩家可按 [＄{key:use}] 拆开§b「货物」§r，获得其中的物品；若对着其他玩家拆开，则将物品给予目标玩家。

§e【超时】§r
 · 接单后获得 ＄{meituanOrderBaseSeconds} 秒基础配送时间，常规订单每单增加 ＄{meituanOrderPerOrderSeconds} 秒，食物 / 饮品订单每单增加 10 秒。
 · 外卖超时后每秒扣除 ＄{meituanOvertimePenaltyCoins} 金币，连续超时下每次扣款递增 ＄{meituanOvertimePenaltyEscalation} 金币；无金币时，外卖员死亡。

§b「外卖摩托」§r§2（售价：＄{meituanMotorcyclePrice} 金币）§r
 · 按 [＄{key:use}] 放置，移速高于玩家疾跑。
 · 每名外卖员最多放置 ＄{meituanMotorcycleMaxCount} 辆。

胜利条件：跟随§b「完成订单总价最高」§r的最佳顾客获胜；未完成任何订单，或外卖员死亡，则无法获胜。

——
职业设计：樱河

§7相关配置：

重复下单：＄{meituanAllowRepeatOrders}
配送时间独立计时：＄{meituanIndependentDeliveryTime}
超时扣款叠加：＄{meituanOvertimePenaltyStacks}
送单时可被击杀：＄{meituanKillableWhileDelivering}
得知下单顾客名：＄{meituanKnowCustomer}
订单列表显示距离：＄{meituanShowDeliveryDistance}
订单作废令「订单机」进入冷却：＄{meituanVoidOrderCooldown}
无人下单胜利：＄{meituanWinWithNoOrders}隐藏货物信息：＄{meituanHideGoodsInfo}
杀手直觉中高亮外卖员：＄{meituanInstinctHighlight}

「外卖摩托」可被其他职业骑乘：＄{meituanMotorcycleOthersCanRide}§r

### info.screen.roleid.meituan.simple ｜ 职业描述（简介，一两句）（外卖员）

§e§l中立阵营§r
§e【职业操守】§r
 · 身负订单且保有职业操守时不会死亡，掉车或挂机除外；无订单时可被击杀。
 · 有职业操守时被攻击，会被送回出生房间，且此后不再接攻击者所属阵营的订单。
 · 拒绝订单会失去职业操守。
§e【接单】§r
 · 其他玩家用§b「订单机」§r下单，价格为其职业商店价格的 ＄{meituanDiscountPercent}% 。
 · 外卖员自带一把§b「接单机」§r，手持按 [＄{key:use}] 打开窗口接单或拒单。
§e【配送】§r
 · 接单后获得 ＄{meituanOrderBaseSeconds} 秒基础配送时间，常规订单每单增加 ＄{meituanOrderPerOrderSeconds} 秒。
 · 超时每秒扣 ＄{meituanOvertimePenaltyCoins} 金币、连续超时逐次递增；无金币时死亡。
 · 交付§b「货物」§r给对应顾客后，按实付金额 × 25% 进账。
§e【外卖摩托】§r§2（售价：250 金币）§r
 · 每名外卖员最多放置 ＄{meituanMotorcycleMaxCount} 辆。
胜利条件：跟随§b「完成订单总价最高」§r的最佳顾客获胜。

### info.screen.roleid.natsume_anan ｜ 职业描述（完整，含末尾「相关配置」段）（夏目安安）

§a§l平民阵营§r

专属商店可购买书与笔；体力上限为普通平民的 60% 。

§6主动技能【洗脑】§r§2（花费：＄{natsumeBrainwashCost} 金币 | 冷却：＄{natsumeBrainwashCooldownSeconds} 秒 | 范围：＄{natsumeBrainwashRangeBlocks} 格）§r
 · 按 [＄{key:switch}] 在 3 种效果间切换。
 · 使用：选择 1 名玩家，令其使用手中的物品。
 · 切换：选择 1 名玩家与快捷栏序号（0 ~ 8），令其切换到对应快捷栏。
 · 注视：先后选择 2 名玩家，令第 1 位转向第 2 位。
 · 每次成功使用§6【洗脑】§r，触发§e【魔法失控】§r的概率提升 ＄{natsumeMagicPityStep}% ；§e【魔法失控】§r触发后恢复至基础概率。

§6【洗脑·使用】§r导致受操纵者误杀好人时，由夏目安安承担小脑惩罚。

§e【魔法失控】§r§2（基础概率：＄{natsumeMagicBaseChance}%）§r
 · 夏目安安的理智被清空，8 格内的其他玩家一同被卷入失控，期间随机切换物品栏并使用。
 · 失控结束后，夏目安安的理智恢复至满。

——
职业设计：Whrakv

### info.screen.roleid.natsume_anan.simple ｜ 职业描述（简介，一两句）（夏目安安）

§a§l平民阵营§r
体力上限低于普通平民（60%）；专属商店可购买书与笔。
§6主动技能【洗脑】§r§2（花费：＄{natsumeBrainwashCost} 金币 | 冷却：＄{natsumeBrainwashCooldownSeconds} 秒 | 范围：＄{natsumeBrainwashRangeBlocks} 格）§r
 · 按 [＄{key:switch}] 切换效果：令目标使用手持物品、令目标切换到指定快捷栏、令一名目标转向另一名目标。
 · 每次成功使用，§e【魔法失控】§r概率增加 ＄{natsumeMagicPityStep}% ；§e【魔法失控】§r触发后恢复至基础概率。
 · 操纵他人误杀好人时，由夏目安安承担小脑惩罚。
§e【魔法失控】§r§2（基础概率：＄{natsumeMagicBaseChance}%）§r
 · 理智被清空，夏目安安与 8 格内的玩家一同短暂失控、随机切换物品栏并使用。
 · 结束后理智恢复至满。

### info.screen.roleid.nikaido_hiro ｜ 职业描述（完整，含末尾「相关配置」段）（二阶堂希罗）

§a§l平民阵营§r

§e【死亡回溯·情报收集】§r
 · 初始携带§b「希罗的手机」§r，其中记录着本场对局开始时玩家的部分信息。
 · 记录信息包含：所有玩家的房间号、＄{hiroPhoneModifierRevealPercent}% 的玩家的修饰符。
 · 若玩家携带仅特定阵容可被分配的修饰符，则此修饰符必定为不被记录的部分。
 · 极少数对局中，§b「希罗的手机」§r会记录上场对局的信息，其中包含上场对局所有玩家的房间号、职业与修饰符。

§e【死亡回溯·既视感】§r§2（对局开始后: ＄{hiroDejaVuWindowSeconds} 秒）§r
 · 若二阶堂希罗半径 ＄{hiroDejaVuWarnRadiusBlocks} 格内仅有 ＄{hiroDejaVuMinOthers} ~ ＄{hiroDejaVuMaxOthers} 名其他玩家持续 1.5 秒，则上周目落单而死的记忆会使内心提醒自身。
 · 在§e【既视感】§r提醒期间，若二阶堂希罗半径 ＄{hiroDejaVuStrongRadiusBlocks} 格内存在与自身隔墙的其他玩家持续 1.5 秒，则内心会进一步警告自身。
 · 安全时间内，不会触发§e【既视感】§r。
 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 12 格中至少存在 3 名其他玩家，累计 10 秒，使其恢复。

§e【死亡回溯·局限性】§r
 · 二阶堂希罗死亡后，不会对对局产生任何影响——回溯的仅你一人，对其他人而言，你只是简单地死去。

——
职业设计：三四丶

——
§7相关配置：

手机彩蛋概率：＄{hiroPhoneEasterEggPercent}%§r

### info.screen.roleid.nikaido_hiro.simple ｜ 职业描述（简介，一两句）（二阶堂希罗）

§a§l平民阵营§r
初始携带§b「希罗的手机」§r
 · 记录本场开局时所有玩家的房间号，以及 50% 玩家的修饰符；只在开局记录 1 次。
 · 手持按 [右键] 点选头像查看，玩家按房间号排序。
 · 极少数对局中会记录上场对局的信息，并额外显示职业。
§e【死亡回溯·既视感】§r§2（仅开局后 ＄{hiroDejaVuWindowSeconds} 秒内）§r
 · 半径 ＄{hiroDejaVuWarnRadiusBlocks} 格内仅有 ＄{hiroDejaVuMinOthers} ~ ＄{hiroDejaVuMaxOthers} 名其他玩家持续 1.5 秒时，提醒自身。
 · 提醒期间，半径 ＄{hiroDejaVuStrongRadiusBlocks} 格内存在隔墙的玩家，则进一步警告。
 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 12 格中至少存在 3 名其他玩家，累计 10 秒，使其恢复。
§e【死亡回溯·局限性】§r
 · 二阶堂希罗死亡后不影响对局——回溯的仅你一人。

### info.screen.roleid.oil_can_apples ｜ 职业描述（完整，含末尾「相关配置」段）（富士犯）

§e§l中立阵营§r

 · 对局开始时，向所有玩家通报。
 · 拥有富士犯直觉，仅能透视半径 40 格内的玩家。
 · 在场时，地图内§b「红富士」§r与§b「古典鸡尾酒」§r的材质替换为§b「汽油桶」§r与§b「打火机」§r。
 · 对着玩家使用§b「红富士」§r以喂食，使用§b「古典鸡尾酒」§r以灌入被喂食的玩家，被灌入的玩家在持续 2 秒失明后撑死。
 · 若喂食人数不足，则使用§b「古典鸡尾酒」§r将撑死自己。
 · 喂食人数足够后，§b「古典鸡尾酒」§r进入冷却，冷却完成后使用§b「古典鸡尾酒」§r，将不再会撑死自己。
 · 在场时，对局不会结束。
 · 与纵火犯互斥，在轮选模式下，被选中后显示为纵火犯。
 · 若富士犯撑死所有玩家，则富士犯胜利。

商店：开锁器（＄{oilCanApplesLockpickPrice} 金币）

——
职业设计：典狱长&可可

### info.screen.roleid.oil_can_apples.simple ｜ 职业描述（简介，一两句）（富士犯）

§e§l中立阵营§r
 · 仅能透视半径 40 格内的玩家。
 · 在场时，地图内§b「红富士」§r与§b「古典鸡尾酒」§r的材质替换为§b「汽油桶」§r与§b「打火机」§r。
 · 使用§b「红富士」§r喂食，使用§b「古典鸡尾酒」§r灌入，被灌入的玩家在持续 2 秒失明后撑死。
 · 若喂食人数不足，则使用§b「古典鸡尾酒」§r将死亡。
 · 若富士犯撑死所有玩家，则富士犯胜利。

### info.screen.roleid.pig_bo ｜ 职业描述（完整，含末尾「相关配置」段）（超级无敌牛福波奇大帝）

§c§l杀手阵营§r

§b「大地之鞭」§r§2（冷却：＄{pigBoWhipCooldownSeconds} 秒 | 转化耐久：＄{pigBoWhipDurability} 次）§r
 · 按 [＄{key:use}] 蓄力后释放，射程 ＄{pigBoWhipRightRange} 格。
 · 命中杀手或任意中立：直接击杀；若目标是独立中立阵营，额外获得 100 金币。
 · 命中平民或警长：将其转化为§b「内个」§r并消耗 1 点耐久，同时获得 100 金币。可被护盾抵挡。
 · 左键射程 ＄{pigBoWhipLeftRange} 格，只能击杀§b「内个」§r，不击退其他玩家、不消耗耐久，也不受冷却限制。
 · 耐久用尽后，§b「大地之鞭」§r不会立刻破损：失去转化能力，依然能够击杀；再次 [＄{key:use}] 才会导致破损。
 · 其他职业同样可以蓄力，会无视阵营将其转化为§b「内个」§r，但不会获得金币。

§b「内个」§r
 · 转化持续整局；击杀§b「那个」§r不获得金币。
 · 存活的§b「内个」§r周围 ＄{pigBoRestrictedKillRange} 格内，平民与警长只能击杀§b「内个」§r；自身为§b「内个」§r时同样生效。
 · 由超级无敌牛福波奇大帝或其他杀手阵营转化的§b「内个」§r被击杀时不触发小脑惩罚；由非杀手阵营持鞭转化的§b「内个」§r仍触发小脑惩罚。
 · 外观通常为 Noor 皮肤，偶尔出现彩蛋；由非杀手阵营转化的§b「内个」§r固定为 Zuri 皮肤。
 · §b「内个」§r被非§b「大地之鞭」§r击杀时，返还击杀者武器冷却的 ＄{pigBoConvertedKillCooldownReturnPct}% 。

§e【内个直觉】§r
 · §b「内个」§r的轮廓显示为棕色。

——
职业设计：流铭

——
§7相关配置：

科比皮肤彩蛋抽取概率（1/N） ：＄{pigBoKobeSkinOneIn}§r

### info.screen.roleid.pig_bo.simple ｜ 职业描述（简介，一两句）（超级无敌牛福波奇大帝）

§c§l杀手阵营§r
§b「大地之鞭」§r§2（右却：＄{pigBoWhipCooldownSeconds} 秒 | 转化耐久：＄{pigBoWhipDurability} 次）§r
 · 按 [右键] 蓄力后释放，射程 ＄{pigBoWhipRightRange} 格；[左键] 射程 ＄{pigBoWhipLeftRange} 格。
 · 命中杀手或任意中立：直接击杀；独立中立额外获得 100 金币。
 · 命中平民或警长：将其转化为§b「内个」§r，并获得 100 金币，可被护盾抵挡。
 · 按 [左键] 击杀§b「内个」§r，不消耗耐久。
 · 耐久用尽后不会立刻破损：失去转化，击杀照旧；再按 [右键] 才会损坏。
 · 其他职业能够无视阵营转化§b「内个」§r，不会获得金币。
§b「内个」§r
 · §b「内个」§r周围 ＄{pigBoRestrictedKillRange} 格内，平民与警长只能击杀§b「内个」§r。
 · 击杀§b「内个」§r不给金币。
 · 由杀手阵营转化则不触发小脑；由好人阵营持鞭转化仍触发小脑。
 · §b「内个」§r在直觉中轮廓显示为棕色。

### info.screen.roleid.rien ｜ 职业描述（完整，含末尾「相关配置」段）（食指·神谕代行者）

§c§l杀手阵营§r

§e【指令】§r
 · 对局开始后将接收§b「指令」§r：指定随机非友方玩家为目标，并从已解放武器中指定随机武器击杀目标。目标在直觉中为淡蓝色轮廓，完成指令可获得 50 金币。
 · 目标以任意方式死亡后，将接收新的§b「指令」§r。
 · 命中目标但未击杀或命中非目标后，将接收重新指定武器的§b「指令」§r。
§e【剑刃解放】§r
 · 根据解放阶段，§b「指令」§r所抽取的武器池不同。
 · 阶段 I ：初始阶段，可抽取：§b「刀」§r、§b「左轮手枪」§r。
 · 阶段 II ：完成 2 次§b「指令」§r后，新增：§b「短管霰弹枪」§r、§b「手榴弹」§r。
 · 阶段 III ：首次开启§6【Furioso】§r后，新增：§b「镰刀」§r与其余武器。

§e【业】§r
 · 击杀玩家时，若目标或武器与§b「指令」§r不同，则增加 ＄{rienWrongTargetKarma} 层§b「业」§r；若目标与武器均与§b「指令」§r不同，则增加 ＄{rienBothWrongKarma} 层§b「业」§r。
 · §b「业」§r达到 5 层后，获得永久缓慢 I 。
 · §b「业」§r达到 10 层后，失去无限体力。
 · §b「业」§r达到 15 层后，心情类型变为真，并清空理智。
 · §b「业」§r达到 20 层后，接收到§b「自杀指令」§r，无法再击杀其他玩家。

§6主动技能【重抽】§r§2（冷却：＄{rienSkillCooldownSeconds} 秒）§r
§6【重抽·目标】§r
 · 增加 ＄{rienTargetKarma} 层§b「业」§r，接收重新指定目标的§b「指令」§r，优先指定与上次不同的目标。
§6【重抽·武器】§r
 · 增加 ＄{rienWeaponKarma} 层§b「业」§r，接收重新指定武器的§b「指令」§r。
 · 若使用时，未拥有§b「神谕终端·双蛇杖」§r，则获得 1 根，并额外增加 ＄{rienMissingStaffKarma} 层§b「业」§r。

§6主动技能【Furioso】§r§2（花费：＄{rienFuriosoPrice} 金币 | 冷却：275 秒）§r
 · 通过商店购买使用，令§b「指令」§r变为“重现那颗激愤之心”，持续 40 秒。
 · 此状态下，皮肤变为里恩，全场播放《SAIKAI - Mili》，获得 1 层临时护盾，所有武器无使用冷却，§b「业」§r不会增加。
 · 结束后，清除临时护盾，并接收新的§b「指令」§r，但皮肤不会复原。

§b「神谕终端·双蛇杖」§r§2（售价：＄{rienStaffPrice} 金币）§r
 · 持续变为§b「指令」§r当前指定的武器。若被其他职业获得，则固定变为§b「叉勺」§r。
 · 若当前为消耗性武器，且使用后未命中玩家，将失去§b「神谕终端·双蛇杖」§r。
 · 至多同时拥有 1 根§b「神谕终端·双蛇杖」§r。

§b「镰刀」§r
 · 长按 [＄{key:use}] 蓄力，松开后向前突进 10 格，仅可穿过玩家。
 · 突进后，击杀沿途玩家，至多击杀 2 名。

§b「叉勺」§r
 · 长按 [＄{key:use}] 蓄力 2 秒，松开后自杀。

——
职业设计：流铭

### info.screen.roleid.rien.simple ｜ 职业描述（简介，一两句）（食指·神谕代行者）

§c§l杀手阵营§r
§6主动技能【重抽】§r§2（冷却：＄{rienSkillCooldownSeconds} 秒）§r
 · 增加 ＄{rienTargetKarma} 层§b「业」§r，接收重新指定目标或武器的§b「指令」§r。
 · 未持有§b「神谕终端·双蛇杖」§r时重抽武器会获得 1 根，并额外增加 ＄{rienMissingStaffKarma} 层§b「业」§r。
§e【指令】§r
 · 随机指定一名非友方玩家为目标，并从已解放的武器中随机指定一种。
 · 目标在直觉中显示为淡蓝色轮廓，用指定武器击杀可额外获得 50 金币。
 · 目标死亡或离线后重新抽取目标与武器指令。
 · 命中玩家后重新抽取武器指令。
§e【业】§r
 · 目标或武器与§b「指令」§r不符时增加 7 层§b「业」§r。
 · 达到 5 层获得永久缓慢 I ，10 层失去无限体力，15 层心情变为真并清空理智。
 · 达到 20 层时，接收§b「自杀指令」§r。
§e【剑刃解放】§r
 · 初始可抽取§b「刀」§r、§b「左轮手枪」§r。
 · 亲手击杀 2 名指令目标后，新增§b「短管霰弹枪」§r、§b「手榴弹」§r。
 · 首次开启§6【Furioso】§r后永久新增§b「镰刀」§r与其余武器。
§b「神谕终端·双蛇杖」§r§2（售价：＄{rienStaffPrice} 金币）§r
 · 持续变为§b「指令」§r当前指定的武器。
 · 消耗性武器未命中时失去，至多同时拥有 1 根。

### info.screen.roleid.saeki_miria ｜ 职业描述（完整，含末尾「相关配置」段）（佐伯米莉亚）

§a§l平民阵营§r

§6主动技能【互换】§r§2（花费：＄{saekiMiriaSkillCost} 金币 | 冷却：＄{saekiMiriaCooldownSeconds} 秒）§r
 · 对 ＄{saekiMiriaRange} 格以内、准心所指的玩家长按 [＄{key:ability}] 施法 ＄{saekiMiriaChargeSeconds} 秒，与其互换皮肤、位置、物品、职业与修饰符，持续 ＄{saekiMiriaSwapSeconds} 秒。
 · 施法期间，若目标移动、离开范围、准心移开或松开技能键，则§6【互换】§r中断，不计入冷却。
 · §6【互换】§r无视墙体阻挡，可隔墙与目标互换。
 · 互换结束后，双方强制换回、无视条件，§6【互换】§r进入冷却。
 · 互换期间若有一方死亡，则另一方永久保持当前状态，并会收到通知。
 · 互换成立后的 ＄{saekiMiriaSwapMuteSeconds} 秒内，双方无法说话。
 · 互换期间，新的佐伯米莉亚使用§6【互换】§r的效果变为令双方的互换提前结束。
 · 新的佐伯米莉亚按 [＄{key:sneak}] 与 [＄{key:ability}] 使用§6【互换】§r，则永久锁定当前状态，无法再换回。
§6【互换·未完成的心愿】§r
 · 本局累计死亡达 ＄{saekiMiriaWishDeaths} 人后，对着尸体使用§6【互换】§r，可牺牲自身与尸体互换。

——
职业设计：三四丶

——
§7相关配置：

互换物品：开
互换金币：关
【互换·未完成的心愿】保留原身份：关§r

### info.screen.roleid.saeki_miria.simple ｜ 职业描述（简介，一两句）（佐伯米莉亚）

§a§l平民阵营§r
§6主动技能【互换】§r§2（花费：＄{saekiMiriaSkillCost} 金币 | 冷却：＄{saekiMiriaCooldownSeconds} 秒）§r
 · 对 ＄{saekiMiriaRange} 格内准心所指的玩家长按 [＄{key:ability}] 施法 ＄{saekiMiriaChargeSeconds} 秒，与其互换皮肤、位置、物品、职业与修饰符 ＄{saekiMiriaSwapSeconds} 秒。
 · 可隔墙使用。
 · 互换期间若有一方死亡，另一方永久保持当前状态。
 · 互换成立后 ＄{saekiMiriaSwapMuteSeconds} 秒内双方无法说话。
§6【互换·未完成的心愿】§r
 · 本局累计死亡达 ＄{saekiMiriaWishDeaths} 人后，可对尸体使用§6【互换】§r。

### info.screen.roleid.sansi ｜ 职业描述（完整，含末尾「相关配置」段）（小骑士三四）

§9§l警长阵营§r

初始携带§b「钩索」§r与§b「大剑」§r。
§b「钩索」§r§2（冷却：＄{sansiGrappleCooldownSeconds} 秒）§r
 · 将自身水平拉向落钩点，射程 10 格。
§b「大剑」§r§2（击杀冷却：＄{sansiGreatswordCooldownSeconds} 秒）§r
 · 长按 [＄{key:use}] 蓄力，攻击距离随蓄力时间成正比增加，至多 ＄{sansiGreatswordMaxRange} 格。

§e【第六感】§r
 · 受到致命伤害时，免疫此伤害，同时自身自动远离并面向攻击者。
 · 触发后失效。

——
职业设计：三四丶

——
§7相关配置：

【第六感】转向攻击者：＄{sansiSixthSenseTurnHead}§r

### info.screen.roleid.sansi.simple ｜ 职业描述（简介，一两句）（小骑士三四）

§9§l警长阵营§r
初始携带§b「钩索」§r与§b「大剑」§r
 · §b「钩索」§r（冷却：＄{sansiGrappleCooldownSeconds} 秒）：将自身拉向 10 格内的目标点。
 · §b「大剑」§r（击杀冷却：＄{sansiGreatswordCooldownSeconds} 秒）：蓄力时攻击距离逐渐增加，至多 ＄{sansiGreatswordMaxRange} 格。
§e【第六感】§r
 · 受到致命伤害时免疫该伤害，同时自动远离并面向攻击者。
 · 触发后失效。

### info.screen.roleid.scene ｜ 职业描述（完整，含末尾「相关配置」段）（稀音）

§a§l平民阵营§r

初始携带§b「摄影车」§r；商店可购买§b「摄影车」§r、§b「遥控器」§r与§b「彩色相纸」§r。

 · 未骑乘§b「摄影车」§r时移动缓慢；§b「摄影车」§r被破坏时会收到通知。
 · 体力上限更低，理智下降速度更慢。

§6主动技能【回收】§r§2（冷却：＄{sceneRecallCooldownSeconds} 秒）§r
 · 收回遥控范围内最近的§b「摄影车」§r。
 · 被回收的§b「摄影车」§r再部署冷却 ＄{sceneRedeployCooldownSeconds} 秒。

——
职业设计：小雨

### info.screen.roleid.scene.simple ｜ 职业描述（简介，一两句）（稀音）

§a§l平民阵营§r
初始携带§b「摄影车」§r；商店可购买§b「摄影车」§r、§b「遥控器」§r与§b「彩色相纸」§r。
 · 未骑乘§b「摄影车」§r时移动缓慢、体力上限更低，理智下降速度更慢。
§6主动技能【回收】§r§2（冷却：＄{sceneRecallCooldownSeconds} 秒）§r
 · 收回遥控范围内最近的§b「摄影车」§r。
 · 被回收的§b「摄影车」§r再部署冷却 15 秒。

### info.screen.roleid.soyokokoda ｜ 职业描述（完整，含末尾「相关配置」段）（soyokokoda）

§9§l警长阵营§r

初始携带§b「狙击枪」§r、§b「倍镜」§r与 ＄{soyokokodaBulletCount} 发§b「马格南子弹」§r。
 · 手持§b「狙击枪」§r时，自愿获得失明、黑暗与缓慢效果。

§6主动技能【专注】§r§2（花费：＄{soyokokodaImmunityCost} 金币 | 冷却：＄{soyokokodaImmunityCooldownSeconds} 秒）§r
 · 舍弃失明、黑暗与缓慢效果 ＄{soyokokodaImmunityDurationSeconds} 秒。
 · 同时清除§b「狙击枪」§r的装填冷却。

——
职业设计：Whrakv

——
§7相关配置：

持枪负面效果延迟消失：＄{soyokokodaPenaltyLinger}§r

### info.screen.roleid.soyokokoda.simple ｜ 职业描述（简介，一两句）（soyokokoda）

§9§l警长阵营§r
初始携带§b「狙击枪」§r、§b「倍镜」§r与 ＄{soyokokodaBulletCount} 发§b「马格南子弹」§r。
 · 手持§b「狙击枪」§r时，自愿获得失明、黑暗与缓慢效果。
§6主动技能【专注】§r§2（花费：＄{soyokokodaImmunityCost} 金币 | 冷却：＄{soyokokodaImmunityCooldownSeconds} 秒）§r
 · 舍弃失明、黑暗与缓慢效果 ＄{soyokokodaImmunityDurationSeconds} 秒。
 · 同时清除§b「狙击枪」§r的装填冷却。

### info.screen.roleid.tainted_judas ｜ 职业描述（完整，含末尾「相关配置」段）（堕化犹大）

§c§l杀手阵营§r

§6主动技能【遁影】§r§2（冷却：＄{judasBayonetCooldownSeconds} 秒）§r
 · 手持§b「暗仪刺刀」§r，长按 [＄{key:use}] 或点按 [＄{key:ability}] 进入§9<遁影状态>§r。
 · 松开 [＄{key:use}] 或再次点按 [＄{key:ability}] 退出§9<遁影状态>§r，并进入冷却。

§9<遁影状态>§r
 · 模型消失并化为暗影，攻击者仅有击中暗影才能造成伤害。
 · 移动速度提升，强制开启疾跑，无碰撞体积；无碰撞体积在§9<遁影状态>§r结束后延迟 ＄{judasShadowNoCollideLingerSeconds} 秒消失。
 · 被接触的玩家视角被锁定、无法转动，直到§9<遁影状态>§r结束。
 · 初始持续 ＄{judasBayonetChargeSeconds} 秒，每接触 1 位玩家增加 0.5 秒。
 · §9<遁影状态>§r结束后，被接触的玩家陷入 ＄{judasBlindBaseSeconds} 秒黑暗，每接触 1 位玩家增加 ＄{judasBlindPerVictimSeconds} 秒；随后被施加 1 层§9<暗影标记>§r；并打开半径 ＄{judasShadowOpenDoorRadius} 格内未上锁的门。
 · 持有§b「长子名分」§r后，接触范围增大、受击范围不变；§9<遁影状态>§r结束后，在原地留下持续 ＄{judasSmokeSeconds} 秒、半径 ＄{judasSmokeRadius} 格的黑烟，踏入的非杀手阵营玩家获得缓慢 I 。

§9<暗影标记>§r
 · §9<暗影标记>§r累计 ＄{judasMarksToKill} 层后，消耗全部层数并受到致死伤害；持有§b「长子名分」§r后，需要累计的层数下降至 ＄{judasBirthrightMarksToKill} 层。
 · 堕化犹大的杀手直觉中，再施加 1 层§9<暗影标记>§r便受到致死伤害的玩家显示为黄色高亮。
 · 杀手阵营与杀手方中立阵营不会被施加§9<暗影标记>§r。

——
职业设计：三四丶

——
§7相关配置：

<遁影状态>期间强制开启疾跑：＄{judasShadowForceSprint}
<遁影状态>期间屏幕边框变红：＄{judasShadowBorderEnabled}
<遁影状态>期间显示受击判定箱：＄{judasShadowHitboxDebug}
<遁影状态>结束后施加失明：＄{judasBlindEnabled}
<遁影状态>结束后施加黑暗：＄{judasDarknessEnabled}
<遁影状态>结束后打开附近未上锁的门：＄{judasShadowOpenDoors}
<遁影状态>结束后，无碰撞体积延迟结束：＄{judasShadowNoCollideLinger}§r

### info.screen.roleid.tainted_judas.simple ｜ 职业描述（简介，一两句）（堕化犹大）

§c§l杀手阵营§r
§6主动技能【遁影】§r§2（冷却：＄{judasBayonetCooldownSeconds} 秒）§r
 · 手持§b「暗仪刺刀」§r，长按 [＄{key:use}] 或点按 [＄{key:ability}] 进入§9<遁影状态>§r。
§9<遁影状态>§r
 · 模型消失并化为暗影，强制疾跑，无碰撞体积，仅命中暗影时才会受到伤害。
 · 定住被接触的玩家，并在结束时对其施加§9<暗影标记>§r。
 · 初始持续 ＄{judasBayonetChargeSeconds} 秒，每接触 1 位玩家增加 0.5 秒。
 · 结束时，令被接触的玩家陷入 ＄{judasBlindBaseSeconds} 秒黑暗，每接触 1 位玩家增加 ＄{judasBlindPerVictimSeconds} 秒；同时打开 ＄{judasShadowOpenDoorRadius} 格内未上锁的门，＄{judasShadowNoCollideLingerSeconds} 秒内保持无碰撞体积。
 · 持有§b「长子名分」§r后，接触范围增大、受击范围不变，结束时留下减速黑烟。
§9<暗影标记>§r
 · 累计 ＄{judasMarksToKill} 层后触发并消耗全部层数，令其受到致死伤害。
 · 持有§b「长子名分」§r后，累计 ＄{judasBirthrightMarksToKill} 层即触发。

### info.screen.roleid.tono_hanna ｜ 职业描述（完整，含末尾「相关配置」段）（远野汉娜）

§a§l平民阵营§r

§6主动技能【飘浮】§r§2（冷却：＄{tonoHannaFloatCooldownSeconds} 秒）§r
 · 点按 [＄{key:ability}] 进入§9<飘浮>§r状态，再次点按退出；手持§b「扫帚」§r或§b「魔法扫帚」§r按 [右键] 同样可以开关。
 · §9<飘浮>§r因体力耗尽而强制中断后，进入冷却；主动退出不进入冷却。

§9<飘浮>§r：
 · §9<飘浮>§r时将持续消耗体力，消耗速度为疾跑的 ＄{tonoHannaDrainPctNoBroom}% ，无视重力移动，且不会在直觉中显示轮廓。
 · 体力耗尽会强制中断§9<飘浮>§r。
 · 进入§9<飘浮>§r时：若位于地面，则会升高 0.5 格；若手持§b「魔法扫帚」§r，则会令半径 ＄{tonoHannaEscortRadiusBlocks} 格内最近的其他玩家一并进入§9<飘浮>§r。
 · §9<飘浮>§r最高离地 0.5 格，无法上升。
 · §9<飘浮>§r以任意方式结束后，被连带进入§9<飘浮>§r的玩家会一同结束。

§b「扫帚」§r§2（售价：＄{tonoHannaBroomPrice} 金币）§r
 · 通过商店购买获得，购买后，可再花费 ＄{tonoHannaBroomEnchantPrice} 金币附魔，升级为§b「魔法扫帚」§r。
 · §9<飘浮>§r时，若手持§b「扫帚」§r，则体力消耗速度降低至疾跑的 ＄{tonoHannaDrainPctBroom}% ；若手持§b「魔法扫帚」§r，则体力消耗速度进一步减少至疾跑的 ＄{tonoHannaDrainPctMagicBroom}% 。
 · 至多同时拥有 1 把任意§b「扫帚」§r。

——
职业设计：三四丶

——
§7相关配置：

飘浮速度：＄{tonoHannaFloatSpeedPct}%
飘浮期间对直觉隐形：开§r

### info.screen.roleid.tono_hanna.simple ｜ 职业描述（简介，一两句）（远野汉娜）

§a§l平民阵营§r
§6主动技能【飘浮】§r§2（冷却：10 秒）§r
 · 点按 [＄{key:ability}] 进入§9<飘浮>§r状态，再次点按退出；手持§b「扫帚」§r或§b「魔法扫帚」§r按 [右键] 同样可以开关。
 · 因体力耗尽而强制中断后进入冷却。
§9<飘浮>§r
 · 持续消耗体力，消耗速度为疾跑的 150% ；无视重力移动，最高离地 0.5 格且无法上升。
 · 不会在直觉中显示轮廓。
 · 若手持§b「魔法扫帚」§r，则令半径 ＄{tonoHannaEscortRadiusBlocks} 格内最近的其他玩家一并进入§9<飘浮>§r，自身§9<飘浮>§r结束后一同结束。
§b「扫帚」§r§2（售价：＄{tonoHannaBroomPrice} 金币）§r
 · 购买后可再花费 ＄{tonoHannaBroomEnchantPrice} 金币附魔为§b「魔法扫帚」§r。
 · §9<飘浮>§r时手持§b「扫帚」§r或§b「魔法扫帚」§r，体力消耗速度分别降低至疾跑的 125% 或 75% 。

### skill.mozzarella.bad_soyokokoda.vanish ｜ 技能名（凑so）

隐匿行踪

### skill.mozzarella.bad_soyokokoda.vanish_compensation ｜ 技能名（凑so）

隐匿行踪·代偿

### skill.mozzarella.bad_soyokokoda.vanish_sprint ｜ 技能名（凑so）

隐匿行踪·急行

### skill.mozzarella.cluster.rally ｜ 技能名（集群）

集群作战

### skill.mozzarella.coco.gaze ｜ 技能名（泽渡可可）

千里眼

### skill.mozzarella.coco.stream ｜ 技能名（泽渡可可）

直播

### skill.mozzarella.faker.cycle ｜ 技能名（伪造家）

切换伪装

### skill.mozzarella.faker.forge ｜ 技能名（伪造家）

伪造

### skill.mozzarella.faker.forge.unusable ｜ 技能名（伪造家）

——

### skill.mozzarella.fanny.mischief_maker ｜ 技能名（古怪神探）

麻烦制造者

### skill.mozzarella.fanny.pool.athlete ｜ 技能名（古怪神探）

疾走

### skill.mozzarella.fanny.pool.clockmaker ｜ 技能名（古怪神探）

天降神兵

### skill.mozzarella.fanny.pool.exampler ｜ 技能名（古怪神探）

全员内卷

### skill.mozzarella.fanny.pool.ghost ｜ 技能名（古怪神探）

隐匿调查

### skill.mozzarella.fanny.pool.heavenly_gift ｜ 技能名（古怪神探）

天降之物

### skill.mozzarella.fanny.pool.hoan_meirin ｜ 技能名（古怪神探）

气功

### skill.mozzarella.fanny.pool.lightning ｜ 技能名（古怪神探）

天崩地裂

### skill.mozzarella.fanny.pool.maid_sakuya ｜ 技能名（古怪神探）

幻世§b「The World」§r

### skill.mozzarella.fanny.pool.noisemaker ｜ 技能名（古怪神探）

震耳欲聋

### skill.mozzarella.fanny.pool.spellbreaker ｜ 技能名（古怪神探）

服务器BUG

### skill.mozzarella.fanny.pool.star ｜ 技能名（古怪神探）

耀眼夺目

### skill.mozzarella.fanny.pool.trapper ｜ 技能名（古怪神探）

雷区

### skill.mozzarella.fanny.pool.wind_yaose ｜ 技能名（古怪神探）

噤声

### skill.mozzarella.fog2.manifest ｜ 技能名

显形

### skill.mozzarella.fog2.spread ｜ 技能名

蔓延

### skill.mozzarella.fog2.swap ｜ 技能名

替形

### skill.mozzarella.fog_shadow.manifest ｜ 技能名（过往的雾影）

显形

### skill.mozzarella.haiqing.destiny_echo ｜ 技能名（命运少女）

宿命回响

### skill.mozzarella.haiqing.destiny_echo_frenzy ｜ 技能名（命运少女）

宿命终结

### skill.mozzarella.houshou_margo.voice_blackout ｜ 技能名（宝生玛格）

模仿·伪声（环境：停电）

### skill.mozzarella.houshou_margo.voice_brew ｜ 技能名（宝生玛格）

模仿·伪声（注射器：刺入）

### skill.mozzarella.houshou_margo.voice_revolver ｜ 技能名（宝生玛格）

模仿·伪声（左轮手枪：射击）

### skill.mozzarella.judas.shadow_toggle ｜ 技能名

遁影

### skill.mozzarella.judas.shadow_toggle.unusable ｜ 技能名

——

### skill.mozzarella.loose_soyokokoda.vanish_sprint ｜ 技能名（亡命凑so）

隐匿行踪·急行

### skill.mozzarella.miria.swap ｜ 技能名

互换

### skill.mozzarella.miria.swap.unusable ｜ 技能名

——

### skill.mozzarella.natsume_anan.aim ｜ 技能名（夏目安安）

洗脑·注视

### skill.mozzarella.natsume_anan.brainwash ｜ 技能名（夏目安安）

洗脑

### skill.mozzarella.natsume_anan.cycle ｜ 技能名（夏目安安）

洗脑·切换模式

### skill.mozzarella.natsume_anan.switch_item ｜ 技能名（夏目安安）

洗脑·切换

### skill.mozzarella.natsume_anan.use_item ｜ 技能名（夏目安安）

洗脑·使用

### skill.mozzarella.rien.target ｜ 技能名（食指·神谕代行者）

重抽·目标

### skill.mozzarella.rien.weapon ｜ 技能名（食指·神谕代行者）

重抽·武器

### skill.mozzarella.scene.recall ｜ 技能名（稀音）

回收

### skill.mozzarella.soyokokoda.immunity ｜ 技能名（soyokokoda）

专注

### skill.mozzarella.tono_hanna.float ｜ 技能名（远野汉娜）

飘浮

### item.mozzarella.birthright ｜ 物品名

长子名分

### item.mozzarella.birthright.desc ｜ 物品提示（背包里光标悬停）

持有即生效：接触范围更大、2 层标记即致死、遁影结束留下黑烟。

### item.mozzarella.broom ｜ 物品名

扫帚

### item.mozzarella.broom.desc ｜ 物品提示（背包里光标悬停）

手持时飘浮更省体力。

### item.mozzarella.broom.enchant ｜ 物品名

为扫帚附魔

### item.mozzarella.coco_photo ｜ 物品名

自拍照

### item.mozzarella.coco_photo.desc ｜ 物品提示（背包里光标悬停）

可以贴在任何地方。
令观察者成为观众。

### item.mozzarella.deception ｜ 物品名

欺诈

### item.mozzarella.deception.desc ｜ 物品提示（背包里光标悬停）

伪造家初始携带道具。
与场上的§b「伪造玩家」§r互换位置与皮肤 15 秒。

### item.mozzarella.desperate_magnum ｜ 物品名

亡命马格南

### item.mozzarella.desperate_magnum.desc ｜ 物品提示（背包里光标悬停）

贯穿人数无上限，可击杀同一条枪线上的所有玩家，但无法贯穿墙体。

### item.mozzarella.earth_whip ｜ 物品名

大地之鞭

### item.mozzarella.earth_whip.desc.left ｜ 物品名

左键击杀§b「内个」§r。

### item.mozzarella.earth_whip.desc.right ｜ 物品名

右键蓄力将目标转化为§b「内个」§r。

### item.mozzarella.elevator_binding_tool ｜ 物品名

电梯绑定工具

### item.mozzarella.elevator_binding_tool.desc ｜ 物品提示（背包里光标悬停）

右键电梯间进入绑定模式，该间成为组首成员。
绑定模式下右键其他电梯间加入组，左键完成绑定。
同一电梯组的电梯间按高度排序上下层。

### item.mozzarella.explosive_magnum ｜ 物品名

爆破马格南

### item.mozzarella.explosive_magnum.desc ｜ 物品提示（背包里光标悬停）

命中墙体或玩家后爆炸，爆炸效果与手榴弹相同。

### item.mozzarella.fake_food ｜ 物品名

伪造食物

### item.mozzarella.fake_food.desc ｜ 物品提示（背包里光标悬停）

手持右键目标，从背包里把食物或饮品掉包为赝品；
食用赝品只会听见一声嗤笑、眼前一黑，并减少大量理智。

### item.mozzarella.fake_gun ｜ 物品名

伪造枪

### item.mozzarella.fake_gun.desc ｜ 物品提示（背包里光标悬停）

右键只发出枪声与枪口火焰，随后消耗。
开火后数秒内，其他玩家眼中你仍举着伪造枪。

### item.mozzarella.fake_gun.desc2 ｜ 物品名

可丢弃，且只有伪造家本人能够拾取。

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

右键选择杀手或杀手方中立阵营玩家，向其发出互换邀请。
对方接受后，双方互换职业，获得互换奖励金币，且§6【宿命回响】§r使用次数增加1次。
由§e【你有我有】§r的累计转账补发，或在§6【宿命回响】§r者死亡时补发。

### item.mozzarella.fate_guidance_invite ｜ 物品名

命运的指引？

### item.mozzarella.fate_guidance_invite.desc ｜ 物品提示（背包里光标悬停）

命运少女赠予了你互换命运的邀请函。
手持右键接受，与她无视距离互换。

### item.mozzarella.grapple_hook ｜ 物品名

钩索

### item.mozzarella.grapple_hook.desc ｜ 物品提示（背包里光标悬停）

右键向前射出钩索，射程 10 格。
命中方块或玩家后，获得水平面上的力，将自身拉向目标点。
冷却 15 秒。

### item.mozzarella.greatsword ｜ 物品名

大剑

### item.mozzarella.greatsword.desc ｜ 物品提示（背包里光标悬停）

近战武器，长按右键蓄力，松开挥剑。
攻击距离随蓄力时间增加，初始 2 格，上限 6 格，蓄力 1.6 秒时达到上限。
蓄力时间达到 0.8 秒后，才能击杀目标。
蓄力时间至多 4.6 秒，超过后因疲惫放下大剑，不进行攻击。
击杀冷却 20 秒。

### item.mozzarella.hamburger ｜ 物品名

汉堡

### item.mozzarella.hamburger.desc ｜ 物品提示（背包里光标悬停）

为什么不吃个超大的汉堡呢？

### item.mozzarella.hiro_phone ｜ 物品名

希罗的手机

### item.mozzarella.hiro_phone.desc ｜ 物品提示（背包里光标悬停）

二阶堂希罗的手机。
右键以查看来自上周目的玩家记录。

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

手持时飘浮最省体力，并可使身边最近的玩家一起飘浮。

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

右键放置，移速高于玩家疾跑，仅外卖员能够骑乘。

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

外卖员的订单管理器。
手持右键打开接单机，查看当前的所有订单。

### item.mozzarella.order_machine ｜ 物品名

订单机

### item.mozzarella.order_machine.desc ｜ 物品提示（背包里光标悬停）

右键打开订单界面，以折扣价购买职业商店内的物品，或下单食物与饮品。

### item.mozzarella.penetrating_magnum ｜ 物品名

贯穿马格南

### item.mozzarella.penetrating_magnum.desc ｜ 物品提示（背包里光标悬停）

可贯穿 1 位目标，至多同时击杀 2 位玩家。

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
对摄影车右键骑乘，累计骑乘 60 秒后销毁。
潜行时对摄影车右键取出照片。

### item.mozzarella.rc_remote ｜ 物品名

遥控器

### item.mozzarella.rc_remote.desc ｜ 物品提示（背包里光标悬停）

右键遥控最近的在摄影车，范围 32 格。
遥控方式：
W 前进、S 后退、AD 转向。
左键消耗彩色相纸摄影，右键销毁。

### item.mozzarella.rien_furioso ｜ 物品名

Furioso

### item.mozzarella.rien_furioso.tooltip1 ｜ 物品名

重现那颗激愤之心。

### item.mozzarella.rien_furioso.tooltip2 ｜ 物品名

购买后立即开启，持续 40 秒；武器无冷却且不增加业。

### item.mozzarella.rien_furioso.tooltip3 ｜ 物品名

期间不获得完成指令的额外 50 金币。

### item.mozzarella.rien_furioso.tooltip4 ｜ 物品名

开启获得临时护盾，结束时移除临时护盾。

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

右键立即开火；命中后变形，不掉落。

### item.mozzarella.rien_scythe ｜ 物品名

神谕终端·双蛇杖·镰刀

### item.mozzarella.rien_scythe.tooltip ｜ 物品名

右键蓄力至少 %s 秒，松手冲刺 10 格，至多击杀两人。

### item.mozzarella.rien_shotgun ｜ 物品名

神谕终端·双蛇杖·霰弹枪

### item.mozzarella.rien_shotgun.tooltip ｜ 物品名

右键蓄力后松手射击；未命中则消失。

### item.mozzarella.rien_spoon ｜ 物品名

神谕终端·双蛇杖·叉勺

### item.mozzarella.rien_spoon.tooltip ｜ 物品名

右键蓄力至少 2 秒后松手自杀；提前松手取消。

### item.mozzarella.rien_staff ｜ 物品名

神谕终端·双蛇杖

### item.mozzarella.rien_staff.foreign ｜ 物品名

其他职业持有时固定变为叉勺。

### item.mozzarella.rien_staff.tooltip ｜ 物品名

神谕终端·双蛇杖随指令变形；命中后重新抽取指令武器。

### item.mozzarella.shadow_bayonet ｜ 物品名

暗仪刺刀

### item.mozzarella.shadow_bayonet.desc ｜ 物品提示（背包里光标悬停）

长按右键遁入暗影。
期间穿过其他玩家可施加暗影标记。

### item.mozzarella.shadow_bayonet.uses ｜ 物品名

还能遁影 %s / %s 次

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

买下以模仿痕迹，生成§b「虚假玩家」§r。

### item.mozzarella.trauma_excite ｜ 物品名

创伤激发

### item.mozzarella.trauma_excite.desc ｜ 物品提示（背包里光标悬停）

买下以立刻激发场上的§9<命运创伤>§r。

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

§9<命运创伤>§r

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

### message.mozzarella.athlete_all_four ｜ 游戏内提示（聊天栏 / 动作栏）

喜报：运动员大人已完成雪人四项

### message.mozzarella.bad_soyokokoda.compensation ｜ 游戏内提示（聊天栏 / 动作栏）

§6【代偿】§r：获得 %1＄s 颗马格南，隐身与消高亮 %2＄s 秒

### message.mozzarella.bad_soyokokoda.compensation_ready ｜ 游戏内提示（聊天栏 / 动作栏）

上一次未命中：§6【隐匿行踪·代偿】§r已就绪

### message.mozzarella.bad_soyokokoda.escaped ｜ 游戏内提示（聊天栏 / 动作栏）

高亮已抹除，速度提升 %s 秒

### message.mozzarella.bad_soyokokoda.exposed ｜ 游戏内提示（聊天栏 / 动作栏）

已暴露，被全图透视 %s 秒

### message.mozzarella.bad_soyokokoda.loaded ｜ 游戏内提示（聊天栏 / 动作栏）

已装填：%s

### message.mozzarella.bad_soyokokoda.vanished ｜ 游戏内提示（聊天栏 / 动作栏）

行踪已隐去 %s 秒

### message.mozzarella.cluster.life_lost ｜ 游戏内提示（聊天栏 / 动作栏）

集群生命减少

### message.mozzarella.cluster.lives_reduced ｜ 游戏内提示（聊天栏 / 动作栏）

你们的生命减少了

### message.mozzarella.cluster.rally_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

§6【集群作战】§r冷却中

### message.mozzarella.coco.gaze_begin ｜ 游戏内提示（聊天栏 / 动作栏）

正在凝视，按 Shift 退出

### message.mozzarella.coco.no_coin ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，无法开播

### message.mozzarella.coco.off_camera ｜ 游戏内提示（聊天栏 / 动作栏）

已取消出镜

### message.mozzarella.coco.on_camera ｜ 游戏内提示（聊天栏 / 动作栏）

已出镜，观众将被你的千里眼看见

### message.mozzarella.coco.proxy_started ｜ 游戏内提示（聊天栏 / 动作栏）

%s 用照片代为开播

### message.mozzarella.coco.stream_destroyed ｜ 游戏内提示（聊天栏 / 动作栏）

直播设备被破坏

### message.mozzarella.coco.stream_ended ｜ 游戏内提示（聊天栏 / 动作栏）

直播结束

### message.mozzarella.coco.stream_new_viewer ｜ 游戏内提示（聊天栏 / 动作栏）

%s 进入直播间，你获得金币

### message.mozzarella.coco.stream_replaced ｜ 游戏内提示（聊天栏 / 动作栏）

上场直播已结束

### message.mozzarella.coco.stream_started ｜ 游戏内提示（聊天栏 / 动作栏）

%s 已开播，走到直播设备旁使用以观看

### message.mozzarella.coco.stream_tip ｜ 游戏内提示（聊天栏 / 动作栏）

使用设备可切换出镜，用自拍照可代播

### message.mozzarella.coco.watch_begin ｜ 游戏内提示（聊天栏 / 动作栏）

正在观看直播，按 Shift 退出

### message.mozzarella.coco.witch_begin ｜ 游戏内提示（聊天栏 / 动作栏）

泽渡可可魔女化

### message.mozzarella.coco.witch_countdown ｜ 游戏内提示（聊天栏 / 动作栏）

魔女化剩余 %s 秒

### message.mozzarella.coco.witch_timeout ｜ 游戏内提示（聊天栏 / 动作栏）

魔女化时间耗尽，泽渡可可倒下

### message.mozzarella.elevator.binding_added ｜ 游戏内提示（聊天栏 / 动作栏）

已加入电梯组（共 %s 层），左键完成绑定

### message.mozzarella.elevator.binding_done ｜ 游戏内提示（聊天栏 / 动作栏）

电梯组绑定完成（共 %s 层）

### message.mozzarella.elevator.binding_duplicate ｜ 游戏内提示（聊天栏 / 动作栏）

该电梯间已在组内

### message.mozzarella.elevator.binding_start ｜ 游戏内提示（聊天栏 / 动作栏）

已进入绑定模式，右键电梯间加入电梯组，左键完成绑定

### message.mozzarella.elevator.cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

电梯处于使用间隔

### message.mozzarella.elevator.no_lower ｜ 游戏内提示（聊天栏 / 动作栏）

下方已无电梯间

### message.mozzarella.elevator.no_upper ｜ 游戏内提示（聊天栏 / 动作栏）

上方已无电梯间

### message.mozzarella.elevator.wrong_target ｜ 游戏内提示（聊天栏 / 动作栏）

只能对电梯间使用

### message.mozzarella.faker.deception.no_dummy ｜ 游戏内提示（聊天栏 / 动作栏）

场上没有§b「伪造玩家」§r

### message.mozzarella.faker.deception.used ｜ 游戏内提示（聊天栏 / 动作栏）

已与§b「伪造玩家」§r交换位置与皮肤

### message.mozzarella.faker.dummy_active ｜ 游戏内提示（聊天栏 / 动作栏）

场上已有§b「伪造玩家」§r，当前无法使用§6【伪造】§r

### message.mozzarella.faker.dummy_spawned ｜ 游戏内提示（聊天栏 / 动作栏）

§b「伪造玩家」§r已就位

### message.mozzarella.faker.fear_warning ｜ 游戏内提示（聊天栏 / 动作栏）

你的手在抖，那不是真正的人

### message.mozzarella.faker.food.bitten ｜ 游戏内提示（聊天栏 / 动作栏）

这是假的

### message.mozzarella.faker.food.hint ｜ 游戏内提示（聊天栏 / 动作栏）

需准心对准目标才能使用

### message.mozzarella.faker.food.no_target ｜ 游戏内提示（聊天栏 / 动作栏）

目标没有对应物品

### message.mozzarella.faker.food.swapped ｜ 游戏内提示（聊天栏 / 动作栏）

已掉包，窃取到 %s

### message.mozzarella.faker.held.charged_knife ｜ 游戏内提示（聊天栏 / 动作栏）

刀·蓄力

### message.mozzarella.faker.held.empty ｜ 游戏内提示（聊天栏 / 动作栏）

空手

### message.mozzarella.faker.held.gun ｜ 游戏内提示（聊天栏 / 动作栏）

枪

### message.mozzarella.faker.held.knife ｜ 游戏内提示（聊天栏 / 动作栏）

刀

### message.mozzarella.faker.held.rush_knife ｜ 游戏内提示（聊天栏 / 动作栏）

刀·冲锋

### message.mozzarella.faker.held_locked ｜ 游戏内提示（聊天栏 / 动作栏）

§b「伪造玩家」§r已释放，无法更改手持物

### message.mozzarella.faker.held_switched ｜ 游戏内提示（聊天栏 / 动作栏）

下个§b「伪造玩家」§r：%s

### message.mozzarella.faker.mark_moved ｜ 游戏内提示（聊天栏 / 动作栏）

标记已转移

### message.mozzarella.faker.mark_placed ｜ 游戏内提示（聊天栏 / 动作栏）

标记已埋下，可在此处释放§b「伪造玩家」§r

### message.mozzarella.faker.no_skin_source ｜ 游戏内提示（聊天栏 / 动作栏）

场上无其他存活玩家，无法释放§b「伪造玩家」§r

### message.mozzarella.faker.skin_cleared ｜ 游戏内提示（聊天栏 / 动作栏）

已取消指定，下位§b「伪造玩家」§r随机穿戴皮肤

### message.mozzarella.faker.skin_fallback ｜ 游戏内提示（聊天栏 / 动作栏）

伪造玩家所伪装的玩家已不在场，改为§b「随机皮肤」§r

### message.mozzarella.faker.skin_prepicked ｜ 游戏内提示（聊天栏 / 动作栏）

下位§b「伪造玩家」§r将穿戴 %s 的皮肤

### message.mozzarella.fanny.athlete_sprint ｜ 游戏内提示（聊天栏 / 动作栏）

很急，你现在跑得飞快！

### message.mozzarella.fanny.awakened ｜ 游戏内提示（聊天栏 / 动作栏）

§6【麻烦制造者】§r潜能激发。

### message.mozzarella.fanny.clock_done ｜ 游戏内提示（聊天栏 / 动作栏）

天降神兵！游戏时间已减少

### message.mozzarella.fanny.clock_min ｜ 游戏内提示（聊天栏 / 动作栏）

游戏时间所剩无几，无法削减

### message.mozzarella.fanny.donate_cleared ｜ 游戏内提示（聊天栏 / 动作栏）

已取消转账对象

### message.mozzarella.fanny.donate_got ｜ 游戏内提示（聊天栏 / 动作栏）

收到匿名转账 %s 金币

### message.mozzarella.fanny.donate_got_named ｜ 游戏内提示（聊天栏 / 动作栏）

%1＄s 向你转账 %2＄s 金币

### message.mozzarella.fanny.donate_no_target ｜ 游戏内提示（聊天栏 / 动作栏）

未选定转账对象，打开背包选定一位

### message.mozzarella.fanny.donate_picked ｜ 游戏内提示（聊天栏 / 动作栏）

已选定转账对象：%1＄s，每次任务转出 %2＄s 金币

### message.mozzarella.fanny.donate_poor ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，至少需要 %s 金币

### message.mozzarella.fanny.donate_sent ｜ 游戏内提示（聊天栏 / 动作栏）

已转给 %1＄s：%2＄s 金币（累计 %3＄s / %4＄s）

### message.mozzarella.fanny.donate_target_gone ｜ 游戏内提示（聊天栏 / 动作栏）

转账目标已不在场

### message.mozzarella.fanny.ghost_triggered ｜ 游戏内提示（聊天栏 / 动作栏）

隐匿调查开始！

### message.mozzarella.fanny.gift ｜ 游戏内提示（聊天栏 / 动作栏）

天降之物！获得 %s 金币和 1 个汉堡

### message.mozzarella.fanny.levitation_triggered ｜ 游戏内提示（聊天栏 / 动作栏）

你突然深谙气功之道，左脚踩右脚上天

### message.mozzarella.fanny.lightning_struck ｜ 游戏内提示（聊天栏 / 动作栏）

今天没看天气预报就出门，遭雷劈了

### message.mozzarella.fanny.noise_heard ｜ 游戏内提示（聊天栏 / 动作栏）

噪音震耳欲聋，你开始大喊，用狮吼功震飞前方玩家

### message.mozzarella.fanny.problem_triggered ｜ 游戏内提示（聊天栏 / 动作栏）

此刻，内卷之时！

### message.mozzarella.fanny.rolled ｜ 游戏内提示（聊天栏 / 动作栏）

§6【麻烦制造者】§r发动：%s

### message.mozzarella.fanny.silenced ｜ 游戏内提示（聊天栏 / 动作栏）

服务器出现BUG！技能与背包暂无法使用

### message.mozzarella.fanny.snare_hit ｜ 游戏内提示（聊天栏 / 动作栏）

地雷触发，困住正前方玩家

### message.mozzarella.fanny.snare_hit_global ｜ 游戏内提示（聊天栏 / 动作栏）

地雷触发，困住 %s 位玩家

### message.mozzarella.fanny.snare_miss ｜ 游戏内提示（聊天栏 / 动作栏）

地雷未困住任何玩家

### message.mozzarella.fanny.snare_zone ｜ 游戏内提示（聊天栏 / 动作栏）

迷失方向，进入雷区

### message.mozzarella.fanny.snared ｜ 游戏内提示（聊天栏 / 动作栏）

踩到地雷

### message.mozzarella.fanny.star_attracted ｜ 游戏内提示（聊天栏 / 动作栏）

大家都耀眼夺目，目光被附近玩家吸引

### message.mozzarella.fanny.timestop_title ｜ 游戏内提示（聊天栏 / 动作栏）

符卡：幻世§b「The World」§r

### message.mozzarella.fanny.wind_used ｜ 游戏内提示（聊天栏 / 动作栏）

噤声时间，附近变得安静

### message.mozzarella.fog2.caught_here ｜ 游戏内提示（聊天栏 / 动作栏）

你受困于此，无法离开

### message.mozzarella.fog2.corpse_owner_gone ｜ 游戏内提示（聊天栏 / 动作栏）

复活目标已不在场

### message.mozzarella.fog2.corpse_too_fresh ｜ 游戏内提示（聊天栏 / 动作栏）

这具尸体暂时无法复活为雾影残像

### message.mozzarella.fog2.fear_gained ｜ 游戏内提示（聊天栏 / 动作栏）

恐惧值增加（%s / %s）

### message.mozzarella.fog2.interrupted ｜ 游戏内提示（聊天栏 / 动作栏）

本相已散

### message.mozzarella.fog2.intro ｜ 游戏内提示（聊天栏 / 动作栏）

恐慌需要蔓延到 %s 位玩家身上

### message.mozzarella.fog2.no_attacker ｜ 游戏内提示（聊天栏 / 动作栏）

仍没有玩家碰过你

### message.mozzarella.fog2.no_corpse ｜ 游戏内提示（聊天栏 / 动作栏）

准心未对准尸体

### message.mozzarella.fog2.no_shadow ｜ 游戏内提示（聊天栏 / 动作栏）

雾影已散，若不接替，%s 秒后残像消散

### message.mozzarella.fog2.no_target ｜ 游戏内提示（聊天栏 / 动作栏）

准心未对准玩家

### message.mozzarella.fog2.scattered ｜ 游戏内提示（聊天栏 / 动作栏）

你散作黑雾，外形更替为 %s

### message.mozzarella.fog2.seen ｜ 游戏内提示（聊天栏 / 动作栏）

你看见了不该看见的东西

### message.mozzarella.fog2.spread_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

§6【蔓延】§r冷却中，剩余 %s 秒

### message.mozzarella.fog2.spread_done ｜ 游戏内提示（聊天栏 / 动作栏）

%s 已复活为雾影残像（%s / %s）

### message.mozzarella.fog2.spread_exhausted ｜ 游戏内提示（聊天栏 / 动作栏）

§6【蔓延】§r已无使用次数

### message.mozzarella.fog2.succeeded ｜ 游戏内提示（聊天栏 / 动作栏）

你已接过雾影本相

### message.mozzarella.fog2.swapped ｜ 游戏内提示（聊天栏 / 动作栏）

已与 %s 交换位置，%s 秒后换回

### message.mozzarella.fog2.swapped_back ｜ 游戏内提示（聊天栏 / 动作栏）

已换回位置

### message.mozzarella.fog2.too_late ｜ 游戏内提示（聊天栏 / 动作栏）

已经太迟，本相散尽

### message.mozzarella.fog2.too_poor ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，需要 %s

### message.mozzarella.fog_shadow.already_manifest ｜ 游戏内提示（聊天栏 / 动作栏）

已显形

### message.mozzarella.fog_shadow.attacker ｜ 游戏内提示（聊天栏 / 动作栏）

你命中的东西散开了

### message.mozzarella.fog_shadow.chaos ｜ 游戏内提示（聊天栏 / 动作栏）

受到精神影响，物品栏被打乱

### message.mozzarella.fog_shadow.hidden_hit ｜ 游戏内提示（聊天栏 / 动作栏）

有人撞到了你，无法移动

### message.mozzarella.fog_shadow.interrupted ｜ 游戏内提示（聊天栏 / 动作栏）

显形被打断

### message.mozzarella.fog_shadow.no_window ｜ 游戏内提示（聊天栏 / 动作栏）

仅能在完成任务后的一段时间内显形

### message.mozzarella.fog_shadow.not_revealed ｜ 游戏内提示（聊天栏 / 动作栏）

本相尚未显现

### message.mozzarella.fog_shadow.revealed ｜ 游戏内提示（聊天栏 / 动作栏）

你的本相已显现，无人看得见你

### message.mozzarella.fog_shadow.window_open ｜ 游戏内提示（聊天栏 / 动作栏）

任务完成，现在可以显形

### message.mozzarella.forbidden_panel.pushed ｜ 游戏内提示（聊天栏 / 动作栏）

这里禁止通行，你被推开了

### message.mozzarella.haiqing.echo_killer_target ｜ 游戏内提示（聊天栏 / 动作栏）

无法标记杀手阵营玩家

### message.mozzarella.haiqing.echo_marked ｜ 游戏内提示（聊天栏 / 动作栏）

§6【宿命回响】§r已标记 %s

### message.mozzarella.haiqing.echo_no_target ｜ 游戏内提示（聊天栏 / 动作栏）

正前方无可标记玩家

### message.mozzarella.haiqing.echo_refreshed ｜ 游戏内提示（聊天栏 / 动作栏）

命运重启：§6【宿命回响】§r使用次数增加

### message.mozzarella.haiqing.echo_trauma_target ｜ 游戏内提示（聊天栏 / 动作栏）

无法标记命运创伤中的玩家

### message.mozzarella.haiqing.echo_used ｜ 游戏内提示（聊天栏 / 动作栏）

§6【宿命回响】§r无使用次数，互换身份后增加

### message.mozzarella.haiqing.frenzy_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

§6【宿命终结】§r冷却中，剩余 %s 秒

### message.mozzarella.haiqing.frenzy_fail ｜ 游戏内提示（聊天栏 / 动作栏）

当前无法使用§6【宿命终结】§r

### message.mozzarella.haiqing.frenzy_on ｜ 游戏内提示（聊天栏 / 动作栏）

已进入无护盾疯魔模式

### message.mozzarella.haiqing.guidance_granted ｜ 游戏内提示（聊天栏 / 动作栏）

获得§b「命运的指引」§r

### message.mozzarella.haiqing.guidance_invite_expired ｜ 游戏内提示（聊天栏 / 动作栏）

邀请已失效

### message.mozzarella.haiqing.guidance_invite_got ｜ 游戏内提示（聊天栏 / 动作栏）

收到§b「命运的指引？」§r，手持右键接受互换

### message.mozzarella.haiqing.guidance_invite_sent ｜ 游戏内提示（聊天栏 / 动作栏）

互换邀请已发给 %s，等待对方接受

### message.mozzarella.haiqing.guidance_invite_title ｜ 游戏内提示（聊天栏 / 动作栏）

命运少女赠予你互换命运的邀请函

### message.mozzarella.haiqing.guidance_lost ｜ 游戏内提示（聊天栏 / 动作栏）

邀请目标无效

### message.mozzarella.haiqing.guidance_no_target ｜ 游戏内提示（聊天栏 / 动作栏）

场上没有可邀请的杀手同伙

### message.mozzarella.haiqing.guidance_not_held ｜ 游戏内提示（聊天栏 / 动作栏）

未持有§b「命运的指引」§r

### message.mozzarella.haiqing.guidance_reward ｜ 游戏内提示（聊天栏 / 动作栏）

互换达成：获得 %s 金币

### message.mozzarella.haiqing.knife_red ｜ 游戏内提示（聊天栏 / 动作栏）

创伤模式：刀施加命运创伤

### message.mozzarella.haiqing.lucky_alive ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_alive_broadcast ｜ 游戏内提示（聊天栏 / 动作栏）

>>> 死亡将收割仅剩之人的命运 <<<

### message.mozzarella.haiqing.lucky_dead ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_elapsed ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_marked ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点：标记】§r触发，被标记者发光

### message.mozzarella.haiqing.lucky_marked_broadcast ｜ 游戏内提示（聊天栏 / 动作栏）

>>> 被命运所视者已不在少数 <<<

### message.mozzarella.haiqing.lucky_time ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_trauma ｜ 游戏内提示（聊天栏 / 动作栏）

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.swap_done ｜ 游戏内提示（聊天栏 / 动作栏）

命运交错：互换成功

### message.mozzarella.haiqing.teammates_gone_maiden ｜ 游戏内提示（聊天栏 / 动作栏）

已无击杀能力队友，刀转为击杀模式，受创伤者理智锁定

### message.mozzarella.haiqing.teammates_gone_victim ｜ 游戏内提示（聊天栏 / 动作栏）

命运创伤正侵蚀你的理智

### message.mozzarella.haiqing.transfer_cleared ｜ 游戏内提示（聊天栏 / 动作栏）

已取消转账对象

### message.mozzarella.haiqing.transfer_got ｜ 游戏内提示（聊天栏 / 动作栏）

命运少女转给你转账 %s 金币

### message.mozzarella.haiqing.transfer_no_target ｜ 游戏内提示（聊天栏 / 动作栏）

未选定转账对象，打开背包选定

### message.mozzarella.haiqing.transfer_picked ｜ 游戏内提示（聊天栏 / 动作栏）

已选定转账对象：%s（每任务转出 %s 金币）

### message.mozzarella.haiqing.transfer_poor ｜ 游戏内提示（聊天栏 / 动作栏）

余额为 0，本次转账跳过（需要 %s 金币）

### message.mozzarella.haiqing.transfer_sent ｜ 游戏内提示（聊天栏 / 动作栏）

§e【你有我有】§r：已转给 %s %s 金币（累计 %s 次）

### message.mozzarella.haiqing.transfer_target_gone ｜ 游戏内提示（聊天栏 / 动作栏）

转账对象已不在场，选择已清空

### message.mozzarella.haiqing.trauma_applied ｜ 游戏内提示（聊天栏 / 动作栏）

已受命运创伤

### message.mozzarella.haiqing.trauma_auto_excited ｜ 游戏内提示（聊天栏 / 动作栏）

§9<命运创伤>§r激发，理智将被永久侵蚀，直至创伤解除

### message.mozzarella.haiqing.trauma_excited ｜ 游戏内提示（聊天栏 / 动作栏）

§9<命运创伤>§r被激发：物品冷却 %s 秒，无法发言，理智被锁定

### message.mozzarella.haiqing.trauma_notice ｜ 游戏内提示（聊天栏 / 动作栏）

周围玩家听不见你的声音

### message.mozzarella.haiqing.you_are_marked ｜ 游戏内提示（聊天栏 / 动作栏）

你已被§6【宿命回响】§r标记

### message.mozzarella.houshou_margo.no_mana ｜ 游戏内提示（聊天栏 / 动作栏）

魔力不足

### message.mozzarella.houshou_margo.trace_spawned ｜ 游戏内提示（聊天栏 / 动作栏）

痕迹已留在原地

### message.mozzarella.houshou_margo.voice_cast ｜ 游戏内提示（聊天栏 / 动作栏）

已播放“虚拟音效”

### message.mozzarella.judas.ally_kill_bounty ｜ 游戏内提示（聊天栏 / 动作栏）

被标记的 %1＄s 死于同伙，你分得 %2＄s 金币

### message.mozzarella.judas.broke_shield ｜ 游戏内提示（聊天栏 / 动作栏）

暗影吞噬 %s 的护盾

### message.mozzarella.judas.marked ｜ 游戏内提示（聊天栏 / 动作栏）

你受到暗影沾染（%1＄s / %2＄s）

### message.mozzarella.judas.safe_time ｜ 游戏内提示（聊天栏 / 动作栏）

安全时间内无法使用§6【遁影】§r

### message.mozzarella.judas.shadow_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

刺刀冷却中，无法使用§6【遁影】§r

### message.mozzarella.judas.shadow_need_bayonet ｜ 游戏内提示（聊天栏 / 动作栏）

需要手持§b「暗仪刺刀」§r才能使用§6【遁影】§r

### message.mozzarella.judas.shield_broken ｜ 游戏内提示（聊天栏 / 动作栏）

暗影吞噬你的护盾

### message.mozzarella.loose_soyokokoda.haste ｜ 游戏内提示（聊天栏 / 动作栏）

急行：速度提升（%s 秒）

### message.mozzarella.loose_soyokokoda.instinct_broken ｜ 游戏内提示（聊天栏 / 动作栏）

开枪后直觉透视免疫失效

### message.mozzarella.loose_soyokokoda.instinct_immune ｜ 游戏内提示（聊天栏 / 动作栏）

直觉已无法锁定你（%s 秒）

### message.mozzarella.meituan.cant_kill_delivering ｜ 游戏内提示（聊天栏 / 动作栏）

你无法杀死具备§e【职业操守】§r的外卖员

### message.mozzarella.meituan.cant_open_goods ｜ 游戏内提示（聊天栏 / 动作栏）

你的职业操守使你不愿这么做

### message.mozzarella.meituan.cant_order_self ｜ 游戏内提示（聊天栏 / 动作栏）

外卖员无法使用订单机

### message.mozzarella.meituan.customer_inventory_full ｜ 游戏内提示（聊天栏 / 动作栏）

顾客无法接收物品

### message.mozzarella.meituan.delivered ｜ 游戏内提示（聊天栏 / 动作栏）

已交付 %s：%s（货款 %s 金币入账）

### message.mozzarella.meituan.delivered_hidden ｜ 游戏内提示（聊天栏 / 动作栏）

已交付 %s（货款 %s 金币入账）

### message.mozzarella.meituan.empty_goods ｜ 游戏内提示（聊天栏 / 动作栏）

货箱是空的

### message.mozzarella.meituan.faction_banned ｜ 游戏内提示（聊天栏 / 动作栏）

你遭到 %s 玩家的攻击，不再接该阵营的订单

### message.mozzarella.meituan.faction_blocked_customer ｜ 游戏内提示（聊天栏 / 动作栏）

外卖员已屏蔽你方阵营的订单

### message.mozzarella.meituan.gave_goods ｜ 游戏内提示（聊天栏 / 动作栏）

已将货物交给 %s：%s

### message.mozzarella.meituan.goods_right_customer ｜ 游戏内提示（聊天栏 / 动作栏）

货物应当交给正确的顾客

### message.mozzarella.meituan.integrity_death_room ｜ 游戏内提示（聊天栏 / 动作栏）

你被 %s 击杀，已被送回出生房间

### message.mozzarella.meituan.integrity_lost ｜ 游戏内提示（聊天栏 / 动作栏）

你已失去职业操守，不再免疫死亡

### message.mozzarella.meituan.integrity_lost_tip ｜ 游戏内提示（聊天栏 / 动作栏）

你不再具备§e【职业操守】§r

### message.mozzarella.meituan.machine_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

订单机冷却中，剩余 %s 秒

### message.mozzarella.meituan.machine_dead ｜ 游戏内提示（聊天栏 / 动作栏）

订单机没有信号，外卖员已不在线

### message.mozzarella.meituan.motorcycle_max ｜ 游戏内提示（聊天栏 / 动作栏）

你最多仅能放置 %s 辆摩托

### message.mozzarella.meituan.motorcycle_meituan_only ｜ 游戏内提示（聊天栏 / 动作栏）

仅外卖员可骑乘外卖摩托

### message.mozzarella.meituan.my_inventory_full ｜ 游戏内提示（聊天栏 / 动作栏）

背包已满，无法接收物品

### message.mozzarella.meituan.new_order ｜ 游戏内提示（聊天栏 / 动作栏）

有新的外卖订单

### message.mozzarella.meituan.no_rider_available ｜ 游戏内提示（聊天栏 / 动作栏）

外卖员暂无法接单

### message.mozzarella.meituan.not_enough_coins ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，下单失败

### message.mozzarella.meituan.not_ready_goods ｜ 游戏内提示（聊天栏 / 动作栏）

货物未准备

### message.mozzarella.meituan.opened_goods ｜ 游戏内提示（聊天栏 / 动作栏）

已拆开货箱，获得 %s

### message.mozzarella.meituan.order_pending ｜ 游戏内提示（聊天栏 / 动作栏）

已有一笔订单配送中，当前无法再次下单

### message.mozzarella.meituan.order_placed ｜ 游戏内提示（聊天栏 / 动作栏）

下单成功：%s（花费 %s 金币），外卖员配送中

### message.mozzarella.meituan.order_rejected ｜ 游戏内提示（聊天栏 / 动作栏）

外卖员拒绝了你的订单

### message.mozzarella.meituan.order_request ｜ 游戏内提示（聊天栏 / 动作栏）

新订单请求：%s（%s 金币），已弹出接单界面

### message.mozzarella.meituan.order_voided ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废

### message.mozzarella.meituan.order_voided.customer_death ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：顾客死亡

### message.mozzarella.meituan.order_voided.game_end ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：对局结束

### message.mozzarella.meituan.order_voided.meituan_death ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：外卖员死亡

### message.mozzarella.meituan.order_voided.meituan_gone ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：外卖员已离场

### message.mozzarella.meituan.order_voided.stolen ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：货物被窃

### message.mozzarella.meituan.order_voided.timeout ｜ 游戏内提示（聊天栏 / 动作栏）

你的订单已作废：配送超时

### message.mozzarella.meituan.order_waiting ｜ 游戏内提示（聊天栏 / 动作栏）

已下单，等待外卖员接单

### message.mozzarella.meituan.overtime_death ｜ 游戏内提示（聊天栏 / 动作栏）

超时罚金扣光了你的金币

### message.mozzarella.meituan.overtime_penalty ｜ 游戏内提示（聊天栏 / 动作栏）

外卖超时，扣除 %s 金币

### message.mozzarella.meituan.overtime_start ｜ 游戏内提示（聊天栏 / 动作栏）

!!!订单已超时!!!

### message.mozzarella.meituan.picked_up ｜ 游戏内提示（聊天栏 / 动作栏）

已取货：%s

### message.mozzarella.meituan.received ｜ 游戏内提示（聊天栏 / 动作栏）

外卖到了：%s

### message.mozzarella.meituan.received_goods ｜ 游戏内提示（聊天栏 / 动作栏）

%s 给了你一件货物：%s

### message.mozzarella.meituan.refund ｜ 游戏内提示（聊天栏 / 动作栏）

订单作废，退款 %s 金币

### message.mozzarella.meituan.safe_time_blocked ｜ 游戏内提示（聊天栏 / 动作栏）

安全时间内无法使用订单机

### message.mozzarella.meituan.tray_empty ｜ 游戏内提示（聊天栏 / 动作栏）

托盘上没有可取的货物

### message.mozzarella.meituan.unstoppable ｜ 游戏内提示（聊天栏 / 动作栏）

你的职业操守令你不可阻挡

### message.mozzarella.meituan.wrong_customer ｜ 游戏内提示（聊天栏 / 动作栏）

目标不是此货物的顾客

### message.mozzarella.miria.aim_lost ｜ 游戏内提示（聊天栏 / 动作栏）

准心离开目标，施法中断

### message.mozzarella.miria.busy_target ｜ 游戏内提示（聊天栏 / 动作栏）

目标正处于另一场互换

### message.mozzarella.miria.charging ｜ 游戏内提示（聊天栏 / 动作栏）

§6【互换】§r：正在对 %1＄s 施法，剩余 %2＄s 秒

### message.mozzarella.miria.cost_paid ｜ 游戏内提示（聊天栏 / 动作栏）

§6【互换】§r花费 %s 金币

### message.mozzarella.miria.ended ｜ 游戏内提示（聊天栏 / 动作栏）

互换结束，双方已换回

### message.mozzarella.miria.ended_early ｜ 游戏内提示（聊天栏 / 动作栏）

互换提前结束，双方已换回

### message.mozzarella.miria.immune_target ｜ 游戏内提示（聊天栏 / 动作栏）

目标的身份无法互换

### message.mozzarella.miria.interrupted ｜ 游戏内提示（聊天栏 / 动作栏）

施法中断

### message.mozzarella.miria.locked_forever ｜ 游戏内提示（聊天栏 / 动作栏）

身份已永久锁定，双方不再能够换回

### message.mozzarella.miria.no_money ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，无法使用§6【互换】§r（需要 %s 金币）

### message.mozzarella.miria.no_target ｜ 游戏内提示（聊天栏 / 动作栏）

准心前方无可选目标

### message.mozzarella.miria.penalty_limit ｜ 游戏内提示（聊天栏 / 动作栏）

由于佐伯米莉亚存活，在佐伯米莉亚死亡或使用§6【互换·未完成的心愿】§r前，你无法使用杀手直觉且视野受限！

### message.mozzarella.miria.permanent ｜ 游戏内提示（聊天栏 / 动作栏）

对方死亡，已无法换回

### message.mozzarella.miria.released ｜ 游戏内提示（聊天栏 / 动作栏）

松开技能键，施法中断

### message.mozzarella.miria.stuck ｜ 游戏内提示（聊天栏 / 动作栏）

对方离场，已无法换回

### message.mozzarella.miria.swapped_self ｜ 游戏内提示（聊天栏 / 动作栏）

已与 %1＄s 互换，%2＄s 秒后换回

### message.mozzarella.miria.swapped_target ｜ 游戏内提示（聊天栏 / 动作栏）

你被互换，%s 秒后换回，再按技能键可提前结束

### message.mozzarella.miria.target_far ｜ 游戏内提示（聊天栏 / 动作栏）

超出施法范围，施法中断

### message.mozzarella.miria.target_gone ｜ 游戏内提示（聊天栏 / 动作栏）

目标已离开，施法中断

### message.mozzarella.miria.target_moved ｜ 游戏内提示（聊天栏 / 动作栏）

目标移动，施法中断

### message.mozzarella.miria.wish_corpse_gone ｜ 游戏内提示（聊天栏 / 动作栏）

尸体的灵魂已经不在了

### message.mozzarella.miria.wish_done_self ｜ 游戏内提示（聊天栏 / 动作栏）

§6【未完成的心愿】§r已了：你换回了 %s，自己倒在这里

### message.mozzarella.miria.wish_done_target ｜ 游戏内提示（聊天栏 / 动作栏）

%s 用自己的命把你换了回来

### message.mozzarella.miria.wish_not_ready ｜ 游戏内提示（聊天栏 / 动作栏）

§6【未完成的心愿】§r尚不可用

### message.mozzarella.miria.wish_target_gone ｜ 游戏内提示（聊天栏 / 动作栏）

那名玩家已经不在场上

### message.mozzarella.miria.wish_used ｜ 游戏内提示（聊天栏 / 动作栏）

§6【未完成的心愿】§r已使用

### message.mozzarella.natsume.afflicted ｜ 游戏内提示（聊天栏 / 动作栏）

被卷入魔法失控，身体不受控制

### message.mozzarella.natsume.aim_actor_gone ｜ 游戏内提示（聊天栏 / 动作栏）

转向者已不在场

### message.mozzarella.natsume.aim_done ｜ 游戏内提示（聊天栏 / 动作栏）

已让 %1＄s 转向 %2＄s

### message.mozzarella.natsume.aim_first ｜ 游戏内提示（聊天栏 / 动作栏）

已选定转向者：%1＄s，再瞄准目标使用技能

### message.mozzarella.natsume.backlash ｜ 游戏内提示（聊天栏 / 动作栏）

被你操纵的玩家误杀他人，你受到反噬

### message.mozzarella.natsume.blame_taken ｜ 游戏内提示（聊天栏 / 动作栏）

身体不受控制，但这不是你的错

### message.mozzarella.natsume.magic_out_of_control ｜ 游戏内提示（聊天栏 / 动作栏）

>>> 魔法失控 <<<

### message.mozzarella.natsume.no_coin ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足，无法使用§6【洗脑】§r

### message.mozzarella.natsume.no_target ｜ 游戏内提示（聊天栏 / 动作栏）

目标已不在场

### message.mozzarella.natsume.switch_done ｜ 游戏内提示（聊天栏 / 动作栏）

已让 %1＄s 切换至第 %2＄s 格

### message.mozzarella.natsume.use_done ｜ 游戏内提示（聊天栏 / 动作栏）

已让 %1＄s 使用手持物

### message.mozzarella.nikaido_hiro.deja_vu_reset ｜ 游戏内提示（聊天栏 / 动作栏）

……人群的声音。这次，应该还来得及

### message.mozzarella.nikaido_hiro.deja_vu_strong ｜ 游戏内提示（聊天栏 / 动作栏）

……不应该继续向前了

### message.mozzarella.nikaido_hiro.deja_vu_warn ｜ 游戏内提示（聊天栏 / 动作栏）

……在这里落单是不明智的

### message.mozzarella.nikaido_hiro.phone_locked ｜ 游戏内提示（聊天栏 / 动作栏）

手机已上锁，无法查看

### message.mozzarella.oil_can_apples.cooling ｜ 游戏内提示（聊天栏 / 动作栏）

古典鸡尾酒还在冷却，暂时无法激发饱腹感

### message.mozzarella.oil_can_apples.ignite_failed ｜ 游戏内提示（聊天栏 / 动作栏）

喂下的红富士不足，你被自己身上的红富士撑死了

### message.mozzarella.oil_can_apples.stuffed ｜ 游戏内提示（聊天栏 / 动作栏）

你感到自己快被撑死了

### message.mozzarella.pig_bo.converted_no_coin ｜ 游戏内提示（聊天栏 / 动作栏）

转化成功

### message.mozzarella.pig_bo.neutral_kill_reward ｜ 游戏内提示（聊天栏 / 动作栏）

击杀非杀手方中立，获得100金币

### message.mozzarella.pig_bo.restricted ｜ 游戏内提示（聊天栏 / 动作栏）

附近有§b「内个」§r，必须先击杀§b「内个」§r

### message.mozzarella.poll.admin_no_vote ｜ 游戏内提示（聊天栏 / 动作栏）

投票管理员不能参与投票，只能查看与结束投票

### message.mozzarella.poll.already_confirmed ｜ 游戏内提示（聊天栏 / 动作栏）

你已经确认过了，不能再改票

### message.mozzarella.poll.confirmed ｜ 游戏内提示（聊天栏 / 动作栏）

已确认并计入统计（%s 票），不能再改票

### message.mozzarella.poll.ended ｜ 游戏内提示（聊天栏 / 动作栏）

本轮投票已结束

### message.mozzarella.poll.saved ｜ 游戏内提示（聊天栏 / 动作栏）

投票已保存为草稿（%s 票），确认后才计入统计

### message.mozzarella.rc_car.despawn_countdown ｜ 游戏内提示（聊天栏 / 动作栏）

摄影车将在 %s 秒后销毁

### message.mozzarella.rc_car.despawn_notify ｜ 游戏内提示（聊天栏 / 动作栏）

你的摄影车已到期销毁

### message.mozzarella.rc_car.destroyed_notify ｜ 游戏内提示（聊天栏 / 动作栏）

你的摄影车被破坏

### message.mozzarella.rc_car.film_full ｜ 游戏内提示（聊天栏 / 动作栏）

相纸已满（%s）

### message.mozzarella.rc_car.film_loaded ｜ 游戏内提示（聊天栏 / 动作栏）

已装填相纸（%s / %s）

### message.mozzarella.rc_car.max_reached ｜ 游戏内提示（聊天栏 / 动作栏）

同时最多部署 %s 台摄影车

### message.mozzarella.rc_car.no_car ｜ 游戏内提示（聊天栏 / 动作栏）

遥控距离内没有你的摄影车

### message.mozzarella.rc_car.no_film ｜ 游戏内提示（聊天栏 / 动作栏）

没有相纸，手持彩色相纸右键摄影车装填

### message.mozzarella.rc_car.no_retrieve_role ｜ 游戏内提示（聊天栏 / 动作栏）

无法取出照片，仅稀音可从摄影车取出

### message.mozzarella.rc_car.no_ride_role ｜ 游戏内提示（聊天栏 / 动作栏）

仅稀音可骑乘摄影车

### message.mozzarella.rc_car.photo_taken ｜ 游戏内提示（聊天栏 / 动作栏）

咔嚓——

### message.mozzarella.rc_car.redeploy_cooldown ｜ 游戏内提示（聊天栏 / 动作栏）

摄影车再部署冷却中

### message.mozzarella.rc_car.too_far ｜ 游戏内提示（聊天栏 / 动作栏）

摄影车超出遥控距离

### message.mozzarella.sansi.dodged ｜ 游戏内提示（聊天栏 / 动作栏）

对方闪避了此次攻击

### message.mozzarella.sansi.grapple_safe_time ｜ 游戏内提示（聊天栏 / 动作栏）

安全时间内无法使用§b「钩索」§r

### message.mozzarella.sansi.greatsword_safe_time ｜ 游戏内提示（聊天栏 / 动作栏）

安全时间内无法使用§b「大剑」§r

### message.mozzarella.scene.recall_none ｜ 游戏内提示（聊天栏 / 动作栏）

遥控距离内没有可回收的摄影车

### message.mozzarella.soyokokoda.immunity_too_poor ｜ 游戏内提示（聊天栏 / 动作栏）

金币不足 %s，无法使用§6【专注】§r

### message.mozzarella.tono_hanna.enchant_full ｜ 游戏内提示（聊天栏 / 动作栏）

背包已满，附魔失败

### message.mozzarella.tono_hanna.enchant_has_magic ｜ 游戏内提示（聊天栏 / 动作栏）

你已有 1 把§b「魔法扫帚」§r

### message.mozzarella.tono_hanna.enchant_no_broom ｜ 游戏内提示（聊天栏 / 动作栏）

背包里没有§b「扫帚」§r

### message.mozzarella.tono_hanna.enchant_ok ｜ 游戏内提示（聊天栏 / 动作栏）

§b「扫帚」已附魔为「魔法扫帚」§r

### message.mozzarella.tono_hanna.escort_lifted ｜ 游戏内提示（聊天栏 / 动作栏）

你被一起抬了起来

### message.mozzarella.tono_hanna.escort_released ｜ 游戏内提示（聊天栏 / 动作栏）

你被放了下来

### message.mozzarella.tono_hanna.float_off ｜ 游戏内提示（聊天栏 / 动作栏）

§9<飘浮>§r已关闭

### message.mozzarella.tono_hanna.float_on ｜ 游戏内提示（聊天栏 / 动作栏）

§9<飘浮>§r已开启

### message.mozzarella.tono_hanna.no_stamina ｜ 游戏内提示（聊天栏 / 动作栏）

体力不足，无法飘浮

### message.mozzarella.tono_hanna.stamina_out ｜ 游戏内提示（聊天栏 / 动作栏）

体力耗尽，§9<飘浮>§r被迫中断

### message.mozzarella.version.client_missing ｜ 游戏内提示（聊天栏 / 动作栏）

[Mozzarella] 你没有安装 Mozzarella，或版本过旧。服务器版本为 %s。

### message.mozzarella.version.mismatch ｜ 游戏内提示（聊天栏 / 动作栏）

[Mozzarella] 你的版本是 %1＄s，服务器是 %2＄s。版本不一致时新职业可能缺贴图与文本，部分功能不生效且不会报错，请换成与服务器相同的版本。

### message.mozzarella.vote.finished ｜ 游戏内提示（聊天栏 / 动作栏）

角色投票结束：共 %s 人投票，%s 个角色获得权重提升

### message.mozzarella.vote.started ｜ 游戏内提示（聊天栏 / 动作栏）

角色投票开始，请在窗口中投票

### message.mozzarella.vote.submitted ｜ 游戏内提示（聊天栏 / 动作栏）

已提交投票

### message.mozzarella.worm.take_control ｜ 游戏内提示（聊天栏 / 动作栏）

你变成了区

### screen.mozzarella.coco.gaze_empty ｜ 界面文字

现在没有人在看你的照片或直播

### screen.mozzarella.coco.gaze_title ｜ 界面文字

选择要凝视的人

### screen.mozzarella.fanny.choice ｜ 界面文字

麻烦制造者·潜能激发

### screen.mozzarella.fanny.choice_hint ｜ 界面文字

选择要触发的事件，%s 秒后自动选择

### screen.mozzarella.fanny.donate ｜ 界面文字

慷慨解囊

### screen.mozzarella.fanny.donate_nobody ｜ 界面文字

场上没有可转账的目标

### screen.mozzarella.fanny.donate_pending ｜ 界面文字

剩余 %s 次

### screen.mozzarella.fanny.donate_skip ｜ 界面文字

放弃

### screen.mozzarella.fanny.donate_sub ｜ 界面文字

剩余 %1＄s 次｜累计转账 %2＄s / %3＄s

### screen.mozzarella.fanny.donate_title ｜ 界面文字

选择转账对象，每次任务转出 %s 金币

### screen.mozzarella.haiqing.guidance_select ｜ 界面文字

选择 1 名杀手同伙

### screen.mozzarella.hiro_phone.back_hint ｜ 界面文字

点击任意处返回

### screen.mozzarella.hiro_phone.detail_title ｜ 界面文字

个人信息

### screen.mozzarella.hiro_phone.empty ｜ 界面文字

还没有记录

### screen.mozzarella.hiro_phone.hint ｜ 界面文字

点击头像查看具体信息（按房间号排序）

### screen.mozzarella.hiro_phone.modifier_unknown ｜ 界面文字

未知

### screen.mozzarella.hiro_phone.modifiers ｜ 界面文字

修饰符：

### screen.mozzarella.hiro_phone.none ｜ 界面文字

无

### screen.mozzarella.hiro_phone.role ｜ 界面文字

职业：%s

### screen.mozzarella.hiro_phone.role_label ｜ 界面文字

职业：

### screen.mozzarella.hiro_phone.room ｜ 界面文字

房间 %s

### screen.mozzarella.hiro_phone.room_label ｜ 界面文字

房间号：

### screen.mozzarella.hiro_phone.title ｜ 界面文字

玩家信息记录

### screen.mozzarella.meituan.active_empty ｜ 界面文字

手上没有进行中的订单

### screen.mozzarella.meituan.active_header ｜ 界面文字

已接取（%s）

### screen.mozzarella.meituan.customer ｜ 界面文字

顾客：%s

### screen.mozzarella.meituan.goods_unknown ｜ 界面文字

待取货

### screen.mozzarella.meituan.kind ｜ 界面文字

种类：%s

### screen.mozzarella.meituan.order_board ｜ 界面文字

接单机

### screen.mozzarella.meituan.order_request ｜ 界面文字

新订单请求

### screen.mozzarella.meituan.pending_empty ｜ 界面文字

暂无可接的订单

### screen.mozzarella.meituan.pending_header ｜ 界面文字

待接取（%s）

### screen.mozzarella.meituan.pending_line ｜ 界面文字

%1＄s · %2＄s · %3＄s 金币 · 剩余%4＄s 秒

### screen.mozzarella.meituan.price ｜ 界面文字

金额：%s 金币

### screen.mozzarella.natsume.aim_actor ｜ 界面文字

选择转向者

### screen.mozzarella.natsume.aim_target ｜ 界面文字

选择朝向目标

### screen.mozzarella.natsume.switch_player ｜ 界面文字

选择要让其切换物品栏的玩家

### screen.mozzarella.natsume.switch_slot ｜ 界面文字

选择要让其切换到的快捷栏序号，0~8

### screen.mozzarella.natsume.title ｜ 界面文字

洗脑

### screen.mozzarella.natsume.use_item ｜ 界面文字

选择要让其使用物品的玩家

### screen.mozzarella.news.hint ｜ 界面文字

滚轮 / ↑ ↓ / PgUp · PgDn 滚动，Home / End 到顶到底

### screen.mozzarella.news.title ｜ 界面文字

更新公告

### screen.mozzarella.order_machine ｜ 界面文字

订单机

### screen.mozzarella.order_machine.empty ｜ 界面文字

没有可下单的物品

### screen.mozzarella.painting.clear ｜ 界面文字

清空

### screen.mozzarella.painting.done ｜ 界面文字

绘画完毕

### screen.mozzarella.painting.hint ｜ 界面文字

左键拖动上色，右键擦除；把 16×16 的格子半数填满以完成

### screen.mozzarella.painting.progress ｜ 界面文字

已填满 %s / %s

### screen.mozzarella.painting.title ｜ 界面文字

画板

### screen.mozzarella.poll.admin ｜ 界面文字 · 职业投稿投票

投票管理员

### screen.mozzarella.poll.cannot.admin ｜ 界面文字 · 职业投稿投票

投票管理员不参与投票，只能查看结果与结束投票

### screen.mozzarella.poll.cannot.confirmed ｜ 界面文字 · 职业投稿投票

你已经确认过这轮投票了，票数不能再改

### screen.mozzarella.poll.cannot.ended ｜ 界面文字 · 职业投稿投票

本轮投票已经结束，不能再改票

### screen.mozzarella.poll.confirm.message ｜ 界面文字 · 职业投稿投票

确认后立即计入统计，并且不能再改票

### screen.mozzarella.poll.confirm.ok ｜ 界面文字 · 职业投稿投票

确认并计票

### screen.mozzarella.poll.confirm.title ｜ 界面文字 · 职业投稿投票

确认投票？

### screen.mozzarella.poll.detail ｜ 界面文字 · 职业投稿投票

详情

### screen.mozzarella.poll.ended ｜ 界面文字 · 职业投稿投票

投票已结束

### screen.mozzarella.poll.faction.all ｜ 界面文字 · 职业投稿投票

全部

### screen.mozzarella.poll.faction.bound ｜ 界面文字 · 职业投稿投票

绑定职业

### screen.mozzarella.poll.faction.bound.short ｜ 界面文字 · 职业投稿投票

绑定

### screen.mozzarella.poll.faction.innocent ｜ 界面文字 · 职业投稿投票

平民

### screen.mozzarella.poll.faction.innocent.short ｜ 界面文字 · 职业投稿投票

平民

### screen.mozzarella.poll.faction.killer ｜ 界面文字 · 职业投稿投票

杀手

### screen.mozzarella.poll.faction.killer.short ｜ 界面文字 · 职业投稿投票

杀手

### screen.mozzarella.poll.faction.killer_neutral ｜ 界面文字 · 职业投稿投票

杀手方中立

### screen.mozzarella.poll.faction.killer_neutral.short ｜ 界面文字 · 职业投稿投票

杀中

### screen.mozzarella.poll.faction.neutral ｜ 界面文字 · 职业投稿投票

中立

### screen.mozzarella.poll.faction.neutral.short ｜ 界面文字 · 职业投稿投票

中立

### screen.mozzarella.poll.faction.sheriff ｜ 界面文字 · 职业投稿投票

警长

### screen.mozzarella.poll.faction.sheriff.short ｜ 界面文字 · 职业投稿投票

警长

### screen.mozzarella.poll.field.bound ｜ 界面文字 · 职业投稿投票

绑定职业

### screen.mozzarella.poll.field.coins ｜ 界面文字 · 职业投稿投票

初始金币

### screen.mozzarella.poll.field.description ｜ 界面文字 · 职业投稿投票

职业描述

### screen.mozzarella.poll.field.exclusive ｜ 界面文字 · 职业投稿投票

互斥职业

### screen.mozzarella.poll.field.goal ｜ 界面文字 · 职业投稿投票

职业目标

### screen.mozzarella.poll.field.income ｜ 界面文字 · 职业投稿投票

被动收入

### screen.mozzarella.poll.field.maps ｜ 界面文字 · 职业投稿投票

限定地图

### screen.mozzarella.poll.field.max_spawn ｜ 界面文字 · 职业投稿投票

最大刷新数量

### screen.mozzarella.poll.field.min_players ｜ 界面文字 · 职业投稿投票

最小玩家门槛

### screen.mozzarella.poll.field.mood ｜ 界面文字 · 职业投稿投票

心情类型

### screen.mozzarella.poll.field.new_items ｜ 界面文字 · 职业投稿投票

新增物品

### screen.mozzarella.poll.field.pool ｜ 界面文字 · 职业投稿投票

占用阵营池数量

### screen.mozzarella.poll.field.shop ｜ 界面文字 · 职业投稿投票

商店物品

### screen.mozzarella.poll.field.stamina ｜ 界面文字 · 职业投稿投票

体力

### screen.mozzarella.poll.field.start_items ｜ 界面文字 · 职业投稿投票

初始物品

### screen.mozzarella.poll.field.story ｜ 界面文字 · 职业投稿投票

职业故事

### screen.mozzarella.poll.field.transformable ｜ 界面文字 · 职业投稿投票

是否被其他职业变换

### screen.mozzarella.poll.hint ｜ 界面文字 · 职业投稿投票

左键投票／再点取消 · 右键或点§b「详情」§r看投稿全文 · 关窗只存草稿，点§b「提交投票」§r并确认后才计票

### screen.mozzarella.poll.no_match ｜ 界面文字 · 职业投稿投票

没有符合条件的投稿

### screen.mozzarella.poll.no_votes_left ｜ 界面文字 · 职业投稿投票

每人只有 %s 票，需先取消一票再投

### screen.mozzarella.poll.picked ｜ 界面文字 · 职业投稿投票

已投

### screen.mozzarella.poll.result ｜ 界面文字 · 职业投稿投票

结果

### screen.mozzarella.poll.result.empty ｜ 界面文字 · 职业投稿投票

还没有已确认的票。

### screen.mozzarella.poll.result.hidden ｜ 界面文字 · 职业投稿投票

本轮结果暂不可见：先确认自己的票，或等投票管理员结束投票

### screen.mozzarella.poll.result.no_voters ｜ 界面文字 · 职业投稿投票

每个选项是谁投的，只有投票管理员能看到

### screen.mozzarella.poll.result.subtitle ｜ 界面文字 · 职业投稿投票

已确认 %1＄s 人 · 每人 %2＄s 票

### screen.mozzarella.poll.result.title ｜ 界面文字 · 职业投稿投票

投票结果

### screen.mozzarella.poll.search ｜ 界面文字 · 职业投稿投票

搜索…

### screen.mozzarella.poll.sort.name ｜ 界面文字 · 职业投稿投票

按名称排序

### screen.mozzarella.poll.sort.votes ｜ 界面文字 · 职业投稿投票

按票数排序

### screen.mozzarella.poll.submit ｜ 界面文字 · 职业投稿投票

已保存

### screen.mozzarella.poll.submit_dirty ｜ 界面文字 · 职业投稿投票

提交投票

### screen.mozzarella.poll.submitted ｜ 界面文字 · 职业投稿投票

已确认

### screen.mozzarella.poll.subtitle ｜ 界面文字 · 职业投稿投票

共 %1＄s 份投稿 · %2＄s 人已投票

### screen.mozzarella.poll.subtitle_hidden ｜ 界面文字 · 职业投稿投票

共 %s 份投稿 · 投票期间不公开票数

### screen.mozzarella.poll.tag.admin ｜ 界面文字 · 职业投稿投票

投票管理员

### screen.mozzarella.poll.tag.confirmed ｜ 界面文字 · 职业投稿投票

已确认

### screen.mozzarella.poll.tag.ended ｜ 界面文字 · 职业投稿投票

投票已结束

### screen.mozzarella.poll.title ｜ 界面文字 · 职业投稿投票

职业投票

### screen.mozzarella.poll.unit ｜ 界面文字 · 职业投稿投票

票

### screen.mozzarella.poll.unvote ｜ 界面文字 · 职业投稿投票

取消这一票

### screen.mozzarella.poll.vote ｜ 界面文字 · 职业投稿投票

投这一票

### screen.mozzarella.poll.votes_left ｜ 界面文字 · 职业投稿投票

剩余 %s 票

### screen.mozzarella.vote.category.civilian ｜ 界面文字

§e【平民】§r已选：%s/%s

### screen.mozzarella.vote.category.killer ｜ 界面文字

§e【狼】§r已选：%s/%s

### screen.mozzarella.vote.category.neutral ｜ 界面文字

§e【中立】§r已选：%s/%s

### screen.mozzarella.vote.category.police ｜ 界面文字

§e【警】§r已选：%s/%s

### screen.mozzarella.vote.confirm ｜ 界面文字

确认投票

### screen.mozzarella.vote.hint ｜ 界面文字

每栏上限：狼×1　警×1　中立×1　平民×3，可不选满

### screen.mozzarella.vote.title ｜ 界面文字

角色投票

### screen.roleintroduce.category.mozzarella ｜ 界面标题 · 职业介绍

花菜

### death_reason.mozzarella.afterimage_fade ｜ 死因（死亡提示）

随雾影一同消散

### death_reason.mozzarella.boredom ｜ 死因（死亡提示）

因无聊而深深睡去

### death_reason.mozzarella.destiny_echo ｜ 死因（死亡提示）

被宿命回响连锁索命

### death_reason.mozzarella.destiny_trauma ｜ 死因（死亡提示）

命运创伤剜刻于心

### death_reason.mozzarella.earth_whip ｜ 死因（死亡提示）

使用大地之鞭击杀

### death_reason.mozzarella.failed_satiety ｜ 死因（死亡提示）

撑死

### death_reason.mozzarella.fear ｜ 死因（死亡提示）

受困于无尽嗤笑之中

### death_reason.mozzarella.general_attack ｜ 死因（死亡提示）

大剑斩杀

### death_reason.mozzarella.natsume_backlash ｜ 死因（死亡提示）

被洗脑魔法反噬

### death_reason.mozzarella.overtime ｜ 死因（死亡提示）

超时罚金耗尽

### death_reason.mozzarella.rien_grenade ｜ 死因（死亡提示）

使用神谕终端·双蛇杖·手榴弹击杀

### death_reason.mozzarella.rien_knife ｜ 死因（死亡提示）

使用神谕终端·双蛇杖·刀击杀

### death_reason.mozzarella.rien_revolver ｜ 死因（死亡提示）

使用神谕终端·双蛇杖·左轮手枪击杀

### death_reason.mozzarella.rien_scythe ｜ 死因（死亡提示）

使用神谕终端·双蛇杖·镰刀击杀

### death_reason.mozzarella.rien_shotgun ｜ 死因（死亡提示）

使用神谕终端·双蛇杖·霰弹枪击杀

### death_reason.mozzarella.rien_spoon ｜ 死因（死亡提示）

遵循勺子指令自杀

### death_reason.mozzarella.shadow_mark ｜ 死因（死亡提示）

被暗影吞噬

### death_reason.mozzarella.stuffed ｜ 死因（死亡提示）

撑死

### death_reason.mozzarella.unfinished_wish ｜ 死因（死亡提示）

以命换命，了却未竟的心愿

### death_reason.mozzarella.witch_claw ｜ 死因（死亡提示）

被魔女的利爪撕碎

### death_reason.mozzarella.witch_timeout ｜ 死因（死亡提示）

魔女化时限耗尽时化为泡影

### subtitles.mozzarella.earth_whip_crack ｜ 音效字幕

大地之鞭抽响

### subtitles.mozzarella.earth_whip_windup ｜ 音效字幕

大地之鞭绷紧

### subtitles.mozzarella.faker_deception_hit ｜ 音效字幕

伪造玩家惨叫

### subtitles.mozzarella.faker_deception_use ｜ 音效字幕

欺诈得逞

### subtitles.mozzarella.faker_deception_vanish ｜ 音效字幕

伪造玩家消失

### subtitles.mozzarella.faker_sneer ｜ 音效字幕

一声嗤笑

### subtitles.mozzarella.fog_shadow_egg ｜ 音效字幕

？？？

### subtitles.mozzarella.judas_charge_end ｜ 音效字幕

暗影散去

### subtitles.mozzarella.judas_charge_start ｜ 音效字幕

暗仪刺刀蓄力

### subtitles.mozzarella.judas_mark ｜ 音效字幕

暗影缠身

### subtitles.mozzarella.natsume_magic ｜ 音效字幕

魔法失控的喧闹派对

### subtitles.mozzarella.rien_charge_loop ｜ 音效字幕

镰刀持续旋转

### subtitles.mozzarella.rien_saikai ｜ 音效字幕

SAIKAI — Furioso

### subtitles.mozzarella.rien_slash ｜ 音效字幕

镰刀斩裂空间

### subtitles.mozzarella.rien_windup ｜ 音效字幕

镰刀旋转蓄势

### directive.mozzarella.rien.furioso ｜ 指令文本（里恩）

重现那颗激愤之心

### directive.mozzarella.rien.grenade ｜ 指令文本（里恩）

致：应当用手榴弹将 %s 化为血雾纷飞时

### directive.mozzarella.rien.knife ｜ 指令文本（里恩）

致：应当用小刀将 %s 削成三百三十片时

### directive.mozzarella.rien.none ｜ 指令文本（里恩）

等待下一道指令……

### directive.mozzarella.rien.revolver ｜ 指令文本（里恩）

致：应当用左轮在 %s 脑门上开一个五英寸的洞时

### directive.mozzarella.rien.scythe ｜ 指令文本（里恩）

应该用镰刀像某人一样，将 %s 沿着空间斩裂时

### directive.mozzarella.rien.shotgun ｜ 指令文本（里恩）

致：应当用霰弹在 %s 心脏上绽放时

### directive.mozzarella.rien.spoon ｜ 指令文本（里恩）

应当用勺子挖开 %s 的头颅

### preview.mozzarella.rien.inventory_full ｜ 预览文字

请先在背包中留出一个空位

### preview.mozzarella.rien.lobby_only ｜ 预览文字

仅可在未开局且自身存活、非旁观模式时开启镰刀预览

### preview.mozzarella.rien.off ｜ 预览文字

镰刀局外预览已关闭，测试镰刀已收回

### preview.mozzarella.rien.on ｜ 预览文字

镰刀局外预览已开启。取出背包中的测试镰刀，按 F5 切换视角；右键蓄力至少 %s 秒，松手挥砍冲刺。不会击杀玩家。关闭：/rienScytheTest off

### preview.mozzarella.rien.put_away_staff ｜ 预览文字

请先把背包中的神谕终端·双蛇杖及其形态放入箱子，再开启镰刀预览

### preview.mozzarella.rien.role_required ｜ 预览文字

请先改为代行者：/changeRole @s mozzarella:rien

### faction.mozzarella.meituan.innocent ｜ 阵营名

乘客阵营

### faction.mozzarella.meituan.killer ｜ 阵营名

§c§l杀手阵营§r

### faction.mozzarella.meituan.neutral ｜ 阵营名

§e§l独立中立阵营§r

### faction.mozzarella.meituan.neutral_killer ｜ 阵营名

杀手方中立阵营

### faction.mozzarella.meituan.unknown ｜ 阵营名

未知阵营

### faction.mozzarella.meituan.vigilante ｜ 阵营名

义警阵营

### entity.mozzarella.bug_worm ｜ 实体名

Bug蛆

### entity.mozzarella.faker_dummy ｜ 实体名

伪造玩家

### entity.mozzarella.grapple_hook ｜ 实体名

钩索

### entity.mozzarella.livestream ｜ 实体名

直播设备

### entity.mozzarella.rainbow_worm ｜ 实体名

彩虹蛆

### entity.mozzarella.rc_car ｜ 实体名

摄影车

### block.mozzarella.elevator ｜ 方块名

电梯间

### block.mozzarella.elevator.desc ｜ 方块名

站上去跳跃或潜行，即可在同一个电梯组内上下传送。
用电梯绑定工具把多个电梯间按高度绑成一组。

### block.mozzarella.forbidden_panel ｜ 方块名

禁止镶板

### block.mozzarella.forbidden_panel.desc ｜ 方块名

触碰到该镶板的玩家会被送往最近的合法位置。

### effect.mozzarella.heart_racing ｜ 状态效果名

心跳加快

### effect.mozzarella.soyokokoda_penalty ｜ 状态效果名

持枪惩罚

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

### game.win.star.fog_shadow ｜ 结算文字

恐慌刻进了每一双眼睛，雾影就此散去

### game.win.star.fog_shadow_v2 ｜ 结算文字

恐慌蔓延开来，再无安全之处

### toast.mozzarella.version.desc ｜ 弹窗提示

你的版本 %1＄s / 服务器版本 %2＄s

### toast.mozzarella.version.title ｜ 弹窗提示

Mozzarella 的版本不一致！

### tooltip.mozzarella.forbidden_panel ｜ 通用 tooltip

触碰到该镶板的玩家会被送往最近的合法位置

### itemGroup.mozzarella.main ｜ 创造模式物品栏分类名

Mozzarella

### resourcepack.mozzarella.overrides ｜ 资源包名

Mozzarella 宿主文本覆盖

### task.mozzarella.painting ｜ 任务文本

画板作画

### criterion.mozzarella.xiaonao_penalty ｜ 成就条件文本

小脑惩罚次数

### replay.mozzarella.pig_bo.converted ｜ 对局回放文本

%1＄s 使用大地之鞭将 %2＄s 转化为“那个”

### shop.mozzarella.fog2.swap ｜ 商店文本

替形
