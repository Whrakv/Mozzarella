# zh_cn.json 新键稿（只放新键）

> 这份文件**只装新出现的键**（本版本新增、`zh_cn-编辑稿.md` 里还没有的那些），
> 所以它通常很短，也不会打扰你正在改的那份大编辑稿。
> 格式与主编辑稿一致：**`### 键名` 后面跟着的文字就是这个键的值**（可以多行）。
> 你在这里写好后交回，我把这些键的值合并进 `zh_cn.json`；主编辑稿会在下一次整体重跑时把它们吸收进去。

## 怎么写

1. **直接写纯文本**；需要我转换时，在值的第一行写一句要求（例如「（HUD 一行，淡灰）」「（按键写成 {key:技能键}）」）。
2. **不要动**：`${字段名}`、`${key:名字}`、`${snip:名字}`、`%s` / `%1$s` 这些占位符，数量和顺序要保持。
3. 不确定某个键用在哪、该写成什么风格时：留空不填即可，我会在汇报里说明它出现在游戏里的什么位置。

## 键名前缀速查（判断这个键是干什么的）

| 前缀 | 用途 |
| --- | --- |
| `announcement.star.role.*` / `.goals.*` | 职业公布时的职业名 / 职业目标 |
| `announcement.star.win.*` / `star.story.role.*` | 胜利播报 / 剧情文本 |
| `info.screen.roleid.*` | 职业介绍（不带后缀＝完整描述，`.simple`＝简介） |
| `message.mozzarella.*` | 游戏内提示（聊天栏 / 动作栏） |
| `skill.mozzarella.*` | 技能名与技能提示 |
| `hud.mozzarella.*` | HUD 文案 |
| `item.mozzarella.*` | 物品名与说明（`.desc`、`.@Tooltip`） |
| `screen.mozzarella.*` / `gui.mozzarella.*` | 自定义界面（投票、手机、接单机等） |
| `commands.mozzarella.*` | 指令反馈 |
| `text.autoconfig.mozzarella.option.*` | 配置项名称与 tooltip（`.@Tooltip` 是同一项的说明） |
| `text.autoconfig.mozzarella.category.*` / `config.mozzarella.group.*` | 配置界面分类名 |
| `death_reason.mozzarella.*` / `directive.mozzarella.*` | 死因 / 里恩指令文本 |
| `subtitles.mozzarella.*` | 音效字幕 |

## 颜色码速查

`§0`黑 `§1`深蓝 `§2`深绿 `§3`深青 `§4`深红 `§5`深紫 `§6`金 `§7`灰 `§8`深灰 `§9`蓝 `§a`绿 `§b`青 `§c`红 `§d`粉 `§e`黄 `§f`白
样式码：`§l`粗体 `§o`斜体 `§n`下划线 `§m`删除线 `§k`乱码 `§r`复位

## 新键

### tag.mozzarella.spectator_top

§7[最🐷旁观]

### text.autoconfig.mozzarella.option.oilCanApplesHeldAppleScale

红富士：手持大小倍数

### text.autoconfig.mozzarella.option.oilCanApplesHeldAppleScale.@Tooltip

富士犯手里那件「红富士」（汽油桶的替身外观）在手持时的放大倍数。
只在手持时生效（第一/第三人称），背包图标与掉落物不变；位置与角度完全照汽油桶。
放大后会等量增加喂食距离：每放大 1 倍 +1 格（2 倍 = 4 格）。
1.0 = 原版苹果大小。
范围：1~16。默认：2。

### commands.mozzarella.id.style_name_color_only

%s 对 ID（name）不生效：ID 只能染色（颜色 / 渐变），样式开关只能加在前缀或后缀上。

### text.autoconfig.mozzarella.category.debug

调试

### text.autoconfig.mozzarella.option.sniperDiagnostics

狙击枪诊断

### text.autoconfig.mozzarella.option.sniperDiagnostics.@Tooltip

开着时，每次左键开火都会在快捷栏标题上显示判定结果：已打出 / 没打出来 + 原因（手上不是狙击枪、还在冷却、膛里没有子弹）。
每次点击还会在日志里写一行 [SniperDiag]（客户端与服务端各一份）。
用来分辨「这一枪是我没打出来还是游戏有问题」。
默认：关。

### announcement.star.win.oil_can_apples

富士犯胜利！

### game.win.star.oil_can_apples

富士犯喂食并灌入了所有玩家！

### skill.mozzarella.pig_bo.neck

辘轳首·伸长

### text.autoconfig.mozzarella.option.pigBoNeckMaxLength

辘轳首·伸长：最长距离（格）

### text.autoconfig.mozzarella.option.pigBoNeckMaxLength.@Tooltip

按住技能键时头最多能伸多远，头可以穿墙。
范围：1~64。默认：30。

### text.autoconfig.mozzarella.option.pigBoNeckSpeed

辘轳首·伸长：速度（格/秒）

### text.autoconfig.mozzarella.option.pigBoNeckSpeed.@Tooltip

头伸出与收回的速度，两个方向相同。
范围：1~100。默认：15。

### text.autoconfig.mozzarella.option.pigBoNeckCooldownSeconds

辘轳首·伸长：冷却（秒）

### text.autoconfig.mozzarella.option.pigBoNeckCooldownSeconds.@Tooltip

头完全收回后开始计算的冷却。
范围：0~300。默认：20。

### text.autoconfig.mozzarella.option.pigBoNeckAllowItems

辘轳首·伸长：伸长时可使用道具

### text.autoconfig.mozzarella.option.pigBoNeckAllowItems.@Tooltip

开启后伸长期间仍可使用道具，道具从视角所在的头部最前端发出。
关闭时伸长期间无法使用道具。默认：关。

### announcement.star.modifier.train_wine

列车的酒

### info.screen.modifier.train_wine

连续喝两杯酒试试呢

### subtitles.mozzarella.train_wine_bgm

列车的酒：音乐

### text.autoconfig.mozzarella.category.train_wine

列车的酒

### text.autoconfig.mozzarella.option.trainWineRadius

音乐范围（格）

### text.autoconfig.mozzarella.option.trainWineRadius.@Tooltip

这个距离内的玩家能听到音乐，再往外 1.5 格内逐渐变小，更远就听不到。
范围：1~32。默认：3。

### text.autoconfig.mozzarella.option.trainWineDurationSeconds

持续时间（秒）

### text.autoconfig.mozzarella.option.trainWineDurationSeconds.@Tooltip

音乐与果冻弹跳持续多久。音乐每段约 5 秒，设得更长时按节拍循环。
范围：1~60。默认：5。

### text.autoconfig.mozzarella.option.trainWineExtendSeconds

延长时间（秒）

### text.autoconfig.mozzarella.option.trainWineExtendSeconds.@Tooltip

上头期间每再喝一杯酒水，音乐与果冻弹跳延长多久。
0 = 不延长。
范围：0~30。默认：3。

### text.autoconfig.mozzarella.option.trainWineMaxExtends

最多延长次数

### text.autoconfig.mozzarella.option.trainWineMaxExtends.@Tooltip

一次上头最多能靠再喝酒延长几次。
0 = 不限次数。
范围：0~10。默认：0（不限）。

### text.autoconfig.mozzarella.option.trainWineWindowSeconds

连喝判定（秒）

### text.autoconfig.mozzarella.option.trainWineWindowSeconds.@Tooltip

两杯酒水之间最多相隔多久，才算连续喝下两杯。
范围：1~60。默认：5。

### commands.mozzarella.randomstart.running

游戏正在进行或正在开局，不能随机开局。

### commands.mozzarella.randomstart.voting

地图投票正在进行，不能随机开局。

### commands.mozzarella.randomstart.no_map

没有可随机的地图。

### commands.mozzarella.randomstart.no_map_for_mode

连随了 %2$s 次都没抽到支持%1$s的地图。

### commands.mozzarella.randomstart.map

随机到地图：%s

### commands.mozzarella.mappool.player_only

只有玩家能打开随机地图池界面。

### commands.mozzarella.mappool.saved

随机地图池已更新：%s / %s 张地图参与随机

### commands.mozzarella.mappool.saved_empty

没有勾选任何地图：随机时照常使用全部地图

### screen.mozzarella.mappool.title

随机地图池

### screen.mozzarella.mappool.hint

勾选的地图参与随机换图，关闭界面即生效

### screen.mozzarella.mappool.count

已勾选 %s / %s

### screen.mozzarella.mappool.all

全选

### screen.mozzarella.mappool.none

全不选

### screen.mozzarella.mappool.done

完成

### screen.mozzarella.mappool.empty

没有找到任何地图

### screen.mozzarella.mappool.host_not_in_config

[未列入地图配置，宿主不会随机到]

### screen.mozzarella.mappool.host_disabled

[地图配置设为不可选，宿主不会随机到]

### screen.mozzarella.mappool.host_players

[人数限制 %s~%s]

### announcement.star.role.sansi.nameless

不得其名

### skill.mozzarella.sansi.dark_moon_infuse

附着黑夜气息

### message.mozzarella.sansi.dark_moon_need_sword

需要手持§b「黑月大剑」§r

### message.mozzarella.sansi.dark_moon_already

黑月大剑已附着黑夜气息

### message.mozzarella.sansi.dark_moon_charging

蓄力中无法附着黑夜气息

### message.mozzarella.sansi.dark_moon_faded

黑夜气息消散了

### item.mozzarella.dark_moon_greatsword

黑月大剑

### item.mozzarella.dark_moon_greatsword.desc

购买后替换“大剑”，手持黑月大剑时，小骑士三四可以按下技能键为其“附着黑夜气息”，使其下一次攻击的蓄力速度加快（%1$s%%），并且下一次满蓄攻击会将黑夜气息化作剑气发射出去，剑气会击杀其接触到的第一名玩家。
其余属性与“大剑”相同。
“附着黑夜气息”冷却%2$ss，剑气击杀玩家也会使“黑月大剑”进入击杀冷却。

### subtitles.mozzarella.dark_moon_wave

黑月大剑：剑气

### text.autoconfig.mozzarella.option.sansiDarkMoonPrice

黑月大剑：价格

### text.autoconfig.mozzarella.option.sansiDarkMoonPrice.@Tooltip

小骑士三四商店里黑月大剑的价格。
范围：0~2000。默认：450。

### text.autoconfig.mozzarella.option.sansiDarkMoonInfuseCooldownSeconds

附着黑夜气息：冷却（秒）

### text.autoconfig.mozzarella.option.sansiDarkMoonInfuseCooldownSeconds.@Tooltip

附着成功后开始计算。
范围：0~300。默认：60。

### text.autoconfig.mozzarella.option.sansiDarkMoonInfuseDurationSeconds

附着黑夜气息：持续时间（秒）

### text.autoconfig.mozzarella.option.sansiDarkMoonInfuseDurationSeconds.@Tooltip

附着后多久内没用掉，黑夜气息就会消散。
0 = 不限时，直到下一次攻击。
范围：0~300。默认：30。

### text.autoconfig.mozzarella.option.sansiDarkMoonChargeSpeedPct

附着黑夜气息：蓄力加快（%）

### text.autoconfig.mozzarella.option.sansiDarkMoonChargeSpeedPct.@Tooltip

附着后下一次攻击的蓄力速度加快多少。
例如 40：蓄满所需时间变为原来的 1/1.4。
范围：0~300。默认：40。

### text.autoconfig.mozzarella.option.sansiDarkMoonWaveRange

剑气：射程（格）

### text.autoconfig.mozzarella.option.sansiDarkMoonWaveRange.@Tooltip

剑气最远飞多远，撞墙即散。
范围：2~64。默认：24。

### text.autoconfig.mozzarella.option.sansiDarkMoonWaveSpeed

剑气：速度（格/秒）

### text.autoconfig.mozzarella.option.sansiDarkMoonWaveSpeed.@Tooltip

剑气飞行速度。
范围：5~120。默认：30。

### text.autoconfig.mozzarella.option.sansiDarkMoonNameless

黑月大剑：不得其名

### text.autoconfig.mozzarella.option.sansiDarkMoonNameless.@Tooltip

开启后，本局小骑士三四买下黑月大剑时，其职业名显示为「不得其名」。
只改显示：查阅、猜测职业的界面里仍显示原名，照常可以搜到、选中并完成击杀。
默认：开。

### scene_task.noellesroles.painting

画板作画

### text.autoconfig.mozzarella.option.haiqingFakeRevolverPrice

商店：假左轮手枪售价

### text.autoconfig.mozzarella.option.haiqingFakeRevolverPrice.@Tooltip

命运少女商店中【假左轮手枪】的售价。
0 = 不上架。
范围：0~1000。默认：80。

