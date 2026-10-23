# zh_cn.json 编辑稿（最简纯文本）

> 本文件是 `src/main/resources/assets/mozzarella/lang/zh_cn.json` 的可编辑副本。
> **一行 `### 键名` 后面跟着的文字，就是这个键的值**——真实换行＝游戏里的换行，可以多行、可以有空行。
> 键名行本身**不要改、不要删、不要改顺序**；只改它下面的文字。

## 怎么写

1. **直接写纯文本，不用管任何代码**：颜色、按键、格式这些由我按你的说明转换。
2. **需要我转换时，在值的第一行写一句要求**（随手写就行）。例如：
   - `（职业介绍，第一行用阵营色大字）`
   - `（按键都写成 {key:技能键} 那种）`
   - `（淡灰、不要斜体）`
   从第二行开始就是正式文本；不需要转换的值直接写正文即可。
3. **不要动这几样**（它们是代码认的，数量与顺序都要保持）：
   - `${字段名}`、`${key:名字}`、`${snip:名字}`：配置值 / 按键名 / 段落占位符。
   - `%s`、`%1$s`、`%2$s`：运行时填的参数（数量、玩家名等）；带序号的可以调换顺序。
   - `§` 开头的格式码：留着、删掉、改写都行，我会按上下文补齐。

## 颜色码速查（想指定颜色时用）

`§0`黑 `§1`深蓝 `§2`深绿 `§3`深青 `§4`深红 `§5`深紫 `§6`金 `§7`灰 `§8`深灰 `§9`蓝 `§a`绿 `§b`青 `§c`红 `§d`粉 `§e`黄 `§f`白
样式码：`§l`粗体 `§o`斜体 `§n`下划线 `§m`删除线 `§k`乱码 `§r`复位（一段样式收尾要写）

## 别的

- 书写规范（第三人称陈述、句末「。」、`~` 表区间、技能名「」、物品名 `< >`、配置项 tooltip 三段式等）
  见 `docs/文本风格规范.md`；我按你写的文本做格式转换，不会改你的措辞。
- **想新增键**不在这里做：新键会出现在旁边那份 `zh_cn-新键稿.md`，你只填那份即可，本文件不受影响。

### announcement.star.role.pig_bo

超级无敌牛福波奇大帝

### announcement.star.goals.pig_bo

建立超级无敌牛福波奇大帝国

### info.screen.roleid.pig_bo

§c§l杀手阵营§r

§b「大地之鞭」§r§2（冷却：${pigBoWhipCooldownSeconds} 秒 | 转化耐久：${pigBoWhipDurability} 次）§r
 · 按 [${key:use}] 蓄力后释放，射程 ${pigBoWhipRightRange} 格。
 · 命中杀手或任意中立：直接击杀；若目标是独立中立阵营，额外获得 100 金币。
 · 命中平民或警长：将其转化为§b「内个」§r并消耗 1 点耐久，同时获得 100 金币。可被护盾抵挡。
 · 左键射程 ${pigBoWhipLeftRange} 格，只能击杀§b「内个」§r，不击退其他玩家、不消耗耐久，也不受冷却限制。
 · 耐久用尽后，§b「大地之鞭」§r不会立刻破损：失去转化能力，依然能够击杀；再次 [${key:use}] 才会导致破损。
 · 其他职业同样可以蓄力，会无视阵营将其转化为§b「内个」§r，但不会获得金币。

§b「辘轳首·伸长」§r§2（冷却：${pigBoNeckCooldownSeconds} 秒）§r
 · 按住 [${key:ability}]，头沿视线方向持续伸出，最长 ${pigBoNeckMaxLength} 格，可以穿墙；视角跟随头的最前端。
 · 松开即收回，松开后不能再次伸出；头完全收回后进入冷却。
 · 伸长期间无法移动。
 · 伸出的头被枪械或刀命中，等同于本体被命中。

§b「内个」§r
 · 转化持续整局；击杀§b「那个」§r不获得金币。
 · 存活的§b「内个」§r周围 ${pigBoRestrictedKillRange} 格内，平民与警长只能击杀§b「内个」§r；自身为§b「内个」§r时同样生效。
 · 由超级无敌牛福波奇大帝或其他杀手阵营转化的§b「内个」§r被击杀时不触发小脑惩罚；由非杀手阵营持鞭转化的§b「内个」§r仍触发小脑惩罚。
 · 外观通常为 Noor 皮肤，偶尔出现彩蛋；由非杀手阵营转化的§b「内个」§r固定为 Zuri 皮肤。
 · §b「内个」§r被非§b「大地之鞭」§r击杀时，返还击杀者武器冷却的 ${pigBoConvertedKillCooldownReturnPct}% 。

§e【内个直觉】§r
 · §b「内个」§r的轮廓显示为棕色。

——
职业设计：流铭

——
§7相关配置：

科比皮肤彩蛋抽取概率（1/N） ：${pigBoKobeSkinOneIn}§r

### info.screen.roleid.pig_bo.simple

§c§l杀手阵营§r
§b「大地之鞭」§r§2（右却：${pigBoWhipCooldownSeconds} 秒 | 转化耐久：${pigBoWhipDurability} 次）§r
 · 按 [右键] 蓄力后释放，射程 ${pigBoWhipRightRange} 格；[左键] 射程 ${pigBoWhipLeftRange} 格。
 · 命中杀手或任意中立：直接击杀；独立中立额外获得 100 金币。
 · 命中平民或警长：将其转化为§b「内个」§r，并获得 100 金币，可被护盾抵挡。
 · 按 [左键] 击杀§b「内个」§r，不消耗耐久。
 · 耐久用尽后不会立刻破损：失去转化，击杀照旧；再按 [右键] 才会损坏。
 · 其他职业能够无视阵营转化§b「内个」§r，不会获得金币。
§b「内个」§r
 · §b「内个」§r周围 ${pigBoRestrictedKillRange} 格内，平民与警长只能击杀§b「内个」§r。
 · 击杀§b「内个」§r不给金币。
 · 由杀手阵营转化则不触发小脑；由好人阵营持鞭转化仍触发小脑。
 · §b「内个」§r在直觉中轮廓显示为棕色。

### item.mozzarella.earth_whip

大地之鞭

### item.mozzarella.earth_whip.desc.right

右键蓄力将目标转化为§b「内个」§r。

### item.mozzarella.earth_whip.desc.left

左键击杀§b「内个」§r。

### message.mozzarella.pig_bo.restricted

附近有§b「内个」§r，必须先击杀§b「内个」§r

### message.mozzarella.pig_bo.converted_no_coin

转化成功

### message.mozzarella.pig_bo.neutral_kill_reward

击杀非杀手方中立，获得100金币

### text.autoconfig.mozzarella.category.pig_bo

超级无敌牛福波奇大帝

### text.autoconfig.mozzarella.option.pigBoWhipCooldownSeconds

大地之鞭右键冷却（秒）

### text.autoconfig.mozzarella.option.pigBoWhipCooldownSeconds.@Tooltip

右键蓄力命中后的冷却。0表示没有冷却；默认30秒。左键不受此冷却影响。

### text.autoconfig.mozzarella.option.pigBoWhipLeftRange

大地之鞭左键攻击距离（格）

### text.autoconfig.mozzarella.option.pigBoWhipLeftRange.@Tooltip

左键击杀「那个」的最大距离。默认6格。

### text.autoconfig.mozzarella.option.pigBoWhipRightRange

大地之鞭右键命中距离（格）

### text.autoconfig.mozzarella.option.pigBoWhipRightRange.@Tooltip

右键蓄力后的选目标和服务端命中距离。默认6格。

### text.autoconfig.mozzarella.option.pigBoWhipDurability

大地之鞭耐久（转化次数）

### text.autoconfig.mozzarella.option.pigBoWhipDurability.@Tooltip

右键成功转化消耗1点，左键和右键击杀/破盾不消耗；0表示无限使用。默认3次。
耐久用尽后不会立刻破损：只是失去右键蓄力（左键处决照旧），需要再用一次右键才会把鞭子用坏。

### text.autoconfig.mozzarella.option.pigBoRestrictedKillRange

‘那个’限制击杀距离

### text.autoconfig.mozzarella.option.pigBoRestrictedKillRange.@Tooltip

平民与警长周围此距离内有存活的被转化玩家时，只能击杀被转化者。穿墙，按三维距离计算；0表示只有自身被转化时生效。默认15格。

### text.autoconfig.mozzarella.option.pigBoKobeSkinOneIn

科比皮肤彩蛋概率（1/N）

### text.autoconfig.mozzarella.option.pigBoKobeSkinOneIn.@Tooltip

每次首次转化时独立抽取。0表示关闭，1表示必定出现，24表示约1/24概率。测试时可暂设为1。

### text.autoconfig.mozzarella.option.pigBoConvertedDeathRewards

‘那个’死亡仍计赏金

### text.autoconfig.mozzarella.option.pigBoConvertedDeathRewards.@Tooltip

被转化的玩家（那个）死亡时，是否照普通玩家计入各类与「死亡 / 击杀」挂钩的金币奖励。
关（默认）：命运少女【宿命回响】的标记连锁、堕化犹大的盟友击杀奖励都会跳过他们。
开：照常计入，这些奖励照发。

### text.autoconfig.mozzarella.option.pigBoConvertedKillCooldownReturnPct

‘那个’：非鞭击杀返还冷却

### text.autoconfig.mozzarella.option.pigBoConvertedKillCooldownReturnPct.@Tooltip

用大地之鞭以外的武器击杀「那个」后，按该武器剩余冷却的百分比返还。
用大地之鞭自己处决「那个」不返还：鞭子的冷却照常吃。
0 = 不返还（默认），100 = 直接清掉冷却。
口径与三四【第六感】一致：延迟一 tick 再返，因为武器冷却是击杀之后才挂上的。
只影响击杀「那个」，击杀其他目标不返还。
范围：0~100。

### announcement.star.role.fanny

古怪神探

### announcement.star.goals.fanny

搜查，分析，解明！

### info.screen.roleid.fanny

§a§l平民阵营§r

§e【慷慨解囊】§r
 · 打开背包，在玩家列表中点击选定 1 位收款人，再次点击取消选定。
 · 此后每完成 1 个任务，自动向该玩家匿名转账 ${fannyDonatePerTask} 金币；金币不足则跳过，收款人不变。
 · 累计转账 ${fannyAwakenThreshold} 金币后，§6【麻烦制造者】§r潜能激发。

§6主动技能【麻烦制造者】§r§2（冷却：${fannyMischiefCooldownSeconds} 秒）§r
 · 从技能事件池中随机抽取 1 个触发。
 · 潜能激发后抽取 2 个事件，选择其一触发；${fannyChoiceTimeoutSeconds} 秒内未选择则自动选择。

技能事件池
 · §e【震耳欲聋】§r：所有玩家说话传播范围提升，无视变声效果，同时击退正前方 4 格内的玩家。
 · §e【耀眼夺目】§r：所有玩家看向 10 格内距离自身最近的其他玩家。
 · §e【隐匿调查】§r：所有玩家隐身 ${fannyGhostDurationSeconds} 秒。
 · §e【疾走】§r：所有玩家获得 ${fannyAthleteDurationSeconds} 秒的速度 V 。
 · §e【天降神兵】§r：减少游戏时间 45 秒。
 · §e【气功】§r：所有玩家获得 1 秒的飘浮 I 。
 · §e【幻世「The World」】§r：时间停止 5 秒。
 · §e【服务器BUG】§r：所有玩家无法使用技能、打开背包，持续 ${fannySilenceDurationSeconds} 秒。
 · §e【雷区】§r：所有玩家在原地放置地雷陷阱，5 秒后激活，持续 ${fannySnareActiveSeconds} 秒；踩到已激活地雷陷阱的玩家将被禁锢 3 秒。
 · §e【全员内卷】§r：所有玩家开始做题，做错题目将死亡，或消耗 100 金币抵消死亡。
 · §e【噤声】§r：所有玩家语音以外的音量降低至 5% 。
 · §e【天崩地裂】§r：所有玩家遭受雷劈，随后着火 5 秒。
 · §e【天降之物】§r：所有玩家获得 ${fannyHeavenlyGiftMoney} 金币和 1 个汉堡。

——
职业设计：流铭

——
§7相关配置：

【慷慨解囊】转账非匿名：${fannyDonateRevealSender}

【震耳欲聋】全局生效：${fannyGlobalNoisemaker}
【耀眼夺目】全局生效：${fannyGlobalStar}
【隐匿调查】全局生效：${fannyGlobalGhost}
【疾走】全局生效：${fannyGlobalAthlete}
【气功】全局生效：${fannyGlobalHoanMeirin}
【雷区】全局生效：${fannyGlobalTrapper}
【天崩地裂】全局生效：${fannyGlobalLightning}

【震耳欲聋】权重：${fannyWeightNoisemaker}
【耀眼夺目】权重：${fannyWeightStar}
【隐匿调查】权重：${fannyWeightGhost}
【疾走】权重：${fannyWeightAthlete}
【天降神兵】权重：${fannyWeightClockmaker}
【气功】权重：${fannyWeightHoanMeirin}
【幻世「The World」】权重：${fannyWeightMaidSakuya}
【服务器BUG】权重：${fannyWeightSpellbreaker}
【雷区】权重：${fannyWeightTrapper}
【全员内卷】权重：${fannyWeightExampler}
【噤声】权重：${fannyWeightWindYaose}
【天崩地裂】权重：${fannyWeightLightning}
【天降之物】权重：${fannyWeightHeavenlyGift}§r

### info.screen.roleid.fanny.simple

§a§l平民阵营§r
§e【慷慨解囊】§r
 · 在背包中点选收款人，再次点击取消；每完成 1 个任务自动匿名转账 ${fannyDonatePerTask} 金币。
 · 累计转账 ${fannyAwakenThreshold} 金币后，§6【麻烦制造者】§r潜能激发。
§6主动技能【麻烦制造者】§r§2（冷却：${fannyMischiefCooldownSeconds} 秒）§r
 · 随机触发技能池中的 1 项，以所有玩家为目标生效。
 · 潜能激发后抽取 2 个事件、选择其一触发；10 秒内未选择则自动选择。
技能池：震耳欲聋、耀眼夺目、隐匿调查、疾走、天降神兵、气功、幻世「The World」、服务器BUG、雷区、全员内卷、噤声、天崩地裂、天降之物。

### skill.mozzarella.fanny.mischief_maker

麻烦制造者

### message.mozzarella.fanny.rolled

§6【麻烦制造者】§r发动：%s

### message.mozzarella.fanny.donate_sent

已转给 %1$s：%2$s 金币（累计 %3$s / %4$s）

### message.mozzarella.fanny.donate_picked

已选定转账对象：%1$s，每次任务转出 %2$s 金币

### message.mozzarella.fanny.donate_cleared

已取消转账对象

### message.mozzarella.fanny.donate_no_target

未选定转账对象，打开背包选定一位

### widget.mozzarella.fanny.select

转给 %1$s（每次任务 %2$s 金币）

### widget.mozzarella.fanny.deselect

不再转给 %s

### hud.mozzarella.fanny.donate_none

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.fanny.donate_to

转账对象：%1$s（每任务 %2$s 金币）

### hud.mozzarella.fanny.donate_progress

觉醒进度：%1$s / %2$s

### hud.mozzarella.fanny.donate_awakened

麻烦制造者 · 觉醒

### message.mozzarella.fanny.donate_got

收到匿名转账 %s 金币

### message.mozzarella.fanny.donate_got_named

%1$s 向你转账 %2$s 金币

### message.mozzarella.fanny.donate_poor

金币不足，至少需要 %s 金币

### message.mozzarella.fanny.donate_target_gone

转账目标已不在场

### message.mozzarella.fanny.awakened

§6【麻烦制造者】§r潜能激发。

### screen.mozzarella.fanny.donate

慷慨解囊

### screen.mozzarella.fanny.donate_title

选择转账对象，每次任务转出 %s 金币

### screen.mozzarella.fanny.donate_sub

剩余 %1$s 次｜累计转账 %2$s / %3$s

### screen.mozzarella.fanny.donate_pending

剩余 %s 次

### screen.mozzarella.fanny.donate_skip

放弃

### screen.mozzarella.fanny.donate_nobody

场上没有可转账的目标

### screen.mozzarella.fanny.choice

麻烦制造者·潜能激发

### screen.mozzarella.fanny.choice_hint

选择要触发的事件，%s 秒后自动选择

### message.mozzarella.fanny.noise_heard

噪音震耳欲聋，你开始大喊，用狮吼功震飞前方玩家

### message.mozzarella.fanny.star_attracted

大家都耀眼夺目，目光被附近玩家吸引

### message.mozzarella.fanny.athlete_sprint

很急，你现在跑得飞快！

### message.mozzarella.fanny.clock_min

游戏时间所剩无几，无法削减

### message.mozzarella.fanny.clock_done

天降神兵！游戏时间已减少

### message.mozzarella.fanny.timestop_title

符卡：幻世「The World」

### message.mozzarella.fanny.silenced

服务器出现BUG！技能与背包暂无法使用

### message.mozzarella.fanny.snared

踩到地雷

### message.mozzarella.fanny.snare_hit

地雷触发，困住正前方玩家

### message.mozzarella.fanny.snare_hit_global

地雷触发，困住 %s 位玩家

### message.mozzarella.fanny.snare_miss

地雷未困住任何玩家

### message.mozzarella.fanny.snare_zone

迷失方向，进入雷区

### message.mozzarella.fanny.wind_used

噤声时间，附近变得安静

### skill.mozzarella.fanny.pool.noisemaker

震耳欲聋

### skill.mozzarella.fanny.pool.star

耀眼夺目

### skill.mozzarella.fanny.pool.ghost

隐匿调查

### skill.mozzarella.fanny.pool.hoan_meirin

气功

### skill.mozzarella.fanny.pool.athlete

疾走

### skill.mozzarella.fanny.pool.clockmaker

天降神兵

### skill.mozzarella.fanny.pool.maid_sakuya

幻世「The World」

### skill.mozzarella.fanny.pool.spellbreaker

服务器BUG

### skill.mozzarella.fanny.pool.trapper

雷区

### skill.mozzarella.fanny.pool.wind_yaose

噤声

### skill.mozzarella.fanny.pool.exampler

全员内卷

### skill.mozzarella.fanny.pool.lightning

天崩地裂

### skill.mozzarella.fanny.pool.heavenly_gift

天降之物

### message.mozzarella.fanny.gift

天降之物！获得 %s 金币和 1 个汉堡

### message.mozzarella.fanny.lightning_struck

今天没看天气预报就出门，遭雷劈了

### message.mozzarella.fanny.ghost_triggered

隐匿调查开始！

### message.mozzarella.fanny.levitation_triggered

你突然深谙气功之道，左脚踩右脚上天

### message.mozzarella.fanny.problem_triggered

此刻，内卷之时！

### announcement.star.role.haiqing

命运少女

### announcement.star.goals.haiqing

追寻命运的指引

### info.screen.roleid.haiqing

§c§l杀手阵营§r

§6主动技能【宿命回响】§r
 · 标记面前玩家，被标记者在 ${haiqingMarkRevealSeconds} 秒后会得知自己被标记。
 · 某被标记者死亡时，其余被标记者一并死亡，且每位死亡的被标记者都会给予命运少女 ${haiqingChainKillCoin} 金币。
 · 被标记者在杀手直觉中显示淡蓝色高亮。
 · 仅能使用 1 次，交换身份后使用次数增加 1 次。
 · 同一对局内的所有命运少女共享使用次数。
 · 当杀手阵营仅剩 1 名命运少女时，此技能变为§6【宿命终结】§r。

§b「命运的指引」§r
 · §e【你有我有】§r累计转账 ${haiqingGuidanceFromTransfers} 次、或§6【宿命回响】§r者死亡时获得。
 · 手持并 [${key:use}] 选择 1 名杀手或杀手方中立阵营的玩家，向其发出互换邀请。
 · 对方收到§b「命运的指引？」§r，手持并 [${key:use}] 接受后：双方互换身份、物品与金币，命运少女获得 ${haiqingGuidanceSwapReward} 金币，且§6【宿命回响】§r使用次数增加 1 次。
 · §b「命运的指引」§r与§b「命运的指引？」§r手持时其他玩家看不见。
 · 至多同时拥有 1 张§b「命运的指引」§r。

§e【你有我有】§r
 · 开局获得 ${haiqingStartCoins} 金币；完成任务按杀手规则获得 5 金币。
 · 打开背包，选择 1 名玩家作为转账对象，转账对象只能是杀手或杀手方中立阵营玩家；此后每完成 1 次任务，向目标转账。
 · 成功转账后自身本次任务净收入 ${haiqingTransferNetIncome} 金币，队友实际收到 ${haiqingTransferCoins} 金币。
 · 金币不足以转账时跳过，转账对象保留。
 · 转账对象死亡或离线后清空转账对象。

§e【命运流转】§r
 · 场上有具备击杀能力的队友时，命运少女的刀变蓝，进入§d<创伤模式>§r：不击杀、静音，命中施加§d<命运创伤>§r。
 · 场上无具备击杀能力的队友时，命运少女的刀变红，进入§d<击杀模式>§r：无静音，正常命中击杀。
§d<命运创伤>§r
 · 携带§d<命运创伤>§r的玩家在杀手直觉中深蓝色高亮。
 · 被施加§d<命运创伤>§r ${haiqingTraumaNotifySeconds} 秒后，玩家会收到提示。
§6主动技能【创伤激发】§r§2（花费：${haiqingTraumaExcitePrice} 金币 | 冷却： ${haiqingTraumaExciteCooldownSeconds} 秒）§r
 · 立即激发场上全部创伤：物品冷却 ${haiqingTraumaExciteItemCooldownSeconds} 秒、无法发言、理智锁至 ${haiqingTraumaExciteSanityPercent}% ，持续 ${haiqingTraumaExciteSeconds} 秒。
 · 场上不存在命运少女以外的杀手时，无需购买，立刻激发：物品冷却 ${haiqingTraumaAutoItemCooldownSeconds} 秒、无法发言、理智永久锁定为 ${haiqingTraumaSanityPercent}% 。
 · 场上不存在命运少女时，创伤解除、理智随之恢复。

§e【幸运点】§r
 · 对局中出现与数字 6 相关的节点时，每节点各触发一次，命运少女获得 ${haiqingLuckyCoinMin} ~ ${haiqingLuckyCoinMax} 金币，取值为 5 的倍数。
 · 节点：游戏时间剩余 6 分钟、游戏时间经过 6 分钟、死亡玩家达到 6 人、存活玩家仅剩 6 人、§d<命运创伤>§r者达到 6 人。

§6主动技能【宿命终结】§r§2（冷却：${haiqingFrenzyCooldownSeconds} 秒）§r
 · 开启 1 次没有护盾的疯魔模式，持续 ${haiqingFrenzyDurationSeconds} 秒。
 · 同一对局内的所有命运少女共享冷却时间。

——
职业设计：三四丶

——
§7相关配置：

【命运交错】互换金币：${haiqingSwapBalance}
【命运流转】创伤累计处死：${haiqingTraumaExecuteEnabled}
【命运创伤】高亮颜色：${haiqingTraumaColor}§r

### info.screen.roleid.haiqing.simple

§c§l杀手阵营§r
§6主动技能【宿命回响】§r
 · 标记面前玩家，仅可使用 1 次，交换身份后使用次数增加 1 次。
 · 被标记者连锁死亡，每名给予 ${haiqingChainKillCoin} 金币。
§6主动技能【宿命终结】§r§2（冷却：${haiqingFrenzyCooldownSeconds} 秒）§r
 · 杀手阵营仅剩 1 名命运少女时，开启无护盾疯魔模式，持续 30 秒。
§e【命运流转】§r
 · 有具备击杀能力的队友时，刀进入§d<创伤模式>§r：不击杀、静音，命中施加§d<命运创伤>§r。
 · 无此类队友时，刀变红，正常击杀。
§d<命运创伤>§r
 · 命中即施加，并使目标在杀手直觉中深蓝色高亮；此时不静音、物品也不进入冷却。
 · 携带 15 秒后会收到提示。
§6主动技能【创伤激发】§r§2（花费：${haiqingTraumaExcitePrice} 金币 | 冷却：${haiqingTraumaExciteCooldownSeconds} 秒）§r
 · 立即激发场上全部创伤：物品冷却 ${haiqingTraumaExciteItemCooldownSeconds} 秒、无法发言、理智锁至 ${haiqingTraumaExciteSanityPercent}% ，持续 ${haiqingTraumaExciteSeconds} 秒。
 · 场上不存在命运少女以外的杀手时自动激发：物品冷却 ${haiqingTraumaAutoItemCooldownSeconds} 秒、无法发言、理智永久锁定为 ${haiqingTraumaSanityPercent}% 。
§e【你有我有】§r
 · 每完成 1 个任务，所选杀手阵营玩家收到 ${haiqingTransferCoins} 金币；自身本次任务净收入 ${haiqingTransferNetIncome} 金币。
§e【幸运点】§r
 · 对局中出现与数字 6 相关的节点时，每节点各触发一次，获得 20 ~ ${haiqingLuckyCoin} 金币。

### skill.mozzarella.haiqing.destiny_echo

宿命回响

### skill.mozzarella.haiqing.destiny_echo_frenzy

宿命终结

### message.mozzarella.haiqing.trauma_notice

周围玩家听不见你的声音

### hud.mozzarella.haiqing.trauma_banner

§d<命运创伤>§r

### message.mozzarella.haiqing.guidance_lost

邀请目标无效

### widget.mozzarella.haiqing.transfer_select

选 %s 为转账对象（每次任务 %s 金币）

### widget.mozzarella.haiqing.transfer_deselect

取消转账给 %s

### hud.mozzarella.haiqing.transfer_none

未选定转账对象（每任务 %s 金币）

### hud.mozzarella.haiqing.transfer_none_eligible

无可转账的杀手阵营玩家

### hud.mozzarella.haiqing.transfer_to

转账对象：%s（每任务 %s 金币）

### hud.mozzarella.haiqing.transfer_progress

转账进度：%s / %s 次（满即补发§b「命运的指引」§r）

### message.mozzarella.haiqing.transfer_picked

已选定转账对象：%s（每任务转出 %s 金币）

### message.mozzarella.haiqing.transfer_cleared

已取消转账对象

### message.mozzarella.haiqing.transfer_target_gone

转账对象已不在场，选择已清空

### message.mozzarella.haiqing.transfer_no_target

未选定转账对象，打开背包选定

### message.mozzarella.haiqing.transfer_poor

余额为 0，本次转账跳过（需要 %s 金币）

### message.mozzarella.haiqing.transfer_sent

§e【你有我有】§r：已转给 %s %s 金币（累计 %s 次）

### message.mozzarella.haiqing.transfer_got

命运少女转给你转账 %s 金币

### message.mozzarella.haiqing.guidance_granted

获得§b「命运的指引」§r

### message.mozzarella.haiqing.trauma_applied

已受命运创伤

### message.mozzarella.haiqing.trauma_excited

§d<命运创伤>§r被激发：物品冷却 %s 秒，无法发言，理智被锁定

### message.mozzarella.haiqing.trauma_auto_excited

§d<命运创伤>§r激发，理智将被永久侵蚀，直至创伤解除

### item.mozzarella.trauma_excite

创伤激发

### item.mozzarella.trauma_excite.desc

买下以立刻激发场上的§d<命运创伤>§r。

### message.mozzarella.haiqing.teammates_gone_maiden

已无击杀能力队友，刀转为击杀模式，受创伤者理智锁定

### message.mozzarella.haiqing.teammates_gone_victim

命运创伤正侵蚀你的理智

### message.mozzarella.haiqing.knife_red

创伤模式：刀施加命运创伤

### message.mozzarella.haiqing.swap_done

命运交错：互换成功

### message.mozzarella.haiqing.echo_used

§6【宿命回响】§r无使用次数，互换身份后增加

### message.mozzarella.haiqing.echo_refreshed

命运重启：§6【宿命回响】§r使用次数增加

### message.mozzarella.haiqing.echo_no_target

正前方无可标记玩家

### message.mozzarella.haiqing.echo_killer_target

无法标记杀手阵营玩家

### message.mozzarella.haiqing.echo_trauma_target

无法标记命运创伤中的玩家

### message.mozzarella.haiqing.echo_marked

§6【宿命回响】§r已标记 %s

### message.mozzarella.haiqing.you_are_marked

你已被§6【宿命回响】§r标记

### message.mozzarella.haiqing.frenzy_cooldown

§6【宿命终结】§r冷却中，剩余 %s 秒

### message.mozzarella.haiqing.frenzy_fail

当前无法使用§6【宿命终结】§r

### message.mozzarella.haiqing.frenzy_on

已进入无护盾疯魔模式

### message.mozzarella.haiqing.lucky_time

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_elapsed

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_trauma

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_marked

§e【幸运点：标记】§r触发，被标记者发光

### message.mozzarella.haiqing.lucky_marked_broadcast

>>> 被命运所视者已不在少数 <<<

### message.mozzarella.haiqing.lucky_dead

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_alive

§e【幸运点】§r触发，获得 %s 金币

### message.mozzarella.haiqing.lucky_alive_broadcast

>>> 死亡将收割仅剩之人的命运 <<<

### death_reason.mozzarella.destiny_echo

被宿命回响连锁索命

### death_reason.mozzarella.general_attack

大剑斩杀

### death_reason.mozzarella.earth_whip

使用大地之鞭击杀

### replay.mozzarella.pig_bo.converted

%1$s 使用大地之鞭将 %2$s 转化为“那个”

### announcement.star.role.koishi

古明地恋

### announcement.star.lose.koishi

乘客获胜！

### announcement.star.win.koishi

乘客获胜！

### announcement.star.goals.koishi

紧闭的恋之瞳

### info.screen.roleid.koishi

§c§l杀手阵营§r

§e【无意识】§r
 · 无法被 ${koishiPassiveRadius} 格以外的玩家看见，但产生的声音、文字与交互均会被发现。
 · 若有玩家在 4 格内看见了古明地恋，§e【无意识】§r对该玩家失效。
 · 处于失效状态的玩家，若持续 ${koishiExposureTimeout} 秒未看见古明地恋，则§e【无意识】§r对其恢复作用。
 · 安全时间内，§e【无意识】§r没有失效范围。

§e【反应「妖怪测谎机」】§r
 · 非杀手、杀手方中立阵营默认显示为淡绿色高亮。
 · 杀手、杀手方中立阵营显示为黑色高亮，且不会变化。
 · 进入§e【无意识】§r失效范围、但没有看见古明地恋的玩家，显示为粉色高亮。
 · 能够看见古明地恋的玩家，显示为红色高亮。

§e【本能「本我的解放」】§r
 · 初始持有刀，刀的冷却时间为普通刀的 ${koishiInitialKnifeCooldownPct}% 。
 · 每抬起刀命中目标，刀的冷却减少 ${koishiKnifeCooldownReductionPct}% 。

§e【抑制「Super Ego」】§r
 · 若 ${koishiBoredomTimeout} 秒内未抬起刀命中目标，将因无聊而深深睡去。

§e【心符「没我之爱」】§r
 · 若场上仅剩古明地恋和纵火犯，或场上存在亡命徒，则无聊限时降低至 ${koishiArsonBoredomTimeout} 秒。

——
职业设计：恋恋

### info.screen.roleid.koishi.simple

§c§l杀手阵营§r
§e【无意识】§r
 · 仅能被 ${koishiPassiveRadius} 格内的玩家看见。
 · 被发现后，该玩家持续 ${koishiExposureTimeout} 秒未看见古明地恋，才会恢复不可视。
§e【反应「妖怪测谎机」】§r
 · 直觉中以 4 色高亮分辨威胁：非杀手阵营为淡绿色、杀手与杀手方中立为黑色、进入失效范围但未看见的为粉色、能够看见的为红色。
§e【本能「本我的解放」】§r
 · 每抬起刀命中目标，刀的冷却减少 ${koishiKnifeCooldownReductionPct}% 。
§e【抑制「Super Ego」】§r
 · ${koishiBoredomTimeout} 秒内未抬起刀命中目标，则因无聊而深深睡去。
§e【心符「没我之爱」】§r
 · 若场上仅剩古明地恋和纵火犯，或场上存在亡命徒，无聊限时降低至 ${koishiArsonBoredomTimeout} 秒。

### hud.mozzarella.koishi.boredom

恋恋逐渐睡着：%s 秒

### hud.mozzarella.koishi.boredom_warn

你逐渐感到疲惫

### death_reason.mozzarella.boredom

因无聊而深深睡去

### announcement.star.role.soyokokoda

soyokokoda

### announcement.star.goals.soyokokoda

使用帅气的秒狙，瞬杀敌人

### info.screen.roleid.soyokokoda

§9§l警长阵营§r

初始携带§b「狙击枪」§r、§b「倍镜」§r与 ${soyokokodaBulletCount} 发§b「马格南子弹」§r。
 · 手持§b「狙击枪」§r时，自愿获得失明、黑暗与缓慢效果。

§6主动技能【专注】§r§2（花费：${soyokokodaImmunityCost} 金币 | 冷却：${soyokokodaImmunityCooldownSeconds} 秒）§r
 · 舍弃失明、黑暗与缓慢效果 ${soyokokodaImmunityDurationSeconds} 秒。
 · 同时清除§b「狙击枪」§r的装填冷却。

——
职业设计：Whrakv

——
§7相关配置：

持枪负面效果延迟消失：${soyokokodaPenaltyLinger}§r

### info.screen.roleid.soyokokoda.simple

§9§l警长阵营§r
初始携带§b「狙击枪」§r、§b「倍镜」§r与 ${soyokokodaBulletCount} 发§b「马格南子弹」§r。
 · 手持§b「狙击枪」§r时，自愿获得失明、黑暗与缓慢效果。
§6主动技能【专注】§r§2（花费：${soyokokodaImmunityCost} 金币 | 冷却：${soyokokodaImmunityCooldownSeconds} 秒）§r
 · 舍弃失明、黑暗与缓慢效果 ${soyokokodaImmunityDurationSeconds} 秒。
 · 同时清除§b「狙击枪」§r的装填冷却。

### star.story.role.soyokokoda

soyo招招招。

### skill.mozzarella.soyokokoda.immunity

专注

### message.mozzarella.soyokokoda.immunity_too_poor

金币不足 %s，无法使用§6【专注】§r

### announcement.star.role.sansi

小骑士三四

### announcement.star.goals.sansi

运用强大的追踪与近战能力击溃敌人

### info.screen.roleid.sansi

§9§l警长阵营§r

初始携带§b「钩索」§r与§b「大剑」§r。
§b「钩索」§r§2（冷却：${sansiGrappleCooldownSeconds} 秒）§r
 · 将自身水平拉向落钩点，射程 10 格。
§b「大剑」§r§2（击杀冷却：${sansiGreatswordCooldownSeconds} 秒）§r
 · 长按 [${key:use}] 蓄力，攻击距离随蓄力时间成正比增加，至多 ${sansiGreatswordMaxRange} 格。
§b「黑月大剑」§r§2（商店购买）§r
 · 购买后替换“大剑”，手持黑月大剑时，小骑士三四可以按下 [${key:ability}] 为其“附着黑夜气息”，使其下一次攻击的蓄力速度加快（${sansiDarkMoonChargeSpeedPct}%），并且下一次满蓄攻击会将黑夜气息化作剑气发射出去，剑气会击杀其接触到的第一名玩家。
 · 其余属性与“大剑”相同。
 · “附着黑夜气息”冷却 ${sansiDarkMoonInfuseCooldownSeconds} 秒，剑气击杀玩家也会使“黑月大剑”进入击杀冷却。

§e【第六感】§r
 · 受到致命伤害时，免疫此伤害，同时自身自动远离并面向攻击者。
 · 触发后失效。

——
职业设计：三四丶

——
§7相关配置：

【第六感】转向攻击者：${sansiSixthSenseTurnHead}§r

### info.screen.roleid.sansi.simple

§9§l警长阵营§r
初始携带§b「钩索」§r与§b「大剑」§r
 · §b「钩索」§r（冷却：${sansiGrappleCooldownSeconds} 秒）：将自身拉向 10 格内的目标点。
 · §b「大剑」§r（击杀冷却：${sansiGreatswordCooldownSeconds} 秒）：蓄力时攻击距离逐渐增加，至多 ${sansiGreatswordMaxRange} 格。
§e【第六感】§r
 · 受到致命伤害时免疫该伤害，同时自动远离并面向攻击者。
 · 触发后失效。

### message.mozzarella.sansi.greatsword_safe_time

安全时间内无法使用§b「大剑」§r

### message.mozzarella.sansi.grapple_safe_time

安全时间内无法使用§b「钩索」§r

### hud.mozzarella.sansi.sixth_sense_ready

就绪

### hud.mozzarella.sansi.sixth_sense_used

已触发

### hud.mozzarella.sansi.sixth_sense_triggered

已触发

### hud.mozzarella.sansi.sixth_sense

第六感

### announcement.star.role.cluster

集群

### announcement.star.goals.cluster

我们，一同，一起，一并

### message.mozzarella.cluster.lives_reduced

你们的生命减少了

### message.mozzarella.oil_can_apples.cooling

古典鸡尾酒还在冷却，暂时无法激发饱腹感

### message.mozzarella.oil_can_apples.ignite_failed

喂下的红富士不足，你被自己身上的红富士撑死了

### message.mozzarella.oil_can_apples.stuffed

你感到自己快被撑死了

### death_reason.mozzarella.stuffed

撑死

### death_reason.mozzarella.failed_satiety

撑死

### item.mozzarella.oil_can_apples.red_fuji

红富士

### item.mozzarella.oil_can_apples.old_fashioned

古典鸡尾酒

### hud.mozzarella.oil_can_apples.feed_progress

喂食进度：%s / %s

### hud.mozzarella.oil_can_apples.satiety_ready

饱腹感已就绪

### info.screen.roleid.cluster

§c§l杀手阵营§r

职业抽取时，若杀手阵营存在集群，则所有杀手阵营的玩家均被分配为集群。

§e【集群效应】§r
 · 所有集群共享生命，无视距离语音交流。
 · 若场上存在 X 名集群，则所有集群需累计受到致死伤害 X 次后一同死亡。
 · 集群的任意物品进入冷却后，使 ${clusterProximityBlocks} 格内的其他集群重置物品冷却。
 · 若某集群受到致死伤害，则 8 格内的其他集群受到同样的致死伤害。
§e【孤立效应】§r
 · 集群距离其他集群 8 格以上时，物品冷却时长增加至 ${clusterIsolatedCooldownPct}% 。

§6主动技能【集群作战】§r§2（冷却：${clusterRallyCooldownSeconds} 秒）§r
 · 将所有集群传送至自身。
 · 所有集群共享冷却。

——
职业设计：恋恋

### info.screen.roleid.cluster.simple

§c§l杀手阵营§r
所有集群无视距离语音交流。
X 名集群需累计被攻击 X 次后死亡。
${clusterProximityBlocks} 格内存在其他集群时，互相重置物品冷却，且一并受到攻击。
${clusterProximityBlocks} 格内无其他集群时，物品冷却时长增加至 ${clusterIsolatedCooldownPct}% 。
§6主动技能【集群作战】§r§2（冷却：${clusterRallyCooldownSeconds} 秒）§r
 · 将所有集群传送至自身，所有集群共享冷却。

### skill.mozzarella.cluster.rally

集群作战

### message.mozzarella.cluster.rally_cooldown

§6【集群作战】§r冷却中

### message.mozzarella.cluster.life_lost

集群生命减少

### hud.mozzarella.cluster.lives

集群生命：%s

### skill.mozzarella.natsume_anan.brainwash

洗脑

### skill.mozzarella.natsume_anan.use_item

洗脑·使用

### skill.mozzarella.natsume_anan.switch_item

洗脑·切换

### skill.mozzarella.natsume_anan.aim

洗脑·注视

### skill.mozzarella.natsume_anan.cycle

洗脑·切换模式

### message.mozzarella.natsume.no_target

目标已不在场

### message.mozzarella.natsume.no_coin

金币不足，无法使用§6【洗脑】§r

### message.mozzarella.natsume.use_done

已让 %1$s 使用手持物

### message.mozzarella.natsume.switch_done

已让 %1$s 切换至第 %2$s 格

### message.mozzarella.natsume.aim_first

已选定转向者：%1$s，再瞄准目标使用技能

### message.mozzarella.natsume.aim_done

已让 %1$s 转向 %2$s

### message.mozzarella.natsume.aim_actor_gone

转向者已不在场

### message.mozzarella.natsume.magic_out_of_control

>>> 魔法失控 <<<

### message.mozzarella.natsume.afflicted

被卷入魔法失控，身体不受控制

### message.mozzarella.natsume.backlash

被你操纵的玩家误杀他人，你受到反噬

### message.mozzarella.natsume.blame_taken

身体不受控制，但这不是你的错

### screen.mozzarella.natsume.title

洗脑

### screen.mozzarella.natsume.use_item

选择要让其使用物品的玩家

### screen.mozzarella.natsume.switch_player

选择要让其切换物品栏的玩家

### screen.mozzarella.natsume.switch_slot

选择要让其切换到的快捷栏序号，0~8

### screen.mozzarella.natsume.aim_actor

选择转向者

### screen.mozzarella.natsume.aim_target

选择朝向目标

### announcement.star.role.natsume_anan

夏目安安

### announcement.star.goals.natsume_anan

暗中操纵他人，隐匿于人群

### info.screen.roleid.natsume_anan

§a§l平民阵营§r

专属商店可购买书与笔；体力上限为普通平民的 60% 。

§6主动技能【洗脑】§r§2（花费：${natsumeBrainwashCost} 金币 | 冷却：${natsumeBrainwashCooldownSeconds} 秒 | 范围：${natsumeBrainwashRangeBlocks} 格）§r
 · 按 [${key:switch}] 在 3 种效果间切换。
 · 使用：选择 1 名玩家，令其使用手中的物品。
 · 切换：选择 1 名玩家与快捷栏序号（0 ~ 8），令其切换到对应快捷栏。
 · 注视：先后选择 2 名玩家，令第 1 位转向第 2 位。
 · 每次成功使用§6【洗脑】§r，触发§e【魔法失控】§r的概率提升 ${natsumeMagicPityStep}% ；§e【魔法失控】§r触发后恢复至基础概率。

§6【洗脑·使用】§r导致受操纵者误杀好人时，由夏目安安承担小脑惩罚。

§e【魔法失控】§r§2（基础概率：${natsumeMagicBaseChance}%）§r
 · 夏目安安的理智被清空，8 格内的其他玩家一同被卷入失控，期间随机切换物品栏并使用。
 · 失控结束后，夏目安安的理智恢复至满。

——
职业设计：Whrakv

### info.screen.roleid.natsume_anan.simple

§a§l平民阵营§r
体力上限低于普通平民（60%）；专属商店可购买书与笔。
§6主动技能【洗脑】§r§2（花费：${natsumeBrainwashCost} 金币 | 冷却：${natsumeBrainwashCooldownSeconds} 秒 | 范围：${natsumeBrainwashRangeBlocks} 格）§r
 · 按 [${key:switch}] 切换效果：令目标使用手持物品、令目标切换到指定快捷栏、令一名目标转向另一名目标。
 · 每次成功使用，§e【魔法失控】§r概率增加 ${natsumeMagicPityStep}% ；§e【魔法失控】§r触发后恢复至基础概率。
 · 操纵他人误杀好人时，由夏目安安承担小脑惩罚。
§e【魔法失控】§r§2（基础概率：${natsumeMagicBaseChance}%）§r
 · 理智被清空，夏目安安与 8 格内的玩家一同短暂失控、随机切换物品栏并使用。
 · 结束后理智恢复至满。

### death_reason.mozzarella.natsume_backlash

被洗脑魔法反噬

### subtitles.mozzarella.natsume_magic

魔法失控的喧闹派对

### star.story.role.natsume_anan

夏目安安，看似柔弱的少女，却掌握着以言语与暗示操纵人心的魔法。她总能让人在不知不觉间照着她的意思行动——只是这份力量并不总是听话，一旦失控，连她自己也会被卷入那场喧闹的派对。

### announcement.star.role.coco

泽渡可可

### announcement.star.goals.coco

孤独的实况博主

### info.screen.roleid.coco

§e§l中立阵营§r

§6主动技能【直播】§r§2（花费：${cocoStreamCost} 金币 | 冷却：${cocoStreamCooldownSeconds} 秒）§r
 · 在前方摆下§b「直播设备」§r，任何玩家按 [右键] 即可进入直播间，视角切换至§b「直播设备」§r上，再次按 [右键] 或点按 [Shift] 退出。
 · 每有名玩家首次进入直播间，泽渡可可获得 ${cocoStreamViewerBonus} 金币。
 · 泽渡可可使用§b「直播设备」§r可切换出镜，出镜时观众将可被§e【千里眼】§r观察。
 · 直播持续 ${cocoStreamSeconds} 秒后，自动下播。
 · §b「直播设备」§r可被破坏。
 · 手持§b「自拍照」§r对§b「直播设备」§r按 [右键] 可代为出镜，无需自身在场。

§e【千里眼】§r
 · 若有玩家在观察§b「自拍照」§r或正在观看泽渡可可出镜的直播时，屏幕右侧将列出观众。
 · 同时按 [Shift] + [G] 可从观众中选择 1 名，切换至第三人称视角观察，按 [Shift] 退出观察。若观察对象距离过远，则画面显示为空白。

§e【嘴臭】§r
 · 与玩家相处 ${cocoSocialSeconds} 秒后会辱骂对方，理智下降速度增加 ${cocoMoodDrainExtraPercent}% 。
§e【捉迷藏创伤综合征】§r
 · 独处超过 ${cocoAloneSeconds} 秒，理智下降速度加快 50% 。

§e【魔女化】§r
 · 若理智归零，立刻进入§e【魔女化】§r状态。
 · 此状态下，全场玩家接收到 ${cocoWitchSeconds} 秒倒计时。泽渡可可需在限时内杀死所有玩家。
 · 攻击玩家造成击退，对同一玩家攻击 ${cocoClawHitsToKill} 次后致死。
 · 空手按 [右键] 门可直接撬开，摧毁门锁。
 · 获得 1 层护盾，被破坏 ${cocoShieldRegenSeconds} 秒后恢复。
 · 所有玩家均变为§e【千里眼】§r的观众。
 · 180 秒后，若未杀死所有玩家，则死亡。
 · 若§e【魔女化】§r期间被杀死，或超时结束，则对局恢复至§e【魔女化】§r开始前一刻。

胜利条件：
1. 未进入§e【魔女化】§r，存活到最后即可获胜，不影响其他阵营。
2. 进入§e【魔女化】§r，则需杀死所有玩家以获胜。

——
职业设计：典狱长&可可

### info.screen.roleid.coco.simple

§e§l中立阵营§r
玩家观看自拍照或直播时，会变为观众，在屏幕右侧列出。泽渡可可能够通过观众视角以第三人称进行观察。
若与玩家相处 ${cocoSocialSeconds} 秒或独处超过 ${cocoAloneSeconds} 秒，理智下降速度增加 ${cocoMoodDrainExtraPercent}% 。
理智归零将§e【魔女化】§r：${cocoWitchSeconds} 秒内杀死所有玩家以获胜，攻击玩家 ${cocoClawHitsToKill} 次以致死，空手可撬门，全场玩家变为观众，自带被破坏后经过 30 秒即可恢复的护盾。
§e【魔女化】§r期间若死亡或超时则对局回溯至§e【魔女化】§r开始前一刻，但自身死亡。
未§e【魔女化】§r时存活到最后以获胜；§e【魔女化】§r后杀死所有玩家以获胜。

### message.mozzarella.coco.witch_begin

泽渡可可魔女化

### message.mozzarella.coco.witch_countdown

魔女化剩余 %s 秒

### message.mozzarella.coco.witch_timeout

魔女化时间耗尽，泽渡可可倒下

### hud.mozzarella.coco.gaze

千里眼：%s 人

### hud.mozzarella.coco.gaze_entry

%1$s（%2$s 格）

### skill.mozzarella.coco.stream

直播

### skill.mozzarella.coco.gaze

千里眼

### message.mozzarella.coco.no_coin

金币不足，无法开播

### message.mozzarella.coco.stream_started

%s 已开播，走到直播设备旁使用以观看

### message.mozzarella.coco.stream_tip

使用设备可切换出镜，用自拍照可代播

### message.mozzarella.coco.stream_new_viewer

%s 进入直播间，你获得金币

### message.mozzarella.coco.stream_ended

直播结束

### message.mozzarella.coco.stream_destroyed

直播设备被破坏

### message.mozzarella.coco.stream_replaced

上场直播已结束

### message.mozzarella.coco.proxy_started

%s 用照片代为开播

### message.mozzarella.coco.on_camera

已出镜，观众将被你的千里眼看见

### message.mozzarella.coco.off_camera

已取消出镜

### message.mozzarella.coco.watch_begin

正在观看直播，按 Shift 退出

### message.mozzarella.coco.gaze_begin

正在凝视，按 Shift 退出

### screen.mozzarella.coco.gaze_title

选择要凝视的人

### screen.mozzarella.coco.gaze_empty

现在没有人在看你的照片或直播

### star.story.role.coco

泽渡可可，一个人开着直播的实况博主。她受不了独处太久——那会把她拽回捉迷藏里再没被找到的那个下午；可她也待不住人堆，超过一会儿就忍不住开口伤人。于是她只能在两种难受之间反复横跳，直到有一天什么都撑不住了。

### title.mozzarella.coco.rewind

时 间 回 溯

### title.mozzarella.coco.rewind.subtitle

魔女倒下了，%s 人被拉回魔女化之前

### title.mozzarella.coco.rewind.subtitle_none

魔女倒下了，一切回到魔女化之前

### death_reason.mozzarella.witch_claw

被魔女的利爪撕碎

### death_reason.mozzarella.witch_timeout

魔女化时限耗尽时化为泡影

### message.mozzarella.judas.safe_time

安全时间内无法使用§6【遁影】§r

### message.mozzarella.judas.shadow_cooldown

刺刀冷却中，无法使用§6【遁影】§r

### message.mozzarella.judas.shadow_need_bayonet

需要手持§b「暗仪刺刀」§r才能使用§6【遁影】§r

### skill.mozzarella.judas.shadow_toggle

遁影

### skill.mozzarella.judas.shadow_toggle.unusable

——

### message.mozzarella.judas.marked

你受到暗影沾染（%1$s / %2$s）

### message.mozzarella.judas.shield_broken

暗影吞噬你的护盾

### message.mozzarella.judas.broke_shield

暗影吞噬 %s 的护盾

### message.mozzarella.judas.ally_kill_bounty

被标记的 %1$s 死于同伙，你分得 %2$s 金币

### subtitles.mozzarella.judas_charge_start

暗仪刺刀蓄力

### subtitles.mozzarella.judas_mark

暗影缠身

### subtitles.mozzarella.judas_charge_end

暗影散去

### subtitles.mozzarella.earth_whip_crack

大地之鞭抽响

### subtitles.mozzarella.earth_whip_windup

大地之鞭绷紧

### announcement.star.role.tainted_judas

堕化犹大

### announcement.star.role.oil_can_apples

富士犯

### announcement.star.goals.oil_can_apples

喂所有人吃苹果，然后灌入他们

### info.screen.roleid.oil_can_apples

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

商店：开锁器（${oilCanApplesLockpickPrice} 金币）

——
职业设计：典狱长&可可

### info.screen.roleid.oil_can_apples.simple

§e§l中立阵营§r
 · 仅能透视半径 40 格内的玩家。
 · 在场时，地图内§b「红富士」§r与§b「古典鸡尾酒」§r的材质替换为§b「汽油桶」§r与§b「打火机」§r。
 · 使用§b「红富士」§r喂食，使用§b「古典鸡尾酒」§r灌入，被灌入的玩家在持续 2 秒失明后撑死。
 · 若喂食人数不足，则使用§b「古典鸡尾酒」§r将死亡。
 · 若富士犯撑死所有玩家，则富士犯胜利。

### announcement.star.goals.tainted_judas

一个背叛者，一个噬影杀手

### info.screen.roleid.tainted_judas

§c§l杀手阵营§r

§6主动技能【遁影】§r§2（冷却：${judasBayonetCooldownSeconds} 秒）§r
 · 手持§b「暗仪刺刀」§r，长按 [${key:use}] 或点按 [${key:ability}] 进入§d<遁影状态>§r。
 · 松开 [${key:use}] 或再次点按 [${key:ability}] 退出§d<遁影状态>§r，并进入冷却。

§d<遁影状态>§r
 · 模型消失并化为暗影，攻击者仅有击中暗影才能造成伤害。
 · 移动速度提升，强制开启疾跑，无碰撞体积；无碰撞体积在§d<遁影状态>§r结束后延迟 ${judasShadowNoCollideLingerSeconds} 秒消失。
 · 被接触的玩家视角被锁定、无法转动，直到§d<遁影状态>§r结束。
 · 初始持续 ${judasBayonetChargeSeconds} 秒，每接触 1 位玩家增加 0.5 秒。
 · §d<遁影状态>§r结束后，被接触的玩家陷入 ${judasBlindBaseSeconds} 秒黑暗，每接触 1 位玩家增加 ${judasBlindPerVictimSeconds} 秒；随后被施加 1 层§d<暗影标记>§r；并打开半径 ${judasShadowOpenDoorRadius} 格内未上锁的门。
 · 持有§b「长子名分」§r后，接触范围增大、受击范围不变；§d<遁影状态>§r结束后，在原地留下持续 ${judasSmokeSeconds} 秒、半径 ${judasSmokeRadius} 格的黑烟，踏入的非杀手阵营玩家获得缓慢 I 。

§d<暗影标记>§r
 · §d<暗影标记>§r累计 ${judasMarksToKill} 层后，消耗全部层数并受到致死伤害；持有§b「长子名分」§r后，需要累计的层数下降至 ${judasBirthrightMarksToKill} 层。
 · 堕化犹大的杀手直觉中，再施加 1 层§d<暗影标记>§r便受到致死伤害的玩家显示为黄色高亮。
 · 杀手阵营与杀手方中立阵营不会被施加§d<暗影标记>§r。

——
职业设计：三四丶

——
§7相关配置：

<遁影状态>期间强制开启疾跑：${judasShadowForceSprint}
<遁影状态>期间屏幕边框变红：${judasShadowBorderEnabled}
<遁影状态>期间显示受击判定箱：${judasShadowHitboxDebug}
<遁影状态>结束后施加失明：${judasBlindEnabled}
<遁影状态>结束后施加黑暗：${judasDarknessEnabled}
<遁影状态>结束后打开附近未上锁的门：${judasShadowOpenDoors}
<遁影状态>结束后，无碰撞体积延迟结束：${judasShadowNoCollideLinger}§r

### info.screen.roleid.tainted_judas.simple

§c§l杀手阵营§r
§6主动技能【遁影】§r§2（冷却：${judasBayonetCooldownSeconds} 秒）§r
 · 手持§b「暗仪刺刀」§r，长按 [${key:use}] 或点按 [${key:ability}] 进入§d<遁影状态>§r。
§d<遁影状态>§r
 · 模型消失并化为暗影，强制疾跑，无碰撞体积，仅命中暗影时才会受到伤害。
 · 定住被接触的玩家，并在结束时对其施加§d<暗影标记>§r。
 · 初始持续 ${judasBayonetChargeSeconds} 秒，每接触 1 位玩家增加 0.5 秒。
 · 结束时，令被接触的玩家陷入 ${judasBlindBaseSeconds} 秒黑暗，每接触 1 位玩家增加 ${judasBlindPerVictimSeconds} 秒；同时打开 ${judasShadowOpenDoorRadius} 格内未上锁的门，${judasShadowNoCollideLingerSeconds} 秒内保持无碰撞体积。
 · 持有§b「长子名分」§r后，接触范围增大、受击范围不变，结束时留下减速黑烟。
§d<暗影标记>§r
 · 累计 ${judasMarksToKill} 层后触发并消耗全部层数，令其受到致死伤害。
 · 持有§b「长子名分」§r后，累计 ${judasBirthrightMarksToKill} 层即触发。

### death_reason.mozzarella.shadow_mark

被暗影吞噬

### star.story.role.tainted_judas

“除酵节，又叫逾越节，近了。祭司长和文士在想法子怎样杀害耶稣，因他们惧怕百姓。这时，撒但入了那称为加略人犹大的心。他本是十二使徒里的一个。”

—— 《路加福音》第22章第1~3节

### announcement.star.role.faker

伪造家

### announcement.star.goals.faker

有时候，请别太相信你的眼睛......

### info.screen.roleid.faker

§c§l杀手阵营§r

§6主动技能【伪造】§r§2（冷却：${fakerSkillCooldownSeconds} 秒）§r
 · 按 [${key:ability}] 留下仅自身可见的标记，再次按 [${key:ability}] 在标记处召唤§b「伪造玩家」§r。
 · 同时按 [${key:sneak}] + [${key:ability}] 切换§b「伪造玩家」§r的状态，释放后无法切换。
 · §b「伪造玩家」§r消失后，进入冷却。
§b「伪造玩家」§r
 · 通过背包选择§b「伪造玩家」§r的皮肤，再次点击取消选择。若选择目标已不在场，则变为随机玩家的皮肤。
 · 释放后，持续存在 ${fakerDummyLifetimeSeconds} 秒。
 · §b「伪造玩家」§r受击后，戴上嗤笑面具，令攻击者视野放大，视角锁定于§b「伪造玩家」§r，持续 1.5 秒，结束后，§b「伪造玩家」§r消失。
 · 攻击§b「伪造玩家」§r不会消耗或冷却物品，累计攻击§b「伪造玩家」§r${fakerDummyFearKillHits} 次的攻击者将死亡。
§b「伪造玩家·状态」§r
 · 空手：无手持物，释放后四处张望，不移动。
 · 刀：手持刀，释放后四处游荡。
 · 枪：手持左轮手枪，释放后四处游荡。
 · 刀·蓄力：手持刀并蓄力，释放后四处游荡。
 · 刀·冲锋：手持刀并蓄力，释放后向附近 ${fakerDummyChargeRadius} 格内的可视玩家冲刺，间隔 ${fakerDummyChargeIntervalSeconds} 秒。

§b「欺诈」§r
 · 初始物品，使用后消耗，无法购买。
 · 使用后，与场上的§b「伪造玩家」§r交换位置与皮肤，${fakerDeceptionSkinSeconds} 秒后换回。

§b「伪造枪」§r§2（售价：100 金币）§r
 · 造型与左轮手枪无异。
 · 可射击，但不造成伤害，随后消耗。
 · 射击后 ${fakerGunDisguiseSeconds} 秒内，自身在其他玩家的视野中，依然手持§b「伪造枪」§r。
 · 手持物伪装期间，可正常切换与使用物品，但不会隐藏音效。
 · 可丢弃，丢弃后仅伪造家可拾取。
 · 以任意方式击杀玩家后，获得 1 次免费购买次数，不可叠加。

§b「伪造食物」§r§2（售价：25 金币 | 冷却：${fakerFoodUseCooldownSeconds} 秒）§r
 · 瞄准玩家按 [右键] ，从目标背包中窃取 1 份随机食物或饮料并替换为赝品，成功替换后进入冷却。
 · 若目标没有携带食物或饮料，则无法使用§b「伪造食物」§r。
 · 食用赝品的玩家无法完成相关任务，而是听见一声嗤笑，并失去理智值的 ${fakerFoodMoodLossPercent}% 。
 · §b「伪造玩家」§r受击后，增加 1 次免费购买次数。

——
职业设计：樱河

——
§7相关配置：

「伪造玩家」可指定穿戴皮肤：${fakerSkinPickerEnabled}
「伪造玩家」可穿戴伪造家自身皮肤：${fakerDummySelfSkinEnabled}§r

### info.screen.roleid.faker.simple

§c§l杀手阵营§r
§6主动技能【伪造】§r§2（冷却：${fakerSkillCooldownSeconds} 秒）§r
 · 按 [${key:ability}] 留下仅自身可见的标记，再次按 [${key:ability}] 在标记处召唤§b「伪造玩家」§r，消失后技能进入冷却。
 · §b「伪造玩家」§r的外形在背包中事先指定，未指定则为随机存活玩家；释放后持续存在 ${fakerDummyLifetimeSeconds} 秒。
 · 同时按 [${key:sneak}] + [${key:ability}] 切换§b「伪造玩家」§r的状态：空手 / 刀 / 枪 / 刀·蓄力 / 刀·冲锋。
 · §b「伪造玩家」§r受击后，令攻击者视野放大、视角锁定于§b「伪造玩家」§r1.5 秒，随后消失；累计攻击§b「伪造玩家」§r${fakerDummyFearKillHits} 次的攻击者将死亡，且攻击不会消耗或冷却物品。
§b「欺诈」§r：使用后消耗，与§b「伪造玩家」§r互换位置与皮肤 ${fakerDeceptionSkinSeconds} 秒，随后换回。
§b「伪造枪」§r（售价：100 金币）：可射击但不造成伤害，随后消耗；${fakerGunDisguiseSeconds} 秒内其他玩家眼中伪造家仍手持§b「伪造枪」§r。
§b「伪造食物」§r（售价：25 金币 | 冷却：30 秒）：瞄准玩家按 [右键]，窃取 1 份随机食物或饮料并替换为赝品；食用赝品的玩家无法完成相关任务，并失去理智值的 ${fakerFoodMoodLossPercent}% 。

### star.story.role.faker

“哈哈哈，哈哈哈哈哈哈哈哈......”
“你们生下来便带着一副副假面，可却为何还要指责我？”

虚伪，善变，这是他最常听到的词汇。
人人纷纷指责他，仅仅是因为一场火灾，还是一个孩子的他漏出了笑容。
§b「都这种情况还笑得出来？」「你个反社会人格的***」§r

“啊......是吗？你们都这样认为啊......”
“既然如此，哈哈哈， 我就遵循你们的说法，做给你们看吧！”

荒芜的大地上，自相残杀的人们堆成了一个个§b「艺术品」§r
“反正，那场大火，的确是我放的......”

### skill.mozzarella.faker.forge

伪造

### skill.mozzarella.faker.forge.unusable

——

### skill.mozzarella.faker.cycle

切换伪装

### message.mozzarella.faker.mark_placed

标记已埋下，可在此处释放§b「伪造玩家」§r

### message.mozzarella.faker.mark_moved

标记已转移

### message.mozzarella.faker.dummy_spawned

§b「伪造玩家」§r已就位

### message.mozzarella.faker.dummy_active

场上已有§b「伪造玩家」§r，当前无法使用§6【伪造】§r

### message.mozzarella.faker.no_skin_source

场上无其他存活玩家，无法释放§b「伪造玩家」§r

### message.mozzarella.faker.held_locked

§b「伪造玩家」§r已释放，无法更改手持物

### message.mozzarella.faker.held_switched

下个§b「伪造玩家」§r：%s

### message.mozzarella.faker.held.empty

空手

### message.mozzarella.faker.held.knife

刀

### message.mozzarella.faker.held.gun

枪

### message.mozzarella.faker.held.charged_knife

刀·蓄力

### message.mozzarella.faker.held.rush_knife

刀·冲锋

### message.mozzarella.faker.food.no_target

目标没有对应物品

### message.mozzarella.faker.food.swapped

已掉包，窃取到 %s

### message.mozzarella.faker.food.hint

需准心对准目标才能使用

### message.mozzarella.faker.food.bitten

这是假的

### message.mozzarella.faker.deception.no_dummy

场上没有§b「伪造玩家」§r

### message.mozzarella.faker.deception.used

已与§b「伪造玩家」§r交换位置与皮肤

### message.mozzarella.faker.skin_fallback

伪造玩家所伪装的玩家已不在场，改为§b「随机皮肤」§r

### message.mozzarella.faker.skin_prepicked

下位§b「伪造玩家」§r将穿戴 %s 的皮肤

### message.mozzarella.faker.skin_cleared

已取消指定，下位§b「伪造玩家」§r随机穿戴皮肤

### widget.mozzarella.faker.select

让伪造玩家穿戴 %s 的皮肤

### widget.mozzarella.faker.deselect

取消指定，改为随机皮肤

### hud.mozzarella.faker.skin_random

未指定 · 伪造玩家随机穿戴皮肤

### hud.mozzarella.faker.skin_picked

下位伪造玩家：%s 的皮肤

### message.mozzarella.faker.fear_warning

你的手在抖，那不是真正的人

### subtitles.mozzarella.faker_sneer

一声嗤笑

### subtitles.mozzarella.faker_deception_use

欺诈得逞

### subtitles.mozzarella.faker_deception_vanish

伪造玩家消失

### subtitles.mozzarella.faker_deception_hit

伪造玩家惨叫

### death_reason.mozzarella.fear

受困于无尽嗤笑之中

### announcement.star.role.fog_shadow

过往的雾影

### announcement.star.goals.fog_shadow

将恐慌刻进他们的眼睛

### announcement.star.win.fog_shadow

雾影胜利！

### info.screen.roleid.fog_shadow

§e§l中立阵营§r

§e【雾影之相】§r
 · 皮肤变为漆黑人形。
 · 无法被他人看见，也无法被本能透视，无脚步声。
 · 没有碰撞体积。
 · 无法被任何攻击命中与伤害。

§6主动技能【显形】§r
 · 仅在完成任务后的 ${fogShadowManifestWindowSeconds} 秒内可使用。
 · 伴随着嘶吼与持续的心跳，现出身形、缠绕浓浓黑烟，头部亮起红光、浮出血红双眼，持续 ${fogShadowManifestSeconds} 秒。
 · 显形时，雾影将能够被攻击；${fogShadowGazeRange} 格内所有玩家的视线被强制锁向雾影，直到消失。
 · 每次显形会随机抽取神秘皮肤作为外形，另有会改变音效的惊喜皮肤。
§6【显形·恐惧】§r
 · 显形期间，每个注视雾影的平民与警长阵营玩家，理智以 ${fogShadowSanDrainMultiplier} 倍速率下降，并为雾影提供每秒 ${fogShadowFearPerPlayerPerSecond} 点的恐惧值。
 · 注视判定：6 格以内、朝向雾影、无方块遮挡。
§6【显形·精神错乱】§r
 · 每次发动显形时，半径 ${fogShadowChaosRange} 格内位于雾影视野中的玩家，物品栏内的物品顺序被随机调换。
§6【显形·如影随形】§r
 · 受击后不会死亡，立刻取消显形，并失去 {注视雾影的人数 + 1} 点恐惧值。
 · 攻击者恢复 50% 理智，且半径 ${fogShadowHitCooldownRange} 格内所有玩家身上的物品进入 ${fogShadowHitCooldownSeconds} 秒冷却。
 · 按攻击者的攻击方式给予补偿：
 - 一次性手枪：给予 1 把一次性手枪。
 - 警棍、消防斧、刀：弥补此击的耐久损耗，清除冷却。
 - 弓、十字弩：给予 1 根毒箭。
 - 双节棍、空手：无。

§b「无处可逃」§r§2（售价：${fogShadowNowhereToRunPrice} 金币）§r
 · 购买后无视限制立刻显形，可重复购买。

胜利条件：累计 {玩家数 × ${fogShadowWinFearPerPlayer}} 的恐惧值，足够后独立获胜。

——
职业设计：三四丶

### info.screen.roleid.fog_shadow.simple

§e§l中立阵营§r
不可视、不可透视、不可命中、不可碰撞、不可闻脚步声。
§6主动技能【显形】§r：
 · 仅能在完成任务后的 ${fogShadowManifestWindowSeconds} 秒内发动，持续 ${fogShadowManifestSeconds} 秒；现出随机外形，${fogShadowGazeRange} 格内所有玩家强制看向雾影，此时雾影可被攻击。
 · 显形期间，每个注视雾影的好人方玩家以 ${fogShadowSanDrainMultiplier} 倍速率降低理智，并为雾影提供 1 点/秒的恐惧值。
 · 半径 15 格内位于雾影视野中的玩家，物品栏顺序被随机调换。
 · 受击后不死、立刻取消显形，并失去 {注视人数 + 1} 点恐惧值；攻击者恢复 50% 理智，半径 ${fogShadowChaosRange} 格内的玩家物品进入 5 秒冷却，并按攻击方式获得补偿。
可花费 200 金币购买§b「无处可逃」§r立刻显形。
胜利条件：累计 {玩家数 × ${fogShadowWinFearPerPlayer}} 的恐惧值后独立获胜。

### skill.mozzarella.fog_shadow.manifest

显形

### hud.mozzarella.fog_shadow.manifest

显形 %1$s 秒 · 恐惧 %2$s / %3$s · 被 %4$s 人注视

### hud.mozzarella.fog_shadow.window

可显形 %1$s 秒 · 恐惧 %2$s / %3$s

### hud.mozzarella.fog_shadow.idle

恐惧 %1$s / %2$s · 完成任务后可显形

### message.mozzarella.fog_shadow.revealed

你的本相已显现，无人看得见你

### message.mozzarella.fog_shadow.window_open

任务完成，现在可以显形

### message.mozzarella.fog_shadow.not_revealed

本相尚未显现

### message.mozzarella.fog_shadow.already_manifest

已显形

### message.mozzarella.fog_shadow.no_window

仅能在完成任务后的一段时间内显形

### message.mozzarella.fog_shadow.interrupted

显形被打断

### message.mozzarella.fog_shadow.attacker

你命中的东西散开了

### message.mozzarella.fog_shadow.chaos

受到精神影响，物品栏被打乱

### message.mozzarella.fog_shadow.hidden_hit

有人撞到了你，无法移动

### subtitles.mozzarella.fog_shadow_egg

？？？

### game.win.star.fog_shadow

恐慌刻进了每一双眼睛，雾影就此散去

### skill.mozzarella.fog2.manifest

显形

### skill.mozzarella.fog2.spread

蔓延

### skill.mozzarella.fog2.swap

替形

### hud.mozzarella.fog2.manifest

显形 %1$s 秒 · 恐惧 %2$s / %3$s

### hud.mozzarella.fog2.idle

恐惧 %1$s / %2$s · 蔓延剩余 %3$s 次

### hud.mozzarella.fog2.fear_right

恐惧值：%1$s / %2$s

### hud.mozzarella.fog2.manifest_right

显形中 · 恐惧 %1$s / %2$s

### hud.mozzarella.fog2.spread_right

蔓延剩余：%1$s 次

### hud.mozzarella.fog2.manifest_actionbar

显形中：剩余 %1$s 秒

### message.mozzarella.fog2.intro

恐慌需要蔓延到 %s 位玩家身上

### message.mozzarella.fog2.seen

你看见了不该看见的东西

### message.mozzarella.fog2.interrupted

本相已散

### message.mozzarella.fog2.fear_gained

恐惧值增加（%s / %s）

### message.mozzarella.fog2.scattered

你散作黑雾，外形更替为 %s

### message.mozzarella.fog2.spread_done

%s 已复活为雾影残像（%s / %s）

### message.mozzarella.fog2.corpse_too_fresh

这具尸体暂时无法复活为雾影残像

### message.mozzarella.fog2.corpse_owner_gone

复活目标已不在场

### message.mozzarella.fog2.no_target

准心未对准玩家

### message.mozzarella.fog2.no_corpse

准心未对准尸体

### message.mozzarella.fog2.spread_exhausted

§6【蔓延】§r已无使用次数

### message.mozzarella.fog2.spread_cooldown

§6【蔓延】§r冷却中，剩余 %s 秒

### message.mozzarella.fog2.no_attacker

仍没有玩家碰过你

### message.mozzarella.fog2.swapped

已与 %s 交换位置，%s 秒后换回

### message.mozzarella.fog2.swapped_back

已换回位置

### message.mozzarella.fog2.too_poor

金币不足，需要 %s

### message.mozzarella.fog2.no_shadow

雾影已散，若不接替，%s 秒后残像消散

### message.mozzarella.fog2.succeeded

你已接过雾影本相

### message.mozzarella.fog2.too_late

已经太迟，本相散尽

### message.mozzarella.fog2.caught_here

你受困于此，无法离开

### announcement.star.role.fog_shadow_v2

雾影

### announcement.star.goals.fog_shadow_v2

恐慌蔓延

### announcement.star.win.fog_shadow_v2

雾影胜利！

### game.win.star.fog_shadow_v2

恐慌蔓延开来，再无安全之处

### info.screen.roleid.fog_shadow_v2

§e§l中立阵营§r

§e【雾影本相】§r
 · 默认为普通玩家的模样，发动§6【显形】§r后露出本相，本相仅技能目标可视。
 · 拥有雾影直觉，可看到全图内的玩家，自身不被杀手直觉透视。
 · 受困于此，无法因离开游戏区域死亡，而是会被送回出生房间。

§6主动技能【显形】§r§2（花费：${fog2ManifestCost} 金币 | 冷却：${fog2ManifestCooldownSeconds} 秒）§r
 · 对准心所指的玩家发动，现出本相。
 · 本相显现时，令自身停止移动，使目标强制看向雾影，且无法移动与使用物品，理智以 2 倍速率下降，持续 ${fog2ManifestSeconds} 秒。
 · 其他玩家无法看见本相，眼中的雾影为正常玩家。
§6【显形·恐惧】§r
 · 显形期间，理智降低至 0 的玩家，使雾影增加 1 点恐惧值；同一玩家无法重复使恐惧值增加。
 · 无法使用物品的效果，持续至显形结束后的 ${fog2ItemBanAfterSeconds} 秒。
§6【显形·散形】§r
 · 发动§6【显形】§r后的 ${fog2ShieldSeconds} 秒内，获得 1 层临时护盾。
 · 护盾被击破后，显形中止，并获得 ${fog2ScatterInvisibleSeconds} 秒隐身，且皮肤更替为攻击者的皮肤。

§6主动技能【蔓延】§r§2（花费：${fog2SpreadCost} 金币 | 冷却：${fog2SpreadCooldownSeconds} 秒 | 使用次数：${fog2SpreadMaxUses} 次）§r
 · 对已死亡 ${fog2SpreadCorpseAgeSeconds} 秒的尸体按 [${key:use}] 使用，令尸体化作黑雾，随后死者被复活为雾影残像。
 · 无法使用§6【蔓延】§r时，将开启尸体背包。

§6主动技能【替形】§r§2（售价：${fog2SwapCost} 金币 | 冷却：${fog2SwapCooldownSeconds} 秒）§r
 · 从商店中购买以使用。
 · 与上位破坏雾影临时护盾的玩家交换位置，${fog2SwapBackMinSeconds} ~ ${fog2SwapBackMaxSeconds} 秒后再次交换。
 · 若无玩家破坏过雾影的临时护盾，则无法购买使用。

胜利条件：累计 {玩家数 ÷ ${fog2PlayersPerFear}}（向下取整）的恐惧值，足够后独立获胜。

——
职业设计：三四丶

### info.screen.roleid.fog_shadow_v2.simple

§e§l中立阵营§r
全图透视，且不会被透视；离开游戏区域不死，只送回出生房间。
§6主动技能【显形】§r§2（花费：${fog2ManifestCost} 金币 | 冷却：${fog2ManifestCooldownSeconds} 秒）§r：
 · 对目标现出本相，令其强制看向雾影、无法移动与使用物品，理智以 2 倍速率下降，持续 ${fog2ManifestSeconds} 秒；其他玩家看不见本相。
 · 显形期间理智降低至 0 的玩家为雾影增加 1 点恐惧值，同一玩家不可重复。
 ·显形后 ${fog2ShieldSeconds} 秒内获得 1 层临时护盾，护盾被击破则显形中止、获得 ${fog2ScatterInvisibleSeconds} 秒隐身并换上攻击者的皮肤。
§6主动技能【蔓延】§r§2（花费：${fog2SpreadCost} 金币 | 冷却：${fog2SpreadCooldownSeconds} 秒 | ${fog2SpreadMaxUses} 次）§r：
 · 对已死亡 ${fog2SpreadCorpseAgeSeconds} 秒的尸体使用，将其复活为雾影残像。
§6主动技能【替形】§r§2（售价：${fog2SwapCost} 金币 | 冷却：${fog2SwapCooldownSeconds} 秒）§r：
 · 与破坏护盾的玩家交换位置，9 ~ 12 秒后换回。
胜利条件：累计 {玩家数 ÷ ${fog2PlayersPerFear}} 的恐惧值后独立获胜。

### announcement.star.role.fog_shadow_afterimage

雾影残像

### announcement.star.goals.fog_shadow_afterimage

恐慌不曾停歇

### info.screen.roleid.fog_shadow_afterimage

§e§l中立阵营§r

由雾影的§6【蔓延】§r复活，属于雾影阵营。

§e【残像本相】§r
 · 仅雾影阵营的玩家可以看见残像。
 · 拥有雾影直觉，可透视雾影。
 · 其他玩家无法听见残像说话。
 · 半径 ${fog2AfterimageAuraRange} 格内的玩家，理智下降速度变为 2 倍。
 · 雾影使用§6【显形】§r时，残像也会一并显形。
 · 在雾影死亡后 ${fog2SuccessionSeconds} 秒内，对雾影的尸体按 [${key:use}]，成为新的雾影。
 · 由雾影残像转变的雾影，无法使用§6【蔓延】§r。
 · 若场上不存在雾影超过 5 秒，则雾影残像死亡。
 · 受困于此，无法因离开游戏区域死亡，而是会被送回出生房间。

——
职业设计：三四丶

——
§7相关配置：

理智下降光环可叠加：${fog2AfterimageDrainStacks}§r

### info.screen.roleid.fog_shadow_afterimage.simple

§e§l中立阵营§r
由雾影的§6【蔓延】§r复活，属于雾影阵营。
§e【残像本相】§r
 · 仅雾影阵营可见，其他玩家听不见残像说话。
 · 拥有雾影直觉，可透视雾影。
 · 半径 ${fog2AfterimageAuraRange} 格内的玩家，理智下降速度变为 2 倍。
 · 雾影显形时残像一并显形。
 · 雾影死亡后 ${fog2SuccessionSeconds} 秒内对尸体按 [${key:use}]，可成为新的雾影（但无法使用§6【蔓延】§r）。
 · 场上不存在雾影超过 5 秒则残像死亡。

### shop.mozzarella.fog2.swap

替形

### death_reason.mozzarella.afterimage_fade

随雾影一同消散

### announcement.star.role.bad_soyokokoda

凑so

### announcement.star.goals.bad_soyokokoda

静待时机，一击毙命

### announcement.star.goals.loose_koishi

恋恋的无限心跳大冒险专属职业

### announcement.star.goals.loose_soyokokoda

凑so狙狙狙专属职业

### info.screen.roleid.bad_soyokokoda

§c§l杀手阵营§r

初始携带§b「狙击枪」§r与§b「倍镜」§r。
无法在商店中购买除§b「马格南」§r以外的任何杀人物品。

§b「狙击枪」§r
 · 命中 ${badSoyokokodaShieldBypassRange} 格以外的玩家时，无视其护盾。
 · 手持§b「狙击枪」§r时，移动速度降低。
 · 使用§b「狙击枪」§r击杀玩家后，进入 ${badSoyokokodaKillCooldownSeconds} 秒冷却。
 · 开枪时，将发出全图可闻的枪声，并根据弹药类型令自身发光。

§b「马格南」§r
 · 手持§b「狙击枪」§r，按 [R] 装填，优先装填副手栏的§b「马格南」§r，其次按快捷栏顺序装填。
 · §b「马格南子弹」§r（售价：${badSoyokokodaMagnumPrice} 金币 | 发光：${badSoyokokodaShotHighlightSeconds} 秒）：普通子弹。
 · §b「贯穿马格南」§r（售价： ${badSoyokokodaPenetratingMagnumPrice} 金币 | 发光：${badSoyokokodaPenetratingHighlightSeconds} 秒）：可贯穿玩家，至多贯穿 1 次，无法贯穿墙体。
 · §b「消音马格南」§r（售价：${badSoyokokodaSilencedMagnumPrice} 金币 | 发光： 0 秒）：枪声仅传播至半径 ${badSoyokokodaSilencedRadius} 格内。
 · §b「爆破马格南」§r（售价：330 金币 | 发光：${badSoyokokodaPiercingHighlightSeconds} 秒）：命中墙体或玩家后爆炸。
 · §b「穿墙马格南」§r（售价：${badSoyokokodaPiercingMagnumPrice} 金币 | 发光：${badSoyokokodaPiercingHighlightSeconds} 秒）：完全无视墙体，击杀弹道上的所有玩家。

§6主动技能【隐匿行踪】§r§2（冷却：${badSoyokokodaSkillCooldownSeconds} 秒）§r
 · 获得持续 ${badSoyokokodaVanishSeconds} 秒的隐身，隐身期间不隐藏手持物。
 · 隐身期间射击会立刻结束隐身。
§6【隐匿行踪·急行】§r
 · 在发光期间使用，则会立刻解除发光，获得 ${badSoyokokodaShortVanishSeconds} 秒隐身、${badSoyokokodaEscapeSpeedSeconds} 秒速度，并返还 50% 击杀冷却。
§6【隐匿行踪·代偿】§r
 · 若上次射击未命中玩家，则使用§6【隐匿行踪】§r将获得 ${badSoyokokodaCompensationBullets} 颗§b「马格南子弹」§r，且解除发光与隐身时间降低至 2.5 秒，不再获得速度，也不返还击杀冷却。结束后，按发光剩余时间 - 2.5 秒恢复发光。

——
职业设计：soyokokoda

### info.screen.roleid.bad_soyokokoda.simple

§c§l杀手阵营§r
初始携带§b「狙击枪」§r与§b「倍镜」§r。
命中 ${badSoyokokodaShieldBypassRange} 格以外的玩家时无视护盾，手持§b「狙击枪」§r时移速降低，射击后枪声全图可闻，并令自身发光。§b「狙击枪」§r击杀冷却 ${badSoyokokodaKillCooldownSeconds} 秒。
使用§b「马格南」§r作为弹药，各种§b「马格南」§r的效果不同，射击后的发光时间也不同。
§6主动技能【隐匿行踪】§r§2（冷却：${badSoyokokodaSkillCooldownSeconds} 秒）§r：
 · 隐身 ${badSoyokokodaVanishSeconds} 秒，不隐藏手持物。
 · 若在未空枪后发光期间使用，解除发光，获得 ${badSoyokokodaShortVanishSeconds} 秒隐身、${badSoyokokodaEscapeSpeedSeconds} 秒速度，返还击杀冷却 50% 。
 · 若空枪后使用，则获得§b「马格南子弹」§r，隐身时间降低至 2.5 秒，发光在隐身结束后恢复。

### skill.mozzarella.bad_soyokokoda.vanish

隐匿行踪

### skill.mozzarella.bad_soyokokoda.vanish_compensation

隐匿行踪·代偿

### skill.mozzarella.bad_soyokokoda.vanish_sprint

隐匿行踪·急行

### message.mozzarella.bad_soyokokoda.loaded

已装填：%s

### message.mozzarella.bad_soyokokoda.exposed

已暴露，被全图透视 %s 秒

### message.mozzarella.bad_soyokokoda.vanished

行踪已隐去 %s 秒

### message.mozzarella.bad_soyokokoda.escaped

高亮已抹除，速度提升 %s 秒

### message.mozzarella.bad_soyokokoda.compensation_ready

上一次未命中：§6【隐匿行踪·代偿】§r已就绪

### message.mozzarella.bad_soyokokoda.compensation

§6【代偿】§r：获得 %1$s 颗马格南，隐身与消高亮 %2$s 秒

### message.mozzarella.loose_soyokokoda.instinct_immune

直觉已无法锁定你（%s 秒）

### message.mozzarella.loose_soyokokoda.instinct_broken

开枪后直觉透视免疫失效

### skill.mozzarella.loose_soyokokoda.vanish_sprint

隐匿行踪·急行

### message.mozzarella.loose_soyokokoda.haste

急行：速度提升（%s 秒）

### announcement.star.role.saeki_miria

佐伯米莉亚

### announcement.star.goals.saeki_miria

交换身份，瞒天过海

### info.screen.roleid.saeki_miria

§a§l平民阵营§r

§6主动技能【互换】§r§2（花费：${saekiMiriaSkillCost} 金币 | 冷却：${saekiMiriaCooldownSeconds} 秒）§r
 · 对 ${saekiMiriaRange} 格以内、准心所指的玩家长按 [${key:ability}] 施法 ${saekiMiriaChargeSeconds} 秒，与其互换皮肤、位置、物品、职业与修饰符，持续 ${saekiMiriaSwapSeconds} 秒。
 · 施法期间，若目标移动、离开范围、准心移开或松开技能键，则§6【互换】§r中断，不计入冷却。
 · §6【互换】§r无视墙体阻挡，可隔墙与目标互换。
 · 互换结束后，双方强制换回、无视条件，§6【互换】§r进入冷却。
 · 互换期间若有一方死亡，则另一方永久保持当前状态，并会收到通知。
 · 互换成立后的 ${saekiMiriaSwapMuteSeconds} 秒内，双方无法说话。
 · 互换期间，新的佐伯米莉亚使用§6【互换】§r的效果变为令双方的互换提前结束。
 · 新的佐伯米莉亚按 [${key:sneak}] 与 [${key:ability}] 使用§6【互换】§r，则永久锁定当前状态，无法再换回。
§6【互换·未完成的心愿】§r
 · 本局累计死亡达 ${saekiMiriaWishDeaths} 人后，对着尸体使用§6【互换】§r，可牺牲自身与尸体互换。

——
职业设计：三四丶

——
§7相关配置：

互换物品：开
互换金币：关
【互换·未完成的心愿】保留原身份：关§r

### info.screen.roleid.saeki_miria.simple

§a§l平民阵营§r
§6主动技能【互换】§r§2（花费：${saekiMiriaSkillCost} 金币 | 冷却：${saekiMiriaCooldownSeconds} 秒）§r
 · 对 ${saekiMiriaRange} 格内准心所指的玩家长按 [${key:ability}] 施法 ${saekiMiriaChargeSeconds} 秒，与其互换皮肤、位置、物品、职业与修饰符 ${saekiMiriaSwapSeconds} 秒。
 · 可隔墙使用。
 · 互换期间若有一方死亡，另一方永久保持当前状态。
 · 互换成立后 ${saekiMiriaSwapMuteSeconds} 秒内双方无法说话。
§6【互换·未完成的心愿】§r
 · 本局累计死亡达 ${saekiMiriaWishDeaths} 人后，可对尸体使用§6【互换】§r。

### skill.mozzarella.miria.swap

互换

### skill.mozzarella.miria.swap.unusable

——

### message.mozzarella.miria.charging

§6【互换】§r：正在对 %1$s 施法，剩余 %2$s 秒

### message.mozzarella.miria.no_target

准心前方无可选目标

### message.mozzarella.miria.busy_target

目标正处于另一场互换

### message.mozzarella.miria.immune_target

目标的身份无法互换

### message.mozzarella.miria.locked_forever

身份已永久锁定，双方不再能够换回

### message.mozzarella.miria.target_gone

目标已离开，施法中断

### message.mozzarella.miria.target_moved

目标移动，施法中断

### message.mozzarella.miria.target_far

超出施法范围，施法中断

### message.mozzarella.miria.aim_lost

准心离开目标，施法中断

### message.mozzarella.miria.interrupted

施法中断

### message.mozzarella.miria.released

松开技能键，施法中断

### message.mozzarella.miria.no_money

金币不足，无法使用§6【互换】§r（需要 %s 金币）

### message.mozzarella.miria.cost_paid

§6【互换】§r花费 %s 金币

### message.mozzarella.miria.swapped_self

已与 %1$s 互换，%2$s 秒后换回

### message.mozzarella.miria.swapped_target

你被互换，%s 秒后换回，再按技能键可提前结束

### message.mozzarella.miria.ended

互换结束，双方已换回

### message.mozzarella.miria.ended_early

互换提前结束，双方已换回

### message.mozzarella.miria.permanent

对方死亡，已无法换回

### message.mozzarella.miria.stuck

对方离场，已无法换回

### message.mozzarella.miria.wish_not_ready

§6【未完成的心愿】§r尚不可用

### message.mozzarella.miria.penalty_limit

由于佐伯米莉亚存活，在佐伯米莉亚死亡或使用§6【互换·未完成的心愿】§r前，你无法使用杀手直觉且视野受限！

### message.mozzarella.miria.wish_used

§6【未完成的心愿】§r已使用

### message.mozzarella.miria.wish_corpse_gone

尸体的灵魂已经不在了

### message.mozzarella.miria.wish_target_gone

那名玩家已经不在场上

### message.mozzarella.miria.wish_done_self

§6【未完成的心愿】§r已了：你换回了 %s，自己倒在这里

### message.mozzarella.miria.wish_done_target

%s 用自己的命把你换了回来

### announcement.star.role.scene

稀音

### announcement.star.goals.scene

使用“镜头”记录场上的一切！

### info.screen.roleid.scene

§a§l平民阵营§r

初始携带§b「摄影车」§r；商店可购买§b「摄影车」§r、§b「遥控器」§r与§b「彩色相纸」§r。

 · 未骑乘§b「摄影车」§r时移动缓慢；§b「摄影车」§r被破坏时会收到通知。
 · 体力上限更低，理智下降速度更慢。

§6主动技能【回收】§r§2（冷却：${sceneRecallCooldownSeconds} 秒）§r
 · 收回遥控范围内最近的§b「摄影车」§r。
 · 被回收的§b「摄影车」§r再部署冷却 ${sceneRedeployCooldownSeconds} 秒。

——
职业设计：小雨

### info.screen.roleid.scene.simple

§a§l平民阵营§r
初始携带§b「摄影车」§r；商店可购买§b「摄影车」§r、§b「遥控器」§r与§b「彩色相纸」§r。
 · 未骑乘§b「摄影车」§r时移动缓慢、体力上限更低，理智下降速度更慢。
§6主动技能【回收】§r§2（冷却：${sceneRecallCooldownSeconds} 秒）§r
 · 收回遥控范围内最近的§b「摄影车」§r。
 · 被回收的§b「摄影车」§r再部署冷却 15 秒。

### skill.mozzarella.scene.recall

回收

### star.story.role.scene

摄影师稀音，行动较为缓慢，擅长通过“镜头”小车来勘察战场，传达图像信息。不善言辞，喜欢雨天，最近受邀前来为魔女岛等地提供地形考察与战场侦察等服务。

在魔女岛生活期间，她似乎对擅长画画的诺亚格外关注。

### message.mozzarella.rc_car.max_reached

同时最多部署 %s 台摄影车

### message.mozzarella.rc_car.redeploy_cooldown

摄影车再部署冷却中

### message.mozzarella.rc_car.no_car

遥控距离内没有你的摄影车

### message.mozzarella.rc_car.too_far

摄影车超出遥控距离

### message.mozzarella.rc_car.photo_taken

咔嚓——

### message.mozzarella.rc_car.no_film

没有相纸，手持彩色相纸右键摄影车装填

### message.mozzarella.rc_car.film_loaded

已装填相纸（%s / %s）

### message.mozzarella.rc_car.film_full

相纸已满（%s）

### message.mozzarella.rc_car.destroyed_notify

你的摄影车被破坏

### message.mozzarella.rc_car.despawn_notify

你的摄影车已到期销毁

### message.mozzarella.rc_car.despawn_countdown

摄影车将在 %s 秒后销毁

### message.mozzarella.rc_car.no_ride_role

仅稀音可骑乘摄影车

### message.mozzarella.rc_car.no_retrieve_role

无法取出照片，仅稀音可从摄影车取出

### message.mozzarella.scene.recall_none

遥控距离内没有可回收的摄影车

### hud.mozzarella.rc_car.controlling

■ 遥控中 ■

### hud.mozzarella.rc_car.hint

[${key:forward}] / [${key:back}] 前进后退 · [${key:left}] / [${key:right}] 转向 · [${key:attack}] 拍照 · [${key:use}] 销毁 · 滚轮变焦 · [${key:sneak}] 退出

### hud.mozzarella.rc_car.film

相纸：%s

### hud.mozzarella.rc_car.zoom

焦距：× %s

### announcement.star.role.meituan

外卖员

### announcement.star.goals.meituan

你好，你的外卖

### announcement.star.win.meituan

外卖员跟随他的大客户一并获胜！

### star.story.role.meituan

马苏里拉外卖，使命必达！！

### info.screen.roleid.meituan

§e§l中立阵营§r

场上存在外卖员时，其他玩家获得§b「订单机」§r；外卖员本人开局自带一把§b「接单机」§r（商店另售一份备用）。

§b「订单机」§r
 · 使用§b「订单机」§r下单，价格为其职业商店价格的 ${meituanDiscountPercent}% ，向下取整后四舍五入到 5 的倍数。
 · 每位玩家都能下单§b「食物」§r与§b「饮品」§r。
 · 玩家已有订单时，无法再次下单。
 · 订单完成后，§b「订单机」§r进入 ${meituanOrderMachineCooldownSeconds} 秒冷却。
 · 仅能购买 1 次、购买即生效、已有时无法购买的商品，无法通过§b「订单机」§r下单。

§e【职业操守】§r
 · 有进行中订单时，外卖员无法被击杀；无订单时照常被击杀。
 · 一旦拒绝订单，职业操守就此失去，不再免疫死亡。

§e【拒单】§r
 · 当最佳顾客的完成订单总价达到 ${meituanRejectOrderMinAmount} 金币后，可拒绝其以外顾客的订单。
 · 顾客下单后会收到提醒与音效；外卖员手持§b「接单机」§r按 [${key:use}] 打开接单机窗口，可在其中接单或拒单（窗口同时列出已接取与未接取；空手不再能接单）。
 · 拒单时按配置退还顾客的金币，但外卖员会失去职业操守。
 · 有职业操守时被攻击，会被送回出生房间，且此后不再接攻击者所属阵营的订单。

§e【保密发货】§r
 · 有顾客下单后，外卖员透视该玩家：未取货为白色轮廓，已取货为黄色轮廓。
 · 常规订单：获得§b「货物」§r，须将§b「货物」§r交付至对应顾客。
 · 食物 / 饮品订单：须自行去托盘取货，并将取到的货交付至对应顾客。
 · 右键点击顾客，§b「货物」§r拆封并进入顾客物品栏最左侧空位；顾客物品栏已满时无法收货。
 · 顾客实付金额 × 报酬百分比（${meituanRewardPercent}% ）在交付后进账。

§b「货物」§r
 · 手持§b「货物」§r，对顾客按 [${key:use}] 交付。
 · 非外卖员玩家可按 [${key:use}] 拆开§b「货物」§r，获得其中的物品；若对着其他玩家拆开，则将物品给予目标玩家。

§e【超时】§r
 · 接单后获得 ${meituanOrderBaseSeconds} 秒基础配送时间，常规订单每单增加 ${meituanOrderPerOrderSeconds} 秒，食物 / 饮品订单每单增加 10 秒。
 · 外卖超时后每秒扣除 ${meituanOvertimePenaltyCoins} 金币，连续超时下每次扣款递增 ${meituanOvertimePenaltyEscalation} 金币；无金币时，外卖员死亡。

§b「外卖摩托」§r§2（售价：${meituanMotorcyclePrice} 金币）§r
 · 按 [${key:use}] 放置，移速高于玩家疾跑。
 · 每名外卖员最多放置 ${meituanMotorcycleMaxCount} 辆。

胜利条件：跟随§b「完成订单总价最高」§r的最佳顾客获胜；未完成任何订单，或外卖员死亡，则无法获胜。

——
职业设计：樱河

——
§7相关配置：

重复下单：${meituanAllowRepeatOrders}
配送时间独立计时：${meituanIndependentDeliveryTime}
超时扣款叠加：${meituanOvertimePenaltyStacks}
送单时可被击杀：${meituanKillableWhileDelivering}
得知下单顾客名：${meituanKnowCustomer}
订单列表显示距离：${meituanShowDeliveryDistance}
订单作废令「订单机」进入冷却：${meituanVoidOrderCooldown}
无人下单胜利：${meituanWinWithNoOrders}
隐藏货物信息：${meituanHideGoodsInfo}
杀手直觉中高亮外卖员：${meituanInstinctHighlight}

「外卖摩托」可被其他职业骑乘：${meituanMotorcycleOthersCanRide}§r

### info.screen.roleid.meituan.simple

§e§l中立阵营§r
§e【职业操守】§r
 · 身负订单且保有职业操守时不会死亡，掉车或挂机除外；无订单时可被击杀。
 · 有职业操守时被攻击，会被送回出生房间，且此后不再接攻击者所属阵营的订单。
 · 拒绝订单会失去职业操守。
§e【接单】§r
 · 其他玩家用§b「订单机」§r下单，价格为其职业商店价格的 ${meituanDiscountPercent}% 。
 · 外卖员自带一把§b「接单机」§r，手持按 [${key:use}] 打开窗口接单或拒单。
§e【配送】§r
 · 接单后获得 ${meituanOrderBaseSeconds} 秒基础配送时间，常规订单每单增加 ${meituanOrderPerOrderSeconds} 秒。
 · 超时每秒扣 ${meituanOvertimePenaltyCoins} 金币、连续超时逐次递增；无金币时死亡。
 · 交付§b「货物」§r给对应顾客后，按实付金额 × 25% 进账。
§e【外卖摩托】§r§2（售价：250 金币）§r
 · 每名外卖员最多放置 ${meituanMotorcycleMaxCount} 辆。
胜利条件：跟随§b「完成订单总价最高」§r的最佳顾客获胜。

### message.mozzarella.meituan.not_enough_coins

金币不足，下单失败

### message.mozzarella.meituan.order_placed

下单成功：%s（花费 %s 金币），外卖员配送中

### message.mozzarella.meituan.new_order

有新的外卖订单

### message.mozzarella.meituan.tray_empty

托盘上没有可取的货物

### message.mozzarella.meituan.picked_up

已取货：%s

### message.mozzarella.meituan.delivered

已交付 %s：%s（货款 %s 金币入账）

### message.mozzarella.meituan.delivered_hidden

已交付 %s（货款 %s 金币入账）

### message.mozzarella.meituan.order_request

新订单请求：%s（%s 金币），已弹出接单界面

### message.mozzarella.meituan.order_waiting

已下单，等待外卖员接单

### message.mozzarella.meituan.order_rejected

外卖员拒绝了你的订单

### message.mozzarella.meituan.integrity_lost

你已失去职业操守，不再免疫死亡

### message.mozzarella.meituan.integrity_lost_tip

你不再具备§e【职业操守】§r

### message.mozzarella.meituan.faction_banned

你遭到 %s 玩家的攻击，不再接该阵营的订单

### message.mozzarella.meituan.integrity_death_room

你被 %s 击杀，已被送回出生房间

### faction.mozzarella.meituan.innocent

乘客阵营

### faction.mozzarella.meituan.neutral

§e§l独立中立阵营§r

### faction.mozzarella.meituan.neutral_killer

杀手方中立阵营

### faction.mozzarella.meituan.killer

§c§l杀手阵营§r

### faction.mozzarella.meituan.vigilante

义警阵营

### faction.mozzarella.meituan.unknown

未知阵营

### message.mozzarella.meituan.received

外卖到了：%s

### message.mozzarella.meituan.overtime_penalty

外卖超时，扣除 %s 金币

### message.mozzarella.meituan.overtime_death

超时罚金扣光了你的金币

### message.mozzarella.meituan.refund

订单作废，退款 %s 金币

### message.mozzarella.meituan.customer_inventory_full

顾客无法接收物品

### message.mozzarella.meituan.my_inventory_full

背包已满，无法接收物品

### message.mozzarella.meituan.cant_order_self

外卖员无法使用订单机

### message.mozzarella.meituan.machine_dead

订单机没有信号，外卖员已不在线

### message.mozzarella.meituan.safe_time_blocked

安全时间内无法使用订单机

### message.mozzarella.meituan.motorcycle_meituan_only

仅外卖员可骑乘外卖摩托

### message.mozzarella.meituan.motorcycle_max

你最多仅能放置 %s 辆摩托

### message.mozzarella.meituan.order_pending

已有一笔订单配送中，当前无法再次下单

### message.mozzarella.meituan.machine_cooldown

订单机冷却中，剩余 %s 秒

### message.mozzarella.meituan.wrong_customer

目标不是此货物的顾客

### message.mozzarella.meituan.goods_right_customer

货物应当交给正确的顾客

### message.mozzarella.meituan.cant_open_goods

你的职业操守使你不愿这么做

### message.mozzarella.meituan.empty_goods

货箱是空的

### message.mozzarella.meituan.opened_goods

已拆开货箱，获得 %s

### message.mozzarella.meituan.gave_goods

已将货物交给 %s：%s

### message.mozzarella.meituan.received_goods

%s 给了你一件货物：%s

### message.mozzarella.meituan.not_ready_goods

货物未准备

### hud.mozzarella.meituan.order_line

%s · %s · %s · %s 秒

### hud.mozzarella.meituan.order_line_dist

%s · %s · %s · %s 秒 · %s

### hud.mozzarella.meituan.anonymous_customer

匿名顾客

### hud.mozzarella.meituan.ready

已备货

### hud.mozzarella.meituan.awaiting_pickup

待取货

### hud.mozzarella.meituan.unknown_goods

未知货物

### hud.mozzarella.meituan.top_customer

最佳顾客：%s（%s 金币）

### screen.mozzarella.order_machine

订单机

### screen.mozzarella.order_machine.empty

没有可下单的物品

### screen.mozzarella.meituan.order_request

新订单请求

### screen.mozzarella.meituan.order_board

接单机

### screen.mozzarella.meituan.pending_header

待接取（%s）

### screen.mozzarella.meituan.pending_empty

暂无可接的订单

### screen.mozzarella.meituan.pending_line

%1$s · %2$s · %3$s 金币 · 剩余%4$s 秒

### screen.mozzarella.meituan.active_header

已接取（%s）

### screen.mozzarella.meituan.active_empty

手上没有进行中的订单

### screen.mozzarella.meituan.goods_unknown

待取货

### item.mozzarella.order_acceptor

接单机

### item.mozzarella.order_acceptor.desc

外卖员的订单管理器。
手持右键打开接单机，查看当前的所有订单。

### screen.mozzarella.meituan.customer

顾客：%s

### screen.mozzarella.meituan.price

金额：%s 金币

### screen.mozzarella.meituan.kind

种类：%s

### gui.mozzarella.meituan.accept

接单

### gui.mozzarella.meituan.reject

拒单

### message.mozzarella.worm.take_control

你变成了区

### hud.mozzarella.worm.controlling

控制中：区

### hud.mozzarella.worm.hint

[${key:forward}] 前进 · [${key:left}] / [${key:right}] 转向 · [${key:jump}] 跳跃 · [${key:sneak}] 停止当区

### announcement.star.modifier.upside_down

倒吊人

### info.screen.modifier.upside_down

啊~~~倒吊人！！！

你的模型上下颠倒。

### announcement.star.modifier.wei

卫！

### info.screen.modifier.wei

想卫了……

你佩戴卫戍协议中的表情面具，面具在黑暗中可被看见。

### announcement.star.modifier.worm

区

### info.screen.modifier.worm

！？区区？！

死亡后，会在死亡地点留下只顶着你脑袋的§b「区」§r，你可以操控它。
操控方式：[W] 前进、[A] / [D] 转向、[空格] 跳跃、[Shift] 停止当§b「区」§r。

§b「区」§r受到攻击后将死亡。

停止当§b「区」§r或玩家离开游戏后，§b「区」§r消失。
§b「区」§r状态下，仍被视作死亡状态。

### message.mozzarella.vote.started

角色投票开始，请在窗口中投票

### message.mozzarella.vote.submitted

已提交投票

### message.mozzarella.vote.finished

角色投票结束：共 %s 人投票，%s 个角色获得权重提升

### screen.mozzarella.vote.title

角色投票

### screen.mozzarella.vote.hint

每栏上限：狼×1　警×1　中立×1　平民×3，可不选满

### screen.mozzarella.vote.confirm

确认投票

### screen.mozzarella.vote.category.killer

§e【狼】§r已选：%s/%s

### screen.mozzarella.vote.category.police

§e【警】§r已选：%s/%s

### screen.mozzarella.vote.category.neutral

§e【中立】§r已选：%s/%s

### screen.mozzarella.vote.category.civilian

§e【平民】§r已选：%s/%s

### screen.mozzarella.poll.title

职业投票

### screen.mozzarella.poll.subtitle

共 %1$s 份投稿 · %2$s 人已投票

### screen.mozzarella.poll.subtitle_hidden

共 %s 份投稿 · 投票期间不公开票数

### screen.mozzarella.poll.detail

详情

### screen.mozzarella.poll.vote

投这一票

### screen.mozzarella.poll.unvote

取消这一票

### screen.mozzarella.poll.picked

已投

### screen.mozzarella.poll.field.story

职业故事

### screen.mozzarella.poll.field.mood

心情类型

### screen.mozzarella.poll.field.stamina

体力

### screen.mozzarella.poll.field.new_items

新增物品

### screen.mozzarella.poll.field.start_items

初始物品

### screen.mozzarella.poll.field.shop

商店物品

### screen.mozzarella.poll.field.coins

初始金币

### screen.mozzarella.poll.field.income

被动收入

### screen.mozzarella.poll.field.pool

占用阵营池数量

### screen.mozzarella.poll.field.max_spawn

最大刷新数量

### screen.mozzarella.poll.field.transformable

是否被其他职业变换

### screen.mozzarella.poll.field.exclusive

互斥职业

### screen.mozzarella.poll.field.bound

绑定职业

### screen.mozzarella.poll.field.maps

限定地图

### screen.mozzarella.poll.field.min_players

最小玩家门槛

### screen.mozzarella.poll.field.goal

职业目标

### screen.mozzarella.poll.field.description

职业描述

### screen.mozzarella.poll.faction.all

全部

### screen.mozzarella.poll.faction.killer

杀手

### screen.mozzarella.poll.faction.sheriff

警长

### screen.mozzarella.poll.faction.innocent

平民

### screen.mozzarella.poll.faction.neutral

中立

### screen.mozzarella.poll.faction.killer_neutral

杀手方中立

### screen.mozzarella.poll.faction.bound

绑定职业

### screen.mozzarella.poll.faction.killer.short

杀手

### screen.mozzarella.poll.faction.sheriff.short

警长

### screen.mozzarella.poll.faction.innocent.short

平民

### screen.mozzarella.poll.faction.neutral.short

中立

### screen.mozzarella.poll.faction.killer_neutral.short

杀中

### screen.mozzarella.poll.faction.bound.short

绑定

### screen.mozzarella.poll.search

搜索…

### screen.mozzarella.poll.sort.votes

按票数排序

### screen.mozzarella.poll.sort.name

按名称排序

### screen.mozzarella.poll.submit

已保存

### screen.mozzarella.poll.submit_dirty

提交投票

### screen.mozzarella.poll.votes_left

剩余 %s 票

### screen.mozzarella.poll.unit

票

### screen.mozzarella.poll.hint

左键投票／再点取消 · 右键或点§b「详情」§r看投稿全文 · 关窗只存草稿，点§b「提交投票」§r并确认后才计票

### screen.mozzarella.poll.no_match

没有符合条件的投稿

### screen.mozzarella.poll.no_votes_left

每人只有 %s 票，需先取消一票再投

### screen.mozzarella.poll.cannot.confirmed

你已经确认过这轮投票了，票数不能再改

### screen.mozzarella.poll.cannot.ended

本轮投票已经结束，不能再改票

### screen.mozzarella.poll.cannot.admin

投票管理员不参与投票，只能查看结果与结束投票

### screen.mozzarella.poll.result

结果

### screen.mozzarella.poll.result.title

投票结果

### screen.mozzarella.poll.result.subtitle

已确认 %1$s 人 · 每人 %2$s 票

### screen.mozzarella.poll.result.hidden

本轮结果暂不可见：先确认自己的票，或等投票管理员结束投票

### screen.mozzarella.poll.result.empty

还没有已确认的票。

### screen.mozzarella.poll.result.no_voters

每个选项是谁投的，只有投票管理员能看到

### screen.mozzarella.poll.confirm.title

确认投票？

### screen.mozzarella.poll.confirm.message

确认后立即计入统计，并且不能再改票

### screen.mozzarella.poll.confirm.ok

确认并计票

### screen.mozzarella.poll.submitted

已确认

### screen.mozzarella.poll.ended

投票已结束

### screen.mozzarella.poll.admin

投票管理员

### screen.mozzarella.poll.tag.admin

投票管理员

### screen.mozzarella.poll.tag.confirmed

已确认

### screen.mozzarella.poll.tag.ended

投票已结束

### message.mozzarella.poll.saved

投票已保存为草稿（%s 票），确认后才计入统计

### message.mozzarella.poll.confirmed

已确认并计入统计（%s 票），不能再改票

### message.mozzarella.poll.already_confirmed

你已经确认过了，不能再改票

### message.mozzarella.poll.ended

本轮投票已结束

### message.mozzarella.poll.admin_no_vote

投票管理员不能参与投票，只能查看与结束投票

### message.mozzarella.version.mismatch

[Mozzarella] 你的版本是 %1$s，服务器是 %2$s。版本不一致时新职业可能缺贴图与文本，部分功能不生效且不会报错，请换成与服务器相同的版本。

### message.mozzarella.version.client_missing

[Mozzarella] 你没有安装 Mozzarella，或版本过旧。服务器版本为 %s。

### toast.mozzarella.version.title

Mozzarella 的版本不一致！

### toast.mozzarella.version.desc

你的版本 %1$s / 服务器版本 %2$s

### item.mozzarella.fate_guidance

命运的指引

### item.mozzarella.fate_guidance.desc

右键选择杀手或杀手方中立阵营玩家，向其发出互换邀请。
对方接受后，双方互换职业，获得互换奖励金币，且§6【宿命回响】§r使用次数增加1次。
由§e【你有我有】§r的累计转账补发，或在§6【宿命回响】§r者死亡时补发。

### item.mozzarella.fate_guidance_invite

命运的指引？

### item.mozzarella.fate_guidance_invite.desc

命运少女赠予了你互换命运的邀请函。
手持右键接受，与她无视距离互换。

### screen.mozzarella.haiqing.guidance_select

选择 1 名杀手同伙

### message.mozzarella.haiqing.guidance_no_target

场上没有可邀请的杀手同伙

### message.mozzarella.haiqing.guidance_not_held

未持有§b「命运的指引」§r

### message.mozzarella.haiqing.guidance_invite_title

命运少女赠予你互换命运的邀请函

### message.mozzarella.haiqing.guidance_invite_got

收到§b「命运的指引？」§r，手持右键接受互换

### message.mozzarella.haiqing.guidance_invite_sent

互换邀请已发给 %s，等待对方接受

### message.mozzarella.haiqing.guidance_invite_expired

邀请已失效

### message.mozzarella.haiqing.guidance_reward

互换达成：获得 %s 金币

### item.mozzarella.shadow_bayonet

暗仪刺刀

### item.mozzarella.shadow_bayonet.desc

长按右键遁入暗影。
期间穿过其他玩家可施加暗影标记。

### item.mozzarella.shadow_bayonet.uses

还能遁影 %s / %s 次

### item.mozzarella.birthright

长子名分

### item.mozzarella.birthright.desc

持有即生效：接触范围更大、2 层标记即致死、遁影结束留下黑烟。

### item.mozzarella.coco_photo

自拍照

### item.mozzarella.coco_photo.desc

可以贴在任何地方。
令观察者成为观众。

### item.mozzarella.rc_car

“镜头”

### item.mozzarella.rc_car.desc

右键部署，可被破坏。
对摄影车右键骑乘，累计骑乘 60 秒后销毁。
潜行时对摄影车右键取出照片。

### item.mozzarella.rc_remote

遥控器

### item.mozzarella.rc_remote.desc

右键遥控最近的在摄影车，范围 32 格。
遥控方式：
W 前进、S 后退、AD 转向。
左键消耗彩色相纸摄影，右键销毁。

### item.mozzarella.fake_revolver

伪装左轮手枪

### item.mozzarella.fake_revolver.desc

“利用它，见证同类残杀发生的瞬间。”

### item.mozzarella.fake_revolver.desc2

可丢弃，丢弃后无法被任何玩家拾取。

### item.mozzarella.sprite.effect.empty

雪碧

### item.mozzarella.sprite.desc1

“透心凉，心飞扬。”

### item.mozzarella.sprite.desc2

可以完成“喝点东西”任务。

### item.mozzarella.qiaolezi

巧乐兹

### item.mozzarella.hamburger

汉堡

### item.mozzarella.hamburger.desc

为什么不吃个超大的汉堡呢？

### item.mozzarella.qiaolezi.desc1

“美好青春力，一起巧乐兹。”

### item.mozzarella.qiaolezi.desc2

可以完成“吃点东西”任务。

### item.mozzarella.grapple_hook

钩索

### item.mozzarella.grapple_hook.desc

右键向前射出钩索，射程 10 格。
命中方块或玩家后，获得水平面上的力，将自身拉向目标点。
冷却 15 秒。

### item.mozzarella.greatsword

大剑

### item.mozzarella.greatsword.desc

近战武器，长按右键蓄力，松开挥剑。
攻击距离随蓄力时间增加，初始 2 格，上限 6 格，蓄力 1.6 秒时达到上限。
蓄力时间达到 0.8 秒后，才能击杀目标。
蓄力时间至多 4.6 秒，超过后因疲惫放下大剑，不进行攻击。
击杀冷却 20 秒。

### item.mozzarella.fake_gun

伪造枪

### item.mozzarella.fake_food

伪造食物

### item.mozzarella.fake_food.desc

手持右键目标，从背包里把食物或饮品掉包为赝品；
食用赝品只会听见一声嗤笑、眼前一黑，并减少大量理智。

### item.mozzarella.deception

欺诈

### item.mozzarella.deception.desc

伪造家初始携带道具。
与场上的§b「伪造玩家」§r互换位置与皮肤 15 秒。

### item.mozzarella.nowhere_to_run

无处可逃

### item.mozzarella.nowhere_to_run.desc

购买后无视显形窗口限制，立刻显形。

### item.mozzarella.silenced_magnum

消音马格南

### item.mozzarella.silenced_magnum.desc

枪声只在小范围内可闻，射击后不会高亮。

### item.mozzarella.piercing_magnum

穿墙马格南

### item.mozzarella.piercing_magnum.desc

无视墙体，击杀枪线上的所有玩家，射击后高亮时间延长。

### item.mozzarella.penetrating_magnum

贯穿马格南

### item.mozzarella.penetrating_magnum.desc

可贯穿 1 位目标，至多同时击杀 2 位玩家。

### item.mozzarella.desperate_magnum

亡命马格南

### item.mozzarella.desperate_magnum.desc

贯穿人数无上限，可击杀同一条枪线上的所有玩家，但无法贯穿墙体。

### item.mozzarella.explosive_magnum

爆破马格南

### item.mozzarella.explosive_magnum.desc

命中墙体或玩家后爆炸，爆炸效果与手榴弹相同。

### item.mozzarella.magnum.reload_hint

手持狙击枪时按R装填，优先装填副手栏的弹药。

### item.mozzarella.fake_gun.desc

右键只发出枪声与枪口火焰，随后消耗。
开火后数秒内，其他玩家眼中你仍举着伪造枪。

### item.mozzarella.fake_gun.desc2

可丢弃，且只有伪造家本人能够拾取。

### item.mozzarella.order_machine

订单机

### item.mozzarella.order_machine.desc

右键打开订单界面，以折扣价购买职业商店内的物品，或下单食物与饮品。

### item.mozzarella.motorcycle

外卖摩托

### item.mozzarella.motorcycle.desc

右键放置，移速高于玩家疾跑，仅外卖员能够骑乘。

### item.mozzarella.meituan_goods

货物

### item.mozzarella.meituan_goods.desc

外卖员正在配送的货物，交付对应订单后消失。

### item.mozzarella.meituan.food

食物

### item.mozzarella.meituan.drink

饮品

### item.mozzarella.meituan.shop

常规商品

### entity.mozzarella.livestream

直播设备

### entity.mozzarella.rc_car

摄影车

### entity.mozzarella.grapple_hook

钩索

### entity.mozzarella.faker_dummy

伪造玩家

### entity.mozzarella.rainbow_worm

彩虹蛆

### entity.mozzarella.bug_worm

Bug蛆

### config.mozzarella.group.civilian

平民阵营

### config.mozzarella.group.vigilante

警长阵营

### config.mozzarella.group.killer

杀手阵营

### config.mozzarella.group.killer_neutral

杀手方中立阵营

### config.mozzarella.group.independent_neutral

独立中立阵营

### config.mozzarella.group.modifier

修饰符

### config.mozzarella.group.other

其它

### config.mozzarella.current_value

当前值：%s

### config.mozzarella.search_hint

搜索配置...

### config.mozzarella.save

保存并关闭

### config.mozzarella.reset

恢复默认

### config.mozzarella.empty

分类为空

### config.mozzarella.no_result

无匹配结果

### config.mozzarella.local_only

仅本机

### config.mozzarella.hint

修改即时生效于本机；点「保存并关闭」上传服务器（OP）并广播全服

### config.mozzarella.on

开

### config.mozzarella.off

关

### config.mozzarella.color_title

调色（R/G/B）

### config.mozzarella.color_ok

确定

### config.mozzarella.color_click

点击调整

### config.mozzarella.confirm_save_title

有未保存的修改

### config.mozzarella.confirm_save_message

是否保存本次修改？

### config.mozzarella.confirm_save_yes

保存并退出

### config.mozzarella.confirm_save_no

不保存退出

### config.mozzarella.confirm_reset_title

恢复默认

### config.mozzarella.confirm_reset_message

将把全部配置恢复为默认值，且需要再次点「保存并关闭」才会生效。

### config.mozzarella.confirm_reset_yes

恢复默认

### config.mozzarella.confirm_reset_no

取消

### text.autoconfig.mozzarella.title

Mozzarella 职业配置

### text.autoconfig.mozzarella.category.fanny

古怪神探

### text.autoconfig.mozzarella.option.fannyMischiefCooldownSeconds

麻烦制造者：冷却

### text.autoconfig.mozzarella.option.fannyMischiefCooldownSeconds.@Tooltip

【麻烦制造者】的冷却时长。
范围：0~300。默认：60。

### text.autoconfig.mozzarella.option.fannyDonatePerTask

慷慨解囊：每次转账

### text.autoconfig.mozzarella.option.fannyDonatePerTask.@Tooltip

每完成一个任务，从自身余额转给收款人的金币。
0 = 关闭转账机制。
范围：0~200。默认：5。

### text.autoconfig.mozzarella.option.fannyAwakenThreshold

慷慨解囊：觉醒门槛

### text.autoconfig.mozzarella.option.fannyAwakenThreshold.@Tooltip

累计转出多少金币后【麻烦制造者】觉醒。
觉醒前技能照常触发，仅随机抽取一项。
0 = 开局即觉醒。
范围：0~1000。默认：50。

### text.autoconfig.mozzarella.option.fannyChoiceTimeoutSeconds

二选一：等待时间

### text.autoconfig.mozzarella.option.fannyChoiceTimeoutSeconds.@Tooltip

觉醒后二选一的等待时间，超时由服务端代为选择。
范围：1~120。默认：10。

### text.autoconfig.mozzarella.option.fannyDonateRevealSender

慷慨解囊：公开转账人

### text.autoconfig.mozzarella.option.fannyDonateRevealSender.@Tooltip

收款人是否知晓转账来源。
开：显示转账人。
关：匿名转账。
默认：关。

### text.autoconfig.mozzarella.option.fannyWeightNoisemaker

震耳欲聋：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightNoisemaker.@Tooltip

【震耳欲聋】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightStar

耀眼夺目：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightStar.@Tooltip

【耀眼夺目】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightGhost

隐匿调查：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightGhost.@Tooltip

【隐匿调查】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightHoanMeirin

气功：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightHoanMeirin.@Tooltip

【气功】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightAthlete

疾走：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightAthlete.@Tooltip

【疾走】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightClockmaker

天降神兵：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightClockmaker.@Tooltip

【天降神兵】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightMaidSakuya

幻世：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightMaidSakuya.@Tooltip

【幻世「The World」】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightSpellbreaker

服务器BUG：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightSpellbreaker.@Tooltip

【服务器BUG】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightTrapper

雷区：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightTrapper.@Tooltip

【雷区】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightWindYaose

噤声：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightWindYaose.@Tooltip

【噤声】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightExampler

全员内卷：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightExampler.@Tooltip

【全员内卷】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightLightning

天崩地裂：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightLightning.@Tooltip

【天崩地裂】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyWeightHeavenlyGift

天降之物：抽取权重

### text.autoconfig.mozzarella.option.fannyWeightHeavenlyGift.@Tooltip

【天降之物】在技能事件池中的抽取权重。
0 = 不抽取。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fannyHeavenlyGiftMoney

天降之物：发放金币

### text.autoconfig.mozzarella.option.fannyHeavenlyGiftMoney.@Tooltip

【天降之物】给每名存活玩家发放的金币。
汉堡固定一个，不受此项影响。
范围：0~200。默认：30。

### text.autoconfig.mozzarella.option.fannyGlobalNoisemaker

震耳欲聋：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalNoisemaker.@Tooltip

【震耳欲聋】是否对全场玩家生效。
开：全场玩家一同触发。
关：仅以古怪神探为施法者触发。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalStar

耀眼夺目：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalStar.@Tooltip

【耀眼夺目】是否对全场玩家生效。
开：全场玩家一同触发。
关：仅以古怪神探为施法者触发。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalGhost

隐匿调查：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalGhost.@Tooltip

【隐匿调查】是否对全场玩家生效。
开：全场存活玩家一同隐身。
关：仅古怪神探隐身。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalHoanMeirin

气功：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalHoanMeirin.@Tooltip

【气功】是否对全场玩家生效。
开：全场存活玩家一同飘浮。
关：仅古怪神探飘浮。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalAthlete

疾走：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalAthlete.@Tooltip

【疾走】是否对全场玩家生效。
开：全场存活玩家一同获得加速。
关：仅古怪神探获得加速。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalTrapper

雷区：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalTrapper.@Tooltip

【雷区】是否对全场玩家生效。
开：全场存活玩家各自放置地雷。
关：仅以古怪神探为施法者触发。
默认：开。

### text.autoconfig.mozzarella.option.fannyGlobalLightning

天崩地裂：全局生效

### text.autoconfig.mozzarella.option.fannyGlobalLightning.@Tooltip

【天崩地裂】是否对全场玩家生效。
开：全场存活玩家各遭雷劈。
关：仅古怪神探遭雷劈。
默认：开。

### text.autoconfig.mozzarella.option.fannyGhostDurationSeconds

隐匿调查：隐身时长

### text.autoconfig.mozzarella.option.fannyGhostDurationSeconds.@Tooltip

【隐匿调查】隐身效果的持续时间。
范围：1~120。默认：8。

### text.autoconfig.mozzarella.option.fannyHoanMeirinDurationTicks

气功：飘浮时长

### text.autoconfig.mozzarella.option.fannyHoanMeirinDurationTicks.@Tooltip

【气功】飘浮I效果的持续时间，单位为刻。
范围：1~200。默认：20。

### text.autoconfig.mozzarella.option.fannyAthleteDurationSeconds

疾走：加速时长

### text.autoconfig.mozzarella.option.fannyAthleteDurationSeconds.@Tooltip

【疾走】速度V效果的持续时间。
范围：1~120。默认：20。

### text.autoconfig.mozzarella.option.fannySnareDelayTicks

雷区：激活延迟

### text.autoconfig.mozzarella.option.fannySnareDelayTicks.@Tooltip

【雷区】地雷放置后到激活的延迟时间，单位为刻。
范围：1~600。默认：100。

### text.autoconfig.mozzarella.option.fannySnareDurationTicks

雷区：禁锢时长

### text.autoconfig.mozzarella.option.fannySnareDurationTicks.@Tooltip

【雷区】地雷触发后的禁锢时间，单位为刻。
范围：1~200。默认：60。

### text.autoconfig.mozzarella.option.fannySnareActiveSeconds

雷区：持续时长

### text.autoconfig.mozzarella.option.fannySnareActiveSeconds.@Tooltip

【雷区】地雷激活后的持续时间。
范围：10~300。默认：60。

### text.autoconfig.mozzarella.option.fannySilenceDurationSeconds

服务器BUG：沉默时长

### text.autoconfig.mozzarella.option.fannySilenceDurationSeconds.@Tooltip

【服务器BUG】沉默技能与背包的持续时间。
范围：1~120。默认：30。

### text.autoconfig.mozzarella.category.haiqing

命运少女

### text.autoconfig.mozzarella.option.haiqingSwapHoldSeconds

命运的指引：长按时长

### text.autoconfig.mozzarella.option.haiqingSwapHoldSeconds.@Tooltip

§b<命运的指引>§r互换所需的持续长按时间。
范围：1~30。默认：6。

### text.autoconfig.mozzarella.option.haiqingTraumaDeathSeconds

命运创伤：处死阈值

### text.autoconfig.mozzarella.option.haiqingTraumaDeathSeconds.@Tooltip

命运少女在场但无击杀能力队友时，创伤者累计该时长后死亡。
期间出现队友则暂停并重置计时。
范围：1~120。默认：30。

### text.autoconfig.mozzarella.option.haiqingTraumaColor

命运创伤：直觉高亮色

### text.autoconfig.mozzarella.option.haiqingTraumaColor.@Tooltip

创伤者在杀手直觉中的高亮颜色。
默认：命运少女淡蓝加深（#4682B4）。

### text.autoconfig.mozzarella.option.haiqingSwapSoundRadius

命运的指引：音效半径

### text.autoconfig.mozzarella.option.haiqingSwapSoundRadius.@Tooltip

互换成功音效的作用半径。
0 = 仅互换双方可闻。
范围：0~64。默认：0。

### text.autoconfig.mozzarella.option.haiqingStartCoins

你有我有：初始金币

### text.autoconfig.mozzarella.option.haiqingStartCoins.@Tooltip

命运少女开局发放的初始金币，仅在开局分配身份时发放。
范围：0~1000。默认：120。

### text.autoconfig.mozzarella.option.haiqingTransferCoins

你有我有：队友到账金额

### text.autoconfig.mozzarella.option.haiqingTransferCoins.@Tooltip

每次成功转账时队友实际收到的金币，和命运少女自己的净收入分别配置。
范围：0~500。默认：10。

### text.autoconfig.mozzarella.option.haiqingTransferNetIncome

命运少女转账净收入

### text.autoconfig.mozzarella.option.haiqingTransferNetIncome.@Tooltip

成功转账后，命运少女本次任务的最终净收入；0表示任务收入与自身支出抵消。可为负数，余额最低为0。
默认：0。

### text.autoconfig.mozzarella.option.haiqingGuidanceFromTransfers

命运的指引：补发门槛

### text.autoconfig.mozzarella.option.haiqingGuidanceFromTransfers.@Tooltip

通过「你有我有」累计转账该次数后，背包内没有§b<命运的指引>§r则补发一张。
0 = 关闭这条来源。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.haiqingGuidanceSwapReward

命运的指引：互换奖励

### text.autoconfig.mozzarella.option.haiqingGuidanceSwapReward.@Tooltip

互换成功后命运少女额外获得的金币。
范围：0~1000。默认：60。

### text.autoconfig.mozzarella.option.haiqingLuckyCoinMin

幸运点：奖励下限

### text.autoconfig.mozzarella.option.haiqingLuckyCoinMin.@Tooltip

每个「6」节点奖励的随机下限，与上限之间按 5 的倍数取值。
范围：0~1000。默认：20。

### text.autoconfig.mozzarella.option.haiqingLuckyCoinMax

幸运点：奖励上限

### text.autoconfig.mozzarella.option.haiqingLuckyCoinMax.@Tooltip

每个「6」节点奖励的随机上限。
范围：0~1000。默认：60。

### text.autoconfig.mozzarella.option.haiqingTraumaNotifySeconds

命运流转：提示延迟

### text.autoconfig.mozzarella.option.haiqingTraumaNotifySeconds.@Tooltip

创伤者获得创伤后，收到一条快捷栏提示的延迟。
范围：0~120。默认：15。

### text.autoconfig.mozzarella.option.haiqingTraumaSanityPercent

命运流转：理智锁定

### text.autoconfig.mozzarella.option.haiqingTraumaSanityPercent.@Tooltip

创伤激活期间创伤者被锁定的理智百分比。
场上没有命运少女则解除并恢复。
范围：0~100。默认：10。

### text.autoconfig.mozzarella.option.haiqingTraumaExecuteEnabled

命运流转：累计处死

### text.autoconfig.mozzarella.option.haiqingTraumaExecuteEnabled.@Tooltip

创伤累计到阈值时是否直接处死，阈值取「命运创伤：处死阈值」。
开：累计到阈值即处死。
关：仅锁定理智。
默认：关。

### text.autoconfig.mozzarella.option.haiqingTraumaExcitePrice

创伤激发：售价

### text.autoconfig.mozzarella.option.haiqingTraumaExcitePrice.@Tooltip

商店物品【创伤激发】的售价。
买下即立刻激发场上全部现存命运创伤（不发道具、不消耗、不占背包）。
0 = 不上架。
范围：0~1000。默认：20。

### text.autoconfig.mozzarella.option.haiqingTraumaExciteCooldownSeconds

创伤激发：冷却

### text.autoconfig.mozzarella.option.haiqingTraumaExciteCooldownSeconds.@Tooltip

两次购买【创伤激发】之间的间隔。
场上一个创伤者都没有时购买不成立、钱不扣。
范围：0~600。默认：60。

### text.autoconfig.mozzarella.option.haiqingTraumaExciteItemCooldownSeconds

创伤激发：物品冷却

### text.autoconfig.mozzarella.option.haiqingTraumaExciteItemCooldownSeconds.@Tooltip

买【创伤激发】激发后，创伤者身上物品进入冷却的时长。
范围：0~120。默认：10。

### text.autoconfig.mozzarella.option.haiqingTraumaExciteSeconds

创伤激发：持续时长

### text.autoconfig.mozzarella.option.haiqingTraumaExciteSeconds.@Tooltip

买【创伤激发】激发后，无法发言与理智锁定的持续时长。
到点后创伤仍在，可以再买一次激发。
范围：1~300。默认：20。

### text.autoconfig.mozzarella.option.haiqingTraumaExciteSanityPercent

创伤激发：理智锁定

### text.autoconfig.mozzarella.option.haiqingTraumaExciteSanityPercent.@Tooltip

买【创伤激发】激发期间理智被锁到的百分比。
无队友自动激发那一档读「命运流转：理智锁定」。
范围：0~100。默认：25。

### text.autoconfig.mozzarella.option.haiqingTraumaAutoItemCooldownSeconds

无队友自动激发：物品冷却

### text.autoconfig.mozzarella.option.haiqingTraumaAutoItemCooldownSeconds.@Tooltip

命运少女失去最后一名击杀能力队友时，自动激发带给创伤者的物品冷却时长。
禁言与理智锁定在这一档是永久的（直至创伤解除）。
范围：0~300。默认：30。

### text.autoconfig.mozzarella.option.haiqingBlackoutPrice

商店：停电售价

### text.autoconfig.mozzarella.option.haiqingBlackoutPrice.@Tooltip

命运少女商店中【停电】的售价，买下即全场漆黑、不发道具、不占背包。
范围：0~1000。默认：110。

### text.autoconfig.mozzarella.option.haiqingSwapBalance

命运的指引：互换金币

### text.autoconfig.mozzarella.option.haiqingSwapBalance.@Tooltip

互换时是否连同金币一起交换。
开：双方余额对调。
关：金币各自保留。
默认：关。

### text.autoconfig.mozzarella.option.haiqingSwapItemLockSeconds

命运的指引：道具冷却

### text.autoconfig.mozzarella.option.haiqingSwapItemLockSeconds.@Tooltip

互换成功后，双方无法使用任何道具的冷却时长。
不缩短已有的更长冷却。
0 = 不锁定。
范围：0~60。默认：5。

### text.autoconfig.mozzarella.option.haiqingMarkRevealSeconds

宿命回响：知情延迟

### text.autoconfig.mozzarella.option.haiqingMarkRevealSeconds.@Tooltip

【宿命回响】标记后，被标记者得知自己被标记的延迟。
范围：0~300。默认：66。

### text.autoconfig.mozzarella.option.haiqingChainKillCoin

宿命回响：连锁金币

### text.autoconfig.mozzarella.option.haiqingChainKillCoin.@Tooltip

每有一名被标记者因连锁死亡，命运少女获得的金币。
范围：0~1000。默认：30。

### text.autoconfig.mozzarella.option.haiqingLuckyCoin

幸运点：事件金币

### text.autoconfig.mozzarella.option.haiqingLuckyCoin.@Tooltip

当前机制不使用该项，幸运点奖励取「幸运点：奖励下限」与「幸运点：奖励上限」之间。
范围：0~1000。默认：60。

### text.autoconfig.mozzarella.option.haiqingFrenzyCooldownSeconds

死亡回响：冷却

### text.autoconfig.mozzarella.option.haiqingFrenzyCooldownSeconds.@Tooltip

【死亡回响】所有命运少女共享的冷却时长。
范围：0~600。默认：120。

### text.autoconfig.mozzarella.option.haiqingFrenzyDurationSeconds

死亡回响：持续时间

### text.autoconfig.mozzarella.option.haiqingFrenzyDurationSeconds.@Tooltip

【死亡回响】的持续时间。
范围：1~120。默认：30。

### text.autoconfig.mozzarella.category.koishi

古明地恋

### text.autoconfig.mozzarella.option.koishiPassiveRadius

古明地恋：无效距离

### text.autoconfig.mozzarella.option.koishiPassiveRadius.@Tooltip

【无意识】的失效判定半径。
玩家需在此距离内看见古明地恋才会使其能力失效。
范围：1~32。默认：4。

### text.autoconfig.mozzarella.option.koishiExposureTimeout

古明地恋：无效时长

### text.autoconfig.mozzarella.option.koishiExposureTimeout.@Tooltip

【无意识】失效后，玩家持续未看见古明地恋多久，能力对其恢复。
范围：1~180。默认：60。

### text.autoconfig.mozzarella.option.koishiInitialKnifeCooldownPct

古明地恋：初始刀冷却

### text.autoconfig.mozzarella.option.koishiInitialKnifeCooldownPct.@Tooltip

开局的刀以普通刀冷却为基准的冷却百分比。
100 = 与普通刀等长，200 = 2 倍，0 = 不额外施加。
范围：0~1000。默认：200。

### text.autoconfig.mozzarella.option.koishiKnifeCooldownReductionPct

古明地恋：刀冷却缩减

### text.autoconfig.mozzarella.option.koishiKnifeCooldownReductionPct.@Tooltip

每次用刀命中目标，刀的当前冷却按此百分比缩减。
0 = 不缩减。
范围：0~100。默认：20。

### text.autoconfig.mozzarella.option.koishiBoredomTimeout

古明地恋：无聊限时

### text.autoconfig.mozzarella.option.koishiBoredomTimeout.@Tooltip

【抑制「Super Ego」】的无聊限时，超过该时长未用刀命中目标则睡去。
0 = 关闭无聊机制。
范围：0~600。默认：240。

### text.autoconfig.mozzarella.option.koishiArsonBoredomTimeout

古明地恋：残局限时

### text.autoconfig.mozzarella.option.koishiArsonBoredomTimeout.@Tooltip

【心符「没我之爱」】的无聊限时。
0 = 立即睡去。
范围：0~300。默认：90。

### text.autoconfig.mozzarella.category.soyokokoda

Soyokokoda

### text.autoconfig.mozzarella.option.soyokokodaBulletCount

开局：携带子弹

### text.autoconfig.mozzarella.option.soyokokodaBulletCount.@Tooltip

开局携带的马格南子弹总数。
超过单组上限时自动拆分为多组。
范围：1~256。默认：64。

### text.autoconfig.mozzarella.option.soyokokodaImmunityCost

专注：花费金币

### text.autoconfig.mozzarella.option.soyokokodaImmunityCost.@Tooltip

【专注】开启所需的金币。
范围：0~5000。默认：340。

### text.autoconfig.mozzarella.option.soyokokodaImmunityCooldownSeconds

专注：冷却

### text.autoconfig.mozzarella.option.soyokokodaImmunityCooldownSeconds.@Tooltip

【专注】的冷却时长。
0 = 无冷却，仅受金币限制。
范围：0~300。默认：30。

### text.autoconfig.mozzarella.option.soyokokodaImmunityDurationSeconds

专注：持续时间

### text.autoconfig.mozzarella.option.soyokokodaImmunityDurationSeconds.@Tooltip

【专注】单次免疫负面效果的持续时间。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.soyokokodaHeldDebuffLevel

持枪惩罚：效果等级

### text.autoconfig.mozzarella.option.soyokokodaHeldDebuffLevel.@Tooltip

手持狙击枪时施加的失明、黑暗与缓慢的效果等级。
范围：1~10。默认：2。

### text.autoconfig.mozzarella.option.soyokokodaPenaltyLinger

持枪惩罚：延迟消失

### text.autoconfig.mozzarella.option.soyokokodaPenaltyLinger.@Tooltip

放下狙击枪后，持枪惩罚是否自然走完剩余时长。
开：保留惩罚直至时长结束。
关：放下瞬间立刻清除。
默认：关。

### text.autoconfig.mozzarella.category.sansi

三四

### text.autoconfig.mozzarella.option.sansiGrappleCooldownSeconds

钩索：使用冷却

### text.autoconfig.mozzarella.option.sansiGrappleCooldownSeconds.@Tooltip

【钩索】使用后的冷却时长。
范围：0~120。默认：15。

### text.autoconfig.mozzarella.option.sansiGreatswordMaxRange

大剑：最大攻击距离

### text.autoconfig.mozzarella.option.sansiGreatswordMaxRange.@Tooltip

【大剑】蓄满时的最大攻击距离。
蓄力不足时按比例递减，下限固定为 2 格。
范围：2~16。默认：6。

### text.autoconfig.mozzarella.option.sansiGreatswordChargeTicks

大剑：蓄力时间

### text.autoconfig.mozzarella.option.sansiGreatswordChargeTicks.@Tooltip

【大剑】蓄满所需的持续时间，单位为刻。
蓄力过半即可造成击杀。
范围：4~200。默认：32。

### text.autoconfig.mozzarella.option.sansiGreatswordCooldownSeconds

大剑：命中冷却

### text.autoconfig.mozzarella.option.sansiGreatswordCooldownSeconds.@Tooltip

【大剑】命中后的冷却时长。
范围：0~120。默认：20。

### text.autoconfig.mozzarella.option.sansiSixthSenseTurnHead

第六感：触发转向

### text.autoconfig.mozzarella.option.sansiSixthSenseTurnHead.@Tooltip

【第六感】触发免死时是否强制转向攻击者。
开：转向攻击者。
关：仅反向击退，不转向。
默认：开。

### text.autoconfig.mozzarella.category.cluster

集群

### text.autoconfig.mozzarella.option.clusterProximityBlocks

集群：抱团半径

### text.autoconfig.mozzarella.option.clusterProximityBlocks.@Tooltip

传导致死、冷却重置与孤立判定共用的半径。
范围：1~32。默认：8。

### text.autoconfig.mozzarella.option.clusterIsolatedCooldownPct

集群：孤立冷却倍率

### text.autoconfig.mozzarella.option.clusterIsolatedCooldownPct.@Tooltip

孤立时，物品冷却时长的倍率百分比。
范围：100~1000。默认：300。

### text.autoconfig.mozzarella.option.clusterRallyCooldownSeconds

集群作战：冷却

### text.autoconfig.mozzarella.option.clusterRallyCooldownSeconds.@Tooltip

【集群作战】所有集群共享的冷却时长。
范围：0~600。默认：120。

### text.autoconfig.mozzarella.option.clusterVoiceChannelEnabled

集群：无视距离语音

### text.autoconfig.mozzarella.option.clusterVoiceChannelEnabled.@Tooltip

所有集群共用一个无视距离的语音频道（组内自由，组外照旧按正常距离判定）。
只放当前持有集群职业且存活的玩家，死亡、退场或换职业即离开。
需要服务器与客户端都装了 Simple Voice Chat。
默认：开。

### text.autoconfig.mozzarella.category.natsume

夏目安安

### text.autoconfig.mozzarella.option.natsumeBrainwashCooldownSeconds

洗脑：冷却

### text.autoconfig.mozzarella.option.natsumeBrainwashCooldownSeconds.@Tooltip

【洗脑】三种作用各自独立计时，共用此冷却时长。
范围：0~120。默认：5。

### text.autoconfig.mozzarella.option.natsumeBrainwashCost

洗脑：每次消耗

### text.autoconfig.mozzarella.option.natsumeBrainwashCost.@Tooltip

每次成功施展【洗脑】消耗的金币。
范围：0~1000。默认：100。

### text.autoconfig.mozzarella.option.natsumeBrainwashRangeBlocks

洗脑：选人距离

### text.autoconfig.mozzarella.option.natsumeBrainwashRangeBlocks.@Tooltip

【洗脑】可选中玩家的最大距离。
范围：4~64。默认：16。

### text.autoconfig.mozzarella.option.natsumeMagicBaseChance

魔法失控：基础概率

### text.autoconfig.mozzarella.option.natsumeMagicBaseChance.@Tooltip

每次洗脑成功后触发【魔法失控】的基础概率。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.natsumeMagicPityStep

魔法失控：保底递增

### text.autoconfig.mozzarella.option.natsumeMagicPityStep.@Tooltip

未触发时下一次概率的增量，触发后回到基础值。
0 = 不保底。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.category.coco

泽渡可可

### text.autoconfig.mozzarella.option.cocoMinPlayers

可可：最小玩家数

### text.autoconfig.mozzarella.option.cocoMinPlayers.@Tooltip

玩家人数达到此值才会分配泽渡可可。
范围：1~64。默认：8。

### text.autoconfig.mozzarella.option.cocoStartCoins

可可：初始金币

### text.autoconfig.mozzarella.option.cocoStartCoins.@Tooltip

泽渡可可开局获得的金币。
范围：0~1000。默认：100。

### text.autoconfig.mozzarella.option.cocoIncomeSeconds

可可：收入间隔

### text.autoconfig.mozzarella.option.cocoIncomeSeconds.@Tooltip

被动收入的间隔时长。
范围：1~600。默认：120。

### text.autoconfig.mozzarella.option.cocoIncomeAmount

可可：收入金币

### text.autoconfig.mozzarella.option.cocoIncomeAmount.@Tooltip

每次被动收入获得的金币。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.cocoPhotoPrice

商店：自拍照售价

### text.autoconfig.mozzarella.option.cocoPhotoPrice.@Tooltip

可可商店中【自拍照】的售价。
范围：0~1000。默认：100。

### text.autoconfig.mozzarella.option.cocoSocialSeconds

嘴臭：相处时长

### text.autoconfig.mozzarella.option.cocoSocialSeconds.@Tooltip

连续与人相处多久后触发【嘴臭】，理智值加速下降。
范围：1~300。默认：60。

### text.autoconfig.mozzarella.option.cocoAloneSeconds

创伤：独处时长

### text.autoconfig.mozzarella.option.cocoAloneSeconds.@Tooltip

连续独处多久后触发【捉迷藏创伤综合征】，理智值加速下降。
范围：1~300。默认：30。

### text.autoconfig.mozzarella.option.cocoMoodDrainExtraPercent

被动：理智额外掉落

### text.autoconfig.mozzarella.option.cocoMoodDrainExtraPercent.@Tooltip

两条被动触发时，理智值在自然速度之上额外加快的百分比。
范围：0~400。默认：50。

### text.autoconfig.mozzarella.option.cocoWitchSeconds

魔女化：限时

### text.autoconfig.mozzarella.option.cocoWitchSeconds.@Tooltip

魔女化后须在此时间内杀光全场，超时则泽渡可可身亡。
范围：10~900。默认：180。

### text.autoconfig.mozzarella.option.cocoShieldRegenSeconds

魔女化：碎盾恢复

### text.autoconfig.mozzarella.option.cocoShieldRegenSeconds.@Tooltip

魔女化中盾被打碎后，多久未死亡则恢复一格盾。
范围：0~300。默认：30。

### text.autoconfig.mozzarella.option.cocoClawHitsToKill

魔女爪：致死次数

### text.autoconfig.mozzarella.option.cocoClawHitsToKill.@Tooltip

魔女爪对同一目标累计多少下即致死。
范围：1~10。默认：3。

### text.autoconfig.mozzarella.option.cocoClawKnockback

魔女爪：击退等级

### text.autoconfig.mozzarella.option.cocoClawKnockback.@Tooltip

魔女爪命中时的击退等级，与原版击退附魔同量级。
0 = 不击退。
范围：0~5。默认：2。

### text.autoconfig.mozzarella.option.cocoStreamCooldownSeconds

直播：冷却

### text.autoconfig.mozzarella.option.cocoStreamCooldownSeconds.@Tooltip

【直播】的冷却时长。
范围：0~600。默认：120。

### text.autoconfig.mozzarella.option.cocoStreamCost

直播：每次消耗

### text.autoconfig.mozzarella.option.cocoStreamCost.@Tooltip

每次开播消耗的金币。
范围：0~1000。默认：100。

### text.autoconfig.mozzarella.option.cocoStreamSeconds

直播：设备时长

### text.autoconfig.mozzarella.option.cocoStreamSeconds.@Tooltip

直播设备存在多久后自动下播，期间也可被打坏。
范围：10~600。默认：60。

### text.autoconfig.mozzarella.option.cocoStreamViewerBonus

直播：新观众奖励

### text.autoconfig.mozzarella.option.cocoStreamViewerBonus.@Tooltip

每有一名玩家首次进入直播间，主播获得的金币。
范围：0~100。默认：10。

### text.autoconfig.mozzarella.option.cocoRewindEnabled

时间回溯：启用

### text.autoconfig.mozzarella.option.cocoRewindEnabled.@Tooltip

泽渡可可在魔女化期间死亡时，是否将全场拨回魔女化开始的那一刻。
开：期间死亡者复活，位置、背包、金币、理智、盾与局内时间一并还原。
关：期间的死亡全部作数。
默认：开。

### text.autoconfig.mozzarella.option.cocoRewindOnTimeout

时间回溯：超时触发

### text.autoconfig.mozzarella.option.cocoRewindOnTimeout.@Tooltip

魔女化超时倒下是否同样触发回溯。
开：超时也回溯。
关：仅被他人击杀时回溯。
默认：开。

### text.autoconfig.mozzarella.category.judas

堕化犹大

### text.autoconfig.mozzarella.option.judasBayonetPrice

商店：暗仪刺刀售价

### text.autoconfig.mozzarella.option.judasBayonetPrice.@Tooltip

犹大商店中【暗仪刺刀】的售价。
范围：0~1000。默认：130。

### text.autoconfig.mozzarella.option.judasBayonetDurability

暗仪刺刀：遁影次数

### text.autoconfig.mozzarella.option.judasBayonetDurability.@Tooltip

一把【暗仪刺刀】可遁影的次数，用尽后当场断裂。
一次遁影收尾计一次，被安全时间挡下、未进入暗影的不计入。
0 = 不损耗。
范围：0~64。默认：4。

### text.autoconfig.mozzarella.option.judasBayonetRepurchaseDiscountPercent

暗仪刺刀：复购减免

### text.autoconfig.mozzarella.option.judasBayonetRepurchaseDiscountPercent.@Tooltip

买过一把之后，第二把起的价格减免百分比。
50 = 半价，与宿主的刀一致。
0 = 不打折。
范围：0~100。默认：50。

### text.autoconfig.mozzarella.option.judasBirthrightPrice

商店：长子名分售价

### text.autoconfig.mozzarella.option.judasBirthrightPrice.@Tooltip

犹大商店中【长子名分】的售价。
范围：0~2000。默认：300。

### text.autoconfig.mozzarella.option.judasBlackoutPrice

商店：停电售价

### text.autoconfig.mozzarella.option.judasBlackoutPrice.@Tooltip

犹大商店中【停电】的售价。
范围：0~1000。默认：200。

### text.autoconfig.mozzarella.option.judasBayonetCooldownSeconds

暗仪刺刀：冷却

### text.autoconfig.mozzarella.option.judasBayonetCooldownSeconds.@Tooltip

遁影结束后【暗仪刺刀】的冷却时长。
范围：0~300。默认：45。

### text.autoconfig.mozzarella.option.judasBayonetChargeSeconds

暗仪刺刀：蓄力时长

### text.autoconfig.mozzarella.option.judasBayonetChargeSeconds.@Tooltip

按住右键可持续遁影的最长时间，也是被穿过者被定住的时长。
范围：1~30。默认：5。

### text.autoconfig.mozzarella.option.judasBayonetChargeBonusTicks

暗仪刺刀：每人追加时长

### text.autoconfig.mozzarella.option.judasBayonetChargeBonusTicks.@Tooltip

遁影期间每穿过 1 名新玩家，最大持续时间追加的刻数。
20 刻 = 1 秒，同一人只计一次。
0 = 不追加。
范围：0~200。默认：10。

### text.autoconfig.mozzarella.option.judasBlindEnabled

暗仪刺刀：附加失明

### text.autoconfig.mozzarella.option.judasBlindEnabled.@Tooltip

遁影结束时是否给被穿过者施加失明。
失明为持续黑雾，且禁止疾跑。
与「附加黑暗」独立，可同时开启。
默认：关。

### text.autoconfig.mozzarella.option.judasDarknessEnabled

暗仪刺刀：附加黑暗

### text.autoconfig.mozzarella.option.judasDarknessEnabled.@Tooltip

遁影结束时是否给被穿过者施加黑暗。
黑暗间歇压暗视野，仍看得见轮廓，不禁止疾跑。
与「附加失明」独立，可同时开启。
默认：开。

### text.autoconfig.mozzarella.option.judasShadowHitboxDebug

遁影：受击判定箱

### text.autoconfig.mozzarella.option.judasShadowHitboxDebug.@Tooltip

遁影中的堕化犹大是否渲染贴地受击判定箱轮廓。
仅本地生效，不同步。
默认：关。

### text.autoconfig.mozzarella.option.judasShadowOpenDoors

遁影收尾：自动开门

### text.autoconfig.mozzarella.option.judasShadowOpenDoors.@Tooltip

遁影结束时是否自动打开半径内未损坏的列车门。
默认：开。

### text.autoconfig.mozzarella.option.judasShadowOpenDoorRadius

遁影收尾：开门半径

### text.autoconfig.mozzarella.option.judasShadowOpenDoorRadius.@Tooltip

遁影结束时自动开门的作用半径。
范围：0~32。默认：3。

### text.autoconfig.mozzarella.option.judasShadowNoCollideLinger

遁影收尾：残留无碰撞

### text.autoconfig.mozzarella.option.judasShadowNoCollideLinger.@Tooltip

遁影结束后，无碰撞体积是否延迟一段时间再消失。
默认：开。

### text.autoconfig.mozzarella.option.judasShadowNoCollideLingerSeconds

遁影收尾：残留时长

### text.autoconfig.mozzarella.option.judasShadowNoCollideLingerSeconds.@Tooltip

遁影结束后无碰撞体积额外保留的时间。
范围：0~30。默认：3。

### text.autoconfig.mozzarella.option.judasBlindBaseSeconds

暗仪刺刀：失明基础值

### text.autoconfig.mozzarella.option.judasBlindBaseSeconds.@Tooltip

遁影结束时被穿过者失明的时长基础值。
实际时长 = 基础值 + 每人追加 × 被穿过人数。
范围：0~60。默认：1。

### text.autoconfig.mozzarella.option.judasBlindPerVictimSeconds

暗仪刺刀：失明追加

### text.autoconfig.mozzarella.option.judasBlindPerVictimSeconds.@Tooltip

每多穿过一人，为全部被穿过者追加的失明时长。
0 = 失明时长与人数无关。
范围：0~60。默认：1。

### text.autoconfig.mozzarella.option.judasTouchRadius

遁影：接触判定半径

### text.autoconfig.mozzarella.option.judasTouchRadius.@Tooltip

遁影时判定「穿过」他人的额外半径，单位为 0.1 格，5 = 0.5 格。
不影响影子的可打击大小。
范围：0~50。默认：5。

### text.autoconfig.mozzarella.option.judasBirthrightTouchBonus

长子名分：接触半径增量

### text.autoconfig.mozzarella.option.judasBirthrightTouchBonus.@Tooltip

持有【长子名分】时，接触判定半径的额外增量，单位为 0.1 格。
范围：0~50。默认：5。

### text.autoconfig.mozzarella.option.judasMarksToKill

暗影标记：致死层数

### text.autoconfig.mozzarella.option.judasMarksToKill.@Tooltip

累计多少层暗影标记后致死，有盾则消耗等量层数破盾。
范围：1~10。默认：3。

### text.autoconfig.mozzarella.option.judasBirthrightMarksToKill

长子名分：致死层数

### text.autoconfig.mozzarella.option.judasBirthrightMarksToKill.@Tooltip

持有【长子名分】时的暗影标记致死层数。
范围：1~10。默认：2。

### text.autoconfig.mozzarella.option.judasBayonetKnockback

暗仪刺刀：左键击退

### text.autoconfig.mozzarella.option.judasBayonetKnockback.@Tooltip

暗仪刺刀左键命中时的击退等级，与原版击退附魔同量级。
0 = 不击退。
范围：0~5。默认：1。

### text.autoconfig.mozzarella.option.judasSmokeSeconds

长子名分：黑烟时长

### text.autoconfig.mozzarella.option.judasSmokeSeconds.@Tooltip

遁影结束时留下的黑烟持续时间。
范围：1~30。默认：3。

### text.autoconfig.mozzarella.option.judasSmokeRadius

长子名分：黑烟半径

### text.autoconfig.mozzarella.option.judasSmokeRadius.@Tooltip

黑烟的作用半径，踏入者获得缓慢 I。
范围：1~16。默认：3。

### text.autoconfig.mozzarella.option.judasAllyKillCoin

赏金：同伙击杀

### text.autoconfig.mozzarella.option.judasAllyKillCoin.@Tooltip

身上还有暗影标记的人被其他杀手击杀时，每名存活的堕化犹大获得的金币。
0 = 关闭。
范围：0~500。默认：50。

### text.autoconfig.mozzarella.option.judasBayonetSoundVolume

暗仪刺刀：音效音量

### text.autoconfig.mozzarella.option.judasBayonetSoundVolume.@Tooltip

【暗仪刺刀】开始蓄力、标记到人与结束蓄力三个事件音的音量百分比。
0 = 完全关闭。
范围：0~300。默认：100。

### text.autoconfig.mozzarella.option.judasShadowSpeedLevel

遁影：速度等级

### text.autoconfig.mozzarella.option.judasShadowSpeedLevel.@Tooltip

遁影期间给予堕化犹大的速度效果等级。
0 = 不加速，1~10 = 速度 I~X。
范围：0~10。默认：2。

### text.autoconfig.mozzarella.option.judasLockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.judasLockpickPrice.@Tooltip

堕化犹大商店中【开锁器】的售价。
范围：0~2000。默认：50。

### text.autoconfig.mozzarella.option.judasShadowBorderEnabled

遁影：屏幕边框

### text.autoconfig.mozzarella.option.judasShadowBorderEnabled.@Tooltip

遁影期间是否在堕化犹大自己的屏幕四边绘制暗影边框。
仅对其本人显示，不泄露给他人。
剩余时间由边框浓度表示，越接近强制现形越淡。
默认：开。

### text.autoconfig.mozzarella.option.judasShadowBorderThickness

遁影：边框厚度

### text.autoconfig.mozzarella.option.judasShadowBorderThickness.@Tooltip

遁影边框从屏幕边缘向内铺设的像素数，越往内越淡。
范围：1~80。默认：14。

### text.autoconfig.mozzarella.option.judasShadowForceSprint

遁影：强制疾跑

### text.autoconfig.mozzarella.option.judasShadowForceSprint.@Tooltip

遁影期间是否强制疾跑。
与「遁影：速度等级」叠加生效，有前进输入时保持疾跑。
默认：开。

### text.autoconfig.mozzarella.category.faker

伪造家

### text.autoconfig.mozzarella.option.fakerKnifePrice

商店：刀售价

### text.autoconfig.mozzarella.option.fakerKnifePrice.@Tooltip

伪造家商店中【刀】的售价。
范围：0~2000。默认：130。

### text.autoconfig.mozzarella.option.fakerGunPrice

商店：伪造枪售价

### text.autoconfig.mozzarella.option.fakerGunPrice.@Tooltip

伪造家商店中【伪造枪】的售价。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.fakerFoodPrice

商店：伪造食物售价

### text.autoconfig.mozzarella.option.fakerFoodPrice.@Tooltip

伪造家商店中【伪造食物】的售价。
价格为主要限频手段。
范围：0~2000。默认：25。

### text.autoconfig.mozzarella.option.fakerRevolverPrice

商店：左轮售价

### text.autoconfig.mozzarella.option.fakerRevolverPrice.@Tooltip

伪造家商店中【左轮手枪】的售价，高于杀手商店的同类物品。
范围：0~2000。默认：400。

### text.autoconfig.mozzarella.option.fakerLockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.fakerLockpickPrice.@Tooltip

伪造家商店中【开锁器】的售价。
范围：0~2000。默认：80。

### text.autoconfig.mozzarella.option.fakerBlackoutPrice

商店：停电售价

### text.autoconfig.mozzarella.option.fakerBlackoutPrice.@Tooltip

伪造家商店中【停电】的售价。
范围：0~2000。默认：80。

### text.autoconfig.mozzarella.option.fakerSkillCooldownSeconds

伪造：冷却

### text.autoconfig.mozzarella.option.fakerSkillCooldownSeconds.@Tooltip

【伪造】的冷却时长。
冷却自第二段放出伪造玩家之后开始计时。
范围：1~300。默认：20。

### text.autoconfig.mozzarella.option.fakerDummyLifetimeSeconds

伪造玩家：存活时长

### text.autoconfig.mozzarella.option.fakerDummyLifetimeSeconds.@Tooltip

伪造玩家未受击时的存活时长。
范围：1~120。默认：15。

### text.autoconfig.mozzarella.option.fakerDummyDeathDelayTicks

伪造玩家：消散延迟

### text.autoconfig.mozzarella.option.fakerDummyDeathDelayTicks.@Tooltip

伪造玩家受击、戴上嗤笑面具后到消散的延迟，单位为刻，20 刻 = 1 秒。
攻击者被锁定视线的时间与此相同。
范围：1~200。默认：30。

### text.autoconfig.mozzarella.option.fakerDummySpeedPercent

伪造玩家：移动速度

### text.autoconfig.mozzarella.option.fakerDummySpeedPercent.@Tooltip

伪造玩家游荡时的移动速度，按玩家步行速度的百分比。
范围：10~300。默认：100。

### text.autoconfig.mozzarella.option.fakerStareZoomPercent

盯脸惩罚：视野拉近

### text.autoconfig.mozzarella.option.fakerStareZoomPercent.@Tooltip

攻击伪造玩家者被锁定视线期间，视野拉近的倍率百分比，200 = 2 倍。
100 = 只锁视线不拉近。
范围：100~800。默认：200。

### text.autoconfig.mozzarella.option.fakerGunDisguiseSeconds

伪造枪：持枪伪装

### text.autoconfig.mozzarella.option.fakerGunDisguiseSeconds.@Tooltip

【伪造枪】开火后，在他人眼中仍显示为左轮手枪的时长。
范围：1~60。默认：3。

### text.autoconfig.mozzarella.option.fakerFoodMoodLossPercent

伪造食物：心情扣减

### text.autoconfig.mozzarella.option.fakerFoodMoodLossPercent.@Tooltip

食用【伪造食物】时扣除总心情值的百分比。
范围：0~100。默认：80。

### text.autoconfig.mozzarella.option.fakerDeceptionSkinSeconds

欺诈：换皮时长

### text.autoconfig.mozzarella.option.fakerDeceptionSkinSeconds.@Tooltip

【欺诈】交换皮肤后自动换回的时长。
范围：1~120。默认：15。

### text.autoconfig.mozzarella.option.fakerSkinPickerEnabled

伪造玩家：指定皮肤

### text.autoconfig.mozzarella.option.fakerSkinPickerEnabled.@Tooltip

伪造家是否可在背包界面中指定伪造玩家使用的皮肤。
开：选定后才开始计时冷却。
关：随机一名存活玩家。
默认：开。

### text.autoconfig.mozzarella.option.fakerDummyDarknessSeconds

伪造玩家：黑暗时长

### text.autoconfig.mozzarella.option.fakerDummyDarknessSeconds.@Tooltip

攻击伪造玩家者被施加黑暗效果的时长。
0 = 不施加。
范围：0~60。默认：5。

### text.autoconfig.mozzarella.option.fakerFoodUseCooldownSeconds

伪造食物：使用冷却

### text.autoconfig.mozzarella.option.fakerFoodUseCooldownSeconds.@Tooltip

对玩家掉包一次【伪造食物】后再次购买或掉包的间隔，冷却期间商店拒绝购买。
手上已有的那份不受影响。
0 = 不限制。
范围：0~600。默认：30。

### text.autoconfig.mozzarella.option.fakerFoodDarknessSeconds

伪造食物：黑暗时长

### text.autoconfig.mozzarella.option.fakerFoodDarknessSeconds.@Tooltip

食用【伪造食物】者被施加黑暗效果的时长。
0 = 不施加。
范围：0~60。默认：5。

### text.autoconfig.mozzarella.option.fakerDummyChargeRadius

冲刺伪造玩家：触发半径

### text.autoconfig.mozzarella.option.fakerDummyChargeRadius.@Tooltip

选到【冲刺蓄力刀】一档的伪造玩家发起冲锋的触发半径。
追出该半径的一倍半即放弃。
范围：2~48。默认：10。

### text.autoconfig.mozzarella.option.fakerDummyChargeSpeedPercent

冲刺伪造玩家：冲锋速度

### text.autoconfig.mozzarella.option.fakerDummyChargeSpeedPercent.@Tooltip

冲锋时的移动速度，按伪造玩家自身速度的百分比。
范围：10~400。默认：160。

### text.autoconfig.mozzarella.option.fakerDummyChargeIntervalSeconds

冲刺伪造玩家：冲锋间隔

### text.autoconfig.mozzarella.option.fakerDummyChargeIntervalSeconds.@Tooltip

一次冲锋结束后到再次起势的间隔。
0 = 冲锋结束后立刻可再冲。
范围：0~60。默认：4。

### text.autoconfig.mozzarella.option.fakerDummySelfSkinEnabled

伪造玩家：可用自身皮肤

### text.autoconfig.mozzarella.option.fakerDummySelfSkinEnabled.@Tooltip

伪造家自己是否出现在选脸列表中，随机抽取时也计入。
默认：开。

### text.autoconfig.mozzarella.option.fakerDummyFearKillHits

伪造玩家：致死打碎次数

### text.autoconfig.mozzarella.option.fakerDummyFearKillHits.@Tooltip

同一人累计打碎多少具伪造玩家后被吓死，次数跨伪造玩家累计，一局一清。
死因记为恐惧，不记在伪造家名下。
0 = 关闭这条。
范围：0~20。默认：3。

### text.autoconfig.mozzarella.category.fog_shadow

过往的雾影

### text.autoconfig.mozzarella.option.fogShadowManifestSeconds

显形：持续时长

### text.autoconfig.mozzarella.option.fogShadowManifestSeconds.@Tooltip

【显形】现出身形并可被攻击的时长。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.fogShadowManifestWindowSeconds

显形：发动窗口

### text.autoconfig.mozzarella.option.fogShadowManifestWindowSeconds.@Tooltip

完成一个任务后可以发动【显形】的时间窗口。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.fogShadowSkillCooldownSeconds

显形：冷却

### text.autoconfig.mozzarella.option.fogShadowSkillCooldownSeconds.@Tooltip

【显形】的冷却时长。
0 = 无冷却，节奏由发动窗口限制。
范围：0~300。默认：0。

### text.autoconfig.mozzarella.option.fogShadowGazeRange

注视：判定距离

### text.autoconfig.mozzarella.option.fogShadowGazeRange.@Tooltip

多远以内朝向雾影观看算作注视，同时也是显形时强制转头的作用范围。
范围：1~64。默认：6。

### text.autoconfig.mozzarella.option.fogShadowGazeDotPercent

注视：视角阈值

### text.autoconfig.mozzarella.option.fogShadowGazeDotPercent.@Tooltip

视线向量与指向雾影向量的点积门槛，乘 100 存为整数。
30 约为正前方 145° 锥，数值越大要求看得越正。
范围：0~100。默认：30。

### text.autoconfig.mozzarella.option.fogShadowGazeOcclusionCheck

注视：需要无遮挡

### text.autoconfig.mozzarella.option.fogShadowGazeOcclusionCheck.@Tooltip

注视判定是否要求视线无方块遮挡。
开：隔着方块不算注视。
关：隔墙也能为雾影提供恐惧值。
默认：开。

### text.autoconfig.mozzarella.option.fogShadowFearPerPlayerPerSecond

恐惧：每名注视者

### text.autoconfig.mozzarella.option.fogShadowFearPerPlayerPerSecond.@Tooltip

显形期间，每名注视平民与警长阵营玩家每秒提供的恐惧值。
范围：0~20。默认：1。

### text.autoconfig.mozzarella.option.fogShadowIdleFearPerSecond

恐惧：隐匿每秒积累

### text.autoconfig.mozzarella.option.fogShadowIdleFearPerSecond.@Tooltip

非显形状态下每秒自然积累的恐惧值。
0 = 不积累。
范围：0~20。默认：0。

### text.autoconfig.mozzarella.option.fogShadowWinFearPerPlayer

恐惧：获胜线增量

### text.autoconfig.mozzarella.option.fogShadowWinFearPerPlayer.@Tooltip

开局每有一名玩家，获胜所需恐惧值增加的数值。
范围：1~200。默认：10。

### text.autoconfig.mozzarella.option.fogShadowSanDrainMultiplier

恐惧：理智衰落倍率

### text.autoconfig.mozzarella.option.fogShadowSanDrainMultiplier.@Tooltip

注视雾影者理智的额外衰落倍率，以宿主理智自然衰减速率为基准。
该扣除不看目标手上是否有任务。
范围：0~50。默认：5。

### text.autoconfig.mozzarella.option.fogShadowForceStareSeconds

显形：强制转头时长

### text.autoconfig.mozzarella.option.fogShadowForceStareSeconds.@Tooltip

显形时把范围内所有人的视线锁定在雾影身上的时长。
0 = 仅在显形瞬间强制转向一次。
范围：0~60。默认：5。

### text.autoconfig.mozzarella.option.fogShadowChaosRange

精神错乱：作用半径

### text.autoconfig.mozzarella.option.fogShadowChaosRange.@Tooltip

每次显形时，雾影视野内多远的玩家物品栏会被打乱。
0 = 关闭。
范围：0~64。默认：15。

### text.autoconfig.mozzarella.option.fogShadowHitCooldownRange

挨打：冷却半径

### text.autoconfig.mozzarella.option.fogShadowHitCooldownRange.@Tooltip

雾影显形中受击消失时，多远以内的玩家物品进入冷却。
0 = 关闭。
范围：0~64。默认：15。

### text.autoconfig.mozzarella.option.fogShadowHitCooldownSeconds

挨打：冷却时长

### text.autoconfig.mozzarella.option.fogShadowHitCooldownSeconds.@Tooltip

雾影显形中受击消失时，波及范围内玩家物品的冷却时长。
范围：0~60。默认：5。

### text.autoconfig.mozzarella.option.fogShadowNowhereToRunPrice

商店：无处可逃售价

### text.autoconfig.mozzarella.option.fogShadowLockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.fogShadowLockpickPrice.@Tooltip

雾影商店中【开锁器】的售价。
0 = 不上架。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.fogShadowNowhereToRunPrice.@Tooltip

雾影商店中【无处可逃】的售价，买下即刻显形，不进背包，可重复购买。
范围：0~2000。默认：200。

### text.autoconfig.mozzarella.option.fogShadowFootstepVanish

隐匿：消除脚步声

### text.autoconfig.mozzarella.option.fogShadowFootstepVanish.@Tooltip

隐匿时是否不发出脚步声、不产生疾跑粒子。
默认：开。

### text.autoconfig.mozzarella.option.fogShadowEggChance

彩蛋皮肤：基础概率

### text.autoconfig.mozzarella.option.fogShadowEggChance.@Tooltip

显形时抽到彩蛋皮肤的基础概率。
0 且递增为 0 = 关闭彩蛋。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.fogShadowEggPityStep

彩蛋皮肤：保底递增

### text.autoconfig.mozzarella.option.fogShadowEggPityStep.@Tooltip

未抽中彩蛋时下一次概率的增量，抽中后归零。
0 = 不保底。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.fogShadowStareZoomPercent

强制转头：视野拉近

### text.autoconfig.mozzarella.option.fogShadowStareZoomPercent.@Tooltip

被雾影强制转头时视野拉近的倍率百分比。
100 = 不拉近。
范围：100~500。默认：200。

### text.autoconfig.mozzarella.option.fogShadowHiddenHitSlownessSeconds

隐匿挨打：缓慢时长

### text.autoconfig.mozzarella.option.fogShadowHiddenHitSlownessSeconds.@Tooltip

隐匿状态下受击时，雾影自身缓慢 IV 的持续时长。
0 = 不施加。
范围：0~120。默认：30。

### text.autoconfig.mozzarella.option.fogShadowSmokeDensityPercent

显形：黑烟浓度

### text.autoconfig.mozzarella.option.fogShadowSmokeDensityPercent.@Tooltip

显形时黑烟数量的倍率百分比，不影响红眼。
范围：0~400。默认：100。

### text.autoconfig.mozzarella.option.fogShadowMuteWhileHidden

隐匿：无法发言

### text.autoconfig.mozzarella.option.fogShadowMuteWhileHidden.@Tooltip

未显形时，语音与聊天是否一并禁止。
开：隐匿期间无法发声。
关：隐匿期间可正常发声。
默认：开。

### text.autoconfig.mozzarella.option.fogShadowInstinctRange

雾影：透视距离

### text.autoconfig.mozzarella.option.fogShadowInstinctRange.@Tooltip

雾影开透视时能看到的最大距离，超出则不绘制高亮。
0 = 不限距离。
范围：0~64。默认：10。

### text.autoconfig.mozzarella.option.fogShadowScrambleSkins

雾影：皮肤错位

### text.autoconfig.mozzarella.option.fogShadowScrambleSkins.@Tooltip

雾影眼中其他玩家的皮肤是否整体换位，显形期间不换位。
仅影响雾影自己的画面，名字牌不受影响。
默认：开。

### text.autoconfig.mozzarella.option.fogShadowManifestSanZero

显形：见者理智归零

### text.autoconfig.mozzarella.option.fogShadowManifestSanZero.@Tooltip

显形期间落进雾影视野的人理智值是否当场归零。
开：归零，显形结束时归还撞见时的值。
关：仅按注视倍率扣除。
默认：开。

### text.autoconfig.mozzarella.option.fogShadowInstinctColor

雾影：透视高亮色

### text.autoconfig.mozzarella.option.fogShadowInstinctColor.@Tooltip

雾影开透视时其他玩家的高亮颜色，所有人同一颜色。
默认：纯黑（#000000）。

### text.autoconfig.mozzarella.category.fog_shadow2

雾影

### text.autoconfig.mozzarella.option.fog2ManifestCost

显形：售价

### text.autoconfig.mozzarella.option.fog2ManifestCost.@Tooltip

发动【显形】消耗的金币。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.fog2ManifestSeconds

显形：持续时长

### text.autoconfig.mozzarella.option.fog2ManifestSeconds.@Tooltip

一次显形的持续时间。
范围：1~60。默认：6。

### text.autoconfig.mozzarella.option.fog2ManifestCooldownSeconds

显形：冷却

### text.autoconfig.mozzarella.option.fog2ManifestCooldownSeconds.@Tooltip

【显形】的冷却时长。
范围：0~600。默认：30。

### text.autoconfig.mozzarella.option.fog2ManifestDrainMultiplier

显形：理智倍率

### text.autoconfig.mozzarella.option.fog2ManifestDrainMultiplier.@Tooltip

被显形盯住的人理智相对的下降倍率。
可填小数。
范围：0~20。默认：2.0。

### text.autoconfig.mozzarella.option.fog2AfterimageDrainMultiplier

残像：理智倍率

### text.autoconfig.mozzarella.option.fog2AfterimageDrainMultiplier.@Tooltip

每名身边残像叠加的理智下降倍率。
可填小数。
范围：0~20。默认：2.0。

### text.autoconfig.mozzarella.option.fog2AfterimageDrainStacks

残像：倍率可叠加

### text.autoconfig.mozzarella.option.fog2AfterimageDrainStacks.@Tooltip

身边有多名残像时，理智倍率是否叠加。
开：每名残像各乘一份。
关：仅按一份计算。
默认：关。

### text.autoconfig.mozzarella.option.fog2AfterimageAuraRange

残像：光环半径

### text.autoconfig.mozzarella.option.fog2AfterimageAuraRange.@Tooltip

残像理智光环的作用半径。
范围：0~32。默认：5。

### text.autoconfig.mozzarella.option.fog2ItemBanAfterSeconds

显形：禁用物品时长

### text.autoconfig.mozzarella.option.fog2ItemBanAfterSeconds.@Tooltip

显形结束后，被盯住者无法使用任何物品的时长。
范围：0~30。默认：3。

### text.autoconfig.mozzarella.option.fog2ShieldSeconds

散形：护盾时长

### text.autoconfig.mozzarella.option.fog2ShieldSeconds.@Tooltip

显形后附带的临时护盾时长。
0 = 不给盾，散形也不会触发。
范围：0~120。默认：15。

### text.autoconfig.mozzarella.option.fog2ScatterInvisibleSeconds

散形：隐身时长

### text.autoconfig.mozzarella.option.fog2ScatterInvisibleSeconds.@Tooltip

护盾被打碎后的隐身时长。
范围：0~60。默认：10。

### text.autoconfig.mozzarella.option.fog2SpreadCost

蔓延：售价

### text.autoconfig.mozzarella.option.fog2SpreadCost.@Tooltip

【蔓延】的售价。
范围：0~2000。默认：75。

### text.autoconfig.mozzarella.option.fog2SpreadCooldownSeconds

蔓延：冷却

### text.autoconfig.mozzarella.option.fog2SpreadCooldownSeconds.@Tooltip

两次右键尸体发动【蔓延】之间的间隔。
范围：0~600。默认：60。

### text.autoconfig.mozzarella.option.fog2SpreadMaxUses

蔓延：次数上限

### text.autoconfig.mozzarella.option.fog2SpreadMaxUses.@Tooltip

单局内【蔓延】的可用次数。
接班上来的雾影无法使用。
范围：0~10。默认：2。

### text.autoconfig.mozzarella.option.fog2SpreadCorpseAgeSeconds

蔓延：尸体时长

### text.autoconfig.mozzarella.option.fog2SpreadCorpseAgeSeconds.@Tooltip

发动【蔓延】所需的尸体最短死亡时间。
范围：0~600。默认：60。

### text.autoconfig.mozzarella.option.fog2SwapCost

替形：售价

### text.autoconfig.mozzarella.option.fog2SwapCost.@Tooltip

【替形】的商店售价。
范围：0~2000。默认：50。

### text.autoconfig.mozzarella.option.fog2SwapCooldownSeconds

替形：冷却

### text.autoconfig.mozzarella.option.fog2SwapCooldownSeconds.@Tooltip

两次购买【替形】之间的间隔。
范围：0~600。默认：30。

### text.autoconfig.mozzarella.option.fog2SwapBackMinSeconds

替形：回位下限

### text.autoconfig.mozzarella.option.fog2SwapBackMinSeconds.@Tooltip

对调后自动换回的时间下限。
范围：1~120。默认：9。

### text.autoconfig.mozzarella.option.fog2SwapBackMaxSeconds

替形：回位上限

### text.autoconfig.mozzarella.option.fog2SwapBackMaxSeconds.@Tooltip

对调后自动换回的时间上限。
范围：1~120。默认：12。

### text.autoconfig.mozzarella.option.fog2PlayersPerFear

恐惧：获胜线增量

### text.autoconfig.mozzarella.option.fog2PlayersPerFear.@Tooltip

开局每几名玩家令获胜所需恐惧值 +1。
恐惧值仅来自显形期间被雾影清空理智的人，每人只计一次。
范围：1~20。默认：4。

### text.autoconfig.mozzarella.option.fog2SuccessionSeconds

接班：窗口时长

### text.autoconfig.mozzarella.option.fog2SuccessionSeconds.@Tooltip

雾影死后残像摸尸接班的窗口，同时是场上没有雾影后残像消散的倒计时。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.fog2LockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.fog2LockpickPrice.@Tooltip

雾影商店中【开锁器】的售价。
0 = 不上架。
范围：0~2000。默认：80。

### text.autoconfig.mozzarella.option.fog2InstinctColor

雾影：透视高亮色

### text.autoconfig.mozzarella.option.fog2InstinctColor.@Tooltip

雾影与残像开透视时，其他玩家身上的高亮颜色。
默认：纯黑（#000000）。

### text.autoconfig.mozzarella.option.fog2AfterimageInstinctColor

雾影：残像高亮色

### text.autoconfig.mozzarella.option.fog2AfterimageInstinctColor.@Tooltip

雾影开透视时，自己的残像所用的高亮颜色（其余玩家仍用上面的颜色）。
默认：浅灰（#B8B8B8）。

### text.autoconfig.mozzarella.option.fog2VoiceChannelEnabled

雾影：阵营语音频道

### text.autoconfig.mozzarella.option.fog2VoiceChannelEnabled.@Tooltip

雾影与残像共用一个无视距离的语音频道。
只放当前持有该职业且存活的玩家，死亡、退场或换职业即离开。
需要服务器与客户端都装了 Simple Voice Chat。
默认：开。

### text.autoconfig.mozzarella.category.bad_soyokokoda

凑so

### text.autoconfig.mozzarella.option.badSoyokokodaSprintSeconds

凑so：体力时长

### text.autoconfig.mozzarella.option.badSoyokokodaSprintSeconds.@Tooltip

凑so 可连续奔跑的最长时间。
范围：1~120。默认：10。

### text.autoconfig.mozzarella.option.badSoyokokodaStartingBullets

开局：赠送子弹

### text.autoconfig.mozzarella.option.badSoyokokodaStartingBullets.@Tooltip

开局赠送的普通马格南子弹数。
0 = 不赠送。
范围：0~16。默认：0。

### text.autoconfig.mozzarella.option.badSoyokokodaHeldSlownessLevel

持枪惩罚：缓慢等级

### text.autoconfig.mozzarella.option.badSoyokokodaHeldSlownessLevel.@Tooltip

手持狙击枪时自身获得的缓慢效果等级。
0 = 不施加。
范围：0~5。默认：1。

### text.autoconfig.mozzarella.option.badSoyokokodaKillCooldownSeconds

狙击枪：击杀冷却

### text.autoconfig.mozzarella.option.badSoyokokodaKillCooldownSeconds.@Tooltip

用狙击枪击杀玩家后，枪的冷却时长。
0 = 不额外冷却。
范围：0~300。默认：60。

### text.autoconfig.mozzarella.option.badSoyokokodaShotHighlightSeconds

普通马格南：高亮时长

### text.autoconfig.mozzarella.option.badSoyokokodaShotHighlightSeconds.@Tooltip

普通马格南开火后自身被全图透视高亮的时长。
0 = 不高亮。
范围：0~60。默认：3。

### text.autoconfig.mozzarella.option.badSoyokokodaPiercingHighlightSeconds

穿墙马格南：高亮时长

### text.autoconfig.mozzarella.option.badSoyokokodaPiercingHighlightSeconds.@Tooltip

穿墙马格南开火后自身被全图透视高亮的时长。
范围：0~60。默认：8。

### text.autoconfig.mozzarella.option.badSoyokokodaShotSoundVolume

枪声：音量

### text.autoconfig.mozzarella.option.badSoyokokodaShotSoundVolume.@Tooltip

普通与穿墙马格南的枪声音量，可听半径约为该值的 16 倍。
范围：1~60。默认：20。

### text.autoconfig.mozzarella.option.badSoyokokodaSilencedRadius

消音马格南：声音半径

### text.autoconfig.mozzarella.option.badSoyokokodaSilencedRadius.@Tooltip

消音马格南枪声的传播半径。
范围：0~64。默认：6。

### text.autoconfig.mozzarella.option.badSoyokokodaShieldBypassRange

狙击枪：无视护盾距离

### text.autoconfig.mozzarella.option.badSoyokokodaShieldBypassRange.@Tooltip

命中该距离以外的玩家时无视其护盾。
范围：0~200。默认：50。

### text.autoconfig.mozzarella.option.badSoyokokodaSkillCooldownSeconds

隐匿行踪：冷却

### text.autoconfig.mozzarella.option.badSoyokokodaSkillCooldownSeconds.@Tooltip

【隐匿行踪】的冷却时长。
范围：0~600。默认：120。

### text.autoconfig.mozzarella.option.badSoyokokodaVanishSeconds

隐匿行踪：隐身时长

### text.autoconfig.mozzarella.option.badSoyokokodaVanishSeconds.@Tooltip

平时按技能时的隐身时长。
隐身期间不隐藏手持物品，开枪会立刻结束隐身。
范围：1~60。默认：10。

### text.autoconfig.mozzarella.option.badSoyokokodaShortVanishSeconds

隐匿行踪：脱身隐身

### text.autoconfig.mozzarella.option.badSoyokokodaShortVanishSeconds.@Tooltip

自身高亮期间按技能时的隐身时长，同时清除高亮。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.badSoyokokodaEscapeSpeedSeconds

隐匿行踪：脱身加速

### text.autoconfig.mozzarella.option.badSoyokokodaEscapeSpeedSeconds.@Tooltip

脱身时附带加速的持续时长。
0 = 不加速。
范围：0~30。默认：3。

### text.autoconfig.mozzarella.option.badSoyokokodaEscapeSpeedLevel

隐匿行踪：加速等级

### text.autoconfig.mozzarella.option.badSoyokokodaEscapeSpeedLevel.@Tooltip

脱身时那段加速的效果等级。
范围：1~5。默认：2。

### text.autoconfig.mozzarella.option.badSoyokokodaHasteKillCooldownReturnPct

隐匿行踪·急行：返还击杀冷却（%）

### text.autoconfig.mozzarella.option.badSoyokokodaHasteKillCooldownReturnPct.@Tooltip

击杀后在狙击枪冷却期间脱身（技能栏此时显示【隐匿行踪·急行】）时，把那份击杀冷却的剩余时间按这个百分比抹掉。
100 ＝ 直接清空；0 ＝ 关闭这条效果。
范围：0~100。默认：50。

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationBullets

隐匿行踪·代偿：给予的马格南

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationBullets.@Tooltip

上一次射击未命中时，代偿版【隐匿行踪】给出的马格南子弹数。
0 = 不给子弹。
范围：0~8。默认：1。

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationVanishTicks

隐匿行踪·代偿：隐身与消高亮时长

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationVanishTicks.@Tooltip

代偿版的隐身时长，同时也是"抹掉高亮"的时长（单位：刻）。
这段时间过去后，原来的高亮按剩余时间接着走完。
50 刻 = 2.5 秒。
范围：0~200。默认：50。

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationCooldownSeconds

隐匿行踪·代偿：冷却

### text.autoconfig.mozzarella.option.badSoyokokodaCompensationCooldownSeconds.@Tooltip

代偿版【隐匿行踪】用掉之后进入的冷却。
常规版读「隐匿行踪：冷却」。
范围：0~600。默认：60。

### text.autoconfig.mozzarella.option.badSoyokokodaMagnumPrice

商店：马格南售价

### text.autoconfig.mozzarella.option.badSoyokokodaMagnumPrice.@Tooltip

普通马格南子弹的售价。
范围：0~300。默认：90。

### text.autoconfig.mozzarella.option.badSoyokokodaSilencedMagnumPrice

商店：消音马格南售价

### text.autoconfig.mozzarella.option.badSoyokokodaSilencedMagnumPrice.@Tooltip

消音马格南子弹的售价。
范围：0~300。默认：175。

### text.autoconfig.mozzarella.option.badSoyokokodaPiercingMagnumPrice

商店：穿墙马格南售价

### text.autoconfig.mozzarella.option.badSoyokokodaPiercingMagnumPrice.@Tooltip

穿墙马格南子弹的售价。
范围：0~2000。默认：340。

### text.autoconfig.mozzarella.option.badSoyokokodaPenetratingMagnumPrice

商店：贯穿马格南售价

### text.autoconfig.mozzarella.option.badSoyokokodaPenetratingMagnumPrice.@Tooltip

贯穿马格南子弹的售价。
范围：0~300。默认：125。

### text.autoconfig.mozzarella.option.badSoyokokodaPenetratingHighlightSeconds

贯穿马格南：高亮时长

### text.autoconfig.mozzarella.option.badSoyokokodaPenetratingHighlightSeconds.@Tooltip

贯穿马格南开火后自身被全图透视高亮的时长。
范围：0~60。默认：6。

### text.autoconfig.mozzarella.option.badSoyokokodaLockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.badSoyokokodaLockpickPrice.@Tooltip

【开锁器】的售价。
范围：0~2000。默认：80。

### text.autoconfig.mozzarella.option.badSoyokokodaCrowbarPrice

商店：撬棍售价

### text.autoconfig.mozzarella.option.badSoyokokodaCrowbarPrice.@Tooltip

【撬棍】的售价。
范围：0~2000。默认：35。

### text.autoconfig.mozzarella.category.loose_soyokokoda

亡命凑so

### text.autoconfig.mozzarella.option.looseSoyokokodaVanishSeconds

隐匿行踪：免疫直觉

### text.autoconfig.mozzarella.option.looseSoyokokodaVanishSeconds.@Tooltip

亡命凑so 平时按技能后不被直觉透视的时长。
持续期间开枪会令其立刻失效。
范围：1~60。默认：10。

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteWindowSeconds

隐匿行踪：急行窗口

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteWindowSeconds.@Tooltip

每次开枪后，技能临时变为【隐匿行踪·急行】的窗口时长。
窗口内按技能即获得加速并进入冷却。
范围：1~30。默认：5。

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteSpeedSeconds

急行：加速时长

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteSpeedSeconds.@Tooltip

急行窗口内按技能附带加速的持续时长。
0 = 不加速。
范围：0~30。默认：5。

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteSpeedLevel

急行：加速等级

### text.autoconfig.mozzarella.option.looseSoyokokodaHasteSpeedLevel.@Tooltip

急行窗口内那段加速的效果等级。
范围：1~5。默认：1。

### text.autoconfig.mozzarella.option.looseSoyokokodaSkillCooldownSeconds

隐匿行踪：冷却

### text.autoconfig.mozzarella.option.looseSoyokokodaSkillCooldownSeconds.@Tooltip

亡命凑so 主动技能的冷却时长，独立于凑so 的冷却。
范围：0~600。默认：30。

### text.autoconfig.mozzarella.category.saeki_miria

佐伯米莉亚

### text.autoconfig.mozzarella.option.saekiMiriaChargeSeconds

互换：蓄力时长

### text.autoconfig.mozzarella.option.saekiMiriaChargeSeconds.@Tooltip

技能键需按住多久，【互换】才成立。
目标移动、走远、准心移开或松手都会中断。
范围：1~30。默认：10。

### text.autoconfig.mozzarella.option.saekiMiriaSwapSeconds

互换：持续时长

### text.autoconfig.mozzarella.option.saekiMiriaSwapSeconds.@Tooltip

一次【互换】的持续时间，到点强制换回。
范围：5~600。默认：90。

### text.autoconfig.mozzarella.option.saekiMiriaRange

互换：施法距离

### text.autoconfig.mozzarella.option.saekiMiriaRange.@Tooltip

【互换】可作用的最大距离，无视方块遮挡。
范围：1~32。默认：4。

### text.autoconfig.mozzarella.option.saekiMiriaCooldownSeconds

互换：冷却

### text.autoconfig.mozzarella.option.saekiMiriaCooldownSeconds.@Tooltip

一次互换结束后到再次使用的间隔。
蓄力中断不进入冷却。
范围：0~600。默认：0。

### text.autoconfig.mozzarella.option.saekiMiriaSkillCost

互换：技能花费

### text.autoconfig.mozzarella.option.saekiMiriaSkillCost.@Tooltip

使用一次【互换】消耗的金币，互换成立时扣除。
按下技能键时即检查余额。
0 = 免费。
范围：0~300。默认：200。

### text.autoconfig.mozzarella.option.saekiMiriaSwapItems

互换：连物品一起换

### text.autoconfig.mozzarella.option.saekiMiriaSwapItems.@Tooltip

互换时是否连同背包、快捷栏、盔甲与副手物品一并交换。
开：物品随职业一同交换。
关：双方保留各自物品。
默认：开。

### text.autoconfig.mozzarella.option.saekiMiriaSwapBalance

互换：连金币一起换

### text.autoconfig.mozzarella.option.saekiMiriaSwapBalance.@Tooltip

互换时是否连同金币一并交换。
与「连物品一起换」各自独立。
默认：关。

### text.autoconfig.mozzarella.option.saekiMiriaSwapMuteSeconds

互换：静音时长

### text.autoconfig.mozzarella.option.saekiMiriaSwapMuteSeconds.@Tooltip

互换成立后，双方有多少秒无法打字与语音。
0 = 不静音。
范围：0~60。默认：10。

### text.autoconfig.mozzarella.option.saekiMiriaWishDeaths

未完成的心愿：所需死亡人数

### text.autoconfig.mozzarella.option.saekiMiriaWishDeaths.@Tooltip

本局累计死亡达到多少人之后，才能对尸体使用【互换·未完成的心愿】。
被复活过的人再次死亡也计入。
范围：0~30。默认：6。

### text.autoconfig.mozzarella.option.saekiMiriaWishInheritIdentity

未完成的心愿：复活的玩家保留原身份

### text.autoconfig.mozzarella.option.saekiMiriaWishInheritIdentity.@Tooltip

关：被拉回的人承接米莉亚的职业、修饰符、皮肤与位置（照【互换】办）。
开：保留自己的职业、物品与金币，仅单纯复活。
两种口径下米莉亚都死亡，且不计入任何人的击杀。
默认：关。

### text.autoconfig.mozzarella.category.scene

稀音

### text.autoconfig.mozzarella.option.sceneCarPrice

商店：摄影车售价

### text.autoconfig.mozzarella.option.sceneCarPrice.@Tooltip

稀音商店中【摄影车】的售价。
范围：1~1000。默认：200。

### text.autoconfig.mozzarella.option.sceneFilmPrice

商店：彩色相纸售价

### text.autoconfig.mozzarella.option.sceneFilmPrice.@Tooltip

稀音商店中【彩色相纸】的售价。
范围：1~500。默认：50。

### text.autoconfig.mozzarella.option.sceneFilmPerPurchase

彩色相纸：单次数量

### text.autoconfig.mozzarella.option.sceneFilmPerPurchase.@Tooltip

稀音商店中每次购买【彩色相纸】获得的张数。
范围：1~16。默认：2。

### text.autoconfig.mozzarella.option.sceneRemotePrice

商店：遥控器售价

### text.autoconfig.mozzarella.option.sceneRemotePrice.@Tooltip

稀音商店中【遥控器】的售价。
范围：1~500。默认：50。

### text.autoconfig.mozzarella.option.sceneSprintSeconds

稀音：奔跑时长

### text.autoconfig.mozzarella.option.sceneSprintSeconds.@Tooltip

稀音体力上限对应的最长连续奔跑时长。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.sceneSlownessLevel

稀音：缓慢等级

### text.autoconfig.mozzarella.option.sceneSlownessLevel.@Tooltip

未骑乘摄影车时持续获得的缓慢效果等级。
0 = 关闭。
范围：0~4。默认：1。

### text.autoconfig.mozzarella.option.sceneMoodDrainReductionLevel

稀音：理智减缓等级

### text.autoconfig.mozzarella.option.sceneMoodDrainReductionLevel.@Tooltip

被动理智值下降速率的减缓等级。
1 级 = -30%，2 级 = -60%，3 级 = -90%。
范围：0~3。默认：1。

### text.autoconfig.mozzarella.option.sceneRecallCooldownSeconds

回收：冷却

### text.autoconfig.mozzarella.option.sceneRecallCooldownSeconds.@Tooltip

【回收】的冷却时长。
范围：0~300。默认：30。

### text.autoconfig.mozzarella.option.sceneRedeployCooldownSeconds

摄影车：再部署时长

### text.autoconfig.mozzarella.option.sceneRedeployCooldownSeconds.@Tooltip

使用【回收】后摄影车无法放置的时长。
范围：0~120。默认：15。

### text.autoconfig.mozzarella.option.rcCarControlRangeBlocks

摄影车：遥控距离

### text.autoconfig.mozzarella.option.rcCarControlRangeBlocks.@Tooltip

摄影车的最大遥控距离，超出即自动断开。
范围：8~128。默认：36。

### text.autoconfig.mozzarella.option.rcCarDetonateRadiusBlocks

摄影车：自爆半径

### text.autoconfig.mozzarella.option.rcCarDetonateRadiusBlocks.@Tooltip

摄影车自爆可击杀玩家的半径。
范围：1~8。默认：3。

### text.autoconfig.mozzarella.option.rcCarFilmCapacity

摄影车：相纸容量

### text.autoconfig.mozzarella.option.rcCarFilmCapacity.@Tooltip

单台摄影车可容纳的彩色相纸数。
范围：1~64。默认：2。

### text.autoconfig.mozzarella.option.rcCarSpeedPct

摄影车：车速

### text.autoconfig.mozzarella.option.rcCarSpeedPct.@Tooltip

摄影车车速的缩放倍率百分比。
100 = 基准速度，约 4.4 格/秒。
范围：10~300。默认：100。

### text.autoconfig.mozzarella.option.rcCarMaxPerPlayer

摄影车：每人上限

### text.autoconfig.mozzarella.option.rcCarMaxPerPlayer.@Tooltip

每名玩家同时可部署的摄影车数量。
范围：1~8。默认：2。

### text.autoconfig.mozzarella.option.rcCarRideDespawn

摄影车：骑乘销毁

### text.autoconfig.mozzarella.option.rcCarRideDespawn.@Tooltip

骑乘摄影车是否累计销毁倒计时。
开：累计骑乘时间，到时销毁。
关：骑乘不销毁。
默认：开。

### text.autoconfig.mozzarella.option.rcCarRideDespawnSeconds

摄影车：销毁倒计时

### text.autoconfig.mozzarella.option.rcCarRideDespawnSeconds.@Tooltip

摄影车累计骑乘的最大时长，达到后销毁。
范围：5~600。默认：60。

### text.autoconfig.mozzarella.option.rcCarAllowNonSceneRide

摄影车：允许他人骑乘

### text.autoconfig.mozzarella.option.rcCarAllowNonSceneRide.@Tooltip

稀音以外的职业是否可以骑乘摄影车。
开：任何玩家均可骑乘。
关：仅稀音可骑乘。
默认：开。

### text.autoconfig.mozzarella.option.rcCarDetonateLethal

摄影车：自爆击杀

### text.autoconfig.mozzarella.option.rcCarDetonateLethal.@Tooltip

摄影车自爆是否可以击杀玩家。
开：范围内玩家死亡。
关：仅有爆炸声光。
默认：关。

### text.autoconfig.mozzarella.option.rcCarAllowOthersRetrievePhoto

摄影车：允许他人取照

### text.autoconfig.mozzarella.option.rcCarAllowOthersRetrievePhoto.@Tooltip

稀音以外的职业是否可从摄影车取出照片。
开：任何玩家均可取出。
关：仅稀音可取出。
默认：关。

### text.autoconfig.mozzarella.option.meituanOrderBaseSeconds

送单时间：基础秒数

### text.autoconfig.mozzarella.option.meituanOrderBaseSeconds.@Tooltip

接单后获得的基础配送时间：死线 = 接单时刻 + 该值 + 该单增量，与进行中订单数无关。
范围：1~120。默认：20。

### text.autoconfig.mozzarella.option.meituanOrderPerOrderSeconds

送单时间：每单秒数

### text.autoconfig.mozzarella.option.meituanOrderPerOrderSeconds.@Tooltip

每接一笔常规订单固定追加的配送时长，不乘以进行中订单数。
范围：0~60。默认：10。

### text.autoconfig.mozzarella.option.meituanPickupExtraPerOrderSeconds

取货单：额外秒数

### text.autoconfig.mozzarella.option.meituanPickupExtraPerOrderSeconds.@Tooltip

每接一笔食物与饮品取货单，在常规订单增量之上固定追加的时长。
范围：0~60。默认：10。

### text.autoconfig.mozzarella.option.meituanDiscountPercent

订单机：折扣百分比

### text.autoconfig.mozzarella.option.meituanDiscountPercent.@Tooltip

订单机价格 = 商店价 × (100 - 该值) / 100，向下取整后四舍五入到 5 的倍数。
范围：0~100。默认：25。

### text.autoconfig.mozzarella.option.meituanRewardPercent

报酬：入账百分比

### text.autoconfig.mozzarella.option.meituanRewardPercent.@Tooltip

外卖员交付后实际入账 = 订单金额 × 该百分比 / 100，向下取整。
顾客实付金额不变。
范围：0~100。默认：25。

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyCoins

超时：每秒扣款

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyCoins.@Tooltip

每笔订单超时后每秒的基础扣款额（递增另计）。
0 = 不扣。
范围：0~200。默认：1。

### text.autoconfig.mozzarella.option.meituanKnowCustomer

保密发货：显示顾客名

### text.autoconfig.mozzarella.option.meituanKnowCustomer.@Tooltip

外卖员是否知晓下单玩家，关闭后 HUD 不显示顾客名。
开：显示顾客名。
关：不显示，透视轮廓照旧。
默认：关。

### text.autoconfig.mozzarella.option.meituanHideGoodsInfo

保密发货：隐藏货物

### text.autoconfig.mozzarella.option.meituanHideGoodsInfo.@Tooltip

外卖员的订单 HUD 与交付提示是否隐藏普通订单的货物信息。
取货订单照旧显示。
默认：开。

### text.autoconfig.mozzarella.option.meituanIndependentDeliveryTime

送单时间：独立计时

### text.autoconfig.mozzarella.option.meituanIndependentDeliveryTime.@Tooltip

外卖员各笔订单是否各自独立计时。
开：每笔订单自接单时刻起算固定工期，互不影响。
关：名下所有订单共享一份配送时间，接新单会顺延旧单。
默认：关。

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyStacks

超时：扣款叠加

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyStacks.@Tooltip

同时有多笔订单超时时，每秒的扣款如何计算。
开：每秒扣款 = 各超时订单当前扣款额之和。
关：取各超时订单当前扣款额中的最大值。
默认：关。

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyEscalation

超时：扣款递增

### text.autoconfig.mozzarella.option.meituanOvertimePenaltyEscalation.@Tooltip

每笔订单超时后，每秒扣款比上一秒递增的金币数。
每笔订单各自从基础值开始累加，该订单完成或作废后归零。
0 = 不递增。
范围：0~200。默认：1。

### text.autoconfig.mozzarella.option.meituanRejectOrderMinAmount

拒单：总价门槛

### text.autoconfig.mozzarella.option.meituanRejectOrderMinAmount.@Tooltip

最佳顾客的完成订单总价达到该金额后，外卖员可拒绝其以外顾客的订单。
拒单会失去职业操守。
0 = 关闭拒单。
范围：0~100000。默认：500。

### text.autoconfig.mozzarella.option.meituanInstinctHighlight

直觉：高亮外卖员

### text.autoconfig.mozzarella.option.meituanInstinctHighlight.@Tooltip

杀手直觉中是否将外卖员显示为自身职业色高亮。
开：相当于暴露位置。
关：无特殊高亮。
默认：关。

### text.autoconfig.mozzarella.option.meituanWinWithNoOrders

胜利：无人下单判定

### text.autoconfig.mozzarella.option.meituanWinWithNoOrders.@Tooltip

全场无人完成交付时外卖员是否获胜。
开：跟随平民阵营获胜。
关：不胜。
默认：关。

### text.autoconfig.mozzarella.option.meituanRefundPercent

作废：退款百分比

### text.autoconfig.mozzarella.option.meituanRefundPercent.@Tooltip

订单作废时退给顾客的实付金额百分比。
作废包括超时、顾客死亡、外卖员死亡与对局结束。
范围：0~100。默认：0。

### text.autoconfig.mozzarella.option.meituanMotorcycleOthersCanRide

摩托：允许他人骑乘

### text.autoconfig.mozzarella.option.meituanMotorcycleOthersCanRide.@Tooltip

外卖摩托是否允许其他职业骑乘。
开：任何玩家均可骑乘。
关：仅外卖员可骑乘。
默认：关。

### text.autoconfig.mozzarella.option.meituanMotorcycleMaxCount

摩托：数量上限

### text.autoconfig.mozzarella.option.meituanMotorcycleMaxCount.@Tooltip

每名外卖员同时可存在的摩托数量。
范围：1~3。默认：1。

### text.autoconfig.mozzarella.option.meituanKillableWhileDelivering

送单：可被击杀

### text.autoconfig.mozzarella.option.meituanKillableWhileDelivering.@Tooltip

身负进行中订单时外卖员是否可被击杀。
开：照常可被击杀。
关：免疫致死，掉线与挂机除外。
默认：关。

### text.autoconfig.mozzarella.option.meituanFoodPrice

订单机：食物售价

### text.autoconfig.mozzarella.option.meituanFoodPrice.@Tooltip

订单机中「食物」的未打折售价。
范围：0~200。默认：80。

### text.autoconfig.mozzarella.option.meituanDrinkPrice

订单机：饮品售价

### text.autoconfig.mozzarella.option.meituanDrinkPrice.@Tooltip

订单机中「饮品」的未打折售价。
范围：0~200。默认：80。

### text.autoconfig.mozzarella.option.meituanMotorcyclePrice

商店：摩托售价

### text.autoconfig.mozzarella.option.meituanMotorcyclePrice.@Tooltip

外卖员商店中【外卖摩托】的售价。
范围：0~500。默认：250。

### text.autoconfig.mozzarella.option.meituanOrderAcceptorPrice

商店：接单机售价

### text.autoconfig.mozzarella.option.meituanOrderAcceptorPrice.@Tooltip

外卖员商店中【接单机】的售价（接单机开局自带一把，这里是补一把的价）。
0 = 不上架。
范围：0~2000。默认：50。

### text.autoconfig.mozzarella.option.meituanShowDeliveryDistance

订单列表：显示距离

### text.autoconfig.mozzarella.option.meituanShowDeliveryDistance.@Tooltip

右侧订单列表是否实时显示与雇主的距离，单位为米。
默认：开。

### text.autoconfig.mozzarella.option.meituanAllowRepeatOrders

订单机：允许重复下单

### text.autoconfig.mozzarella.option.meituanAllowRepeatOrders.@Tooltip

已有一笔未完成订单时是否可再次下单。
开：可重复下单。
关：未完成期间订单机不可用。
默认：关。

### text.autoconfig.mozzarella.option.meituanOrderMachineCooldownSeconds

订单机：冷却

### text.autoconfig.mozzarella.option.meituanOrderMachineCooldownSeconds.@Tooltip

订单交付完成后到下次下单的冷却时长。
0 = 无冷却。
范围：0~300。默认：60。

### text.autoconfig.mozzarella.option.meituanVoidOrderCooldown

订单机：作废也冷却

### text.autoconfig.mozzarella.option.meituanVoidOrderCooldown.@Tooltip

订单作废时是否同样进入订单机冷却。
开：作废也进入冷却。
关：只有完成才进入冷却。
默认：关。

### text.autoconfig.mozzarella.category.oil_can_apples

富士犯

### text.autoconfig.mozzarella.option.oilCanApplesLockpickPrice

商店：开锁器售价

### text.autoconfig.mozzarella.option.oilCanApplesLockpickPrice.@Tooltip

富士犯商店中【开锁器】的售价（店内只有这一条）。
0 = 不上架。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.category.meituan

外卖员

### text.autoconfig.mozzarella.category.worm

区

### text.autoconfig.mozzarella.option.wormShowName

区：显示死者姓名

### text.autoconfig.mozzarella.option.wormShowName.@Tooltip

区头顶是否显示死者的名字。
默认：开。

### text.autoconfig.mozzarella.option.wormSpeedPercent

区：爬行速度

### text.autoconfig.mozzarella.option.wormSpectatorXray

区：旁观者透视

### text.autoconfig.mozzarella.option.wormSpectatorXray.@Tooltip

维持区状态期间是否保留直觉透视轮廓。
开：照常可见直觉轮廓。
关：屏蔽自身透视，停止当区后恢复。
默认：关。

### text.autoconfig.mozzarella.option.wormSpeedPercent.@Tooltip

爬行速度占原作基础速度 0.3 的百分比。
范围：10~200。默认：60。

### text.autoconfig.mozzarella.category.vote

角色投票

### text.autoconfig.mozzarella.option.voteWeightDeltaPercent

投票：权重增量

### text.autoconfig.mozzarella.option.voteWeightDeltaPercent.@Tooltip

被投中角色的刷新权重增量百分比，5 = 基线的 1.05 倍。
范围：0~200。默认：5。

### text.autoconfig.mozzarella.option.voteBaselineWeightPercent

投票：基线权重

### text.autoconfig.mozzarella.option.voteBaselineWeightPercent.@Tooltip

所有可正常刷新角色的基线权重百分比，100 = 1.0。
只有增量与基线的比值有意义。
范围：1~200。默认：100。

### text.autoconfig.mozzarella.option.voteTimeoutSeconds

投票：超时结算

### text.autoconfig.mozzarella.option.voteTimeoutSeconds.@Tooltip

发起投票后强制结算的时限。
0 = 无时限，仅靠全员提交或手动结束。
范围：0~600。默认：60。

### text.autoconfig.mozzarella.option.pollShowAuthor

职业投票：显示制作人

### text.autoconfig.mozzarella.option.pollShowAuthor.@Tooltip

局外【职业投票】是否显示投稿的制作人。
关：列表与详情页均不显示，搜索也搜不到人名。
默认：开。

### text.autoconfig.mozzarella.option.pollShowCountsToAll

职业投票：公开票数

### text.autoconfig.mozzarella.option.pollShowCountsToAll.@Tooltip

局外【职业投票】是否对所有人公开实时票数与排名。
开：所有人可见。
关：仅 OP 可见。
默认：关。

### commands.mozzarella.vote.start

已发起角色投票，窗口已发给所有在线玩家。

### commands.mozzarella.vote.already

已有进行中的投票，请先结束当前投票。

### commands.mozzarella.vote.none

当前没有进行中的投票。

### commands.mozzarella.vote.ended

已手动结算当前投票。

### commands.mozzarella.vote.weight.header

当前职业权重（自定义权重：%s，基线：%s；金色★=被投票提权）：

### commands.mozzarella.vote.weight.on

开

### commands.mozzarella.vote.weight.off

关（权重不生效，用 /toggleCustomRoleWeights 开启）

### commands.mozzarella.vote.weight.footer

共%s个可投职业，其中%s个被提权。

### commands.mozzarella.poll.header

职业投票：%1$s 人投过票，共 %2$s 份投稿

### commands.mozzarella.poll.hidden

投票期间不公开票数。

### commands.mozzarella.poll.empty

目前还没有人投票。

### commands.mozzarella.poll.reset

已清空 %s 名玩家的投票，本轮投票重新开放。

### commands.mozzarella.poll.end.done

已结束本轮投票：所有人都能看到结果，也不能再投票。

### commands.mozzarella.poll.end.already

本轮投票已经结束了。

### commands.mozzarella.poll.admin.header

投票管理员：

### commands.mozzarella.poll.admin.effective

 当前生效：%s

### commands.mozzarella.poll.admin.scope_server.short

服务器级

### commands.mozzarella.poll.admin.scope_save.short

存档级

### commands.mozzarella.poll.admin.state_open

 本轮投票进行中。

### commands.mozzarella.poll.admin.state_ended

 本轮投票已结束。

### commands.mozzarella.poll.admin.added

已把 %1$s 指定为投票管理员（%2$s）。

### commands.mozzarella.poll.admin.removed

已撤销 %1$s 的投票管理员身份（%2$s）。

### commands.mozzarella.poll.admin.already

%s 已经是投票管理员了。

### commands.mozzarella.poll.admin.not_admin

%s 不在投票管理员名单里。

### commands.mozzarella.poll.admin.cleared

已清空 %2$s 的投票管理员名单（%1$s 人）。

### commands.mozzarella.poll.admin.scope_unavailable

当前是单机 / 局域网，没有可用的服务器级名单——要服务器级请到专用服务器上执行。

### commands.mozzarella.poll.admin.cleared_all

已清空全部投票管理员名单（服务器级 %1$s 人、存档级 %2$s 人）。

### commands.mozzarella.poll.admin.no_target

找不到该玩家。

### commands.mozzarella.id.current_none

%s 现在没有任何 ID 外观（已清空）。

### commands.mozzarella.id.bad_color

颜色格式不对：%s 不是 #RRGGBB 或 RRGGBB。

### commands.mozzarella.id.cleared

已清空 %s 的全部 ID 外观。

### commands.mozzarella.id.no_team

目标玩家不在任何队伍里，没有可继承的队伍外观。

### commands.mozzarella.id.updated

已更新 %s 的 ID 外观：

### commands.mozzarella.id.gradient_too_few

渐变至少要两个颜色，只给一个不算渐变。

### commands.mozzarella.id.gradient_need_colors

该位置还没有渐变色，请至少给两个颜色（或先给颜色再换方式）。

### commands.mozzarella.id.rainbow_static

static 不支持 rainbow；彩虹流动光请用 dynamic 或 flowing。

### commands.mozzarella.id.obfuscated_name

乱码对 ID（name）不生效：它只能加在前缀或后缀上。

### commands.mozzarella.id.inherited

已从队伍 %1$s 继承颜色与前后缀（对象：%2$s），该队伍已删除。

### commands.mozzarella.weight.none

当前没有权重被改动的职业（表里没有的即默认 1.0）。

### commands.mozzarella.weight.header

当前被改过权重的职业（%s 条）：

### commands.mozzarella.weight.line

 · %s：%s

### commands.mozzarella.weight.line_boosted

 · %s：%s §7（新职业限时提升中）§r

### commands.mozzarella.weight.one

%s 当前权重：%s（%s）

### commands.mozzarella.weight.window_on

在新职业限时提升窗口内，会被写成 3.0

### commands.mozzarella.weight.window_off

不在限时提升窗口内

### commands.mozzarella.weight.all_header

所有职业的当前权重（共 %s 个，未列出的按 1.0 算；加粗显示的是被改过的）：

### commands.mozzarella.weight.all_line

 · %s：%s §8（默认）§r

### commands.mozzarella.weight.boost_header

本版本登记了概率提升的职业（%s 个，含尚未生效/已过期的）：

### commands.mozzarella.weight.boost_line

 · %s：当前权重 %s，生效时间 %s ~ %s

### commands.mozzarella.weight.boost_none

本版本还没有登记任何概率提升职业。

### commands.mozzarella.task.unknown_kind

没有名为 %s 的任务种类。目前可用：%s。

### commands.mozzarella.task.slot_taken

%s 手上已经有别的自定义任务了（宿主只有一个自定义任务槽），先让他做完。

### commands.mozzarella.task.granted

已给 %s 派发一条「%s」任务。

### message.mozzarella.sansi.dodged

对方闪避了此次攻击

### text.autoconfig.mozzarella.category.desperate_faith

绝境信徒

### text.autoconfig.mozzarella.option.desperateFaithGrantEnabled

绝境信徒：启用发放

### text.autoconfig.mozzarella.option.desperateFaithGrantEnabled.@Tooltip

是否在满足条件时，主动给最后一名杀手发放【绝境信徒】修饰符。
效果沿用宿主那一套（唯一杀手时给钱与永久增益）。
默认：开。

### text.autoconfig.mozzarella.option.desperateFaithGoodThreshold

绝境信徒：好人方人数下限

### text.autoconfig.mozzarella.option.desperateFaithGoodThreshold.@Tooltip

好人方（平民阵营 + 警长 / 义警阵营）存活人数达到该值以上才可能发放。
范围：1~40。默认：8。

### text.autoconfig.mozzarella.option.desperateFaithMaxRemainingSeconds

绝境信徒：剩余时间上限（秒）

### text.autoconfig.mozzarella.option.desperateFaithMaxRemainingSeconds.@Tooltip

本局剩余的游戏时间不超过该秒数时才可能发放。
范围：0~1800。默认：300（剩余 5 分钟以内）。

### block.mozzarella.forbidden_panel

禁止镶板

### block.mozzarella.forbidden_panel.desc

触碰到该镶板的玩家会被送往最近的合法位置。

### tooltip.mozzarella.forbidden_panel

触碰到该镶板的玩家会被送往最近的合法位置

### message.mozzarella.forbidden_panel.pushed

这里禁止通行，你被推开了

### message.mozzarella.nikaido_hiro.phone_locked

手机已上锁，无法查看

### commands.mozzarella.news.player_only

该命令只能由玩家执行（公告页是客户端界面）。

### screen.mozzarella.news.title

更新公告

### screen.mozzarella.news.hint

滚轮 / ↑ ↓ / PgUp · PgDn 滚动，Home / End 到顶到底

### screen.mozzarella.news.toc

目录

### screen.mozzarella.news.version

版本 %s

### gui.mozzarella.news.close

关闭

### commands.mozzarella.config.reload

已重载Mozzarella配置并同步给所有玩家。

### commands.mozzarella.config.player_only

该指令只能由玩家执行（用于打开配置界面）。

### commands.mozzarella.config.upload_ok

配置已应用到服务器，并同步给所有在线玩家。

### commands.mozzarella.config.upload_denied

只有OP才能修改服务器配置；你的改动仅保存在本地，已被服务端配置覆盖。

### commands.mozzarella.config.upload_bad

上传的配置数据无法解析，已忽略。

### commands.mozzarella.setmode.success

已将下一局模式设为 %s，只影响下一局，不会立即开始游戏。

### commands.mozzarella.setmode.invalid

未知模式：%s。可用模式：%s

### commands.mozzarella.setmode.random_loose

已将下一局预设为随机亡命模式，抽到：%s（只影响下一局，不会立即开始游戏）。

### itemGroup.mozzarella.main

Mozzarella

### resourcepack.mozzarella.overrides

Mozzarella 宿主文本覆盖

### effect.mozzarella.heart_racing

心跳加快

### effect.mozzarella.soyokokoda_penalty

持枪惩罚

### screen.roleintroduce.category.mozzarella

花菜

### hud.mozzarella.athlete_sprint

奔跑进度：%1$s / %2$s 米

### hud.mozzarella.athlete_milestone

达到目标，获得 50 金币

### hud.mozzarella.mood_freeze

你感到神清气爽

### hud.mozzarella.heart_racing_food

饮食不健康，身体不适

### hud.mozzarella.heart_racing_sprint

持续奔跑，身体不适

### message.mozzarella.athlete_all_four

喜报：运动员大人已完成雪人四项

### announcement.star.role.loose_soyokokoda

亡命凑so

### announcement.star.role.loose_koishi

恋跳·恋

### hud.sre.tip.gamemode.loose_soyokokoda

凑so狙狙狙

### hud.sre.tip.gamemode.loose_koishi

恋恋的无限心跳大冒险

### info.screen.roleid.loose_soyokokoda

§e§l中立阵营§r

亡命徒模式的凑so变体。
初始携带§b「狙击枪」§r、§b「倍镜」§r、§b「撬棍」§r与亡命马格南 ×64，无商店。

 · §b「狙击枪」§r无射击冷却与击杀冷却，装填冷却为 2.5 秒。
 · 体力无限，射击后不发光。
 · 亡命马格南：贯穿人数无上限，无法贯穿墙体。

§6主动技能【隐匿行踪】§r§2（冷却：${looseSoyokokodaSkillCooldownSeconds} 秒）§r
 · 令自身 ${looseSoyokokodaVanishSeconds} 秒内不被直觉透视；持续期间开枪会使其立刻失效。
 · 射击后 ${looseSoyokokodaHasteWindowSeconds} 秒内变为§6【隐匿行踪·急行】§r：额外获得 ${looseSoyokokodaHasteSpeedSeconds} 秒加速。

——
原型职业设计：soyokokoda
变体职业设计：恋恋

### info.screen.roleid.loose_soyokokoda.simple

§e§l中立阵营§r
初始携带§b「狙击枪」§r、§b「倍镜」§r、§b「撬棍」§r与亡命马格南 ×64，无商店。
§b「狙击枪」§r
 · 无射击冷却与击杀冷却，装填冷却 2.5 秒。
 · 体力无限，射击后不发光。
§b「亡命马格南」§r
 · 贯穿人数无上限，无法贯穿墙体。
§6主动技能【隐匿行踪】§r§2（冷却：${looseSoyokokodaSkillCooldownSeconds} 秒）§r
 · ${looseSoyokokodaVanishSeconds} 秒内不被直觉透视，持续期间开枪会使其立刻失效。
 · 射击后 ${looseSoyokokodaHasteWindowSeconds} 秒内变为§6【隐匿行踪·急行】§r，额外获得 ${looseSoyokokodaHasteSpeedSeconds} 秒加速。

### info.screen.roleid.loose_koishi

§e§l中立阵营§r

亡命徒模式的古明地恋变体。

 · 仅 4 格内的玩家可看见自身。
 · 暴露后，发现者持续 5 秒未看见自身，则对其恢复不可视。
 · 隔着墙时，恋跳·恋互相可见轮廓。
 · 刀无击杀冷却。

§d<隔墙轮廓>§r
 · 不可视自身：淡绿色高亮。
 · 进入范围但不可视：粉色高亮。
 · 可视自身：红色高亮。

——
职业设计：恋恋
皮肤绘制：冰冰敢摸屎（B站昵称）

### info.screen.roleid.loose_koishi.simple

§e§l中立阵营§r
仅 4 格内的玩家可看见自身；暴露后，发现者持续 5 秒未看见自身，则再次不可视。
 · 刀无击杀冷却。
§d<隔墙轮廓>§r
 · 隔着墙时，恋跳·恋互相可见轮廓：不可视为淡绿色、进入范围但不可视为粉色、可视为红色。

### block.mozzarella.elevator

电梯间

### block.mozzarella.elevator.desc

站上去跳跃或潜行，即可在同一个电梯组内上下传送。
用电梯绑定工具把多个电梯间按高度绑成一组。

### item.mozzarella.elevator_binding_tool

电梯绑定工具

### item.mozzarella.elevator_binding_tool.desc

右键电梯间进入绑定模式，该间成为组首成员。
绑定模式下右键其他电梯间加入组，左键完成绑定。
同一电梯组的电梯间按高度排序上下层。

### message.mozzarella.elevator.binding_start

已进入绑定模式，右键电梯间加入电梯组，左键完成绑定

### message.mozzarella.elevator.binding_added

已加入电梯组（共 %s 层），左键完成绑定

### message.mozzarella.elevator.binding_duplicate

该电梯间已在组内

### message.mozzarella.elevator.binding_done

电梯组绑定完成（共 %s 层）

### message.mozzarella.elevator.wrong_target

只能对电梯间使用

### message.mozzarella.elevator.no_upper

上方已无电梯间

### message.mozzarella.elevator.no_lower

下方已无电梯间

### message.mozzarella.elevator.cooldown

电梯处于使用间隔

### text.autoconfig.mozzarella.category.elevator

电梯

### text.autoconfig.mozzarella.option.elevatorCooldownSeconds

电梯：传送冷却

### text.autoconfig.mozzarella.option.elevatorCooldownSeconds.@Tooltip

使用电梯后的冷却时长，按玩家独立计时。
范围：0~10。默认：1。

### message.mozzarella.meituan.no_rider_available

外卖员暂无法接单

### message.mozzarella.meituan.faction_blocked_customer

外卖员已屏蔽你方阵营的订单

### message.mozzarella.meituan.unstoppable

你的职业操守令你不可阻挡

### message.mozzarella.meituan.cant_kill_delivering

你无法杀死具备§e【职业操守】§r的外卖员

### message.mozzarella.meituan.order_voided

你的订单已作废

### item.mozzarella.meituan.suit

外卖员服装

### death_reason.mozzarella.overtime

超时罚金耗尽

### death_reason.mozzarella.destiny_trauma

命运创伤剜刻于心

### death_reason.mozzarella.unfinished_wish

以命换命，了却未竟的心愿

### announcement.mozzarella.loose_soyokokoda.welcome

欢迎登车——亡命凑so

### announcement.mozzarella.loose_soyokokoda.premise

本场模式为：凑so狙狙狙

### announcement.mozzarella.loose_soyokokoda.goal

活到最后

### announcement.mozzarella.loose_koishi.welcome

欢迎登车——恋跳·恋

### announcement.mozzarella.loose_koishi.premise

本场模式为：恋恋的无限心跳大冒险

### announcement.mozzarella.loose_koishi.goal

活到最后

### item.mozzarella.faker.free_food_count

伪造食物（免费 × %s）

### hud.mozzarella.faker.free_charges

免费次数：枪 × %s · 食物 × %s

### text.autoconfig.mozzarella.option.sansiSixthSenseCooldownReturnPct

第六感：返还冷却

### text.autoconfig.mozzarella.option.sansiSixthSenseCooldownReturnPct.@Tooltip

【第六感】触发免死时，返还攻击者所用武器剩余冷却的百分比。
范围：0~100。默认：75。

### message.mozzarella.meituan.overtime_start

!!!订单已超时!!!

### message.mozzarella.meituan.order_voided.meituan_death

你的订单已作废：外卖员死亡

### message.mozzarella.meituan.order_voided.customer_death

你的订单已作废：顾客死亡

### message.mozzarella.meituan.order_voided.meituan_gone

你的订单已作废：外卖员已离场

### message.mozzarella.meituan.order_voided.stolen

你的订单已作废：货物被窃

### message.mozzarella.meituan.order_voided.timeout

你的订单已作废：配送超时

### message.mozzarella.meituan.order_voided.game_end

你的订单已作废：对局结束

### announcement.star.win.loose_ends

结局已定！

### announcement.star.win.loose_end

结局已定！

### announcement.star.loose_ends.winner

亡命者 %s 获胜！

### announcement.star.loose_ends.goal

激烈的战斗最终迎来胜者！

### announcement.mozzarella.loose_end.win_title

结局已定！

### announcement.mozzarella.loose_end.win_message

激烈的战斗最终迎来胜者！

### announcement.mozzarella.loose_soyokokoda.winner

亡命凑so %s 获胜！

### announcement.mozzarella.loose_koishi.winner

恋跳·恋 %s 获胜！

### announcement.star.role.tono_hanna

远野汉娜

### announcement.star.goals.tono_hanna

这就是本小姐的魔法desuwa！

### info.screen.roleid.tono_hanna

§a§l平民阵营§r

§6主动技能【飘浮】§r§2（冷却：${tonoHannaFloatCooldownSeconds} 秒）§r
 · 点按 [${key:ability}] 进入§d<飘浮>§r状态，再次点按退出；手持§b「扫帚」§r或§b「魔法扫帚」§r按 [右键] 同样可以开关。
 · §d<飘浮>§r因体力耗尽而强制中断后，进入冷却；主动退出不进入冷却。

§d<飘浮>§r：
 · §d<飘浮>§r时将持续消耗体力，消耗速度为疾跑的 ${tonoHannaDrainPctNoBroom}% ，无视重力移动，且不会在直觉中显示轮廓。
 · 体力耗尽会强制中断§d<飘浮>§r。
 · 进入§d<飘浮>§r时：若位于地面，则会升高 0.5 格；若手持§b「魔法扫帚」§r，则会令半径 ${tonoHannaEscortRadiusBlocks} 格内最近的其他玩家一并进入§d<飘浮>§r。
 · §d<飘浮>§r最高离地 0.5 格，无法上升。
 · §d<飘浮>§r以任意方式结束后，被连带进入§d<飘浮>§r的玩家会一同结束。

§b「扫帚」§r§2（售价：${tonoHannaBroomPrice} 金币）§r
 · 通过商店购买获得，购买后，可再花费 ${tonoHannaBroomEnchantPrice} 金币附魔，升级为§b「魔法扫帚」§r。
 · §d<飘浮>§r时，若手持§b「扫帚」§r，则体力消耗速度降低至疾跑的 ${tonoHannaDrainPctBroom}% ；若手持§b「魔法扫帚」§r，则体力消耗速度进一步减少至疾跑的 ${tonoHannaDrainPctMagicBroom}% 。
 · 至多同时拥有 1 把任意§b「扫帚」§r。

——
职业设计：三四丶

——
§7相关配置：

飘浮速度：${tonoHannaFloatSpeedPct}%
飘浮期间对直觉隐形：开§r

### info.screen.roleid.tono_hanna.simple

§a§l平民阵营§r
§6主动技能【飘浮】§r§2（冷却：10 秒）§r
 · 点按 [${key:ability}] 进入§d<飘浮>§r状态，再次点按退出；手持§b「扫帚」§r或§b「魔法扫帚」§r按 [右键] 同样可以开关。
 · 因体力耗尽而强制中断后进入冷却。
§d<飘浮>§r
 · 持续消耗体力，消耗速度为疾跑的 150% ；无视重力移动，最高离地 0.5 格且无法上升。
 · 不会在直觉中显示轮廓。
 · 若手持§b「魔法扫帚」§r，则令半径 ${tonoHannaEscortRadiusBlocks} 格内最近的其他玩家一并进入§d<飘浮>§r，自身§d<飘浮>§r结束后一同结束。
§b「扫帚」§r§2（售价：${tonoHannaBroomPrice} 金币）§r
 · 购买后可再花费 ${tonoHannaBroomEnchantPrice} 金币附魔为§b「魔法扫帚」§r。
 · §d<飘浮>§r时手持§b「扫帚」§r或§b「魔法扫帚」§r，体力消耗速度分别降低至疾跑的 125% 或 75% 。

### skill.mozzarella.tono_hanna.float

飘浮

### item.mozzarella.broom

扫帚

### item.mozzarella.broom.desc

手持时飘浮更省体力。

### item.mozzarella.broom.enchant

为扫帚附魔

### item.mozzarella.magic_broom

魔法扫帚

### item.mozzarella.magic_broom.desc

手持时飘浮最省体力，并可使身边最近的玩家一起飘浮。

### message.mozzarella.tono_hanna.float_on

§d<飘浮>§r已开启

### message.mozzarella.tono_hanna.float_off

§d<飘浮>§r已关闭

### message.mozzarella.tono_hanna.stamina_out

体力耗尽，§d<飘浮>§r被迫中断

### message.mozzarella.tono_hanna.no_stamina

体力不足，无法飘浮

### message.mozzarella.tono_hanna.escort_lifted

你被一起抬了起来

### message.mozzarella.tono_hanna.escort_released

你被放了下来

### message.mozzarella.tono_hanna.enchant_no_broom

背包里没有§b「扫帚」§r

### message.mozzarella.tono_hanna.enchant_has_magic

你已有 1 把§b「魔法扫帚」§r

### message.mozzarella.tono_hanna.enchant_full

背包已满，附魔失败

### message.mozzarella.tono_hanna.enchant_ok

§b「扫帚」已附魔为「魔法扫帚」§r

### text.autoconfig.mozzarella.category.tono_hanna

远野汉娜

### text.autoconfig.mozzarella.option.tonoHannaDrainPctNoBroom

飘浮体力消耗：空手（%）

### text.autoconfig.mozzarella.option.tonoHannaDrainPctNoBroom.@Tooltip

空手飘浮时体力条的消耗速率，100 ＝ 与疾跑同速。
越大越费：150 就是每秒烧掉 1.5 倍。
范围：25~500。默认：150。

### text.autoconfig.mozzarella.option.tonoHannaDrainPctBroom

飘浮体力消耗：扫帚（%）

### text.autoconfig.mozzarella.option.tonoHannaDrainPctBroom.@Tooltip

手持（主手或副手）<扫帚>飘浮时体力条的消耗速率。
范围：25~500。默认：125。

### text.autoconfig.mozzarella.option.tonoHannaDrainPctMagicBroom

飘浮体力消耗：魔法扫帚（%）

### text.autoconfig.mozzarella.option.tonoHannaDrainPctMagicBroom.@Tooltip

手持<魔法扫帚>飘浮时体力条的消耗速率。
范围：25~500。默认：75。

### text.autoconfig.mozzarella.option.tonoHannaFloatSpeedPct

飘浮速度（%）

### text.autoconfig.mozzarella.option.tonoHannaFloatSpeedPct.@Tooltip

飘浮时的水平移动速度，100 ＝ 原版空中移动那一档。
实测口径：默认 100 的体感与疾跑接近（约 4.4 格/秒）；200 约两倍疾跑，300 约三倍。
范围：25~300。默认：100。

### text.autoconfig.mozzarella.option.tonoHannaFloatCooldownSeconds

【飘浮】冷却（秒）

### text.autoconfig.mozzarella.option.tonoHannaFloatCooldownSeconds.@Tooltip

【飘浮】的冷却时长。技能本体释放时不进冷却（技能栏一直显示就绪），只有体力耗尽被强制中断时才上这条冷却。
范围：0~600。默认：10。

### text.autoconfig.mozzarella.option.tonoHannaBroomPrice

商店：扫帚售价

### text.autoconfig.mozzarella.option.tonoHannaBroomPrice.@Tooltip

商店里<扫帚>的价格。
设为 0 则不上架。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.tonoHannaBroomEnchantPrice

商店：为扫帚附魔售价

### text.autoconfig.mozzarella.option.tonoHannaBroomEnchantPrice.@Tooltip

商店里<为扫帚附魔>的价格：消耗背包里一把<扫帚>，换一把<魔法扫帚>。
设为 0 则不上架。
范围：0~2000。默认：250。

### text.autoconfig.mozzarella.option.tonoHannaEscortRadiusBlocks

魔法扫帚：连带半径（格）

### text.autoconfig.mozzarella.option.tonoHannaEscortRadiusBlocks.@Tooltip

持<魔法扫帚>飘浮时，能把多少格内最近的一名玩家一起抬起来。
设为 0 则关闭连带。
范围：0~8。默认：2。

### text.autoconfig.mozzarella.option.tonoHannaInstinctImmunityWhileFloating

飘浮期间对直觉隐形

### text.autoconfig.mozzarella.option.tonoHannaInstinctImmunityWhileFloating.@Tooltip

飘浮期间是否在所有玩家的直觉（杀手透视）中不可见。
默认：开。

### announcement.star.role.houshou_margo

宝生玛格

### announcement.star.goals.houshou_margo

为达目的，欺诈他人

### info.screen.roleid.houshou_margo

§a§l平民阵营§r

§6主动技能【模仿】§r§2（<魔力>消耗：${houshouMargoStartMana} 点）§r
§6【模仿·伪声】§r
 · 点按 [${key:ability}]，以自身为中心，令半径 ${houshouMargoMimicRadiusBlocks} 格内的玩家听到“虚假音效”。
 · 点按 [${key:switch}]，“虚假音效”在§b「左轮手枪：射击」§r、§b「环境：停电」§r、§b「注射器：刺入」§r间切换。
 · 常规类型的“虚假音效”，以自身为中心传播，音量随距离衰减，可分辨声音来源。
 · 环境类型的“虚假音效”，直接给受影响的玩家播放，无法分辨声音来源。
 · 播放§b「环境：停电」§r时，会同时响起灯闸的声音。
 · 每次播放消耗 1 点§d<魔力>§r；§d<魔力>§r不足时进入冷却，直到下一点§d<魔力>§r补充为止。
§6【模仿·痕迹】§r§2（花费：${houshouMargoTracePrice} 金币 | 冷却：${houshouMargoTraceCooldownSeconds} 秒）§r
 · 通过商店购买使用，于原地生成持续 ${houshouMargoTraceLifetimeSeconds} 秒的“虚假玩家”。
 · “虚假玩家”无法移动、无碰撞体积、无法被命中，子弹会穿身而过。
 · “虚假玩家”常态隐身，仅宝生玛格可见；开启直觉的其他玩家看到的是一圈轮廓，颜色与普通平民的直觉轮廓完全一致（旁观 / 创造模式看到的是职业色）。
 · “虚假玩家”在直觉中依然显示轮廓。

§d<魔力>§r
 · 初始 1 点，每 ${houshouMargoManaRegenSeconds} 秒恢复 1 点，至多存储 ${houshouMargoMaxMana} 点。
 · 右下角显示当前§d<魔力>§r；未满时一并显示回满倒计时。

§e【欺骗】§r§2（花费：${houshouMargoFakeItemPrice} 金币）§r
 · 能够在商店购买“虚假物品”，原型包含：§b「消防斧」§r、§b「望远镜」§r、§b「存折」§r。
 · “虚假物品”的外观与原型无异，但无法使用，且会在购买 ${houshouMargoFakeItemLifetimeSeconds} 秒后消失。
 · “虚假物品”离开宝生玛格的背包、落入他人的背包 / 容器 / 尸袋，或宝生玛格死亡时，立刻消失。

——
职业设计：三四丶

### info.screen.roleid.houshou_margo.simple

§a§l平民阵营§r
§6主动技能【模仿】§r§2（<魔力>消耗：1 点）§r
 · 按 [${key:ability}] 播放模仿来的“虚假音效”，按 [${key:switch}] 在§b「左轮手枪：射击」§r、§b「环境：停电」§r、§b「注射器：刺入」§r间切换。
 · 常规类型的“虚假音效”音量随距离衰减、可分辨来源；环境类型的直接播放、无法分辨来源。
§d<魔力>§r初始 ${houshouMargoStartMana} 点，每 ${houshouMargoManaRegenSeconds} 秒恢复 1 点，至多 ${houshouMargoMaxMana} 点。
§6【模仿·痕迹】§r§2（花费：${houshouMargoTracePrice} 金币 | 冷却：${houshouMargoTraceCooldownSeconds} 秒）§r
 · 于原地生成持续 ${houshouMargoTraceLifetimeSeconds} 秒的“虚假玩家”，无法移动、无碰撞体积、无法被命中。
 · “虚假玩家”仅宝生玛格可见，在直觉中显示为普通平民轮廓。
§e【欺骗】§r§2（花费：${houshouMargoFakeItemPrice} 金币）§r
 · 可购买“虚假物品”，原型为§b「消防斧」§r、§b「望远镜」§r、§b「存折」§r。
 · 外观与真货无异，但无法使用，购买 ${houshouMargoFakeItemLifetimeSeconds} 秒后消失。

### skill.mozzarella.houshou_margo.voice_revolver

模仿·伪声（左轮手枪：射击）

### skill.mozzarella.houshou_margo.voice_blackout

模仿·伪声（环境：停电）

### skill.mozzarella.houshou_margo.voice_brew

模仿·伪声（注射器：刺入）

### item.mozzarella.houshou_margo.trace

模仿·痕迹

### item.mozzarella.houshou_margo.fake_fire_axe

虚假消防斧

### item.mozzarella.houshou_margo.fake_spyglass

虚假望远镜

### item.mozzarella.houshou_margo.fake_passbook

虚假存折

### hud.mozzarella.houshou_margo.mana

魔力：%s / %s

### hud.mozzarella.houshou_margo.mana_regen

魔力：%s / %s（%s 秒后回复 1 点）

### message.mozzarella.houshou_margo.no_mana

魔力不足

### message.mozzarella.houshou_margo.voice_cast

已播放“虚拟音效”

### message.mozzarella.houshou_margo.trace_spawned

痕迹已留在原地

### text.autoconfig.mozzarella.category.houshou_margo

宝生玛格

### text.autoconfig.mozzarella.option.houshouMargoMaxMana

魔力上限

### text.autoconfig.mozzarella.option.houshouMargoMaxMana.@Tooltip

【魔力】能存几点。两个【模仿】技能各消耗 1 点。
范围：1~10。默认：2。

### text.autoconfig.mozzarella.option.houshouMargoManaRegenSeconds

魔力恢复间隔（秒）

### text.autoconfig.mozzarella.option.houshouMargoManaRegenSeconds.@Tooltip

每多少秒恢复 1 点魔力。
满魔力时不计时（倒计时重置）；花掉一点之后要重新数满一个间隔。
范围：5~600。默认：60。

### text.autoconfig.mozzarella.option.houshouMargoStartMana

开局魔力

### text.autoconfig.mozzarella.option.houshouMargoStartMana.@Tooltip

开局给几点魔力（上限见「魔力上限」）。
范围：0~10。默认：1。

### text.autoconfig.mozzarella.option.houshouMargoMimicRadiusBlocks

【模仿·伪声】传播半径（格）

### text.autoconfig.mozzarella.option.houshouMargoMimicRadiusBlocks.@Tooltip

模仿音效能被听到的半径。原版音效包的传播范围 = 音量 × 16 格，这里按半径折算音量。
范围：1~64。默认：18。

### text.autoconfig.mozzarella.option.houshouMargoTracePrice

商店：【模仿·痕迹】售价

### text.autoconfig.mozzarella.option.houshouMargoTracePrice.@Tooltip

商店里【模仿·痕迹】的价格。设为 0 则不上架。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.houshouMargoTraceLifetimeSeconds

【模仿·痕迹】存续（秒）

### text.autoconfig.mozzarella.option.houshouMargoTraceLifetimeSeconds.@Tooltip

留下的虚假玩家能站多久。
范围：5~600。默认：60。

### text.autoconfig.mozzarella.option.houshouMargoTraceCooldownSeconds

【模仿·痕迹】冷却（秒）

### text.autoconfig.mozzarella.option.houshouMargoTraceCooldownSeconds.@Tooltip

两次购买之间的冷却（冷却挂在商店条目上，期间买不成也不扣钱）。
范围：0~1200。默认：180。

### text.autoconfig.mozzarella.option.houshouMargoFakeItemPrice

商店：「虚假物品」售价

### text.autoconfig.mozzarella.option.houshouMargoFakeItemPrice.@Tooltip

商店里消防斧 / 望远镜 / 存折三件「虚假物品」各自的价格。设为 0 则三件都不上架。
范围：0~2000。默认：100。

### text.autoconfig.mozzarella.option.houshouMargoFakeItemLifetimeSeconds

「虚假物品」存续（秒）

### text.autoconfig.mozzarella.option.houshouMargoFakeItemLifetimeSeconds.@Tooltip

买下的「虚假物品」多少秒后消失；只要落到别人的背包 / 容器 / 尸袋里，也会立刻消失。
范围：1~120。默认：10。

### announcement.star.role.nikaido_hiro

二阶堂希罗

### announcement.star.goals.nikaido_hiro

这是...回溯了吗？

### info.screen.roleid.nikaido_hiro

§a§l平民阵营§r

§e【死亡回溯·情报收集】§r
 · 初始携带§b「希罗的手机」§r，其中记录着本场对局开始时玩家的部分信息。
 · 记录信息包含：所有玩家的房间号、${hiroPhoneModifierRevealPercent}% 的玩家的修饰符。
 · 若玩家携带仅特定阵容可被分配的修饰符，则此修饰符必定为不被记录的部分。
 · 极少数对局中，§b「希罗的手机」§r会记录上场对局的信息，其中包含上场对局所有玩家的房间号、职业与修饰符。

§e【死亡回溯·既视感】§r§2（对局开始后: ${hiroDejaVuWindowSeconds} 秒）§r
 · 若二阶堂希罗半径 ${hiroDejaVuWarnRadiusBlocks} 格内仅有 ${hiroDejaVuMinOthers} ~ ${hiroDejaVuMaxOthers} 名其他玩家持续 1.5 秒，则上周目落单而死的记忆会使内心提醒自身。
 · 在§e【既视感】§r提醒期间，若二阶堂希罗半径 ${hiroDejaVuStrongRadiusBlocks} 格内存在与自身隔墙的其他玩家持续 1.5 秒，则内心会进一步警告自身。
 · 安全时间内，不会触发§e【既视感】§r。
 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 12 格中至少存在 3 名其他玩家，累计 10 秒，使其恢复。

§e【死亡回溯·局限性】§r
 · 二阶堂希罗死亡后，不会对对局产生任何影响——回溯的仅你一人，对其他人而言，你只是简单地死去。

——
职业设计：三四丶

——
§7相关配置：

手机彩蛋概率：${hiroPhoneEasterEggPercent}%§r

### info.screen.roleid.nikaido_hiro.simple

§a§l平民阵营§r
初始携带§b「希罗的手机」§r
 · 记录本场开局时所有玩家的房间号，以及 50% 玩家的修饰符；只在开局记录 1 次。
 · 手持按 [右键] 点选头像查看，玩家按房间号排序。
 · 极少数对局中会记录上场对局的信息，并额外显示职业。
§e【死亡回溯·既视感】§r§2（对局开始后：${hiroDejaVuWindowSeconds} 秒）§r
 · 半径 ${hiroDejaVuWarnRadiusBlocks} 格内仅有 ${hiroDejaVuMinOthers} ~ ${hiroDejaVuMaxOthers} 名其他玩家持续 1.5 秒时，提醒自身。
 · 提醒期间，半径 ${hiroDejaVuStrongRadiusBlocks} 格内存在隔墙的玩家，则进一步警告。
 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 12 格中至少存在 3 名其他玩家，累计 10 秒，使其恢复。
§e【死亡回溯·局限性】§r
 · 二阶堂希罗死亡后不影响对局——回溯的仅你一人。

### item.mozzarella.hiro_phone

希罗的手机

### item.mozzarella.hiro_phone.desc

二阶堂希罗的手机。
右键以查看来自上周目的玩家记录。

### message.mozzarella.nikaido_hiro.deja_vu_warn

……在这里落单是不明智的

### message.mozzarella.nikaido_hiro.deja_vu_strong

……不应该继续向前了

### screen.mozzarella.hiro_phone.title

玩家信息记录

### task.mozzarella.painting

画板作画

### screen.mozzarella.painting.title

画板

### screen.mozzarella.painting.progress

已填满 %s / %s

### screen.mozzarella.painting.hint

左键拖动上色，右键擦除；把 16×16 的格子半数填满以完成

### screen.mozzarella.painting.clear

清空

### screen.mozzarella.painting.done

绘画完毕

### screen.mozzarella.hiro_phone.empty

还没有记录

### screen.mozzarella.hiro_phone.room

房间 %s

### screen.mozzarella.hiro_phone.role

职业：%s

### screen.mozzarella.hiro_phone.modifiers

修饰符：

### screen.mozzarella.hiro_phone.none

无

### screen.mozzarella.hiro_phone.modifier_unknown

未知

### screen.mozzarella.hiro_phone.hint

点击头像查看具体信息（按房间号排序）

### text.autoconfig.mozzarella.category.nikaido_hiro

二阶堂希罗

### text.autoconfig.mozzarella.option.hiroDejaVuWindowSeconds

既视感窗口（秒）

### text.autoconfig.mozzarella.option.hiroDejaVuWindowSeconds.@Tooltip

从开局算起，多少秒之内才判定【死亡回溯·既视感】。
范围：30~900。默认：240（4 分钟）。

### text.autoconfig.mozzarella.option.hiroDejaVuWarnRadiusBlocks

既视感警告半径（格）

### text.autoconfig.mozzarella.option.hiroDejaVuWarnRadiusBlocks.@Tooltip

半径内的人数落在「下限~上限」之间（落单但附近有人）时触发警告。
范围：1~32。默认：12。

### text.autoconfig.mozzarella.option.hiroDejaVuMaxOthers

既视感人数上限

### text.autoconfig.mozzarella.option.hiroDejaVuMaxOthers.@Tooltip

半径内最多还有几名其他玩家时会警告。
范围：0~10。默认：2。

### text.autoconfig.mozzarella.option.hiroDejaVuMinOthers

既视感人数下限

### text.autoconfig.mozzarella.option.hiroDejaVuMinOthers.@Tooltip

半径内至少有几名其他玩家才算「附近有人」。填 0 = 完全落单也警告（投稿表字面口径）；默认 1 = 完全没人时不提示。
范围：0~10。默认：1。

### text.autoconfig.mozzarella.option.hiroDejaVuCooldownSeconds

既视感触发冷却（秒）

### text.autoconfig.mozzarella.option.hiroDejaVuCooldownSeconds.@Tooltip

宽容档：整段既视感回到「无」之后要静默多少秒才能再触发（状态退化时同样静默，防止贴着人数门槛来回走反复报警）。
范围：0~120。默认：5。

### text.autoconfig.mozzarella.option.hiroDejaVuStrongRadiusBlocks

既视感增强半径（格）

### text.autoconfig.mozzarella.option.hiroDejaVuStrongRadiusBlocks.@Tooltip

警告期间，这个半径内隔着墙还有玩家则进一步增强。
范围：1~32。默认：5。

### text.autoconfig.mozzarella.option.hiroPhoneEasterEggPercent

手机「上一局」彩蛋概率（%）

### text.autoconfig.mozzarella.option.hiroPhoneEasterEggPercent.@Tooltip

手机正常显示本局情报；命中这个概率、且存有上一局记录时，改为显示上一局那份并额外显示职业。
0 = 关掉彩蛋。
范围：0~100。默认：5。

### text.autoconfig.mozzarella.option.hiroPhoneModifierRevealPercent

手机显示修饰符的玩家比例（%）

### text.autoconfig.mozzarella.option.hiroPhoneModifierRevealPercent.@Tooltip

开局记录情报时按这个比例挑人：被挑中的人手机上显示修饰符，其余的人显示淡灰的「未知」。
人数向下取整；只有特殊阵营才拿得到的修饰符（如【绝境信徒】）必定落在「不显示」的那一半。
范围：25~75。默认：50。

### message.mozzarella.nikaido_hiro.deja_vu_reset

……人群的声音。这次，应该还来得及

### text.autoconfig.mozzarella.option.hiroDejaVuSustainTicks

既视感蓄力时长（刻）

### text.autoconfig.mozzarella.option.hiroDejaVuSustainTicks.@Tooltip

触发前的蓄力窗口（30 刻 = 1.5 秒）：提醒是「落单且附近有人」持续这么久；警告是提醒已触发后「墙后有人」再持续这么久（第 197 项起两条共用本项）。
冷却中 / 被禁用时不计数，免得冷却一结束立刻触发。
范围：0~200。默认：30。

### text.autoconfig.mozzarella.option.hiroDejaVuResetCount

既视感重置人数

### text.autoconfig.mozzarella.option.hiroDejaVuResetCount.@Tooltip

「回到人群中」的判定：半径内视线至少能看到几名其他玩家。
范围：1~10。默认：3。

### text.autoconfig.mozzarella.option.hiroDejaVuResetSeconds

既视感重置时长（秒）

### text.autoconfig.mozzarella.option.hiroDejaVuResetSeconds.@Tooltip

「回到人群中」需要持续多久才解除永久冷却。
范围：0~120。默认：10。

### item.mozzarella.trace_marker

模仿·痕迹

### item.mozzarella.trace_marker.desc

买下以模仿痕迹，生成§b「虚假玩家」§r。

### hud.mozzarella.nikaido_hiro.deja_vu_name

既视感

### hud.mozzarella.nikaido_hiro.state_triggered

已触发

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

### hud.mozzarella.nikaido_hiro.cd_active_now

生效中

### hud.mozzarella.nikaido_hiro.cd_ready

就绪

### hud.mozzarella.nikaido_hiro.cd_active

冷却中 %s 秒

### screen.mozzarella.hiro_phone.detail_title

个人信息

### screen.mozzarella.hiro_phone.room_label

房间号：

### screen.mozzarella.hiro_phone.role_label

职业：

### screen.mozzarella.hiro_phone.back_hint

点击任意处返回

### text.autoconfig.mozzarella.option.hiroDejaVuMode

既视感：判定等级

### text.autoconfig.mozzarella.option.hiroDejaVuMode.@Tooltip

0 = 宽容：警告是提醒的升级（不再独立触发），整段既视感回到「无」才进一次固定冷却。
1 = 标准（默认）：触发后脱离则被动被禁用，需回到人群中累计够时长才恢复。
2 = 严苛：既视感与警告各自单局只能触发一次。
切换等级后，其它等级的配置项会被禁用。

### text.autoconfig.mozzarella.option.hiroDejaVuShowCooldown

宽容：冷却是否显示

### text.autoconfig.mozzarella.option.hiroDejaVuShowCooldown.@Tooltip

仅「宽容」等级使用：是否在右下角显示一行「【既视感】就绪 / 冷却中 X.X 秒 / 生效中」。
默认：开。

### text.autoconfig.mozzarella.option.hiroDejaVuCrowdRadiusBlocks

标准：人群判定半径（格）

### text.autoconfig.mozzarella.option.hiroDejaVuCrowdRadiusBlocks.@Tooltip

仅「标准」等级使用：恢复到可用状态时，判定人群用的半径。
范围：1~32。默认：12。

### text.autoconfig.mozzarella.option.hiroDejaVuCrowdRequireSight

标准：人群是否需在视野内

### text.autoconfig.mozzarella.option.hiroDejaVuCrowdRequireSight.@Tooltip

仅「标准」等级使用：人群判定是否要求视线不被挡（隔墙的人不算）。
默认：是。

### text.autoconfig.mozzarella.option.hiroDejaVuVerticalToleranceBlocks

既视感：竖直容差（格）

### text.autoconfig.mozzarella.option.hiroDejaVuVerticalToleranceBlocks.@Tooltip

三个半径判定（提醒 / 增强 / 人群）都改成「水平距离照旧用半径 + 竖直方向只允许差这么多格」，避免楼上楼下被算成附近有人。
范围：0~16。默认：2（同层走动、上下半砖、跳一下都算；正常楼层间距 ≥3 格就不会串层）。填 0 = 只认同一水平面。

### info.screen.mozzarella.nikaido_hiro.deja_vu.0

 · §e【既视感】§r触发并离开触发范围后，将进入 ${hiroDejaVuCooldownSeconds} 秒冷却。

### info.screen.mozzarella.nikaido_hiro.deja_vu.1

 · §e【既视感】§r触发并离开触发范围后，将禁用§e【既视感】§r。
 · 禁用后，需回到人群中，令视野内半径 ${hiroDejaVuCrowdRadiusBlocks} 格中至少存在 ${hiroDejaVuResetCount} 名其他玩家，累计 ${hiroDejaVuResetSeconds} 秒，使其恢复。

### info.screen.mozzarella.nikaido_hiro.deja_vu.2

 · §e【既视感】§r每场对局仅能触发 1 次。

### announcement.star.role.rien

食指·神谕代行者

### announcement.star.goals.rien

无我梦中，阿鼻叫唤，支离灭裂

### info.screen.roleid.rien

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
 · 击杀玩家时，若目标或武器与§b「指令」§r不同，则增加 ${rienWrongTargetKarma} 层§b「业」§r；若目标与武器均与§b「指令」§r不同，则增加 ${rienBothWrongKarma} 层§b「业」§r。
 · §b「业」§r达到 5 层后，获得永久缓慢 I 。
 · §b「业」§r达到 10 层后，失去无限体力。
 · §b「业」§r达到 15 层后，心情类型变为真，并清空理智。
 · §b「业」§r达到 20 层后，接收到§b「自杀指令」§r，无法再击杀其他玩家。

§6主动技能【重抽】§r§2（冷却：${rienSkillCooldownSeconds} 秒）§r
§6【重抽·目标】§r
 · 增加 ${rienTargetKarma} 层§b「业」§r，接收重新指定目标的§b「指令」§r，优先指定与上次不同的目标。
§6【重抽·武器】§r
 · 增加 ${rienWeaponKarma} 层§b「业」§r，接收重新指定武器的§b「指令」§r。
 · 若使用时，未拥有§b「神谕终端·双蛇杖」§r，则获得 1 根，并额外增加 ${rienMissingStaffKarma} 层§b「业」§r。

§6主动技能【Furioso】§r§2（花费：${rienFuriosoPrice} 金币 | 冷却：275 秒）§r
 · 通过商店购买使用，令§b「指令」§r变为“重现那颗激愤之心”，持续 40 秒。
 · 此状态下，皮肤变为里恩，全场播放《SAIKAI - Mili》，获得 1 层临时护盾，所有武器无使用冷却，§b「业」§r不会增加。
 · 结束后，清除临时护盾，并接收新的§b「指令」§r，但皮肤不会复原。

§b「神谕终端·双蛇杖」§r§2（售价：${rienStaffPrice} 金币）§r
 · 持续变为§b「指令」§r当前指定的武器。若被其他职业获得，则固定变为§b「叉勺」§r。
 · 若当前为消耗性武器，且使用后未命中玩家，将失去§b「神谕终端·双蛇杖」§r。
 · 至多同时拥有 1 根§b「神谕终端·双蛇杖」§r。

§b「镰刀」§r
 · 长按 [${key:use}] 蓄力，松开后向前突进 10 格，仅可穿过玩家。
 · 突进后，击杀沿途玩家，至多击杀 2 名。

§b「叉勺」§r
 · 长按 [${key:use}] 蓄力 2 秒，松开后自杀。

——
职业设计：流铭

### info.screen.roleid.rien.simple

§c§l杀手阵营§r
§6主动技能【重抽】§r§2（冷却：${rienSkillCooldownSeconds} 秒）§r
 · 增加 ${rienTargetKarma} 层§b「业」§r，接收重新指定目标或武器的§b「指令」§r。
 · 未持有§b「神谕终端·双蛇杖」§r时重抽武器会获得 1 根，并额外增加 ${rienMissingStaffKarma} 层§b「业」§r。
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
§b「神谕终端·双蛇杖」§r§2（售价：${rienStaffPrice} 金币）§r
 · 持续变为§b「指令」§r当前指定的武器。
 · 消耗性武器未命中时失去，至多同时拥有 1 根。

### skill.mozzarella.rien.target

重抽·目标

### skill.mozzarella.rien.weapon

重抽·武器

### item.mozzarella.rien_staff

神谕终端·双蛇杖

### item.mozzarella.rien_furioso

Furioso

### item.mozzarella.rien_staff.tooltip

神谕终端·双蛇杖随指令变形；命中后重新抽取指令武器。

### item.mozzarella.rien_staff.foreign

其他职业持有时固定变为叉勺。

### item.mozzarella.rien_knife

神谕终端·双蛇杖·刀

### item.mozzarella.rien_revolver

神谕终端·双蛇杖·左轮手枪

### item.mozzarella.rien_shotgun

神谕终端·双蛇杖·霰弹枪

### item.mozzarella.rien_grenade

神谕终端·双蛇杖·手榴弹

### item.mozzarella.rien_scythe

神谕终端·双蛇杖·镰刀

### item.mozzarella.rien_spoon

神谕终端·双蛇杖·叉勺

### item.mozzarella.rien_knife.tooltip

左键击退；右键蓄力后松手刺击。

### item.mozzarella.rien_revolver.tooltip

右键立即开火；命中后变形，不掉落。

### item.mozzarella.rien_shotgun.tooltip

右键蓄力后松手射击；未命中则消失。

### item.mozzarella.rien_grenade.tooltip

右键蓄力后松手投掷，蓄力越久投得越远；碰撞爆炸，未命中玩家则消失。

### item.mozzarella.rien_scythe.tooltip

右键蓄力至少 %s 秒，松手冲刺 10 格，至多击杀两人。

### item.mozzarella.rien_spoon.tooltip

右键蓄力至少 2 秒后松手自杀；提前松手取消。

### directive.mozzarella.rien.knife

致：应当用小刀将 %s 削成三百三十片时

### directive.mozzarella.rien.revolver

致：应当用左轮在 %s 脑门上开一个五英寸的洞时

### directive.mozzarella.rien.shotgun

致：应当用霰弹在 %s 心脏上绽放时

### directive.mozzarella.rien.grenade

致：应当用手榴弹将 %s 化为血雾纷飞时

### directive.mozzarella.rien.scythe

应该用镰刀像某人一样，将 %s 沿着空间斩裂时

### directive.mozzarella.rien.spoon

应当用勺子挖开 %s 的头颅

### directive.mozzarella.rien.furioso

重现那颗激愤之心

### directive.mozzarella.rien.none

等待下一道指令……

### hud.mozzarella.rien.status

业：%s / 20 · %s

### hud.mozzarella.rien.two

解放Ⅰ

### hud.mozzarella.rien.four

解放Ⅱ

### hud.mozzarella.rien.five

解放Ⅲ

### text.autoconfig.mozzarella.category.rien

食指_神谕代行者

### subtitles.mozzarella.rien_windup

镰刀旋转蓄势

### subtitles.mozzarella.rien_charge_loop

镰刀持续旋转

### subtitles.mozzarella.rien_slash

镰刀斩裂空间

### subtitles.mozzarella.rien_saikai

SAIKAI — Furioso

### death_reason.mozzarella.rien_knife

使用神谕终端·双蛇杖·刀击杀

### death_reason.mozzarella.rien_revolver

使用神谕终端·双蛇杖·左轮手枪击杀

### death_reason.mozzarella.rien_shotgun

使用神谕终端·双蛇杖·霰弹枪击杀

### death_reason.mozzarella.rien_grenade

使用神谕终端·双蛇杖·手榴弹击杀

### death_reason.mozzarella.rien_scythe

使用神谕终端·双蛇杖·镰刀击杀

### death_reason.mozzarella.rien_spoon

遵循勺子指令自杀

### text.autoconfig.mozzarella.option.rienStaffPrice

神谕终端·双蛇杖价格

### text.autoconfig.mozzarella.option.rienStaffPrice.@Tooltip

神谕终端·双蛇杖价格，默认130。

### text.autoconfig.mozzarella.option.rienFuriosoPrice

Furioso 价格

### text.autoconfig.mozzarella.option.rienFuriosoPrice.@Tooltip

Furioso 价格，默认500。

### text.autoconfig.mozzarella.option.rienSkillCooldownSeconds

双技能共享冷却（秒）

### text.autoconfig.mozzarella.option.rienSkillCooldownSeconds.@Tooltip

双技能共享冷却（秒），默认30。

### text.autoconfig.mozzarella.option.rienTargetKarma

重抽目标增加的业

### text.autoconfig.mozzarella.option.rienTargetKarma.@Tooltip

重抽目标增加的业，默认2。

### text.autoconfig.mozzarella.option.rienWeaponKarma

重抽武器增加的业

### text.autoconfig.mozzarella.option.rienWeaponKarma.@Tooltip

重抽武器增加的业，默认2。

### text.autoconfig.mozzarella.option.rienMissingStaffKarma

补发神谕终端·双蛇杖额外增加的业

### text.autoconfig.mozzarella.option.rienMissingStaffKarma.@Tooltip

补发神谕终端·双蛇杖额外增加的业，默认3。

### text.autoconfig.mozzarella.option.rienBaseKnife

解放Ⅰ：刀基础权重

### text.autoconfig.mozzarella.option.rienBaseKnife.@Tooltip

解放Ⅰ：刀基础权重，默认55。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienBaseRevolver

解放Ⅰ：左轮基础权重

### text.autoconfig.mozzarella.option.rienBaseRevolver.@Tooltip

解放Ⅰ：左轮基础权重，默认45。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienBaseKnifeKarma

解放Ⅰ：每层业的刀权重增量

### text.autoconfig.mozzarella.option.rienBaseKnifeKarma.@Tooltip

解放Ⅰ：每层业的刀权重增量，默认1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienBaseRevolverKarma

解放Ⅰ：每层业的左轮权重增量

### text.autoconfig.mozzarella.option.rienBaseRevolverKarma.@Tooltip

解放Ⅰ：每层业的左轮权重增量，默认-1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedKnife

解放Ⅱ/Ⅲ：刀基础权重

### text.autoconfig.mozzarella.option.rienLiberatedKnife.@Tooltip

解放Ⅱ/Ⅲ：刀基础权重，默认20。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedRevolver

解放Ⅱ/Ⅲ：左轮基础权重

### text.autoconfig.mozzarella.option.rienLiberatedRevolver.@Tooltip

解放Ⅱ/Ⅲ：左轮基础权重，默认30。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedShotgun

解放Ⅱ/Ⅲ：霰弹枪基础权重

### text.autoconfig.mozzarella.option.rienLiberatedShotgun.@Tooltip

解放Ⅱ/Ⅲ：霰弹枪基础权重，默认30。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedGrenade

解放Ⅱ/Ⅲ：手榴弹基础权重

### text.autoconfig.mozzarella.option.rienLiberatedGrenade.@Tooltip

解放Ⅱ/Ⅲ：手榴弹基础权重，默认20。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedKnifeKarma

解放Ⅱ/Ⅲ：每层业的刀权重增量

### text.autoconfig.mozzarella.option.rienLiberatedKnifeKarma.@Tooltip

解放Ⅱ/Ⅲ：每层业的刀权重增量，默认1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedRevolverKarma

解放Ⅱ/Ⅲ：每层业的左轮权重增量

### text.autoconfig.mozzarella.option.rienLiberatedRevolverKarma.@Tooltip

解放Ⅱ/Ⅲ：每层业的左轮权重增量，默认1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedShotgunKarma

解放Ⅱ/Ⅲ：每层业的霰弹枪权重增量

### text.autoconfig.mozzarella.option.rienLiberatedShotgunKarma.@Tooltip

解放Ⅱ/Ⅲ：每层业的霰弹枪权重增量，默认-1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienLiberatedGrenadeKarma

解放Ⅱ/Ⅲ：每层业的手榴弹权重增量

### text.autoconfig.mozzarella.option.rienLiberatedGrenadeKarma.@Tooltip

解放Ⅱ/Ⅲ：每层业的手榴弹权重增量，默认-1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienScythe

解放Ⅲ：镰刀基础概率（%）

### text.autoconfig.mozzarella.option.rienScythe.@Tooltip

解放Ⅲ：镰刀基础概率（%），默认30。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### text.autoconfig.mozzarella.option.rienScytheKarma

每层业的镰刀概率增量（百分点）

### text.autoconfig.mozzarella.option.rienScytheKarma.@Tooltip

每层业的镰刀概率增量（百分点），默认-1。负权重按0处理，剩余权重归一化；不会连续三次抽中相同武器。

### preview.mozzarella.rien.on

镰刀局外预览已开启。取出背包中的测试镰刀，按 F5 切换视角；右键蓄力至少 %s 秒，松手挥砍冲刺。不会击杀玩家。关闭：/rienScytheTest off

### preview.mozzarella.rien.off

镰刀局外预览已关闭，测试镰刀已收回

### preview.mozzarella.rien.lobby_only

仅可在未开局且自身存活、非旁观模式时开启镰刀预览

### preview.mozzarella.rien.role_required

请先改为代行者：/changeRole @s mozzarella:rien

### preview.mozzarella.rien.put_away_staff

请先把背包中的神谕终端·双蛇杖及其形态放入箱子，再开启镰刀预览

### preview.mozzarella.rien.inventory_full

请先在背包中留出一个空位

### hud.mozzarella.rien.charge_ready

蓄力完成 · 松手出镰

### hud.mozzarella.rien.charging

镰刀蓄力中

### hud.mozzarella.rien.spoon_charging

叉勺蓄力中 · 提前松手取消

### hud.mozzarella.rien.spoon_ready

蓄力完成 · 松手自杀

### text.autoconfig.mozzarella.option.rienScytheChargeSeconds

镰刀蓄力时间（秒）

### text.autoconfig.mozzarella.option.rienScytheChargeSeconds.@Tooltip

默认1秒，范围1—30秒。满蓄力后可继续按住，松手才攻击；蓄力条同步使用此配置。不影响叉勺的2秒蓄力。

### text.autoconfig.mozzarella.option.rienWrongTargetKarma

仅击杀错误目标增加的业

### text.autoconfig.mozzarella.option.rienWrongTargetKarma.@Tooltip

武器正确、目标错误时增加的业，默认7。

### text.autoconfig.mozzarella.option.rienWrongWeaponKarma

仅使用错误武器增加的业

### text.autoconfig.mozzarella.option.rienWrongWeaponKarma.@Tooltip

目标正确、武器错误时增加的业，默认7。

### text.autoconfig.mozzarella.option.rienBothWrongKarma

目标和武器皆错增加的业

### text.autoconfig.mozzarella.option.rienBothWrongKarma.@Tooltip

目标与武器均不符合指令时增加的业，默认10。独立取值，不将前两项相加。

### item.mozzarella.rien_furioso.tooltip1

重现那颗激愤之心。

### item.mozzarella.rien_furioso.tooltip2

购买后立即开启，持续 40 秒；武器无冷却且不增加业。

### item.mozzarella.rien_furioso.tooltip3

期间不获得完成指令的额外 50 金币。

### item.mozzarella.rien_furioso.tooltip4

开启获得临时护盾，结束时移除临时护盾。

### item.mozzarella.rien_furioso.tooltip5

永久进入解放Ⅲ，解锁镰刀；结束后重抽指令。

### item.mozzarella.rien_furioso.tooltip6

变为里恩外观，全场播放专属音乐；结束后保留外观。

### item.mozzarella.rien_furioso.tooltip7

购买冷却与疯狂模式相同，生效期间无法重复购买。

### criterion.mozzarella.xiaonao_penalty

小脑惩罚次数

### item.mozzarella.pig_head

猪的头颅

### commands.mozzarella.xiaonao.none

当前还没有设置每月小脑榜（用法：/mzrl:xiaonao <记分板名>，记分板用 /scoreboard objectives add 名字 mozzarella:xiaonao_penalty 建）。

### commands.mozzarella.xiaonao.current

当前每月小脑榜：%1$s，榜一：%2$s。

### commands.mozzarella.xiaonao.no_top

暂无（还没有人有分数）

### commands.mozzarella.xiaonao.unknown

找不到名为 %s 的记分板。

### commands.mozzarella.xiaonao.set

已把记分板 %s 设为每月小脑榜（跨月自动清零）。

