# StarRail Express (SRE) API 速查手册（由 api.md 精读生成）

> 来源：`StarRailExpress-master/docs/api.md`（共 2091 行，已逐段读完）。
> 本文件是「忠实记录 api.md」的速查手册，供 Mozzarella 附属模组开发使用。
>
> **图例：**
> - ✅ = api.md 明确记录
> - ⚠️ = api.md 内部互相矛盾 / 与较新的 RoleData 约定矛盾 / 关键过时点
> - ❌ = 任务清单点名要求、但 **api.md 未记录**（需回到源码确认，不可凭空套用）
>
> **顶层结论（务必先读）：**
> 1. api.md 前半部分（"重要提醒"与 CCA 章节）仍在推荐 `RoleComponent` + CCA，但后半部分的
>    **「职业数据 / RoleData」章节（约 L463）明确改为推荐 `RoleData` 接口**（`SRERole.setRoleData(...)`、
>    `RoleData.getOptional/getNullable(类.class, 玩家)`）。`CLAUDE.md` 亦明确「尽量使用 RoleData，不要使用 CCA」。
>    → 因此文档中所有 **CCA 组件（RoleComponent / ComponentKey / ModComponents / SREAbilityPlayerComponent / DynamicShopComponent 等）
>    的注册方式按文档记录即可，但新代码的职业数据应走 RoleData**。
> 2. 任务清单中若干 API（`RoleDataContext`、`AbilityHandler`、`GameConstants.getInTicks`、RoleSkill 的 Definition builder、
>    `SREModifier` 的 brief/游戏开始结束/随机选取、`ForensicCategory`、`CustomWinnerClass`、`SREGameRoundEndComponent`、
>    `PlayerEconomyManager`、`GameUtils.revivePlayer/win`）**在 api.md 中完全没有出现**，见各节 ❌ 标注。

---

## 0. 重要提醒（api.md 开篇）

- ❌ 不要引用 Wathe 库（如 `GameFunctions`），会导致未初始化崩溃；改用 `GameUtils`。
- 网络同步：16 人以上服务器开销明显，遵循「尽量不同步」原则。
- ⚠️ api.md L77 说「尽量使用 `RoleComponent` 分离存储与同步」，但这是**过时建议**；后文 L520 已改为「推荐使用 `RoleData`」（见 §7）。

---

## 1. 角色基类 / Role System

### 1.1 `io.wifi.starrailexpress.api.SRERole` — 角色抽象基类

构造函数（7 参数）：
```java
SRERole(ResourceLocation identifier, int color, boolean isInnocent,
        boolean canUseKiller, MoodType moodType, int maxSprintTime,
        boolean hideScoreboard)
```
| 参数 | 类型 | 说明 |
|---|---|---|
| identifier | ResourceLocation | 角色唯一 ID |
| color | int | 通告颜色（ARGB 整数） |
| isInnocent | boolean | 是否乘客（平民）阵营 |
| canUseKiller | boolean | 是否具杀手能力 |
| moodType | MoodType | NONE / REAL / FAKE |
| maxSprintTime | int | 最大冲刺时间（tick），-1 无限制 |
| hideScoreboard | boolean | 是否隐藏计分板 |

**枚举 `SRERole.MoodType`**：`NONE`（无）· `REAL`（真实）· `FAKE`（假）。

**链式配置方法（均返回 `SRERole`，可连续调用）：**

| 方法 | 作用 / 参数线索 |
|---|---|
| `setColor(int)` | 设置颜色 |
| `setInnocent(boolean)` | 是否乘客阵营 |
| `setCanUseKiller(boolean)` | 是否有杀手能力 |
| `setMoodType(MoodType)` | 设置心情类型 |
| `setMaxSprintTime(int)` | 冲刺时间（固定值） |
| `setMaxSprintTime(ToIntFunction<Player>)` | 冲刺时间（按玩家动态计算） |
| `setCanSeeTime(boolean)` | 是否可见计时器 |
| `setCanSeeCoin(boolean)` | 是否可见金币 |
| `setCanUseInstinct(boolean)` | 是否可用「本能」技能 |
| `setAbleToPickUpRevolver(boolean)` | 是否可拾取左轮 |
| `setNeutrals(boolean)` | 是否中立阵营 |
| `setNeutralForKiller(boolean)` | 是否对杀手中立（同时置 isNeutrals=true） |
| `setVigilanteTeam(boolean)` | 是否自警阵营 |
| `setCanSeeTeammateKiller(boolean)` | 是否可见队友杀手身份 |
| `setOccupiedRoleCount(int)` | 占用角色池数量（默认 1） |
| `setMax(int)` | 同场最大数量 |
| `setAutoReset(boolean)` | 游戏结束是否自动重置 |
| `setComponentKey(ComponentKey<? extends RoleComponent>)` | ⚠️ 关联 CCA 组件（旧机制） |
| `setCanAutoAddMoney(boolean)` | 是否启用自动加钱 |
| `setCanHavePassiveIncome(boolean)` | 是否启用被动收入 |
| `addChild(Consumer<LimitedInventoryScreen>)` | 添加 HUD/背包界面子元素 |
| `setServerGameTickEvent(BiConsumer<ServerPlayer, SREGameWorldComponent>)` | 服务端每 Tick 回调 |
| `setClientGameTickEvent(BiConsumer<Player, SREGameWorldComponent>)` | 客户端每 Tick 回调 |
| `setInventoryScreenExtensionFactory(Supplier<RoleInventoryScreenExtension>)` | 背包界面扩展工厂（客户端注册，每次打开新建实例） |
| `setRoleData(RoleData实例类::new)` | ✅ **新机制**：声明该职业的 RoleData 工厂（见 §7） |
| `addUnrefreshableTasks(Task...)` / `removeUnrefreshableTasks(Task...)` | SAN 任务黑名单（链式叠加） |
| `addOnlyRefreshableTasks(Task...)` / `removeOnlyRefreshableTasks(Task...)` | SAN 任务白名单（空=不限制） |

任务枚举：`io.wifi.starrailexpress.cca.SREPlayerTaskComponent.Task`（文档示例用到 `Task.SLEEP` / `TOILET` / `EAT` / `DRINK`）。
只读查询：`getUnrefreshableTasks()` / `getOnlyRefreshableTasks()` 返回 `Set<Task>`。

**可重写回调方法（清单）：**

| 方法签名（要点） | 时机 |
|---|---|
| `boolean onDeath(Player victim, boolean spawnBody, @Nullable Player killer, ResourceLocation deathReason)` | 玩家死亡时（返回 false 阻止尸体生成） |
| `boolean onKill(Player victim, boolean spawnBody, @Nullable Player killer, ResourceLocation deathReason)` | 杀手杀死玩家时 |
| `void onFinishQuest(Player player, String quest)` | 完成任务时 |
| `void onInit(MinecraftServer server, ServerPlayer serverPlayer)` | 角色初始化（分配角色后） |
| `void serverTick(ServerPlayer player)` | 服务端每 Tick（游戏进行中） |
| `void clientTick(Player player)` | 客户端每 Tick（游戏进行中） |
| `void rightClickEntity(Player player, Entity victim)` | 右键实体 |
| `void leftClickEntity(Player player, Entity victim)` | 左键实体 |
| `void onAbilityUse(Player player)` | 使用物品（G 键） |
| `boolean onUseGun(Player player)` | 使用左轮手枪 |
| `boolean onUseDerringer(Player player)` | 使用暗器（小手枪） |
| `boolean onGunHit(Player killer, Player victim)` | 左轮命中玩家 |
| `boolean onUseKnife(Player player)` | 使用刀 |
| `boolean onUseKnifeHit(Player player, Player target)` | 刀命中玩家 |
| `InteractionResultHolder<ItemStack> onItemUse(Player player, Level world, InteractionHand hand)` | 右键使用物品 |
| `InteractionResult onUseBlock(Player player, Level world, InteractionHand hand, BlockHitResult hitResult)` | 右键使用方块 |
| `List<ItemStack> getDefaultItems()` | 初始物品列表 |
| `List<ShopEntry> getShopEntries()` | 角色商店条目（优先级高于 ShopContent.customEntries） |
| `void onInventoryScreenInit(LimitedInventoryScreen screen)` | 背包界面 init() 开头（仅客户端） |
| `void onInventoryScreenInitTail(LimitedInventoryScreen screen)` | 背包界面 init() 末尾（仅客户端） |
| `void onInventoryScreenRender(LimitedInventoryScreen screen, GuiGraphics graphics, int mouseX, int mouseY, float delta)` | 背包界面 render() 开头每帧（仅客户端） |
| `boolean canRefreshTask(Player player, Task taskType)` | 动态判断任务能否刷出（默认先白名单后黑名单） |

**静态辅助**：`SREAbilityPlayerComponent comp = SRERole.getCooldownComponent(player);`

### 1.2 `io.wifi.starrailexpress.api.NormalRole` — 标准角色

继承 `SRERole`，适合无特殊 Tick 行为。构造参数与 `SRERole` 完全相同（7 参数）。

### 1.3 `io.wifi.starrailexpress.api.ExtraEffectRole` — 药水效果角色

继承 `NormalRole`，每 20 tick 自动施加药水效果。构造在 7 参数基础上追加 `MobEffectInstance... effects`。
方法：`List<MobEffectInstance> getEffects()`；`ExtraEffectRole addEffect(MobEffectInstance)`（链式）；`ExtraEffectRole removeEffect(MobEffectInstance)`。

---

## 2. 角色注册表 / 角色 ID 常量约定

### 2.1 `io.wifi.starrailexpress.api.TMMRoles`

内置角色常量（api.md 表格）：

| 常量 | ID | 阵营 |
|---|---|---|
| `DISCOVERY_CIVILIAN` | `sre:discovery_civilian` | 乘客（发现模式） |
| `CIVILIAN` | `sre:civilian` | 平民 |
| `VIGILANTE` | `sre:vigilante` | 义警 |
| `KILLER` | `sre:killer` | 杀手 |
| `LOOSE_END` | `sre:loose_end` | 亡命徒（中立） |

注册：
```java
public static final ResourceLocation MY_ROLE_ID = SRE.id("my_role");   // sre: 命名空间
public static final SRERole MY_ROLE = TMMRoles.registerRole(new NormalRole(...).setComponentKey(...)...);
TMMRoles.addRoleComponents(ModComponents.MY_COMPONENT);               // ⚠️ 旧 CCA 组件键注册
```

### 2.2 ResourceLocation 命名空间工厂（约定）

- **`SRE.id("...")`**：主模组 `starrailexpress` 命名空间工厂，产出 `sre:` 前缀（api.md 示例均用它注册角色/游戏模式）。
  内置 ID 都是 `sre:...`。⚠️ api.md 未给出 `SRE` 类的全限定名。
- **`MyMod.id("...")`**：你自己的 mod 命名空间（api.md 修饰符示例用）。
- **`ModRoles`（noellesroles 命名空间）**：`RoleUtils.getRoleFromName("killer")` 注释明确「Noellesroles 命名空间」，
  即 `ModRoles` 里的角色 ID 属 `noellesroles` 命名空间。⚠️ api.md 未给出 `ModRoles` 的全限定名，
  按 modid 推断为 `org.agmas.noellesroles.ModRoles`（同理 `NRModifiers` → `org.agmas.noellesroles`）。
  示例引用：`ModRoles.MY_ROLE`、`ModRoles.KILLER`、`ModRoles.AMON`、`ModRoles.DOCTOR`、`ModRoles.POISONER`、`ModRoles.MY_ROLE_ID`。

---

## 3. 修饰符系统 / Modifier System

### 3.1 `org.agmas.harpymodloader.modifiers.SREModifier`

构造函数（6 参数）：
```java
new SREModifier(
    ResourceLocation identifier,              // 修饰符唯一 ID
    int color,                                // 通告颜色（ARGB 整数）
    @Nullable ArrayList<SRERole> cannotBeAppliedTo,  // 排除职业列表（null=无限制）
    @Nullable ArrayList<SRERole> canOnlyBeAppliedTo, // 白名单职业列表（null=无限制）
    boolean killerOnly,                       // 仅限杀手
    boolean civilianOnly                      // 仅限平民阵营
)
```

链式配置 / 方法：
- `setMax(int)` — 同场最大数量（-1 无限制）
- `setServerGameTickEvent(Consumer<ServerPlayer>)` — 服务端每 Tick
- `setClientGameTickEvent(Consumer<Player>)` — 客户端每 Tick
- `setCannotBeAppliedTo(ArrayList<SRERole>)` / `setCanOnlyBeAppliedTo(ArrayList<SRERole>)`（void）
- `setHidden(boolean)` — 隐藏修饰符（不在 UI 展示，仍可分配，见 Harpymodloader §「隐藏修饰符」）

查询：`identifier()` · `color()` · `cannotBeAppliedTo()` · `canOnlyBeAppliedTo()` ·
`getName()`（无颜色）· `getName(boolean withColor)`。

翻译键：`announcement.star.modifier.<namespace>.<path>`（或兼容简写 `announcement.star.modifier.<path>`）。

> ❌ **api.md 未记录**：任务清单提到的 `brief`（简述）、「游戏开始/结束回调」、「随机选取」等可重写方法
> 在 api.md 的 SREModifier 一节**均未出现**。需要到源码确认（`src/main/java/org/agmas/harpymodloader/modifiers/`）。

### 3.2 `org.agmas.harpymodloader.modifiers.HMLModifiers`

- 字段：`ArrayList<SREModifier> HMLModifiers.MODIFIERS`
- 方法：`SREModifier HMLModifiers.registerModifier(SREModifier modifier)`（返回修饰符本身，支持链式）

### 3.3 分配数量配置 & 指令

- `HarpyModLoaderConfig.modifierMaximum`：每名玩家最多修饰符数（默认 1）。
- `HarpyModLoaderConfig.modifierMultiplier`：按玩家总数乘系数分配修饰符（默认 0.5）。
- 指令 `/setEnabledModifier`：游戏内禁用/启用修饰符。

### 3.4 `org.agmas.harpymodloader.component.WorldModifierComponent`（Level 级 CCA）

组件键：`WorldModifierComponent.KEY`；获取：`WorldModifierComponent.KEY.get(player.level())`。

| 方法 | 说明 |
|---|---|
| `boolean isModifier(Player, SREModifier)` / `isModifier(UUID, SREModifier)` | 判断是否拥有该修饰符 |
| `ArrayList<SREModifier> getModifiers(Player)` / `getModifiers(UUID)` | 获取玩家所有修饰符 |
| `HashMap<UUID, ArrayList<SREModifier>> getModifiers()` | 全局修饰符映射 |
| `List<UUID> getAllWithModifier(SREModifier)` | 拥有该修饰符的所有玩家 |
| `void addModifier(UUID, SREModifier)` | 添加（并同步） |
| `void removeModifier(UUID, SREModifier)` | 移除（并同步） |
| `ArrayList<SREModifier> getDisplayableModifiers(Player)` | 可展示给该玩家的修饰符 |

> 添加/移除分别触发 `ModifierAssigned.EVENT` / `ModifierRemoved.EVENT`（见 §HML 事件）。

---

## 4. 事件系统 / Event System

> 注册模式：`SomeEvent.EVENT.register((参数...) -> { ... });`
> 声明位置：api.md 说「所有事件位于 `io.wifi.starrailexpress.event` 包（以及 `org.agmas.noellesroles.events`）」，
> 但**只有 `OnVendingMachinesBuyItems` 一处明确标注了 `org.agmas.noellesroles.events`**，其余未逐一定位，
> 按文档整体归属 `io.wifi.starrailexpress.event`。以下逐条列全。

### 4.1 游戏生命周期事件（`io.wifi.starrailexpress.event`）

| 事件 | 类型 | 签名要点 | 触发时机 |
|---|---|---|---|
| `AllowGameEnd` | 可拦截（首个非 `NOT_MODIFY` 生效） | `(serverLevel, currentWinStatus, isLooseEndsMode) -> WinStatus` | 判断是否允许游戏结束 |
| `OnGameEnd` | 通知型（全部调用） | `(serverLevel, gameWorldComponent)` | 游戏结束后清理 |
| `OnGameTrueStarted` | 通知型 | `(serverLevel)` | 游戏真正开始（非准备阶段） |
| `OnTrainAreaHaveReseted` | 通知型 | `(serverLevel)` | 列车区域重置完成后 |
| `OnRoundStartWelcomeTimer` | 通知型 | （未给签名） | 每轮开始欢迎计时阶段 |

`WinStatus` 枚举：`NONE` · `NOT_MODIFY`（默认传递）· `KILLERS` · `PASSENGERS` · `TIME` · `LOOSE_END` · `GAMBLER` · `RECORDER` · `CUSTOM`（需设置 `RoundEndComponent.CustomWinnerID` 与 `CustomWinnersPredicates`）。

### 4.2 玩家死亡事件（`io.wifi.starrailexpress.event`）

| 事件 | 类型 | 签名要点 | 触发时机 |
|---|---|---|---|
| `AllowPlayerDeath` | 可拦截（任一返回 false 取消） | `(player, deathReason) -> boolean` | 无击杀者死亡前 |
| `AllowPlayerDeathWithKiller` | 可拦截 | `(victim, killer, deathReason) -> boolean` | 有击杀者死亡前 |
| `AfterShieldAllowPlayerDeath` | 可拦截 | （未给签名） | 护盾逻辑处理后（无击杀者） |
| `AfterShieldAllowPlayerDeathWithKiller` | 可拦截 | （未给签名） | 护盾逻辑处理后（有击杀者） |
| `OnPlayerDeath` | 通知型 | `(player, deathReason)` | 玩家死亡后（无击杀者） |
| `OnPlayerDeathWithKiller` | 通知型 | `(victim, killer, deathReason)` | 玩家死亡后（有击杀者） |
| `OnPlayerKilledPlayer` | 通知型 | `(victim, killer, reason)`，reason: `OnPlayerKilledPlayer.DeathReason` | 玩家击杀玩家 |
| `OnPlayerKilledPlayerIdentifier` | 通知型 | `(victim, killer, deathReasonId)`（ResourceLocation） | 同上（RL 版） |
| `EarlyKillPlayer` | 首个非 null 生效 | `FIND_KILLER_EVENT.register((victim, killer, reason) -> Player)` | 提前确定真实击杀者 |
| `ShouldDropOnDeath` | 可拦截（任一 false 不掉落） | `(player) -> boolean` | 死亡是否掉落物品 |
| `OnShieldBroken` | 通知型 | `(player)` | 护盾破碎 |
| `OnTeammateKilledTeammate` | 通知型 | `(victim, killer)` | 队友击杀队友 |

`OnPlayerKilledPlayer.DeathReason` 枚举：`GUN_SHOOT` · `KNIFE` · `GRENADE` · `BAT` · `POISON` · `ARROW` · `TRIDENT` · `UNKNOWN` · `OTHER`。

### 4.3 技能与交互事件

| 事件 | 类型 | 签名要点 | 触发时机 |
|---|---|---|---|
| `OnRoleSkillUse` | 可拦截（BEFORE/AFTER 均可） | `BEFORE.register((player, role) -> boolean)` / `AFTER.register(...)` | 技能使用前/后 |
| `OnPlayerUsedSkill` | 通知型 | `(player)` | 玩家使用技能（更通用） |
| `OnVendingMachinesBuyItems`（`org.agmas.noellesroles.events`） | 可拦截（任一 false 取消购买） | `(player, shopEntry) -> boolean` | 自动售货机购买前 |
| `OnRevolverUsed` | 通知型 | `(player)` | 左轮手枪使用 |
| `IsShootBackFire` | 返回 true 触发后坐力 | （未给签名） | 射击是否后坐力 |
| `AllowShootRevolverDrop` | 可拦截 | （未给签名） | 左轮射击是否掉落子弹 |
| `IsPlayerPunchable` | 返回 true 可被击打 | `(attacker, target) -> boolean` | 玩家是否可被击打 |
| `AllowPlayerPunching` | 可拦截 | `(attacker, target) -> boolean` | 是否允许出拳 |
| `AllowPlayerOpenLockedDoor` | 可拦截 | `(player) -> boolean` | 是否允许开锁 |
| `AllowPlayerControlled` | 可拦截（任一 false 阻止） | `(controller, target) -> boolean` | 附身/操控职业发动前 |
| `OnGetInstinctHighlight` | 首个非 null 列表生效 | `(player) -> List<...>` | 本能技能高亮实体范围 |
| `OnGiveKillerBalance` | 可拦截 | （未给签名） | 给予杀手金币 |
| `EntityInteractionHandler` | 占位符替换 | 见下 | 实体交互（类似命令方块） |

`EntityInteractionHandler` 占位符：`%target`（目标实体名）· `%player`（交互玩家名）· `%name_player`（玩家显示名）·
`%x/%y/%z`（目标坐标）· `%player_x/%player_y/%player_z`（玩家坐标）· `%world`（维度 ID）· `%distance`（距离）。

### 4.4 渲染与客户端事件（`io.wifi.starrailexpress.event`）

| 事件 | 类型 | 签名要点 |
|---|---|---|
| `RenderClientLightLevel` | 通知型（客户端） | 自定义光照等级显示 |
| `AllowNameRender` | 可拦截（客户端） | `(player) -> boolean` |
| `AllowItemShowInHand` | 可拦截（客户端） | `(player, stack) -> boolean` |
| `AllowOtherCameraType` | 可拦截（客户端） | `(player) -> boolean` |
| `ClientHeldItemSwitchEvent` | 通知型（客户端） | 客户端切换手持物品 |
| `OnOpenInventory` | 任一返回 true 则打开限制背包 | `(localPlayer, screen) -> boolean` |

### 4.5 其他事件（`io.wifi.starrailexpress.event`）

- `CanSeePoison`：可拦截，是否可见毒药相关内容。
- `AFKEventHandler`：通知型，玩家进入/离开 AFK。
- `PlayerInteractionHandler`：通用玩家交互处理入口（与 EntityInteractionHandler 类似）。

### 4.6 背包界面事件（`io.wifi.starrailexpress.event.client.LimitedInventoryScreenEvents`）

4 个事件，对应旧 mixin 注入点：

| 事件 | 时机 | 回调签名 |
|---|---|---|
| `INIT` | `init()` 开头 | `Init.onInit(LimitedInventoryScreen)` |
| `INIT_TAIL` | `init()` 末尾 | 同上 |
| `RENDER` | `render()` 开头（每帧） | `Render.onRender(LimitedInventoryScreen, GuiGraphics, int, int, float)` |
| `RENDER_TAIL` | `render()` 末尾（每帧） | 同上 |

### 4.7 HML 事件（`org.agmas.harpymodloader.events`）

| 事件 | 类型 | 签名要点 | 触发时机 |
|---|---|---|---|
| `ModdedRoleAssigned` | 通知型 | `(player, role)` | 职业分配时（同时触发 `RoleMethodDispatcher.onInit`） |
| `ModdedRoleRemoved` | 通知型 | `(player, role)` | 职业移除时 |
| `ModifierAssigned` | 通知型 | `(player, modifier)` | 修饰符分配时 |
| `ModifierRemoved` | 通知型 | `(player, modifier)` | 修饰符移除时 |
| `GameInitializeEvent` | 通知型 | `(serverLevel, gameWorldComponent, players)` | 游戏初始化后（职业已分配） |
| `OnGamePlayerRolesConfirm` | 通知型（可改映射） | `(serverLevel, roleAssignments)`，`roleAssignments: Map<Player, SRERole>` | 职业分配确认前 |
| `ResetPlayerEvent` | 通知型 | `(player)` | 玩家状态重置（开始前/结束后） |

---

## 5. 技能系统 / Skill System

### 5.1 `org.agmas.noellesroles.RoleSkill`

服务端 G 键技能注册与分发中心。客户端按下技能键自动发送 `AbilityC2SPacket`，服务端经 `RoleSkill` 分发。
带目标的技能需客户端发送 `AbilityWithTargetC2SPacket`。

数据类（record）：`RoleSkillContext(ServerPlayer player, @Nullable UUID target)`。

注册：
```java
RoleSkill.register(MY_ROLE_ID, (context) -> { ServerPlayer player = context.player(); ... });
RoleSkill.register(ModRoles.MY_ROLE, (context) -> { ... });   // 或传 SRERole 对象
```

其他方法：
- `boolean isRegistered(ResourceLocation)` / `isRegistered(SRERole)`
- `boolean unregister(ResourceLocation)`
- `boolean tryRegister(ResourceLocation, Consumer<RoleSkillContext>)` — 失败返回 false 不抛异常
- `boolean beginUse(ServerPlayer)` — 手动触发（含 BEFORE/AFTER 事件）
- `boolean beginUseWithTarget(ServerPlayer, UUID)` — 带目标触发

前后钩子：`OnRoleSkillUse.BEFORE` / `OnRoleSkillUse.AFTER`（见 §4.3）。

> ❌ **api.md 未记录**：任务清单提到的 **`Definition` builder**（RoleSkill 的链式 Definition 构建）、
> **`AbilityHandler`**（技能处理器接口）、**`GameConstants.getInTicks(...)`**（tick 换算）在 api.md 中**均未出现**。
> api.md 仅给出 `RoleSkill.register(...)` 传 `Consumer<RoleSkillContext>` 的简单形式。需到源码
> `src/main/java/org/agmas/noellesroles/RoleSkill.java` 确认新 API。

### 5.2 `io.wifi.starrailexpress.cca.SREAbilityPlayerComponent`（通用技能组件）

组件键：`SREAbilityPlayerComponent.KEY`。获取：`SREAbilityPlayerComponent.KEY.get(player)` 或 `SRERole.getCooldownComponent(player)`。

| 字段 | 类型 | 说明 |
|---|---|---|
| `cooldown` | int | 当前冷却（tick） |
| `charges` | int | 剩余使用次数（-1 无限） |
| `maxCharges` | int | 最大使用次数（HUD 显示用） |
| `status` | int | 自定义状态值（-1 无） |

方法：`void setCooldown(int ticks)`（设置并自动同步）· `void setCharges(int)`（设置并自动同步）· `void init()` · `void clear()`（等同 init）。

> ❌ 任务清单中的「`AbilityHandler` 与 `SREAbilityPlayerComponent.cooldown` 的用法」——api.md 只给了 `cooldown` 字段
> 和 `setCooldown` 方法，**没有 `AbilityHandler`**。

---

## 6. 商店系统 / Shop System

### 6.1 `io.wifi.starrailexpress.util.ShopEntry`

```java
new ShopEntry(ItemStack itemStack, int price, ShopEntry.Type type)
// 自定义购买逻辑：重写 onBuy，返回 true → 自动扣钱并给物品；false → 购买失败
new ShopEntry(itemStack, price, type) { @Override public boolean onBuy(@NotNull Player player) { return true; } }
```
- `ShopEntry.Type` 枚举：`WEAPON`（武器）· `TOOL`（工具）· `POISON`（毒药）。
- 实例方法（示例中出现）：`stack()`（返回条目物品 ItemStack）。

### 6.2 `io.wifi.starrailexpress.game.ShopContent`

```java
ArrayList<ShopEntry> shop = new ArrayList<>();
shop.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(), 75, ShopEntry.Type.TOOL));
ShopContent.customEntries.put(ModRoles.MY_ROLE.getIdentifier(), shop);
```
- 字段：`ShopContent.customEntries`（Map<角色 identifier, ArrayList<ShopEntry>>）。
- 优先级：`SRERole.getShopEntries()` 返回值 **高于** `customEntries`。
- 购买前触发 `OnVendingMachinesBuyItems.EVENT`（§4.3）。

### 6.3 `io.wifi.starrailexpress.cca.DynamicShopComponent`（动态价格组件）

按玩家维度存储「商品价格修正 + 购买次数」（以物品 ID `ResourceLocation` 为键），自动同步给所有者。
价格公式：`effective = max(0, round(basePrice * multiplier) - flatReduction)`。

```java
DynamicShopComponent dyn = DynamicShopComponent.KEY.get(player);
dyn.setPercentDiscount(itemId, 50);   // 降价 50%
dyn.setFlatReduction(itemId, 100);    // 固定减 100
dyn.setMultiplier(itemId, 1.5);       // 溢价 x1.5
dyn.setModifier(itemId, 0.5, 20);     // 先 x0.5 再 -20
dyn.clearModifier(itemId);            // 移除单件修正
dyn.clearAllModifiers();              // 清空全部修正（保留购买次数）
boolean has = dyn.hasModifier(itemId);
int price  = dyn.effectivePrice(itemId, basePrice);   // 计算实际价格
int price2 = dyn.effectivePrice(shopEntry);           // 用条目物品+基础价
int count  = dyn.getPurchaseCount(itemId);
dyn.recordPurchase(itemId);           // 记录一次购买并返回新次数
```
- 接入点：`SREPlayerShopComponent.tryBuy` 统一用 `effectivePrice(entry)` 计价；无修正时 == 基础价。
- 组件在游戏开始与 `resetPlayer` 时随其它玩家组件 `init()/clear()`；仅同步、不写磁盘。
- `/dynamicshop` 指令（权限等级 2）：`discount / flat / multiplier / clear / clearall / query`。
  例：`/dynamicshop discount @a sre:knife 50`。

### 6.4 杀手刀耐久示例（涉及类，供参考）

- `KillerKnifeShopEntry`（`io.wifi.starrailexpress.game`）：自定义 ShopEntry，替换耗尽刀 / 发放带耐久新刀 / 首购挂折扣。
- `KillerKnifeDurability`（`io.wifi.starrailexpress.game`）：耐久工具，`MAX_DURABILITY`、`findDepletedKnife(player)`、`applyFreshDurability(stack)`。
- 配置开关：`SREConfig.knifeDurabilityMode`（商店分类，默认开启，同步客户端）。
- 耐久用逐栈 `MAX_DAMAGE`/`DAMAGE` 数据组件实现；消耗/判定在 `KnifeStabPayload` 服务端处理。

---

## 7. RoleData / SimpleRoleData（新推荐机制）与旧 CCA

### 7.1 RoleData 接口（api.md「职业数据」章节）

- 注册：在 `SRERole` 上用 `.setRoleData(RoleData实例类::new)` 声明工厂，例如
  `TMMRoles.registerRole(new NormalRole(...)).setRoleData(AccountantRoleData::new)`。
- 实例类：可以 `extends SimpleRoleData`，或 `implements RoleData`。
- 获取实例（**Mozzarella 应优先使用**）：
  - `RoleData.getNullable(类.class, 玩家)`
  - `RoleData.getOptional(类.class, 玩家)`
- 生命周期 / 原理：
  1. 所有职业共用一个 CCA：`SRERoleDataPlayerComponent`，仅同步当前职业需要的数据（避免无关职业数据同步）。
  2. 玩家切换到该职业 → 触发 `init` 事件 → 服务端 `serverInit` 创建实例 → 发同步包要求客户端 `clientInit` 创建实例。
  3. 客户端若先收到同步包却没收到创建申请，会先尝试初始化再处理同步包。
  4. 玩家变新职业时，调用旧 RoleData 的 `clear`，然后丢弃旧数据。
  5. 因为每次实例都是新建的，理论上**不需要自己写 `init` 和 `clear` 再同步**（省流量）。

> ❌ **api.md 未记录**：`RoleDataContext`（任务清单要求的「上下文」类）在 api.md 中**未出现**。
> api.md 只提到 `RoleData` / `SimpleRoleData` / `SRERoleDataPlayerComponent` 及 `serverInit/clientInit/init/clear` 生命周期。
> `RoleDataContext` 属较新代码，需回源码确认。

### 7.2 旧 CCA 机制（⚠️ 与 RoleData 约定矛盾/过时）

**`io.wifi.starrailexpress.api.RoleComponent`**（接口，`extends AutoSyncedComponent`）：
```java
Player getPlayer();
void init();      // 角色分配时初始化（清空状态）
void clear();     // 游戏结束清除
void writeToSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup); // 服务端→客户端
void readFromSyncNbt(CompoundTag tag, HolderLookup.Provider registryLookup); // 客户端接收
```
- 默认 `shouldSyncWith` 只同步给玩家自己；需广播则覆盖。
- ⚠️ 矛盾点：api.md L77「尽量使用 RoleComponent」+ L520「对于职业，更建议使用新接口 RoleData」互相冲突；
  且 L129/L326/L335 仍在用 `setComponentKey(ModComponents.MY_ROLE)` / `TMMRoles.addRoleComponents(...)`。
  **以 RoleData 为准（CLAUDE.md 亦要求「尽量使用 RoleData，不要用 CCA」）。**

关联旧类（api.md 中出现但未展开）：`ComponentKey`、`ModComponents`、`ServerTickingComponent`（任务清单点名，
但 api.md 正文中 `ServerTickingComponent` 一词并未出现——仅 TOC/任务清单有，属未记录 ❌）。
`SREAbilityPlayerComponent` / `DynamicShopComponent` / `WorldModifierComponent` 等 CCA 组件字段见各自章节（仍按文档可用）。

**推荐实践（api.md 原样）**：尽量不同步；存「结束时间戳」而非逐 tick 倒计时；倒计时在客户端本地模拟、服务端约 10 秒同步一次。

---

## 8. HUD 渲染 / HUD Rendering

包：`org.agmas.noellesroles.client.event`。相比官方 `HudRenderCallback` 性能更好。

- `RoleHudRenderCallback`：针对**特定职业**，仅在玩家为该职业时调用，无需手动判断。
  ```java
  RoleHudRenderCallback.EVENT.register(ModRoles.MY_ROLE_ID, (context, tickCounter) -> {
      // context.guiWidth(), context.guiHeight(), context.drawString(font, text, x, y, color)
  });
  ```
- `CommonHudRenderCallback`：非特定职业的通用 HUD 回调（api.md 仅提及，未给签名）。

---

## 9. 游戏模式 / Replay / 时间倒流（api.md 出现要点）

### 9.1 `io.wifi.starrailexpress.api.GameMode`

```java
public abstract class GameMode {
    public final ResourceLocation identifier;
    public final int defaultStartTime;  // 分钟
    public final int minPlayerCount;
    public void readFromNbt(CompoundTag nbt, HolderLookup.Provider lookup) {}
    public void writeToNbt(CompoundTag nbt, HolderLookup.Provider lookup) {}
    public void tickCommonGameLoop() {}                         // 客户端+服务端每 Tick
    public void tickClientGameLoop() {}                         // 客户端每 Tick
    public abstract void tickServerGameLoop(ServerLevel serverWorld, SREGameWorldComponent gameWorldComponent);
    public abstract void initializeGame(ServerLevel serverWorld, SREGameWorldComponent gameWorldComponent, List<ServerPlayer> players);
    public void finalizeGame(ServerLevel serverWorld, SREGameWorldComponent gameWorldComponent) {}
}
```

### 9.2 `io.wifi.starrailexpress.api.SREGameModes`

- 内置：`MURDER`（`sre:murder`）· `LOOSE_ENDS`（`wathe:loose_ends`）；`DISCOVERY_ID = sre:discovery`（仅注册，无 GameMode 常量）。
- 注册：`SREGameModes.registerGameMode(MY_MODE_ID, new MyGameMode(MY_MODE_ID))`。

### 9.3 Replay 系统（`io.wifi.starrailexpress.api.replay`）

- `IGameReplayRecorder`：`recordEvent(EventType, Details)`、`recordCustomEvent(MY_EVENT_ID, playerUUID, "msg")`。
- `IGameReplayReader`：`getEvents()` · `getEventsInTimeRange(startMs, endMs)` · `getEventsByPlayer(uuid)` ·
  `getEventsByType(EventType)` · `getAllPlayerUuids()` · `getPlayerName(uuid)`（Optional）。
- `ReplayEventTypes`（表格里作 `EventType`）枚举与详情类：`PLAYER_JOIN/LEAVE`(PlayerJoinLeaveDetails) ·
  `PLAYER_KILL`(PlayerKillDetails) · `PLAYER_POISONED`(PlayerPoisonedDetails) · `TASK_COMPLETE`(TaskCompleteDetails) ·
  `STORE_BUY`(StoreBuyDetails) · `DOOR_OPEN/CLOSE/LOCK/UNLOCK`(DoorActionDetails) · `LOCKPICK_ATTEMPT`(LockpickAttemptDetails) ·
  `ITEM_USED/ITEM_USE`(ItemUsedDetails) · `MOOD_CHANGE`(MoodChangeDetails) · `NOTE_EDIT`(NoteEditDetails) ·
  `GAME_START/GAME_END` · `ROLE_ASSIGNMENT` · `BLACKOUT_START/END`(BlackoutEventDetails) · `ROUND_END`(RoundEndDetails) ·
  `KEY_USED`(KeyUsedDetails) · `SKILL_USED` · `PSYCHO_STATE_CHANGE`(PsychoStateChangeDetails) · `GUN_FIRED`(GunFiredDetails) ·
  `GRENADE_THROWN`(GrenadeThrownDetails) · `CUSTOM_MESSAGE`(CustomEventDetails)。
- 自定义序列化器：`ReplayEventRegistry.registerCustomEvent(id, 类.class, 序列化函数, 反序列化函数)`。

> ❌ **时间倒流（time rewind）**：api.md 中**未出现**任何 time rewind / 时间倒流专用 API。
> Replay 只有「记录 + 读取 + 自定义事件」，没有回退/倒流接口。此项需另查源码。

---

## 10. 其他常用工具类速查

### 10.1 `io.wifi.starrailexpress.game.GameUtils`

- 游戏流程：`startGame(serverLevel, gameMode, timeInMinutes)`（isLobby=false 才生效）· `trueStartGame(...)`（跳过准备阶段）·
  `stopGame(serverLevel)` · `initializeGame(serverLevel)`（内部）· `finalizeGame(serverLevel)` · `addItemCooldowns(serverLevel)`。
- 执行命令：`executeCommand(commandSourceStack, "/say Hello")`。
- 玩家重置：`resetPlayer(serverPlayer)`（游戏中，清背包/状态）· `resetPlayerAfterGame(serverPlayer)`（含结束包）。
- 状态判断：`isPlayerEliminated(player)` · `isPlayerEliminatedIgnoreShitSplit(player)` · `isPlayerAliveAndSurvival(player)`
  / `(player, worldModifierComponent)` · `isPlayerSpectator(player)` · `isPlayerCreative(player)` ·
  `isPlayerSpectatingOrCreative(player)` · `isPlayerSplitPersonalityAndSurvive(player)` → `GameUtils.SPAliveResult`（ALIVE/DEAD/NOT_APPLICABLE）。
- 击杀：`killPlayer(victim, spawnBody, killer)` · `killPlayer(victim, spawnBody, killer, GameConstants.DeathReasons.KNIFE_STAB)`（触发 AllowPlayerDeath/OnPlayerDeath 等事件）·
  `forceKillPlayer(victim, spawnBody, killer, deathReason)`（跳过 AllowPlayerDeath 拦截）。
- 阵营：`differentTeam(role1, role2)`。
- 死亡掉落：`shouldDropOnDeath(itemStack)`。
- 位置限制：`limitPlayerToBox(serverPlayer, new AABB(...))`。
- 自定义胜利：`GameUtils.CustomWinnersPredicates.add(entry -> { entry.getKey() /*Player*/, entry.getValue() /*roleId String*/; return bool; })`。

> ❌ **api.md 未记录**：`revivePlayer(...)`、`win(...)` 在 GameUtils 一节**均未出现**（只有 kill/forceKill）。

### 10.2 `GameConstants.DeathReasons`（死亡原因）

⚠️ api.md 未给出 `GameConstants` 的全限定名（仅 `GameConstants.DeathReasons` 用法），按 GameUtils 同包推断
`io.wifi.starrailexpress.game.GameConstants`。内置死亡原因 7 个：
`fell_out_of_train` · `poison` · `grenade` · `bat_hit` · `gun_shot` · `knife_stab` · `generic`
（在 §4.2 事件里以字符串列出，在 GameUtils 里以 `GameConstants.DeathReasons.KNIFE_STAB` 形式使用）。

> ❌ `GameConstants.getInTicks(...)` 未记录（见 §5 注）。

### 10.3 `io.wifi.starrailexpress.util.TMMItemUtils`

- `clearItem(player, TMMItems.KNIFE)` / `(player, TMMItemTags.GUNS)` / `(player, Predicate<ItemStack>)` → 清除全部，返回数量。
- `clearItem(player, item, 数量)` / `(player, predicate, 数量)` → 清除指定数量。
- `hasItem(player, item)` / `(player, tag)` / `(player, predicate)` → 统计数量（不清除）。

### 10.4 `org.agmas.noellesroles.utils.RoleUtils`（继承 `MCItemsUtils`）

- 胜利控制：`customWinnerWin(serverLevel, "my_winner_id", 0xFF5500)`；
  `customWinnerWin(serverLevel, WinStatus.CUSTOM, "my_winner_id", OptionalInt.of(0xFF5500))`。
- 音效：`playSound(serverPlayer, TMMSounds.KNIFE_HIT, SoundSource.PLAYERS, 1.0f, 1.0f)`；`playSound(serverPlayer, soundEvent, source, x, y, z, volume, pitch)`。
- 属性/效果：`RemoveAllPlayerAttributes(serverPlayer)` · `RemoveAllEffects(player)`。
- 背包：`isPlayerHasFreeSlot(player)`（0-8 快捷栏）· `removeStackItem(serverPlayer, slotIndex)` ·
  `dropAndClearAllSatisfiedItems(serverPlayer, item)` / `(serverPlayer, tag)` · `clearAllSatisfiedItems(serverPlayer, item)` / `(serverPlayer, tagKey)` ·
  `clearAllKnives(serverPlayer)` · `clearAllRevolver(serverPlayer)`。
  （示例中还出现 `RoleUtils.insertStackInFreeSlot(player, fresh)`。）
- 角色变更：`changeRole(player, ModRoles.KILLER)` / `changeRole(player, ModRoles.KILLER, /*record=*/true)`（触发 ModdedRoleRemoved/Assigned）·
  `sendWelcomeAnnouncement(serverPlayer)`。
- 名称/描述：`getRoleName(role|roleId)` · `getRoleDescription(role)` · `getModifierName(modifier)` / `getModifierNameWithColor` / `getModifierDescription` ·
  `getRoleOrModifierName/WithColor/Description/Color/Identifier/TypeName(roleOrModifier)` · `getRoleOrModifierOrItemName/Identifier(...)`。
- 职业查询：`getRoleFromName("killer")`（Noellesroles 命名空间）· `getRole(roleId)`（任意 RL）· `compareRole(role1, role2)`（null 安全）。

> ❌ **api.md 未记录**（任务清单点名）：`CustomWinnerClass`（api.md 只有 `RoundEndComponent.CustomWinnerID` + `CustomWinnersPredicates`）、
> `SREGameRoundEndComponent`（api.md 只有 `RoundEndComponent.CustomWinnerID`）、`PlayerEconomyManager`（api.md 完全未出现）、
> `ForensicCategory`（完全未出现）。这些需回源码确认。

### 10.5 `org.agmas.harpymodloader.Harpymodloader`（主入口）

- `addToForcedRoles(ModRoles.MY_ROLE, player)` — 下局强制职业。
- `addToForcedModifiers(NRModifiers.EXPEDITION, player)` — 下局强制修饰符。
- `setRoleMaximum(ModRoles.MY_ROLE, 2)` / `setRoleMaximum(ResourceLocation, 2)`。
- 伴侣职业：`setOccupationRole(ModRoles.DOCTOR, ModRoles.POISONER)` · `getOccupationRole(role)` · `hasOccupationRole(role)` ·
  `removeOccupationRole(role, companion)` · `clearOccupationRole(role)`（已迁移到 SRERole 存储，此为旧 API）。
- 特殊列表：`SPECIAL_ROLES`（不参与普通分配池，如 CIVILIAN/LOOSE_END）· `OVERWRITE_ROLES`（分配后覆盖先前职业）。

---

## 附 A. 蓄力物品系统 / Chargeable Item

- `io.wifi.starrailexpress.api.ChargeableItem`：
  `getMaxChargeTime(stack, player)` · `getChargePercentage(stack, player, ticksUsingItem)`（0.0~1.0）·
  `onFullyCharged(stack, player)`（default 空）· `getMaxStamina(stack, player)`（default 8.0f）·
  `hasSpecialVisualEffects(stack, player)`（default false）。
- `io.wifi.starrailexpress.api.ChargeableItemRegistry`：**无需注册**，给 Item 类 `implements ChargeableItem` 即可。
  查询：`isChargeable(item)` · `getChargeable(item)` · `getChargeInfo(stack, player)` →
  `ChargeInfo{maxChargeTime, currentTicksUsing, chargePercentage, maxStamina, hasSpecialVisualEffects}` · `onFullyCharged(stack, player)`。

## 附 B. 物品类型 / Item Types（`io.wifi.starrailexpress.contents.item`）

可继承基类：`SkinableItem`（皮肤系统）· `KnifeItem`（近战刀，蓄力刺杀）· `RevolverItem`（左轮，有耐久）·
`BatItem`（球棒）· `GrenadeItem`（手雷，蓄力投掷）· `DefenseItem`（防具，限制使用职业，动画 DRINK）· `NoteItem`（便签，+AdventureUsable）。

- `DefenseItem.canUseByRightClickRolePaths.add("my_role")`（白名单按 path=identifier().getPath()）。
- `SkinableItem`：`abstract String getItemSkinType()` · `String getDefaultSkin()`（default "default"）· `String[] getAvailableSkins()`。

## 附 C. 皮肤系统（`io.wifi.starrailexpress.util.SkinManager`）

- 注册：`SkinManager.registerType("my_weapon")`；`SkinManager.registerSkin(type, skinID, color)`。
- 数据：`isSkinUnlocked(player, stack, skin)` · `unlockSkin(player, stack, skin)` · `unlockSkinForItemType(player, type, skin)` ·
  `lockSkin(player, stack, skin)` · `getEquippedSkin(player, stack)` · `setEquippedSkin(player, stack, skin)` ·
  `setEquippedSkinForItemType(player, type, skin)` · `sync(player)`。
- 货币：`getLootChance(player)` / `addLootChance(player, n)`；`getCoinNum(player)` / `addCoinNum(player, n)`。
- 数据类：`SkinManager.Skin.fromString(type, skin)` → `getColor()` / `getName()` / `tooltipName`。
- 内置类型 `SkinManager.SkinTypes`：`KNIFE`(knife) · `REVOLVER`(revolver) · `BAT`(bat) · `GRENADE`(grenade) · `HAT`(hat)。
- 品质 `SkinManager.QualityColor`：`COMMON`(0xFFEEEEEE) · `UNCOMMON`(0xFF33FF55) · `RARE`(0xFFAAAAFF) · `EPIC`(0xFFAA55FF) ·
  `LEGENDARY`(0xFFFFAA55) · `UNBELIEVABLE`(0xFFFF3F3F)。

## 附 D. 紧急会议系统（`net.exmo.sre.meeting`）

- `MeetingApi.reportBody(reporter, playerBodyEntity)`（发现尸体开会）· `MeetingApi.startMeeting(serverLevel, reporter, null)`（无尸体）·
  `MeetingApi.endMeeting()` · `MeetingApi.isMeetingActive()` · `MeetingApi.isParticipant(playerUuid)`。
- 地图配置 `AreasSettings`（category="meeting"）：`meetingEnabled`(false) · `meetingX/Y/Z`(0) · `meetingChairScanRadius`(12，上限32) ·
  `meetingDiscussSeconds`(60) · `meetingCooldownSeconds`(90)。指令：`/sre:area_manager set meetingEnabled true`。
- 网络包：`MeetingStateS2CPayload`（状态全量同步）、`MeetingSpeakC2SPayload`（发言开关）。
- 客户端：`net.exmo.sre.meeting.client.MeetingClientHandler`、`MeetingHud`。

## 附 E. 背包界面辅助（`io.wifi.starrailexpress.client.gui.screen.ingame`）

- `PlayerPaginationHelper<PlayerInfo>`：`new PlayerPaginationHelper<>(creator, textProvider)`；`setNameExtractor(...)`（启用按名搜索+排序）·
  `setPlayerEntries(list)` · `attachSearchBox(screen)` · `nextPage(screen)` / `prevPage(screen)` / `jumpToPage(screen, page)` ·
  `getCurrentPage()`（0 起）/ `getTotalPages()` / `getVisibleEntries()` · `setSort(comparator)` · `setSearchQuery("abc")`。每页 8 人。
- `RoleScreenHelper<PlayerInfo>`：`new RoleScreenHelper<>(player, ModRoles.AMON, widgetFactory, textProvider, extraDrawer, entriesSupplier)`；
  `setNameExtractor(...)` · `onInit(screen)` · `attachSearchBox(screen)` · `onRender(graphics, screen)`。
- `LimitedInventoryScreen` 公开方法：`addRoleWidget(T)` · `removeRoleWidget(Widget)` · `clearRoleWidgets()` · `reinit()`。
- 扩展接口：`RoleInventoryScreenExtension`；基类 `PlayerListRoleScreenExtension<PlayerInfo>`。

## 附 F. 客户端 JAR 密钥认证（`net.exmo.sre.mod_whitelist`，默认关闭）

配置 `config/starrailexpress-config.json` 的 `"ENABLE_JAR_KEY_AUTH": true` 启用；HMAC-SHA256 校验 jar 摘要，可与
`VERIFY_STARRAILEXPRESS_HASHES` 哈希白名单叠加。签名工具 `tools/sign_sre_jar.py` / `tools/sign_sre_jar.ps1`。

---

## 参考源码路径（api.md 文末原样）

- 角色系统：`src/main/java/io/wifi/starrailexpress/api/`
- 事件列表：`src/main/java/io/wifi/starrailexpress/event/`
- 技能系统：`src/main/java/org/agmas/noellesroles/RoleSkill.java`
- 修饰符系统：`src/main/java/org/agmas/harpymodloader/modifiers/`
- Harpymodloader 事件：`src/main/java/org/agmas/harpymodloader/events/`
- Noellesroles 事件：`src/main/java/org/agmas/noellesroles/events/`
- 皮肤管理：`src/main/java/io/wifi/starrailexpress/util/SkinManager.java`
- 工具类：`src/main/java/io/wifi/starrailexpress/util/TMMItemUtils.java` · `src/main/java/org/agmas/noellesroles/utils/RoleUtils.java`
- 创建扩展指南：`CreateExtention.md`；中文 README：`README.zh.md`

---

## 汇总：api.md 未记录 / 需回源码确认的项（任务清单点名但文档缺失）

| 任务清单项 | api.md 状态 |
|---|---|
| `RoleDataContext`（上下文类） | ❌ 未出现（仅有 RoleData/SimpleRoleData/SRERoleDataPlayerComponent 与 init 生命周期） |
| RoleSkill 的 `Definition` builder | ❌ 未出现（仅 `register(..., Consumer<RoleSkillContext>)`） |
| `AbilityHandler` | ❌ 未出现（仅 `SREAbilityPlayerComponent.cooldown` 字段 + `setCooldown`） |
| `GameConstants.getInTicks(...)` | ❌ 未出现（仅 `GameConstants.DeathReasons`） |
| `SREModifier` 的 `brief` / 游戏开始结束回调 / 随机选取 | ❌ 未出现（仅 setMax / setServerGameTickEvent / setClientGameTickEvent / 名单 setter / setHidden / getName） |
| `ForensicCategory` | ❌ 未出现 |
| `CustomWinnerClass` | ❌ 未出现（仅有 `RoundEndComponent.CustomWinnerID` + `CustomWinnersPredicates`） |
| `SREGameRoundEndComponent` | ❌ 未出现（仅有 `RoundEndComponent.CustomWinnerID`） |
| `PlayerEconomyManager` | ❌ 未出现 |
| `GameUtils.revivePlayer` / `win` | ❌ 未出现（仅 killPlayer / forceKillPlayer） |
| `ModRoles` / `NRModifiers` / `SRE` / `GameConstants` 的全限定名 | ⚠️ api.md 未给全限定名（按上下文推断见正文） |
| 时间倒流（time rewind）API | ❌ 未出现（Replay 仅记录/读取，无倒流） |
