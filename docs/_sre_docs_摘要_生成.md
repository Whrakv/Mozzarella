# StarRailExpress (SRE) 文档开发速查摘要

> 面向 Mozzarella 附属模组开发。来源：`StarRailExpress-master` 下的 `docs/commands.md`、`docs/time_rewind_api.md`、`docs/ui_style.md`、`docs/map_config_example.md`、`COMMANDS.md`、`NOTES.md`、`RHTTHM_CREATOR_GUIDE.md`，以及 `CLAUDE.md` 关键指引。
> 权限等级：`2` ≈ OP，`3` ≈ 更高级管理，`4` ≈ 服务器级。参数 `[]` 可选、`<>` 必需。

---

## 一、全部命令清单（commands.md + COMMANDS.md 合并）

> 命令命名空间总览：`tmm:` 游戏核心、`sre:` SRE 专属、`nametag:` 名签、`mw:` 模组白名单、`goods:` 商品、`noellesroles` Noelle's Roles、无前缀的 HarpyModLoader / Noelle's Roles / 通用命令。

### 1.1 SRE 核心命令（`tmm:` 命名空间）

| 命令路径 | 参数 | 权限 | 用途 |
|---|---|---|---|
| `tmm:start` | `<gameMode>` (ResourceLocation) `[startTimeInMinutes]` (int) | 2 | 启动指定游戏模式 |
| `tmm:stop` | `force` | 2 | 停止游戏（可强制） |
| `tmm:config` | `config <configName> <entry> get/set <value>`、`reload`、`auto_present <flag>`、`set_round <round>`、`reset`、`autoTrainReset <enabled>` | 3 | 运行时管理 SREConfig / HarpyModLoaderConfig / NoellesRolesConfig / StupidExpressConfig |
| `tmm:afk` | `reset`、`status`、`setTime <seconds>` `[targets]` | 2 | AFK 挂机检测管理 |
| `tmm:money` | `get [targets]`、`set <amount> [targets]`、`add <amount> [targets]` | 2 | 金币管理 |
| `tmm:mood` | `get [target]`、`set <mood> [targets]`（float 0.0~1.0） | 2 | 心情 (SAN) 值管理 |
| `tmm:autoStart` | `<seconds>` (int 0~60，0=禁用) | 2 | 倒计时自动开始游戏 |
| `tmm:votemap` | 无参/`<time>`(tick 200~6000)、`status`、`pause`、`resume`、`stop`、`setmode <mode>` | 2 | 地图投票系统 |
| `tmm:switchmap` | `reset_and_scan_all`、`scan_all`、`load <mapName>`、`list`、`random` | 2 | 服务器地图切换 |
| `tmm:fourthroom` | `status`、`generate_test_scene [origin]`(需2)、`reveal`、`play <cardId> [target]`、`endturn`、`buy <itemId>`、`use_item <itemId> <target>`、`task_complete`、`search_notes` | 基础无权限/部分2 | 第四房间模式完整管理 |
| `tmm:createpoint` | `<pos>` (BlockPos) `<path>` (greedy string，格式 `path/name`) | 2 | 创建路径点 |
| `tmm:togglewaypoints` | 无参 / `<target>` / `<target> <visible>` / `<target> <visible> <path> [name]` / `<visible>` | 2 | 管理员路径点可视化 |
| `tmm:showStats` | 无参 / `<player>` (GameProfile) | 无/2 | 查看个人游戏统计 |
| `tmm:showSelectedMapUI` | 无参 | 无 | 展示当前选中地图投票 UI |
| `tmm:netstats` | 无参、`start`、`global`、`player [target]`、`byplayer`、`rankings [limit]`(1~50)、`server_rankings [limit]`、`client_rankings [limit]`、`export [limit]`(1~200) | 2 | 网络性能监控分析 |
| `tmm:giveRoomKey` | `<roomName>` (string) | 2 | 给执行者房间钥匙物品 |
| `tmm:participate` | 无参(切换)、`join`、`leave`、`status` | 无 | 管理是否参与下一局 |
| `tmm:entityData` | `set <targets> (EntitySelector) <data>` (string) | 2 | 为实体附加自定义持久化字符串数据 |
| `tmm:reloadMapConfig` | 无参 | 2 | 重载地图配置 |
| `tmm:reloadReadyArea` | 无参 | 2 | 重载玩家准备区域配置 |
| `tmm:nr fielditem` | `<pos> <always> <effect_type>` | 2 | 管理轮椅等场地物品生成 |
| `tmm:skinsync` | `config stop` / `config <host> <port> <database>`、`sync`、`pull`、`status`、`enable`/`disable` | 2 | 物品皮肤远程同步管理 |
| `tmm:skins` | `[player]` (GameProfile) | 2 | 管理/查看物品皮肤 |
| `tmm:entity_interact_cmd` | `set <targets> <data>` | 2 | 设置右键实体交互执行的命令（COMMANDS.md 中出现，与 `tmm:entityData` 对应） |

### 1.2 SRE 专属命令（`sre:` 命名空间）

| 命令路径 | 参数 | 权限 | 用途 |
|---|---|---|---|
| `sre:narrator` | `<player> (EntitySelector) <message> (Component) [should_interrupt]` (bool) | 2 | 向指定玩家发送旁白 TTS 语音播报 |
| `sre:custom_replay` | `record <message>` / `record_hidden <message>` | 2 | 在游戏回放中记录自定义事件标记 |
| `sre:show_replay` | 无参 | 2 | 展示生成的游戏回放 |
| `sre:replay_screen` | `create <id>(word) <pos>(BlockPos) <width>(1~64) <height>(1~32) <direction>(north/south/east/west)`、`remove <id>`、`list`、`set_default <id>`、`show <id>` | 2 | 管理游戏回放大屏幕显示 |
| `sre:kick` | `<targets> (EntitySelector) [reason]` (string) | 2 | 踢出非 OP 玩家 |
| `sre:shield` | `add <amount> [targets]`、`set <amount> [targets]` | 2 | 管理护盾值 |
| `sre:poison` | `normal/fake` × `set <tick>`(1秒=20tick)/`get [targets]`/`clear [targets]`/`trigger [targets]` | 2 | 给予/移除/触发真毒或假毒（假毒 trigger 也致死） |
| `sre:stamina` | `add <amount> [targets]`、`set <amount> [targets]` | 2 | 管理体力冲刺值 |
| `sre:inventory` / `sre:invsee` | `<target>` (Player) | 2 | GUI 查看玩家物品栏 |
| `sre:monitor` | `search <block_pos>` + (`in_reset_template` 或 `<range>` 0~200) | 2 | 搜索配置安全监控摄像头位置 |
| `sre:vote` | `title <text>`、`add player/text/item ...`、`list`、`start <duration> [allowReVote] [showResults] [syncInterval] [targets] [multiSelect] [function]`、`remove <index>`、`stop`、`pause`、`resume`、`clear`、`status`、`result` | 2 | 完整游戏内投票系统 |
| `sre:reloadRoleConfig` | 无参 | 3 | 重载并同步自定义职业配置 |
| `sre:helium` | `<target> [seconds]` | 2 | 氦气变声效果 |
| `sre:infected` | `<player> <tick>` (int) | 3 | 设置感染状态时长 |
| `sre:eggclear` | `<range>` (float 1.0~500.0) | 3 | 清除范围内布谷鸟蛋实体 |
| `sre:fake_steve` | `event` / `spawn <玩家>` / `replace <玩家>` | 2 | 管理本回合 Fake Steve 事件（预兆/取代） |
| `sre:area_manager` | 见下方 §1.6 | 2/3 | 区域管理器 |
| `sre:camera` | `clear <targets>`、`intro <targets> [durationTicks](1~12000,默认80) [distance](0~256,默认12) [height](-128~256,默认6)`、`path <targets> <json>` | 2 | 电影化运镜（详见 advanced-camera.md） |
| `sre:rewind` | 见 §二 | ≥2 | 时间回溯测试命令 |

### 1.3 HarpyModLoader 命令（无前缀）

| 命令 | 参数 | 权限 | 用途 |
|---|---|---|---|
| `changeRole` | `<player> reset` / `<player> <role>` / `<player> <role> <record_replay>` / `<player> <role> <record_replay> <add_stats>` | 3 | 改变玩家职业，支持回放/统计控制 |
| `changeModifier` | `<player> <modifier> [add/remove/toggle]` | 3 | 管理玩家修饰符 |
| `forceRole` | `<player> [role]` | 3 | 强制分配职业 |
| `forceModifier` | `<player> <modifier>` | 3 | 强制分配修饰符 |
| `setRoleCount` | `killer <count>` / `detective <count>` / `neutral <count>` / `reset` | 3 | 覆盖自动计算的职业数量 |
| `setRoleWeight` | `<role> <weight>` (float ≥0) | 3 | 设置角色类型权重 |
| `setPlayerWeight` | `myRoleWeight` / `playerRoleWeight <player> get [role]` / `playerRoleWeight <player> set <role> <weight>` | 3 | 指定玩家角色类型权重 |
| `toggleCustomRoleWeights` | `<enabled>` (bool) | 3 | 启用/禁用自定义角色权重 |
| `setOccupationRole` | `<mainRole> <companionRole>` | 3 | 设置两职业绑定生成关系 |
| `setEnabledRole` | `enableAll` / `disableAll` / `<role> <enabled>` | 3 | 控制职业本局可用性 |
| `setEnabledModifier` | `enableAll` / `disableAll` / `<modifier> <enabled>` | 3 | 控制修饰符本局可用性 |
| `setCompanionRole` | `<primaryRole> <companionRole>` | 3 | 设置两职业绑定生成关系 |
| `listRoles` | 无参 / `[page]` | 无 | 分页列出所有职业 |
| `roleDetails` | `role <role>` / `modifier <modifier>` | 无 | 查看职业/修饰符详情 |
| `manageRolesUI` | 无参 | 3 | 打开职业管理 GUI |

### 1.4 Noelle's Roles 命令（`noellesroles` 前缀 + 通用）

| 命令 | 参数 | 权限 | 用途 |
|---|---|---|---|
| `broadcast` | `<targets> (EntitySelector) <message>` (greedy string) | 2 | 向玩家广播带格式消息 |
| `noellesroles config` | `reload`、`reset`、`accidentalKillPunishment <bool>`、`skillEchoEvent <bool>`、`skillEchoRandom <int>` 等静态项 | 3 | Noelle's Roles 配置 |
| `noellesroles preset` | `apply <name>`、`list`、`create <name> [params]`、`delete <name>`、`save <name>` | 3 | 职业配置预设 |
| `noellesroles setmax` | `<role> <count>` | 3 | 设置职业每局最大出现数 |
| `room` | `[player]` | 2 | 列车房间分配管理 |
| `stuck` | 无参 | 无 | 卡方块时传送到安全位置 |
| `vt_mode` | `[player] [status]` | 无 | 切换 VTuber 主播模式 |
| `nr_free_cam` | 无参 | 2 | 退出死亡惩罚，恢复旁观者 |
| `DisplayItem` | 无参 | 无 | 聊天栏展示手持物品信息 |
| `cooldown` | `<player> <item> <time>` (int) | 2 | 设置物品冷却 |
| `item extra` | `extra add/set/get/remove <player> <slot> <item> [count]` | 2 | 管理额外物品栏 |
| `goods:add` / `goods:remove` / `goods:list` | `<pos>(Vec3) <slot>(int) <item> [price]` 等 | 3 | 游戏内商品（售货机）管理 |
| `goods:export` / `goods:import` / `goods:unbind` | `<pos> <name>`（export/import）；`<pos>`（unbind） | 2 | 商品绑定文件导出/导入/解绑（`goods_bindings/<name>.snbt`，绑定后以文件为准、双向同步） |
| `goods:cost` / `goods:lottery add` | — | 2 | 抽奖机费用/商品（COMMANDS.md 提及） |
| `repairshop` | 无参 | 2 | 打开修机商店管理界面 |
| `repair start` | `start [minutes]` (int) | 2 | 启动修机模式 |
| `repairrole` | `force <players> <roleId>` / `clear <players>` | 3 | 修机职业分配管理 |
| `repairmap` | `lock add/remove/list`、`escape add/remove/list` | 2 | 修机地图数据（维修锁/逃脱点） |
| `repairpreset` | `export <mapId> <entryId>` | 2 | 导出修机地图预设 |

### 1.5 其他通用命令（无命名空间）

| 命令 | 参数 | 权限 | 用途 |
|---|---|---|---|
| `forceTeam` | `<players> (EntitySelector)` + (`innocent`/`neutral`/`neutral_for_killer`/`killer`/`vigilante`/`reset`) | 3 | 强制设置玩家阵营权重 |
| `listGameRoles` | 无参 | 2 | 列出当前游戏所有玩家角色与修饰符 |
| `stop_when_over` | `<enabled>` (bool) | 4 | 游戏结束后自动关服 |

### 1.6 `sre:area_manager` 区域管理器子命令

**set 子命令**（`<pos>`=Vec3，`<min>/<max>`=BlockPos）：`spawnPos <pos> <yaw> <pitch>`、`spectatorSpawnPos <pos> <yaw> <pitch>`、`readyArea min <min> [max <max>]`、`playArea min <min> [max <max>]`、`sceneArea min <min> [max <max>]`、`resetTemplateArea min <min> [max <max>]`、`resetPasteArea min <min> [max <max>]`、`playAreaOffset <offset>`、`roomCount <count>`、`roomPositions add/remove <roomId> <pos>`、`canJump <bool>`、`canSwim <bool>`、`noReset <bool>`、`haveOutsideSound <bool>`、`sceneOffsetEnabled <bool>`、`sceneOffsetX/Y/Z <double>`、`snowEnabled/sandEnabled/fogEnabled <bool>`、`fogEnd <float 1~10000>`、`fogShape <SPHERE/CYLINDER>`、`mustCopy <bool>`、`mapName <name>`、`disabledTasks add/remove <taskId>`、`disabledRoles add/remove <roleId>`、`weather <clear/rain/thunder>`、`gravity <double>`、`effect <string>`、`time <long>`、`daylightCycle/weatherCycle <bool>`。

**其他**：`get`（对应所有 set 字段的 get 版本）、`create_new`(需3)、`save <mapName> [force]`、`remove <mapName>`(需3)、`info`（显示完整区域配置）。

### 1.7 名签系统（`nametag:`）与模组白名单（`mw:`）

- `nametag:add` / `nametag:remove` / `nametag:set`：`<nameTag> [target]`（set=替换全部）；`nametag:get` / `nametag:list` / `nametag:clear`：`[target]`；`nametag:sync <target>`。均权限 2。
- `mw:reload`（权限 4）、`mw:maxplayers get/set <count>`（权限 4）。

### 1.8 `tmm:game` 聚合命令（多个命令文件分别注册子命令组）

| 子命令 | 结构 | 用途 |
|---|---|---|
| `tmm:game time` | `time`/`time get`、`time set <minutes 0~240> <seconds 0~59>` | 游戏倒计时 |
| `tmm:game murder_time` | `status`、`enabled <bool>`、`hud <bool>`、`defaults`、`reset_triggered`、`events list/clear/remove <id>/trigger <id>/add <id> <elapsed_seconds> <action> <amount> <duration_seconds>` | Murder 随机时间事件系统 |
| `tmm:game visual` | `snow/sand/fog/hud <bool>`、`trainSpeed <int≥0>`、`time <DAY/NOON/NIGHT/MIDNIGHT/SUNDOWN>`、`reset` | 全局视觉/列车环境 |
| `tmm:game penalty` | `penalty stop`、`start <time≥-1> <after_detection> normal` / `entity <entity>` / `pos <pos>` | 死亡惩罚系统 |
| `tmm:game bounds` | `bounds <enabled>` | 边界限制开关 |
| `tmm:game role` | `silent_change <role> [no_sync]`、`send_welcome [killer_count] [role]`、`sync_roles`、`assign_event`、`remove_event`、`role_change_mode <player> <role> [record_replay] [add_stats]`(需3) | 游戏内职业管理 |
| `tmm:game tests` | `prayer`、`gambler_draw`、`gambler_miracle [player]`、`math <forced>` | 测试职业机制 |
| `tmm:game tasks` | `clear task_queue/task_list`、`cancel task_queue/task_list <tid>/all` | 任务队列管理 |
| `tmm:game win` | `win <id>`、`win CUSTOM <color> <id>`、`win CUSTOM_COMPONENT <color> <title> <subtitle>` | 手动触发胜利 |
| `tmm:game reset` | `blocks copy`、`blocks simple`、`entity clear` | 重置地图方块/实体 |
| `tmm:game scan` | `scan`、`scan reset_points`、`scan task_points` | 扫描更新地图数据 |
| `tmm:game blackout` | `blackout` / `blackout stop` | 全图关灯 |
| `tmm:game monitor_broken` | `monitor_broken` / `stop` | 监控摄像头损坏 |
| `tmm:game psycho` | `psycho` / `stop` | 心理效果 |
| `tmm:game body` | `body kill`、`body as_run <command>` | 尸体操作 |
| `tmm:game revive` | `revive <player> to_body [remove_body]`、`revive <player> <pos>` | 复活玩家 |
| `tmm:game kill` | `kill <victim> <death_reason> [killer] [spawn_body] [force]` | 击杀指定玩家 |
| `tmm:game timestop` | `timestop <duration> <message>` / `stop` | 全局时停 |

**murder_time 的 action 语义**：`blackout`(全图关灯，最后参数=秒数)、`damage_door_locks`(随机损坏门锁，amount=目标门数)、`drop_gold`(存活玩家附近生成黄金，amount=每堆金币数，最后参数=堆数)、`announce`(无效果标记)。默认事件池：`opening_blackout`(75~240s,45%,关灯35s)、`damaged_locks`(180~420s,35%,8门)、`scattered_gold`(240~540s,45%,8堆×15)、`second_blackout`(420~720s,30%,关灯45s)、`late_gold`(540~900s,35%,10堆×20)。事件 HUD 复用 `StatusBarHUD`，默认提前 30s 提示，只对能看时间的玩家可见。

---

## 二、时间回溯 API（docs/time_rewind_api.md）

### 2.1 关键类与包

- **包**：`org.agmas.noellesroles.api.time`；区域回溯涉及 `io.wifi.starrailexpress.cca.AreasWorldComponent`。
- **`TimeRewind`**：唯一公开入口（门面）。核心方法：
  - `capture(ServerPlayer)` / `capture(ServerPlayer, TimeRewindOptions)` — 捕获节点（须服务端线程）。
  - `restore(ServerPlayer, TimeRewindSnapshot)` — 立即恢复（无动画，同步）。
  - `smoothRewind(ServerPlayer, TimeRewindSnapshot)` → 返回 `SmoothRewindBuilder`（推荐）。
  - `smoothRestore(ServerPlayer, snapshot, int, Consumer<TimeRewindResult>)` 及无回调重载 — 平滑回溯静态调用。
  - `cancelSmoothRestore(ServerPlayer)` — 取消该玩家回溯（含整队列）。
  - `cancelAllRewinds(MinecraftServer)` — 取消服务端全部回溯（线程安全）。
  - `isSmoothRewinding(ServerPlayer)` / `activeSmoothRewinds()` — 查询。
  - `playVisual(ServerPlayer, int)` — 只播特效预览。
  - `captureArea(ServerLevel, AABB)` / `restoreArea(ServerLevel, TimeRewindAreaSnapshot)` — 区域回溯（立即生效）。
  - `registerComponentAdapter(...)` — 为 CCA 组件注册自定义快照格式（注册表初始化时调用）。
- **`TimeRewindSnapshot`**：不可变玩家节点，方法 `playerId()`、`dimension()`、`position()`、`yRot()`/`xRot()`、`componentCount()`、`warnings()`。
- **`TimeRewindResult`**：`restoredComponents()`、`failures()`、`isSuccess()`；`failures()` 含 `scope()` 与 `message()`。
- **`TimeRewindOptions`**：`DEFAULT` 或 `builder().excludeComponent(id).includeComponent(id).build()`。
- **`SmoothRewindBuilder`**：`duration(int)`（clamp 到 [1,600]，默认50）、`onComplete(Consumer<TimeRewindResult>)`（恰好一次）、`start()`（snapshot 不属于该玩家时返回 false）。
- **`TimeRewindAreaSnapshot` / `TimeRewindAreaResult`**：区域节点与结果。

### 2.2 事件与生命周期

- `TimeRewindPlayback` 初始化时注册 **`OnGameStarted`** 与 **`OnGameEnd`** 两个事件：游戏正式开始/结束时立即取消所有进行中/排队的回溯，防止玩家以旁观/带效果状态进入下一局。
- 注册发生在 `TimeRewind.initialize()`，由 `Noellesroles.onInitialize()` 调用（服务端启动即注册）。手动触发：`TimeRewind.cancelAllRewinds(server)`。

### 2.3 如何注册/使用时间点（Quick Start）

```java
TimeRewindSnapshot snapshot = TimeRewind.capture(player); // 必须服务端线程
// 立即回溯（无动画、不排队、不切旁观）
TimeRewindResult r = TimeRewind.restore(player, snapshot);
// 平滑回溯（动画传送 + 恢复，同一玩家自动排队）
TimeRewind.smoothRewind(player, snapshot)
        .duration(80)
        .onComplete(result -> { /* isSuccess() / failures() */ })
        .start();
```

- 默认捕获策略跳过 `player_skins`、`player_progression`、`nametag_inventory` 三个组件（`TimeRewindOptions.DEFAULT`）；可用自定义 `TimeRewindOptions` 覆盖排除/包含。
- 平滑回溯最终状态与直接回溯完全一致（到达锚点后执行同一个 `TimeRewind.restore`）。

### 2.4 如何做"可倒流的实体/数据"

- **玩家数据**：通过 CCA 组件 + `TimeRewind.registerComponentAdapter(...)`（注册表初始化时调用）为某个 CCA 组件注册自定义快照格式，即可纳入 capture/restore 范围。
- **场景数据**：掉落物、SmallDoor、C4 状态等通过**区域回溯**实现（`captureArea` / `restoreArea`），AABB 用 `AreasWorldComponent.KEY.get(level).getPlayArea()`，要求目标维度与节点一致。
- ⚠️ **注意**（来自 CLAUDE.md）：SRE 内部开发角色数据时**优先使用 SRERole 的 `.setRoleData(RoleData实例类::new)` + `RoleData.getNullable/getOptional(类.class, 玩家)`，而非 CCA**。

### 2.5 排队 / 旁观保护 / 线程

- **排队**：同一玩家多回溯严格按顺序执行；队列中的回溯在真正激活时才记录起点；`isSmoothRewinding` 含排队期都返回 true；回溯期间死亡惩罚系统视其为"正在回溯"。
- **旁观保护**：回溯开始切 `GameType.SPECTATOR`，并施加隐身/无敌/禁移动禁转身/皮肤遮蔽/`TIME_REWIND_MARK` 效果（每 tick 重新施加）。正常结束写回 snapshot 记录的游戏模式（NBT `playerGameType`）；恢复失败/取消/断线都尽力恢复回溯前模式，效果清理精确（只移除会话开始时玩家本没有的效果）。
- **线程**：`capture`/`restore`/`smoothRewind`/`smoothRestore`/`cancelSmoothRestore` 必须在服务端线程；`smoothRestore`/`cancelSmoothRestore` 线程不对抛 `IllegalStateException`。播放由 `ServerTickEvents.END_SERVER_TICK` 驱动。只读查询任意线程安全；`cancelAllRewinds` 内部 `server.execute` 调度。回调在服务端线程执行，勿阻塞。

### 2.6 测试命令 `sre:rewind`

```
/sre:rewind capture [id] [targets]        捕获节点（默认 id=noellesroles:default）
/sre:rewind restore [id] [targets] [ticks] 不带 ticks=直接回溯；带 ticks=平滑回溯
/sre:rewind cancel [targets]
/sre:rewind visual [targets] [ticks]
/sre:rewind area_capture [id] / area_restore [id]
/sre:rewind roledata [id] [targets]       检查节点是否含 RoleData 适配
/sre:rewind status / clear_all / clear_player [targets] [id] / clear_area [id]
```

### 2.7 注意事项

- `duration` clamp [1,600] tick（最多30s）；snapshot 必须属于目标玩家；回溯期间禁止手动移动（mixin 取消移动包，服务端锁定位置归零速度）；维度不一致时跳过平滑滑动但仍执行跨维度恢复；断线时当前+排队请求收到失败结果并尽力恢复模式。

---

## 三、UI 风格约定（docs/ui_style.md）

### 3.1 总体定位

**复古列车/老式车票质感**：深棕黑打底 + 米色文字 + 金色点缀。面板 = "深棕色半透明渐变背景 + 棕褐色描边 + 顶部浅色装饰线"；暖色米白文字，重点金色/阵营色；响应式布局（按屏幕比例计算并 clamp），滚动区 scissor 裁剪，hover 平滑过渡。

样板四屏：`StarRailExpressTitleScreen`（Title 主标题）、`RoleIntroduceScreen`（游戏介绍）、`MapIntroduceScreen`（地图介绍）、`RoleRotationScreen`（轮选模式）。

### 3.2 核心配色（ARGB 常量表）

**基础色板**：
- 面板背景上 `0xD81A1008`、下 `0xD820140A` / `0xD80B1722`（上下渐变）
- 全屏背景上/下 `0xF018120A` / `0xF0061018`
- 面板边框 `0xFF8B6914`（BORDER，棕褐）
- 顶部装饰线 `0x22FFE8C0` ~ `0x33FFE8C0`（半透明浅米色）
- 亮金 `0xFFD4AF37`（GOLD 强调）、棕金 `0xFFC9A84C`（选中混色基准）
- 主文字 `0xFFFFF4DC`（TEXT）、标题 `0xFFF5E8C8`、次要 `0xFF9E8B6E`（MUTED 土褐）、暗米正文 `0xFFC8B898`
- 功能蓝 `0xFF5EB7D8`、绿 `0xFF72C17B`、红 `0xFFE06B65`

**阵营/分类色**：杀手 `0xFFCC2233`、平民 `0xFF44BB66`、守护者 `0xFF22BBCC`、中立 `0xFFCCAA22`、中立-杀手 `0xFFAA44CC`、修饰符 `0xFF8877BB`、赞助商/物品粉 `0xFFFF66AA`。

**交互状态色**：hover 背景 `0x22FFFFFF` 或 `blendColors(底色,主题色,0.25F)`；选中行 `blendColors(0xFF1A1008,0xFFC9A84C,0.32F)`→`blendColors(0xFF120A04,0xFFC9A84C,0.18F)` 渐变；hover 卡片边框 GOLD `0xFFD4AF37`（非活跃 `0xFF5A4530`）；行分隔线 `0x20FFFFFF`；禁用=灰色文字+不响应 hover。

### 3.3 面板绘制范式（严格顺序）

```java
render() { super.render(...); /* 最先 */ /* 再画文本/自定义组件 */ }
renderBackground() { super.renderBackground(...); /* 如需原版背景，最前 */ drawPanel(...); /* drawPanel 放这里 */ }
// drawPanel 三步：
g.fillGradient(x, y, x+w, y+h, 0xD81A1008, 0xD820140A); // 1.渐变
g.renderOutline(x, y, w, h, 0xFF8B6914);                // 2.描边
g.fill(x+1, y+1, x+w-1, y+2, 0x33FFE8C0);              // 3.顶部装饰线
```

双向渐变用 `RoleIntroduceScreen.fillGradient2D`（四角双线性）。

### 3.4 布局约定（响应式）

- 面板宽 `min(700, width*0.9F)`；高 `clamp(height*0.78F, 230, 360)`。
- 左列表约30% / 右详情其余，GAP≈8px；内边距 PAD 6~12px。
- 列表卡片行高 42px（含4px间距）、图标 26px；紧凑行高 28px。
- 顶部栏/标签页高 18~24px；底部预留 24~34px。
- 滚动条宽 3~7px，thumb 最小高 18~20px，GOLD 或半透明米色；滚动区必须 `enableScissor/disableScissor`。

### 3.5 文字排版

- 字体 `Minecraft.getInstance().font`；游戏内面板文字通常**不带阴影**。
- 层级：大标题=金/米色+**粗体**+`pose().scale()`放大；小节标题=`ChatFormatting.GOLD`+粗体；正文=TEXT/`0xFFC8B898` 行高11~16px；次要=GRAY/MUTED；价格数值=GOLD。
- 分割线 `─`+`DARK_GRAY`；长文本 `font.split(text, maxWidth)`；居中 `drawCenteredString`；Markdown 简易解析参考 `StarRailExpressTitleScreen.parseChangelogLines`。

### 3.6 动画与过渡

- 入场 `easeOutCubic(t)`，每项延迟 0.08s，水平滑入 22px；hover 插值 `hoverAnim += (target-hoverAnim)*0.22F`；面板展开插值因子 0.18；呼吸/脉冲正弦波周期 ~360ms、alpha 0.65~1.0。
- 倒计时紧张感：≤10s 红闪（`tick%20<10`）、≤30s 橙黄 `0xFFFFAA33`、其余 BLUE。
- 工具函数（可直接复制）：`easeOutCubic(float)`、`blendColors(int c1,int c2,float t)`（ARGB 线性插值，见原文档代码）。

### 3.7 交互与音效

- 可点击元素必须有 hover 反馈；点击/切标签播 `SimpleSoundInstance`；ESC 返回（游戏内用 `WithParentScreenPauseScreen`）；滚轮滚动 + `isInRect(...)` 命中检测；搜索框尺寸 `leftW-PAD*2 × 18`、占位符 MUTED。

### 3.8 纹理规范（涉及资源的约定）

- Title 背景：CubeMap 全景 `textures/gui/title/background/panorama_[0-5].png`，或 `video/frame_*.png` 帧动画（20 FPS，`FrameAnimationRenderer`，帧间 alpha 混合）。
- 全屏渐变遮罩 `0x33000000 → 0x88000010`；黑屏淡出 `fadeOut 0.025/tick`。
- 无独立"组件样式类名"体系——样式以**常量色板 + 绘制函数 + 屏幕类样板**（`RoleIntroduceScreen`/`MapIntroduceScreen.drawPanelBg`/`RoleRotationScreen.drawPanel`）为规范。

### 3.9 新界面 Checklist

1. 用 §3.2 色板，不引入新主色；阵营用分类色。2. 三步面板绘制。3. 响应式+clamp+scissor。4. hover/选中/禁用三态齐全、插值过渡。5. 文字层级/粗体/颜色遵循 §3.5，游戏内优先翻译键。6. 动画克制、时长≤0.4s。7. ESC 可退出、点击有音效。

---

## 四、地图配置文件格式（docs/map_config_example.md）

> 格式为 **JSON（JSON5 注释仅供提示，实际须删除注释）**。分两层：注册表 + 实例配置。

### 4.1 第 1 层：地图注册表

- **路径**：`<world>/train_vote_maps.json`；**加载类**：`ServerMapConfig.java`。
- 条目字段：`id`（必填，对应 `train_maps/` 下 JSON 文件名；特殊 id=`random` 为随机地图）、`displayName`（必填，翻译键或直）、`description`、`mincount`/`maxcount`（-1=无限制）、`canSelect`（默认 true）、`color`（AARRGGBB）、`gameModes`（空=所有模式）、`repair`（可选修复模式配置）。
- `repair` 子字段：`cloneEntries`（`{source,target,size}` 方块克隆）、`repairStations`（坐标列表）、`lockedDoors`（`{pos,lockId,requiredItem,consume}`）、`lootPoints`（`{pos,category,guaranteed,chance,pool}`）、`escapeRoutes`（`{id,displayKey,pos,capacity,requiredItems}`）、`trialStands`、`hunterSpawns`、`survivorSpawns`。

### 4.2 第 2 层：地图实例配置

- **路径**：`<world>/train_maps/<mapName>.json`；**加载类**：`MapManager.java (loadMap)`；**设置模型**：`AreasSettings.java`。

**必填字段**：
- `spawnPos` / `spectatorSpawnPos`：`{x,y,z,yaw,pitch}`（PosWithOrientation，含朝向度）。
- `readyArea`：准备区域 AABB `{minX,minY,minZ,maxX,maxY,maxZ}`。
- `playAreaOffset`：`{x,y,z}`（将模板区域偏移到游戏区域）。
- `playArea`：玩家可活动范围 AABB。
- `resetTemplateArea`：重置模板源区域 AABB（从中复制方块）。
- `resetPasteArea`：重置粘贴目标区域 AABB。

**可选根级字段**：`roomCount`(int)、`roomPositions`（key "1"/"2"... → Vec3）、`noReset`、`mustCopy`、`effect`（`"namespace:id,level"` 数组）、`minigameQuestEnabled`、`initialItems`（`"itemId;count"`）、`gameModes`（空=所有）、`disabledTasks`/`disabledRoles`/`disabledModifiers`（ID 列表）、`enableSceneTask`。

**场景系统（二选一）**：`scene`（场景库 id）**或** `sceneArea`（内置 AABB）；配套 `sceneScroll`（X/Y/Z/NONE）、`sceneDisplayOffset`、`sceneAsset`（`{schema,sha256,url,trusted}` 远程下载）。

**settings（AreasSettings，推荐嵌套）**：
- 动作类：`canJump`(默认false)、`canInLava`(默认true)、`canSwim`、`canSimpleSwim`、`canUnderWater`、`allowInDeepWater`、`enableOxygenDrowning`(默认false)、`gravityModifier`（最终重力=0.08+modifier）、`fallToDeathHeight`(0=禁用)、`mapStatusBar`(NONE/WARMTH/THIRST/HUNGER)。
- 视觉/环境：`snowEnabled`、`sandEnabled`、`fogEnabled`(默认true)、`fogEnd`(默认200.0)、`fogShape`(SPHERE/CYLINDER)、`weather`(clear/rain/thunder)、`time`(tick)、`daylightCycle`(默认false)、`weatherCycle`(默认false)。
- 音效：`haveOutsideSound`(默认false)、`sceneOutsideSound`(train/wind/sand_storm/snow_storm/circus)。
- 会议：`meetingEnabled`(默认false)、`meetingX/Y/Z`、`meetingChairScanRadius`(默认12)、`meetingDiscussSeconds`(默认60)、`meetingCooldownSeconds`(默认90)。
- 摇铃会议：`bellMeetingEnabled`(默认false)、`bellMeetingStartCooldown`(默认120)、`bellMeetingCooldown`(默认120)。

### 4.3 附录要点

- **旧版兼容**：Settings 字段可直接置于根级自动映射；旧版 `gravity` 等价 `gravityModifier = gravity - 0.08`。
- **数据类型**：Vec3=`{x,y,z}`；PosWithOrientation=`{x,y,z,yaw,pitch}`；AABB=`{minX,minY,minZ,maxX,maxY,maxZ}`。
- **游戏内时间 tick 参考**：0/24000=日出、1000=白天、6000=正午、12000=日落、13000=夜晚开始、18000=午夜、23000=黎明前夕。

---

## 五、要点与注意事项（NOTES.md + RHTTHM_CREATOR_GUIDE.md + CLAUDE.md）

### 5.1 NOTES.md

- **欢迎词**：中英双语列车欢迎文案（"女士们、先生们…感谢您选择哈比航班"），含"按旅程信件入住套房、留意可疑人物、联系警长"等叙事元素。
- **故事生成提示词**：需输出 JSON `{"content":"内容"}` 写背景故事；**不带人名、不带游戏名称**；模板为"哈比列车游戏。{介绍}"。

### 5.2 RHTTHM_CREATOR_GUIDE.md（Rhythm 列车音游曲谱）

- **文件结构**（放 `assets/<modid>/` 下）：
  ```
  <modid>/rhythm/<曲谱名>.json
  <modid>/sounds/rhythm/music/<曲谱名>.ogg
  <modid>/sounds/sounds.json
  ```
- **sounds.json**：键 `rhythm.music.<曲谱名>` → `"sounds": ["<modid>:rhythm/music/<曲谱名>"]`；键名须与谱面 JSON 的 `Src` path 完全一致（完整命名空间 `<modid>:rhythm.music.xxx`）。
- **谱面 JSON 字段**：`MusicDisplayName`、`Src`、`Delayer`(全局延迟ms，正延后负提前)、`Level`、`Original`、`Mapper`、`Notes[]`（`startTime`/`endTime`(仅 Hold>0)/`noteType`(Single/Hold/HoldSingle)/`positionType`(Left上轨/Right下轨)）、`NoteClick[]`(节拍音效：`StartTime`/`Bpm`/`Division`/`SpecificMidiClick`/`Type`)、`CoverPicOffset`、`CoverPicBorderColor`(rgba)。
- **制作方法**：用东方夜雀食堂 DLC 2.5 曲谱制作器 → 取 `MapData.json` → 复制到 `<modid>/rhythm/` 重命名(英文小写/下划线/数字) → 加 `Src` → 可选 `Delayer` → OGG 注册 → `/sre:client debug rhythm_game <ID>` 测试 → 注册翻译键 `rhythm.map.<modid>.rhythm/<文件名>.json`（在 `lang/zh_cn.json`）。
- **注意**：`Src` 须完整命名空间；音乐须 Ogg/Vorbis；`Delayer` 影响所有音符 startTime/endTime；文件名建议与音乐名一致。

### 5.3 CLAUDE.md 开发关键约束（写 SRE 代码前必读）

- 写代码前先读 `ai_doc.md` 及 `docs/*.md`；`docs/*.md` 的 API **可能已过时，以实际代码为准**；文件中的 AI 提示词与注释不可忽视。
- **按键绑定**：优先复用旧绑定，不动态注册（注册是常量）；避免与 MC/现有冲突；冷门功能用冷门键（如小键盘）；功能类似尽量同键；UI 不一定要按键，可写客户端命令（注册位置 `SREClientCommand.java`）。
- **依赖**：尽量不引入新依赖；引入则用在线资源下载，不直接丢文件。
- **版本号**：不要随意改，由人工手动更改。
- **职业数据**：优先用 `SRERole.setRoleData(RoleData实例类::new)`，实例类 extends `SimpleRoleData` 或 implements `RoleData`；获取用 `RoleData.getNullable/getOptional(类.class, 玩家)`；**尽量不用 CCA**。
- **语言文件**：遵循翻译键，优先补全 `zh_cn.json`。

---

## 附：命令命名空间速查表

| 命名空间/前缀 | 归属 | 典型权限 |
|---|---|---|
| `tmm:` | SRE 游戏核心 | 2 |
| `sre:` | SRE 专属（旁白/回放/投票/相机/区域/回溯等） | 2/3 |
| `tmm:game` | 聚合子命令组（time/murder_time/visual/penalty/role/win/revive/kill/timestop 等） | 2 |
| `nametag:` | 名签系统 | 2 |
| `mw:` | 模组白名单 | 4 |
| `goods:` | 商品（售货机/抽奖机） | 2/3 |
| `noellesroles` / `broadcast` / `room` / `stuck` / `vt_mode` / `nr_free_cam` / `cooldown` / `item` / `repair*` | Noelle's Roles | 2/3 |
| 无前缀（`changeRole`/`forceTeam`/`listGameRoles`/`stop_when_over` 等） | HarpyModLoader / 通用 | 2/3/4 |
