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
