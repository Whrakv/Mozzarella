# 玩家 ID 外观（`/mzrl:id`）

管理员给某名玩家改**显示名**的前后缀文字、颜色、渐变与文字样式（第 233 项整体重写，口径见
`docs/ID系统-重构需求.md`）。数据按 UUID 存在 `config/mozzarella_player_ids.json`，跨存档、跨重启保留。

## 一、命令树（严格三层：目标 → 位置 → 行为）

`<target>` **必填**，整条命令要求 **OP 2 级**；根与 `<target>` 这一层都不带执行体，
所以只打 `/mzrl:id` 会显示原版的"Unknown or incomplete command"。

```
/mzrl:id <目标>
├── prefix                                有 set
│   ├── set [<文本>]                      不带文本 = 清空文字；文本是**原版文本组件参数**（第 249 项）
│   ├── color [<16进制>]                  不带颜色 = 清掉颜色
│   ├── gradient [<static|dynamic|flowing> [颜色…|rainbow]]   gradient 单独出现 = 清掉渐变；
│   │                                                        给了方式不给颜色 = 保留原颜色只换方式（没有渐变内容则报错）
│   ├── style [bold|italic|underline|strikethrough|obfuscated]  不带 = 清掉该位置全部样式开关
│   └── clear                             文字 + 颜色 + 样式
├── name                                  与 prefix 同构，但**没有 set**（不给改名，避免冒名）
├── suffix                                与 prefix 完全同构
├── all                                   同时写三个位置（**没有 set**）
└── team                                  无子命令：继承队伍的颜色与前后缀，然后删除该队伍
```

- **`set` 用原版的文本组件参数**（第 249 项，用户 2026/10/2 二次口径）：参数类型就是
  `net.minecraft.commands.arguments.ComponentArgument`（`ComponentArgument.textComponent(buildContext)`，
  取值 `ComponentArgument.getComponent(ctx, "text")`）——`/title`、`/tellraw` 用的同一个，所以：
  - **要么是双引号字符串**（`set "hello world"`），**要么是 JSON 文本**
    （`set {"text":"A","color":"#FF0000"}`、`set [{"text":"A"},{"text":"B"}]`）；
  - `\` 转义、报错行为与原版完全一致；
  - **裸文本（没有双引号）和原版一样解析失败**——我们不再有任何"失败就当纯文字"的回退；
  - 原版该参数自带示例 `"hello world"` / `{"text":"hello world"}`（`ComponentArgument.EXAMPLES`）。
  长度按**可见字符数**截到 32（32 **码点**上限，不 trim；`clampText` 逐段截、样式保留），
  存进配置与同步给客户端的都是**规范化后的组件 JSON**。
- **基底与覆盖（第 249 项）**：`set` 存下来的那份文字是**样式基底**，`color` / `gradient` / `style`
  三样**只作覆盖**——清空覆盖时**完好复原**基底（基底从不被改写，覆盖只在渲染那一刻叠上去）。
  覆盖里设过的字段赢，没设的字段用基底自己的（同原版队伍格式的继承语义）。
- **不带值 = 清空该项**：`set` 不带文本清文字、`color` 不带颜色清颜色、`style` 不带样式名清掉该位置
  **全部**样式开关、`gradient` **单独出现**（连方式都不给）清掉渐变。
- **`gradient <方式>` 不带颜色（第 233 项 ID-12）**：该位置**已有渐变内容**（显式颜色节点，或彩虹流动光）→
  **保留内容、只把方式换掉**；该位置还没有渐变内容 → **报错**（"该位置还没有渐变色，请至少给两个颜色"）。
  `all` 时整条命令**原子**：三个位置里只要有一个没有渐变内容就整体失败，不做半截修改。
  —— 这条**推翻**了早先"`gradient <方式>` 不带颜色 = 清空"的写法。
- **不叠加**：颜色与渐变共用一个颜色槽位（`color` 与 `gradient` 互相重置）；
  渐变方式 static / dynamic / flowing 也是**互斥槽位**，三者互相重置、只能存在一个（换方式时颜色留着）。
- **颜色写法**：`#RRGGBB` 与裸 `RRGGBB` 都收。brigadier 的 `word()` 只允许 `0-9A-Za-z_-+.`，
  **不含 `#`**，所以这里用了自定义参数类型 `command/HexColorArgument`（在 `MozzarellaMod#onInitialize`
  里用 `ArgumentTypeRegistry.registerArgumentType(..., SingletonArgumentInfo.contextFree(...))` 注册，
  不注册的话命令树同步给客户端会炸）。
- **颜色与渐变是同一个槽位**：写单色就把渐变顶掉，反之亦然，不叠加。
- **渐变颜色节点是独立参数**（一个空格一个新节点，最多 8 个），不用分隔符、也不自己 split；
  **只给一个颜色会报错**（那不构成渐变）。
- `style` 一次给一个样式名（`bold` / `italic` / `underline` / `strikethrough` / `obfuscated`）；
  **同一个样式再用一次 = 取消**（切换式）；`all` 时以"三处是否都已经开着"为准，三处一起开或一起关。
  第 274 项新增 **`strikethrough`（删除线）**，与粗体 / 斜体 / 下划线完全同款（含 `all` 的"三处一起开关"），
  **不套 `obfuscated` 那种"对 name 段拒绝"的特殊处理**；文案上**没有新增 lang 键**
  （回执照旧走 `commands.mozzarella.id.updated` 那两条，摘要里用符号 `§mS`）。
- **乱码对 ID 段不生效**：`name style obfuscated` 直接拒绝并提示；`all style obfuscated`
  只作用于前缀与后缀（渲染层也会对 name 段强制忽略）。
- 每次改完回两条：`已更新 X 的 ID 外观：` + **真实渲染出来的预览**，
  再跟一行技术摘要（`prefix #FF0000 §lB | name rainbow/dynamic | suffix …`，纯字面量与符号、不用文案键）。

### 1. `clear` 的语义

| 位置 | 清掉什么 |
| --- | --- |
| `prefix` / `suffix` | 该位置的**文字 + 颜色 + 样式** |
| `name` | 只把样式恢复默认（文字不可改） |
| `all` | 这名玩家的**全部外观**（条目直接删掉，不留空壳） |

### 2. `team`（第 249 项口径修正 + 第 276 项）

`/mzrl:id <目标> team` 把目标当前队伍的**前后缀原样搬过来**（存的就是组件 JSON，一格不差），
**没写颜色的部分补上队伍色**，再把队伍色写给 **ID 段**，然后删掉原队伍。

- 以前是 `getString()` 取下裸文本重新上色，队伍前缀若"每个字各自一个颜色 / 样式"就会丢——
  这就是用户报的"从 team 继承样式与原本样式不完全一致"。
- **第 276 项（用户 2026/10/2）**：队伍前后缀里**没写颜色**的部分，原版是靠**队伍色**兜底渲染的
  （整条显示名都会被队伍色兜底）；而继承是把队伍删掉的，兜底那层没了 ⇒ 原来"因队伍色而变色"的
  前后缀在继承之后变成默认白。现在搬之前先按"父子继承后的实际样式"把组件摊成若干段
  （`PlayerIdAppearance.applyTeamColor`），**只给没颜色的段**补队伍色；自己写了颜色的段
  （含"每个字各自一个颜色"那种）一律原样保留，每段都写了颜色时连组件结构都不动。
- 队伍色另外落到 ID 段，前后缀各自保留自己的颜色（没写的已按队伍色补过）
  → **前缀一种、后缀一种、ID 一种**。

### 3. 渐变三种

| 种类 | 表现 |
| --- | --- |
| `static` | 从头到尾铺一次（`u` 直接作进度，首色 → 末色，不绕回） |
| `dynamic` | **整段同一个颜色**，颜色随时间在节点之间循环缓动——与「小骑士三四 / 远野汉娜」职业名颜色同一口径：`CYCLE_MS = 2000` 毫秒一圈、线性插值、首尾相接 |
| `flowing` | 把同一份渐变按时间平移（`u + phase`），颜色从前往后流 |
| `… rainbow` | **彩虹流动光**：不给颜色，自动按色相循环（`HSBtoRGB(hue, 0.85, 1)`）；只有 `dynamic` / `flowing` 有，`static rainbow` 会回一句"static 不支持 rainbow" |

旧的 `easing` / `animate` 参数作废：缓动与速度现在是固定预设。

## 二、数据模型（第 233 项简化）

```
IdStyle
├─ name：玩家名（第 251 项：离线也能按名字查到样式）
├─ prefix / suffix：两段文字，存的是**原版文本组件 JSON**（第 249 项）
└─ prefixStyle / nameStyle / suffixStyle：三个位置**各一份** Appearance（只作覆盖）
      ├─ single：单色（-1 = 未设）        ┐ 同一个槽位，
      ├─ gradient / colors / rainbow     ┘ 互相重置
      ├─ bold / italic / underline / strikethrough（删除线，第 274 项）
      └─ obfuscated（对 name 段永不生效；删除线没有这条特例）
```

**不再有**旧的"整体 `all` + 分段 `*Style` 覆盖"两层模型，也没有 `easing` / `speed` 字段——
命令里的 `all` 只是"同时写三份"。

**存盘兼容**：读 `config/mozzarella_player_ids.json` 是**宽松解析**——旧文件里的
`all` / `*Style` / `easing` / `speed` 都不会抛异常，且能迁移：

- 只有 `all` 的旧记录 → 展开成三个位置（升级后外观不会凭空消失）；
- 旧 `colors` 列表：1 个 = 单色、多个 = 渐变；旧 `speed > 0` 视为 `flowing`，否则 `static`；
- 旧记录里的 `obfuscated` 对 name 段一律忽略；
- 旧记录里的**裸文本**前后缀（如 `"§d[最🐷之人] "`）在读盘时迁成组件 JSON，
  之后照样能按"逐字符样式"渲染（`migrateText`）。

## 三、渲染

- **基底 + 覆盖**（`PlayerIdAppearance#applyOverride`），三个位置各用自己的 `Appearance`：
  - 没有任何覆盖 → **原样返回基底**（多颜色、多开关、每段样式全保留）；
  - 只有单色 / 开关 → 逐字段覆盖（`Style#applyTo`，覆盖里设过的字段赢）；
  - 带渐变 → 把基底展开成"每段文字 + 自带样式"再**逐字符**上色（渐变只有这样才能"从前往后流"）。
- 名字段的基底是**原样的显示名**（宿主的名片前缀等一并保留），且**这里永远不加乱码**。
- 前缀 / 后缀的文本是组件 JSON，解析结果按内容缓存（`IdStyle#textComponent`），
  渲染路径每帧取用不会反复解析；解析失败一律退回纯文字，绝不因为一个坏 JSON 渲染不出来。
- 老的**内联样式码**（`§c` / `&c`，以及 `l` `o` `n` `m` `k` `r`）只在**旧数据**上认：读盘时
  `legacyInlineToComponent` 把旧档里的裸文本转成等价组件（旧存档兼容，第 25 项的老口径；
  第 233 项那个"样式码让下标越界"的坑在组件化之后天然消失）。
  **新输入不再走这条路**——`set` 由原版的组件参数解析，写颜色请用 JSON 的 `color`，
  或者用双引号字符串（此时 `§` 码是否被解释与原版 `/tellraw` 完全相同）。
- 按**码点**上色（第 196 项）：emoji 是一对代理字符，按 `char` 切会切出半个、渲染成方块/乱码。
- `colorAt(appearance, u, phase)` 是唯一的取色入口：`static` 用 `u`、`dynamic` 用 `phase`、
  `flowing` 用 `u + phase`，彩虹则走色相。

## 四、显示位置（第 217 项定的 5 处）

| 显示位置 | 走哪条路 |
| --- | --- |
| **聊天栏发送者** | 服务端 `mixin/PlayerIdChatSenderMixin`：只钩 `ChatType#bind(ResourceKey, Entity)`（`CHAT` / `EMOTE_COMMAND`），这条重载只有 `ServerGamePacketListenerImpl`（玩家发言）会调 |
| **Tab 列表** | client 侧 `client/mixin/PlayerIdTabListNameMixin`（`PlayerTabOverlay#getNameForDisplay`） |
| **记分板** | client 侧 `client/mixin/PlayerIdScoreboardNameMixin`（`Scoreboard#listPlayerScores`） |
| **头顶名牌** | client 侧 `client/mixin/PlayerIdClientNameMixin`；样式来自 `PlayerIdClientCache`（服务端 `PlayerIdSyncPayload` 全量同步） |
| **准星注视的那行名字** | client 侧 `OnRenderRoleName#RENDER_PLAYER_NAME`（宿主为变装留的口子） |

其余位置（死亡提示、击杀播报、进服退出提示、指令反馈里的名字等）一律显示原样名字。
**不碰原版队伍**：因为完全不用队伍色，ID 颜色不可能影响发光颜色；alpha.1 的 `mozz_id_*`
专属队伍会在加入/改动时自动清理。

第 249 项起五处**都收敛到同一个入口** `PlayerIdAppearance.decorate(base, style)`：
前缀 + 中间段 + 后缀一次给全，第 243 项那个"记分板重复前缀"的去重也在里面
（基底文字里已经带过前缀/后缀就不再加）。

**离线可见（第 251 项，用户 2026/10/2）**：记分板那类地方只拿得到**登录名**
（`PlayerScoreEntry#owner()`，没有 UUID），离线玩家又不在在线列表里——所以以前"玩家不在线时 ID 样式
在记分板看不见"。现在同步包里带上**玩家名**，客户端缓存建 `名字 → UUID` 索引
（`PlayerIdClientCache#byName`），离线条目照样查得到样式，和原版队伍一个道理；
查不到才退回"按在线玩家反查 UUID"。

## 五、代码索引

| 文件 | 职责 |
| --- | --- |
| `id/PlayerIdAppearance.java` | 数据模型（三位置 + 颜色/渐变槽位 + 五个开关）、渲染与取色、存盘（宽松解析）、同步广播与进服延迟补发（第 273 项）、遗留队伍清理 |
| `id/PlayerIdCommands.java` | `/mzrl:id` 命令树与全部行为实现、回执与摘要 |
| `command/HexColorArgument.java` | 颜色参数类型（`#RRGGBB` / `RRGGBB`），需在 `MozzarellaMod` 注册 |
| `network/PlayerIdSyncPayload.java` | S2C 全量样式（新线格式：三位置 × 一份样式） |
| `client/PlayerIdClientCache.java` | 客户端样式缓存（还原成 `IdStyle`，再兜一次"name 段不乱码"，并带第 273 项的单机兜底） |
| `client/mixin/PlayerIdClientNameMixin.java` | 头顶名牌 |
| `client/mixin/PlayerIdTabListNameMixin.java` | Tab 列表 |
| `client/mixin/PlayerIdScoreboardNameMixin.java` | 记分板 |
| `mixin/PlayerIdChatSenderMixin.java` | 聊天栏发送者 |

注册：`MozzarellaConfigSync` 里 `dispatcher.register(PlayerIdCommands.build("mzrl:id"))`。

## 六、同步时机（第 273 项修过一轮）

服务端把**全量**样式装进 `PlayerIdSyncPayload`（S2C）推给客户端，客户端 `PlayerIdClientCache`
缓存成 `STYLES`（UUID → `IdStyle`）与 `NAME_TO_ID`（名字 → UUID），五处显示面渲染时读它。
触发点只有几个：**进服**（`ServerPlayConnectionEvents.JOIN`）、**开局**（`OnGameStarted`）、
**榜一重算**（`PigLeaderboard`）、**改完外观**（`PlayerIdCommands#edit` → `apply`）。

### 1. 第 273 项的 bug：单机（没开局域网）进世界，五处样式全丢

**根因**（2026/10/2 实测 + 反编译确认，不是猜的）：
`ServerPlayConnectionEvents.JOIN` 触发得**比"玩家进玩家列表"还早**——Fabric 把它挂在
`PlayerList#placeNewPlayer` 里"构造 `ClientboundPlayerAbilitiesPacket` 之前"
（运行期 `fabric-networking-api-v1` 的 `PlayerManagerMixin.handlePlayerConnection`：
`method=["onPlayerConnect"]`、`target=".../PlayerAbilitiesS2CPacket;<init>"`），
而原版 `players.add(player)` 在那之后（1.21.1 字节码：abilities 在偏移 431、`players.add` 在偏移 664）。

于是 JOIN 里那次 `broadcast` 遍历 `PlayerList#getPlayers()` 时**不含刚进来的这位**：

| 场景 | 结果 |
| --- | --- |
| **单机（集成服务端、没开局域网）** | 全场只有他一个人 → 收件人是**空列表** → 一个包都没发；"没开对局"时也不会走 `OnGameStarted` 那条广播 → 客户端缓存**一直空着** → Tab / 记分板 / 名牌 / 准星四处一起没样式 |
| **多人服 / 开局域网** | 别人早就在列表里，所以他们收得到；他自己的缓存要等**下一个人进服**或开局 / 改样式时才被填上——这就是"服务器上看着正常"的原因 |

**聊天栏为什么本来就不受影响**：`mixin/PlayerIdChatSenderMixin` 跑在**服务端**，
读的是服务端自己的 `PlayerIdAppearance`（`of(uuid)` → 本地 `DATA`），压根不经过同步包。

**修法（两条一起上，互为保险）**：

1. **服务端补发**（`MozzarellaMod` 的 JOIN）：① 立刻 `sendTo(handler.player)` 单独发给他一份
   （JOIN 那一刻他虽不在玩家列表里，但包是排在登录序列 GameJoin 之后的，客户端处理得到）；
   ② `scheduleResync(handler.player)` 记一笔，`PlayerIdAppearance#serverTick`（挂在
   `END_SERVER_TICK` 上，写法照 `VersionCheck` 的 pending map）在 **40 刻（2 秒）后**再补一次
   全量广播——那时他**已经在玩家列表里**了；玩家中途退出（`getPlayer` 查不到人）就把这一项丢掉。
2. **客户端单机兜底**（`PlayerIdClientCache#of` / `#byName`）：本地缓存里没有这名玩家 / 这个名字时，
   若当前是**集成服务端**（`Minecraft#hasSingleplayerServer()`），直接调
   `PlayerIdAppearance.snapshot()`（第 273 项起改成 `public`，注释里写明"客户端单机兜底会直接调它"）
   把服务端那份灌进缓存——**不走网络，所以不可能丢**。三条自我约束：只认集成服务端、
   **节流 1 秒最多一次**（渲染路径每帧都会问）、整段 `catch Throwable`（单机时服务端线程可能正好在改
   那份数据，读失败就当没有，绝不崩客户端）。

3. **顺带（同一个 bug 排查里发现的）**：客户端**断线时清掉这份缓存**
   （`ClientPlayConnectionEvents.DISCONNECT` → `PlayerIdClientCache#clear()`）。
   原先 `clear()` 根本没有调用点，于是"从服务器退出来再进单机世界"会**残留上一台服务器的样式**
   ——只有查不到时才会被兜底覆盖，查得到就一直错。

> 副作用（好的那面）：修好缓存之后，**Tab / 记分板 / 名牌 / 准星四处一起恢复**（它们读的是同一个
> `PlayerIdClientCache.of` / `byName`），多人服上"刚进服那几秒看不到别人样式"的窗口也一并没了。

### 2. 排查日志（第 273 项留下，低频）

| 日志 | 位置 | 说明 |
| --- | --- | --- |
| `[ID] broadcast: N entries -> M player(s)` | 服务端 `PlayerIdAppearance#broadcast` | 单机没开局域网时 `M` 会是 **0**——一眼看出"没发出去" |
| `[ID] sent to <名字>: N entries` | 服务端 `#sendTo` | JOIN 时单独补发给本人的那份 |
| `[ID] resync 40 ticks after <名字> joined` | 服务端 `#serverTick` | 2 秒后的补发 |
| `[ID] client cache updated from packet: N entries (topPig=…)` | 客户端 `PlayerIdClientCache#accept` | 网络那条路"收到没有" |
| `[ID] client cache rebuilt from the local server: N entries` | 同上（单机兜底） | 单机兜底那条路 |
| `[ID] singleplayer fallback failed: …` | 客户端 `#adoptFromLocalServer` | 兜底读失败（节流后最多 1 秒一条） |
