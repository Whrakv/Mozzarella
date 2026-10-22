# ID 系统重构 · 需求清单（用户口述，逐条累积）

> 用途：用户 2026/10/1 说"当前 ID 系统实现与预期不一致、**太多了**，会从 0 开始告诉我需要做哪些部分"。
> 本文件是**需求收集本**：用户每说一条，我追加一条并编号；**未经用户明确说"开始做"之前不动代码**。
> 已实施的技术细节见 `docs/features/玩家ID外观.md`（那一份描述的是**当前实现**，会随重构一起改写）。
>
> 第一节是**用户已确认的最终规范**（2026/10/1 定稿，含我提问后他给的答复）。

## 一、目标形态（已定稿）

**口径（用户原话）**："只需要是 `/mzrl:id <执行者> <执行位置> <执行样式>` 就可以，
**不要和之前一样到处混一起**"——即严格三层：目标 → 位置 → 行为，同一层内不混放不同性质的东西。

```
/mzrl:id <target>
├── prefix
│   ├── set [<文本>]                  ← 改前缀文字；不带文本 = 清空文字（第 218 项起：不 trim）
│   ├── color [<16进制>]              ← 单色；不带颜色 = 清掉颜色
│   ├── gradient <static|dynamic|flowing> [颜色… | rainbow]   ← 不带颜色 = 清掉渐变
│   ├── style [bold|italic|underline|strikethrough|obfuscated]   ← 不带 = 清掉该位置全部样式（strikethrough = 第 274 项）
│   └── clear                         ← 清掉前缀的「文字 + 颜色 + 样式」
├── name                              ← ID 本体，**没有 set**（不给改文字，避免冒名）
│   ├── color [<16进制>]
│   ├── gradient <static|dynamic|flowing> [颜色… | rainbow]
│   ├── style [bold|italic|underline|strikethrough|obfuscated]   ← 乱码（obfuscated）对 ID 不生效；删除线三处都能用
│   └── clear                         ← 只把样式恢复默认（文字不可改）
├── suffix                            ← 与 prefix 完全同构（含 set）
└── all                               ← 前缀 + ID + 后缀一起改（没有 set）
    ├── color [<16进制>]
    ├── gradient <static|dynamic|flowing> [颜色… | rainbow]
    ├── style [bold|italic|underline|strikethrough|obfuscated]   ← obfuscated 只作用于前缀与后缀
    └── clear                         ← 清空这名玩家的全部外观
└── team                              ← 无子命令：继承当前队伍的颜色与前后缀，并自动删除原队伍
```

> 不再有 `help`（用户列的行为里没有它）；不再有 `easing` / `animate` / 分段 `reset`。

### 0. 通用规则（用户 2026/10/1 追加）

1. **不带值 = 清空**：`set` / `color` / `style` 后面**不给值**时，视为**清空该项**
   （`set` 清文字、`color` 清颜色、`style` 清掉该位置的全部样式开关）。
   `gradient` 单独出现（不带 static/dynamic/flowing）也是清空渐变，见下面第 4 条。
2. **颜色是一个槽位**：`color` 与 `gradient` 本质都是"改颜色"，
   所以**后设置的会把先设置的顶掉**（互相重置为新的值），不是叠加——避免多套颜色叠在一起越理越乱。
3. **渐变的颜色节点**：**空格分隔，一个空格一个新节点**
   （`gradient static #ff0000 #00ff00 #0000ff` = 3 个节点），不用逗号/竖线之类的特殊符号。
4. **渐变"方式"也只有一个槽位**（`static` / `dynamic` / `flowing` 三者互相重置、只能存在一个），
   **颜色沿用**：
   - `gradient <方式>` 而**没给颜色**时：
     - 若该位置**已经有渐变的颜色** → **保留原颜色、只换渐变方式**；
     - 若**原本没有**渐变颜色 → **命令报错**。
   - `gradient`（连方式都不给）→ 就是第 1 条说的**清空渐变**。
   - `gradient <方式> rainbow` → 彩虹流动光（`static` 不接受 `rainbow`）。

### 1. 颜色（color）

`#RRGGBB` 与裸 `RRGGBB` **都接受**（用户已确认）。

### 2. 渐变（gradient）

| 种类 | 表现 |
| --- | --- |
| 静态 `gradient static <#a> <#b> [<#c> …]` | 从头到尾铺一次的渐变（≥2 个颜色节点，按顺序铺满文字） |
| 动态 `gradient dynamic <#a> <#b> […]` | 整体在不同颜色之间**缓动**（同我们「小骑士三四 / 远野汉娜」职业名颜色的缓动） |
| 流动 `gradient flowing <#a> <#b> […]` | 颜色从前往后**流动** |
| `gradient dynamic rainbow` / `gradient flowing rainbow` | **彩虹流动光**：不给颜色，自动按彩虹循环（用户澄清「RGB 其实是彩虹流动光」，英文名由我定为 `rainbow`；只有动态与流动可加） |

### 3. 样式（style）

`bold` / `italic` / `underline` / `strikethrough`（删除线，第 274 项补）/ `obfuscated`（乱码），
英文名由我定。
- **切换式**：已有该样式时再次使用 = 去掉该样式。
- **乱码对 ID 不生效**：`prefix|suffix obfuscated` 生效；`all obfuscated` = 只给前缀与后缀加乱码，ID 段始终不加。

### 4. clear（用户已确认按建议）

| 位置 | 清掉什么 |
| --- | --- |
| `prefix` / `suffix` | 该处的**文字 + 样式** |
| `name` | 只把 ID 段样式恢复默认（文字不可改） |
| `all` | 这名玩家的**全部外观**（等价旧的 `/mzrl:id <玩家> clear`） |

## 二、逐条需求（累积）

> **状态：ID-1 ~ ID-12 全部已实施**，随 **1.14.0.0-alpha.67** 发版（实现说明见 `版本调整记录.md` 的
> `alpha.66 → alpha.67` 一节）。下面保留原始条目，便于回溯口径。

| # | 日期 | 需求 | 状态 |
| --- | --- | --- | --- |
| ID-1 | 2026/10/1 | `/mzrl:id` **后面必须接 `<target>`**：去掉"不填 `<target>` 就只对自己生效"的用法。 | 已实施 |
| ID-2 | 2026/10/1 | 使用 `/mzrl:id` **必须要有管理员权限**（OP 2 级）。 | 已实施 |
| ID-3 | 2026/10/1 | 命令树严格三层：`/mzrl:id <目标> <位置> <行为>`；位置 = prefix/name/suffix/all/team，行为 = color/gradient/style/clear（prefix·suffix 另有 set）。 | 已实施 |
| ID-4 | 2026/10/1 | `style` 是**切换式**：已有该样式时再用一次 = 去掉该样式。 | 已实施 |
| ID-5 | 2026/10/1 | **乱码（obfuscated）对 ID（name 段）不生效**；`all obfuscated` 只作用前缀与后缀。 | 已实施 |
| ID-6 | 2026/10/1 | `team` 保持现状：继承队伍并**自动删除原队伍**，不带子命令。 | 已实施 |
| ID-7 | 2026/10/1 | 渐变的"RGB 式"实为**彩虹流动光**（英文名 `rainbow`），只有动态/流动可加。 | 已实施 |
| ID-8 | 2026/10/1 | 改前后缀**文字**用显式的 `set` 子命令（`/mzrl:id <目标> prefix set <文本>`），不在位置后面直接跟自由文本。 | 已实施 |
| ID-9 | 2026/10/1 | **不带值 = 清空该项**：`set` / `color` / `gradient` / `style` 后面不给值时清空该项。 | 已实施 |
| ID-10 | 2026/10/1 | **`color` 与 `gradient` 互斥**（同一个"颜色"槽位）：后设置的顶掉先设置的，不叠加。 | 已实施 |
| ID-11 | 2026/10/1 | 渐变的颜色节点**用空格分隔**（一个空格一个新节点），不用特殊符号。 | 已实施 |
| ID-12 | 2026/10/1 | 渐变的**方式**（static/dynamic/flowing）也是一个互斥槽位；`gradient <方式>` 不带颜色时**沿用原有渐变色只换方式**，原本没有渐变色则**报错**；而只写 `gradient`（不带方式）仍是**清空渐变**。 | 已实施 |
| ID-13 | 2026/10/2 | **`style` 新增删除线**（`strikethrough`）：切换式，与 `bold` / `italic` / `underline` 完全同款（含 `all`"三处一起开关"），**不套 `obfuscated` 那种"对 name 段拒绝"的特殊处理**。 | 已实施（第 274 项） |

## 三、实施结果（1.14.0.0-alpha.67）

- 注册：`com.mozzarella.config.MozzarellaConfigSync` → `com.mozzarella.id.PlayerIdCommands.build("mzrl:id")`;
  命令树细节与每个节点的行为见重新生成的 **`docs/命令树.md`**（第九节）。
- 数据模型（已按新口径重写）：
  - `IdStyle{ prefix, suffix, prefixStyle, nameStyle, suffixStyle }` —— 三个位置**各自一套样式**，
    旧的"整体 + 分段覆盖"两层结构已删除，`all` 只是命令层的"同时写三份"。
  - `Appearance{ single, colors, gradient, rainbow, bold, italic, underline, obfuscated }` ——
    `Easing` / `speed` 已删（动态固定 2 秒一圈、流动固定同速平移）。
  - 存盘 `config/mozzarella_player_ids.json` 与 `PlayerIdSyncPayload` 线格式同步改写；
    **旧存档宽松兼容**（旧的 `all` 记录展开成三个位置、`speed>0` 折算成流动）。
- 渲染：`STATIC` = 按 `u` 铺一次不绕回；`DYNAMIC` = 整段同色、按 `CYCLE_MS`(2000ms) 线性循环；
  `FLOWING` = `u + phase` 平移绕回；`rainbow` = 色相循环（`HSBtoRGB`）。
  乱码在命令层被拒绝（`name style obfuscated`）、`baseStyle` 不带、客户端缓存再兜一层。
- 顺手修掉的旧 bug：渲染原先用原始下标索引"可见字符表"，前后缀文本含内联样式码 `§c` 会抛
  `IndexOutOfBoundsException`、`&c` 会被原样显示；现在逐 char 对齐并支持内联 `§k`。
- 文案：删 15 键（旧 `help.*` 十一条、`cleared_other`、以及随后清理的 3 个死键 `weight.usage` /
  `poll.admin.scope_server` / `poll.admin.scope_save`），新增 5 键，改写若干；中英键集合保持一致。

## 四、后续可能的调整（用户想到再说）

- `gradient`（不带方式）在"当前只有单色"时会**连颜色槽一起清掉**（color 与 gradient 共用一个槽位）；
  若要"只清渐变、单色留着"，一句话即可改。
- `gradient <方式>` 的"已有渐变内容"把**彩虹**也算在内（所以 `dynamic rainbow` → `flowing` 会保留彩虹）。
- 颜色节点上限目前是 **8 个**（`c1..c8`）。
- 权限口径：本模组其它命令（reload / vote / setmode / task / id）都是 `.requires(hasPermission(2))`，
  而配置上传那条路允许"单机房主"（`hasPermissions(2) || isSingleplayerOwner`）——
  即单机没开作弊时房主改得了配置、却用不了这些命令；如果要统一，说一声即可。

## 五、后续补做（2026/10/2，第 273 / 274 项）

### ID-13 / 第 274 项：`style` 新增删除线

- 数据模型 `Appearance` 加 `strikethrough`（默认 false），并接进全部既有路径：
  `isDefault()` / `copy()` / `clearStyles()` / 存盘读写（键名 `strikethrough`，照 `bold` 那套 `optBoolean`）/
  渲染（`overrideStyle` 与带渐变的逐字符路径都 `withStrikethrough(true)`）。
- 线格式 `PlayerIdSyncPayload.Appearance` 同步加字段（`readAppearance` / `writeAppearance` 顺序一致）。
- 命令层加字面量 `strikethrough`（切换式；`flagOf` / `setFlag` / `flagText` 的 `§mS` 摘要一并加），
  **没有新增 lang 键**。
- 兼容性：**存盘 JSON 与同步包都多了字段，服务端与客户端必须同一版**
  （旧的单端客户端按老顺序读会整包错位）。

### 第 273 项：单机（没开局域网）时 ID 样式在记分板等处全丢

用户的 bug 报告，不是新需求。根因与修法见 `docs/features/玩家ID外观.md` 第六节：
`ServerPlayConnectionEvents.JOIN` 触发得比"玩家进 `PlayerList#players`"还早，
所以 JOIN 那次广播漏掉刚进来的玩家——单机只有一个人时等于一个包都没发。
修法是"服务端 JOIN 补发 + 40 刻延迟重发"与"客户端单机兜底直接读同 JVM 的服务端快照"两条一起上。
