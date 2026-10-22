# 凑so（bad soyokokoda）

> 来源：职业设计表第 39 行（2026-08-22 那份导出，`scratchpad/new.json`）。投稿人 **soyokokoda**。
> 同一份文案已收录在我方投票系统里：`poll/PollRoles.java`（`bad_soyokokoda`，杀手，`#696969`）。
> 状态：**已实现**（1.10.0.0 首版）。
> 代码：`role.BadSoyokokodaRole` / `role.BadSoyokokodaLogic`（开火·装填·高亮·杀后冷却）/
> `role.BadSoyokokodaSkill`、`role.BadSoyokokodaExplosion`（第 271 项：爆破弹的爆炸，照抄宿主手榴弹）、
> `item.SniperAmmo` + `item.SniperAmmoItem`、
> `mixin.BadSoyokokodaSniperMixin`、客户端 `client.BadSoyokokodaTargeting` +
> `client.mixin.FakerDummyGunTargetMixin`（穿墙射线挂在这条链上）+ `client.mixin.BadSoyokokodaReloadMixin`。
> 宿主参考版本：**SRE 4.3.6 / `967214b9`（2026-08-27）**，jar 已同步（`libs/star_rail_express-4.3.6.jar`）。
> 首版是照 4.3.5 写的，同步到 4.3.6 时改了两处，见第七节。

---

## 一、投稿原文整理

| 项 | 值 |
|---|---|
| 名称 / ID / 颜色 | 凑so / `bad soyokokoda` / `#696969`（dim gray） |
| 阵营 | 杀手阵营 |
| 目标 | 静待时机，一击毙命。 |
| 心情 / 体力 | 假心情 / 10 秒 |
| 初始金币 / 被动收入 | 100 / 60 秒 5 块（均为杀手默认） |
| 占用池 / 最大数量 | 1 / 1 |
| 可被其他职业变换 | 启用 |
| 初始物品 | 狙击枪、倍镜 |
| 商店 | 马格南子弹（**90**）、贯穿马格南（**125**）、消音马格南（175）、穿墙马格南（340）、**爆破马格南（= 宿主手榴弹价，默认 330）**、开锁器（80）、撬棍（35）<br>价格几经调整，以配置项默认值为准（爆破马格南例外：它现读宿主 `SREConfig.grenadePrice`，见第十一节） |

描述逐条：

1. 开局自带狙击枪和倍镜
2. 狙击枪在击杀 50 格外的玩家时会无视其护盾
3. 手持狙击枪时会获得缓慢的效果
4. 射击时发出**全图可听见**的声响，并使自身**高亮 3 秒**
5. 高亮 = 被全图玩家透视轮廓，**不管是否隔墙**
6. 用狙击枪击杀玩家后，枪进入 **1 分钟**冷却
7. 消音马格南：声音只在以自身为中心的球形半径 **6 格**内传出，且**不会高亮**
8. 穿墙马格南：**完全无视地形**，只要杀手透视看得见就能隔墙取首级；使自身高亮 **8 秒**
   （1.11.6.0 起还会**串起整条枪线**，见文末）
9. 主动技能【隐匿行踪】：隐身 10 秒（**不隐藏手持物品**）；隐身期间开枪立刻结束隐身并高亮 3 秒
   （不管有没有命中）；若在**开枪后的高亮期间**使用，则立刻消除高亮、进入隐身并获得 3 秒加速，
   此时隐身缩短为 5 秒。冷却 120 秒
10. 无法在杀手商店购买除马格南子弹以外的任何杀人道具（刀、左轮、手榴弹等等）

---

## 二、用户裁定

| # | 问题 | 裁定 |
|---|---|---|
| 1 | 穿墙弹高亮几秒？投稿两处冲突（描述 8 秒 / 新增物品 6 秒） | **8 秒**，作为可配置项 |
| 2 | 开局给几发子弹？初始物品没写子弹，但一发 125、开局 100 金币、被动 60 秒 5 块 → 开场约五分钟内一枪都开不了 | **按投稿：0 发**（配置项默认 0，可调） |
| 3 | 隐身期间名字牌怎么处理？ | **这个游戏里没有名字牌** → 不做任何处理 |

裁定 2 的后果值得留意：他**开场是纯潜伏角色**，第一发子弹要等到第 13 次被动收入（60 秒 × 5 × 5 = 300 秒才够 125 减去初始 100 的那 25……实际是开局 100，攒 25 需要 5 次收入 = 5 分钟）。
觉得太苦把 `badSoyokokodaStartingBullets` 调成 1 或 2 即可。

---

## 三、宿主可复用的实现（已核实）

### 3.1 狙击枪整套是现成的

`TMMItems.SNIPER_RIFLE` / `MAGNUM_BULLET` / `SCOPE` 是宿主自带的（**特警 `swast`** 用的那套），
带瞄准镜、开镜、装填、200 格射线、**50 格外无视护盾**、枪口火光、列车标靶。
所以投稿里 1 / 2 两条根本不用写代码——它本来就是这么运作的。

**同一位投稿人的"好版本" `SoyokokodaRole`（警长阵营狙击手）已经在本模组里**，
`getDefaultItems` 发狙击枪 + 倍镜 + 子弹、`serverTick` 给举枪 debuff，这两块直接照抄它的形状。

### 3.2 开火是"客户端算射线、服务端照收"

- 客户端：`SniperRifleItem.tryShootFromKeybind` → `getGunTarget(user)` 算射线 →
  `ClientPlayNetworking.send(new SniperShootPayload(SHOOT, targetEntityId))`，
  顺手给自己上 80 刻（4 秒）冷却。
- 服务端：`SniperShootPayload$Receiver.receive` 结算——扣弹、放枪声、枪口火光、
  护盾、走火、掉左轮、击杀。

**宿主自己不做视线复核**，所以穿墙弹只要改客户端那条射线就成立，服务端什么都不用动。

### 3.3 那条必须拆掉的误杀惩罚

`Receiver` 里有这么一段：

```java
boolean shouldDropRevolver = game.isInnocent(target) && !creative && holdingSniper;
...
player.setItemInHand(MAIN_HAND, EMPTY);   // 狙击枪没了
player.drop(REVOLVER);                    // 掉一把左轮
moodComponent.setMood(0.0f);              // 理智清零
```

这是给**特警**（警长阵营）定的误杀惩罚。凑so 是杀手，**杀平民正是他的活**——
不拆掉的话他每杀一个平民就自废武功。这也是决定"整段接管"而不是逐条 mixin 的主要原因。

### 3.4 高亮

原版**发光**（`MobEffects.GLOWING`）天生就是"所有人都看得见、隔墙也看得见"，
正好是投稿要的那句"你会被全图玩家透视轮廓，不管是否隔墙"，不用自己写渲染。
唯一要补的是**自己看不见自己的轮廓**，所以另发一条 actionbar 告诉他这几秒是裸奔。

---

## 四、实现

### 4.1 接管开火与装填

`BadSoyokokodaSniperMixin`：`@Inject(HEAD, cancellable, remap = false)` 打在
`SniperShootPayload$Receiver.receive` 上，判定是凑so 就自己走完再 `ci.cancel()`。
路数与古明地恋改刀冷却（`KoishiKnifeCooldownMixin`）一致。

**只接管 `SHOOT` 与 `RELOAD`**；装 / 卸瞄准镜不碰，宿主那份够用。

重写时**刻意保留**的宿主行为：4 秒射击冷却、枪口火光（`ShootMuzzleS2CPayload`）、列车标靶、
50 格外无视护盾（含 `OnShieldBroken` 事件）、`IsShootBackFire` 走火判定、打马。
**刻意去掉**的只有 3.3 那条。

> **优先级 1200**，排在 `FakerDummySniperHitMixin`（默认 1000，管"假人挡枪"）后面。
> 那条会把这一枪改派到假人身上再递归调一次 `receive`；递归进来时目标已经不是玩家了，
> 我们照常扣弹、响枪、高亮——挨骗开的枪也是枪。要是我们排在前面先 cancel 了，假人就挡不住狙。
> （多个 `@Inject` 挂同一个 HEAD 是可以的；但一旦有人 `ci.cancel()`，
> mixin 会在每个回调后插一次取消检查，后面的回调就不跑了——所以顺序在这里是有意义的。）

### 4.2 弹药种类怎么记

宿主的狙击枪**只记发数**（`SREDataComponentTypes.AMMO_COUNT`，上限 2），不记种类。
我方在同一把枪上再挂一个组件 `mozzarella:sniper_ammo`（`List<Integer>`，见
`ModDataComponents.SNIPER_AMMO`），记下已装填那几发的**种类、按装填顺序**：
装填往后追加，开火弹出第 0 个（先装先打）。

- 组件挂在 ItemStack 上 → **客户端也读得到**，穿墙弹的射线判定靠的就是这一点。
- 别人（特警、强盗）的枪上没有这个组件，`peek` 一律返回普通弹，行为与原版一致。
- `SniperAmmo.reconcile` 在开火 / 装填前把长度对回宿主的发数——万一哪条路径绕过了我们，
  多了砍掉队尾、少了按普通弹补齐，不会错位。

### 4.3 装哪一发：副手当选择器

宿主的装填只认普通马格南、只扫物品栏顺序，三种弹并存时没法选。
所以 `SniperAmmo.findAmmo`：**副手拿着哪种就装哪种，副手空着才按物品栏顺序找第一发**。
副手这一格既是现成的选择器，又不占任何按键，规则写在两种子弹的物品提示里。

客户端那边还得补一刀：宿主的 `tryReloadFromKeybind` 扫不到普通马格南就直接 return，
**连 `RELOAD` 包都不发**，服务端接管得再好也没用。所以
`BadSoyokokodaReloadMixin` 照它的形状重写一遍，只把"有没有子弹"换成三种都认。

### 4.4 穿墙弹的射线

宿主的 `SniperProjectileUtil.getSniperHitResult` 会被方块挡住（只对屏障和屏障镶板网开一面）。
穿墙弹换成一条**只做实体检测**的射线（`ProjectileUtil.getEntityHitResult`，压根不看方块），
挂在 `SniperRifleItem.getGunTarget` 的 RETURN 上——**九把枪各写各的 `getXTarget`，
RETURN 注入是这个仓库的老套路**（见 `FakerDummyGunTargetMixin`）。

优先级 **1600**，排在 `FakerDummyGunTargetMixin`（1500）之后，让穿墙这一枪有最后的话语权。

### 4.5 枪声

一条 `level.playSound`，音量按弹种分叉：

| 弹种 | 音量 | 客户端可听半径（≈ 16 × 音量） |
|---|---|---|
| 普通 / 穿墙 | 20（可配） | 320 格 = 任何一张列车图上都是"全图" |
| 消音 | 6 ÷ 16 = 0.375 | 6 格 |

配置里填的是**格数**（消音）与**音量**（普通），换算在代码里做。

### 4.6 高亮与那一分钟

- 开火（不管命中与否）→ `MobEffects.GLOWING` N 秒 + 记一个 `highlightUntil` 时间戳
  （技能的"脱身窗口"要读它；直接读 `hasEffect(GLOWING)` 会把别人给的发光也算进来）。
- 消音弹**唯一的特权就是不高亮**；它仍然会让隐身当场结束——
  消音管的是"别人听不听得见"，不是"人还在不在"。
- 击杀 → `addCooldown(SNIPER_RIFLE, 60s)`。服务端的 `addCooldown` 会下发冷却包，
  盖过客户端自己上的那 4 秒。

### 4.7 【隐匿行踪】

`RoleSkill.skill(...).cooldownSeconds(120).customAnnounce(SkillCooldowns.live(...))`，
冷却走配置并即时生效（本仓库的惯例，见 `feedback_configurable_cooldowns`）。

两副面孔，取决于**按下去那一刻自己在不在高亮**：

| 状态 | 效果 |
|---|---|
| 平时 | 隐身 10 秒 |
| 正被自己开的那一枪照着 | 抹掉高亮 + 隐身 5 秒 + 加速 II 3 秒 |

投稿那句"隐身期间不会隐藏手持物品"**不需要额外做什么**——原版隐身本来就不藏手持物。
一把浮在半空的狙击枪反而是这技能最好的破绽，留着正好。

---

## 五、与投稿的差异 / 待定

- **穿墙弹高亮取 8 秒**（裁定 1）。
- **开局 0 发子弹**（裁定 2），可配。
- **缓慢等级投稿没写**，默认 1 级可配（同一位投稿人的"好版本"是 2 级外加失明 + 黑暗，
  那位是警长、拿枪的代价该更重）。
- **脱身加速等级投稿没写**，默认 2 级可配。
- **枪声是有方位的**（在射手位置播，只是音量足够大），不是"全场同一个音量、听不出方向"。
  高亮本来就把位置交代了，留着方位反而更好听。
- **死亡掉落没做特殊处理**——投稿没写。宿主特警是"死后掉左轮"，凑so 走宿主对杀手的默认规则。
  要改的话照 `SoyokokodaRole.onDeathWithBody` 抄。
- **没做职业故事**（投稿表"职业故事"列为空），所以职业介绍里没有故事页。

---

## 六、待实测

首版全部未进游戏验证，重点看这几处：

1. **`MobEffects.GLOWING` 在对局里是不是真的全场穿墙可见**——宿主有一大堆渲染 mixin，
   万一哪条把发光轮廓吃掉了就得换实现（退路是照雾影那样自己广播状态 + 客户端画）。
2. **穿墙弹**：隔墙锁人开枪能不能打死；假人挡枪与它的优先级有没有打架。
3. **副手换弹**：副手放消音弹按 R 是不是真的装消音弹；三种弹混装（先装普通再装穿墙）时
   打出去的顺序对不对。
4. **接管开火后**杀平民**不会**掉左轮 / 清理智。
5. 杀后一分钟冷却在客户端 HUD 上显示正常（客户端自己上的是 4 秒，会不会闪一下）。
6. 手持狙击枪的缓慢会不会和"体力 10 秒"叠成完全跑不动。

---

## 七、同步宿主 4.3.6 时的修正（1.10.0.1）

首版是照 4.3.5 的 `SniperShootPayload$Receiver` 抄的，同步到 `967214b9` 之后有两处要跟：

1. **无视护盾必须用 `setArmor(0, true)`**。4.3.6 把限时护盾拆成了**独立的一池**
   （`SREArmorPlayerComponent.timedArmor`，`getArmor()` 返回两池之和）。我们原来直接
   `armor.armor = 0` 只清了常驻那一池——顶着临时盾的人会硬吃下这一枪。
   第二个参数 `true` 就是"连限时盾一起清"，宿主自己现在也是这么写的。
2. **枪声分类改回 `SoundSource.MASTER`**。宿主一直用的是 MASTER；我首版写成了 PLAYERS，
   那会被玩家自己的音量条按下去，与"全图听得见"的设计相悖。

其余照 4.3.5 抄的部分（4 秒冷却、枪口火光、列车标靶、走火判定、打马、
以及那条要拆掉的特警误杀惩罚）在 4.3.6 里一字未改，逐条核对过。

---

## 穿墙弹踩的坑（1.11.1.2 修）

**症状**：穿墙马格南能正常击杀，就是穿不了墙。

**原因**：穿墙原本单开了一条 `BadSoyokokodaPierceTargetMixin`，和管"假人挡枪"的
`FakerDummyGunTargetMixin` 一起注入 `SniperRifleItem#getGunTarget` 的 `@At("RETURN")`。
可取消的 `@Inject` 在回调之后会插一句
`if (cir.isCancelled()) return cir.getReturnValue();`，而 `setReturnValue` 本身就等于 cancel——
假人那条是**无条件** `setReturnValue` 的，又因为优先级低（1500 先应用 = 先执行）排在前面，
**穿墙那条回调一次都没跑过**。当初把优先级调到 1600 想"最后说了算"，正好搞反：
优先级高 = 应用得晚 = 排在后面 = 被前面那条短路。

**结论**：同一个注入点上想接力，只能写成**一条链**。现在是
`原始结果 → BadSoyokokodaTargeting.adjust（穿墙）→ FakerDummyTargeting.adjust（假人 / 隐匿雾影）`，
全在 `FakerDummyGunTargetMixin` 一条回调里。顺序不能反：假人是按"原始结果到眼睛的距离"
当射程去找的，穿墙必须先算出那个更远的目标。

---

## 后续追加：贯穿马格南（1.11.3.0）

第四种弹药 `mozzarella:penetrating_magnum`（血红弹药箱）：**子弹穿过第一个人继续飞，
把站在同一条枪线上的第二个人一起带走**。默认 150 金币，摆在商店<b>第二位</b>（紧跟普通马格南）。

实现（`BadSoyokokodaLogic#resolveChain` / `#nextOnLine`）：

- **枪线怎么来的**：客户端只把命中者的实体 id 发过来，没有射线本身。所以服务端用
  「眼睛 → 第一个人身体中心」两点定一线，再从第一个人身上继续往后射。
- **先量后杀**：击杀会把人变成旁观者、位置未必留在原地，所以 `from` / `dir` 都在
  `resolveHit` 之前取好。
- **会被墙挡住**（`level.clip` 一次）。穿人不穿墙——隔墙那是穿墙马格南的活，
  两种弹的能力不重叠。
- **走火中断**：`IsShootBackFire` 判定开枪的人自己死了，链子当场断掉
  （`resolveHit` 因此改成返回 boolean）。
- 每个受害者各自走一遍 50 格破盾判定与击杀冷却。

**只穿前两个**（用户裁定）：串人数写死在 `PENETRATING_TARGETS = 2`，不做成配置项——
1.11.3.0 曾有个 `badSoyokokodaPenetratingTargets` 可以调到 10，1.11.3.1 删了。

配置：`badSoyokokodaPenetratingMagnumPrice`（**125**，1.11.6.0 由 150 下调）、
`badSoyokokodaPenetratingHighlightSeconds`（6）。

---

## 1.11.6.0：穿墙弹改成串起整条枪线

用户裁定：**穿墙马格南击杀枪线上的所有玩家**。它和贯穿弹现在走的是**同一条链**
（`resolveChain`），只差两个参数：

| | 串几个 | 墙 |
|---|---|---|
| 贯穿马格南 | 2 个（`PENETRATING_TARGETS`） | **挡** |
| 穿墙马格南 | **全部**（`PIERCING_TARGETS = Integer.MAX_VALUE`） | **不挡** |

穿墙这一路不做 `level.clip` 那次墙体复核——地形本来就不在它眼里，再让墙把链掐断说不通。

`Integer.MAX_VALUE` 看着吓人，但循环**一定会停**：每轮都往 `hit` 集合里加一个人，
而 `nextOnLine` 会跳过 `hit` 里的人，**场上人数就是天然的上界**。

两种弹的定位于是分开了：贯穿弹便宜、吃站位；穿墙弹贵、吃视野——
排成一列又隔着墙的时候才是它真正的场面。

同版还改了两个默认价：**普通马格南 125 → 90**、**贯穿马格南 150 → 125**。
（穿墙 340 与消音 175 没动。）

> 顺带澄清一条：「大于一定距离无视护盾」**一直就是可配置项**，
> `badSoyokokodaShieldBypassRange`，默认 50（即宿主狙击枪那个数），
> `resolveHit` 每次开火现读，改完即时生效，介绍页里也是 `${badSoyokokodaShieldBypassRange}` 这个 token。
> 只是代码注释里写死了"50 格外无视护盾"，读着像硬编码，1.11.6.0 一并改掉了。

## 八、1.13 更新：亡命凑so（mod_version 1.12.2.8）

1.13 计划第七节：亡命徒模式新增职业【亡命凑so】（`mozzarella:loose_soyokokoda`，
`LooseSoyokokodaRole extends BadSoyokokodaRole`）——机制照搬凑so，两处差异（用户裁定）：

| 项 | 凑so | 亡命凑so |
|---|---|---|
| 穿墙马格南 | 商店有（340） | **商店没有**（`getShopEntries` 不列该条目） |
| 狙击枪射击冷却 | 4 秒基础 + 击杀后 1 分钟 | **全部取消**（`BadSoyokokodaLogic` 按角色分支跳过：开火前检查、射击后冷却、杀后冷却） |
| 装填冷却 | 120 tick | 保留（装填是操作，不是射击） |

- **模式**：`mozzarella:loose_soyokokoda`（`LooseSoyokokodaGameMode extends WTLooseEndsGameMode`）——
  开局全员亡命凑so，保留亡命徒模式"互杀至最后一人获胜"结算；
  开局发职业初始物品（狙击枪+倍镜+配置子弹）+ 亡命模式武器组（撬棍/德林杰/刀/防御试剂）+ **额外 5 发普通马格南**。
- **技能**：【隐匿行踪】与凑so同款（`BadSoyokokodaSkill.register`）。
- **启动**：`/tmm:start mozzarella:loose_soyokokoda`（需地图支持与官方验证）或
  `/mozzarella loose-random`（三种亡命模式随机）。

## 九、1.14.0.0-alpha.40：【隐匿行踪·代偿】与【急行】（第 134 项）

> 需求来源：`发布/更新公告 - 内部.md` 第 134 项 + 用户当天的两条口径补充。
> **只做在普通凑so 上**——亡命凑so 有它自己那套急行窗口（第八节），两者互不干涉。

### 规则

- **代偿**：上一次射击<b>没打死任何玩家</b>（射空、被护盾/免死挡下、打尸体、打马都算）→
  技能就绪为【隐匿行踪·代偿】。这一次按技能：
  - 获得 `badSoyokokodaCompensationBullets`（默认 1）颗马格南；
  - 隐身与"抹掉高亮"降为 `badSoyokokodaCompensationVanishTicks`（默认 **50 刻 = 2.5 秒**）；
    静默期一过，原来那段时间<b>按剩余刻数接着走完</b>；
  - <b>不给加速</b>；
  - 本次进冷却 `badSoyokokodaCompensationCooldownSeconds`（默认 **60 秒**，常规是 120）。
- **状态的两种出口**（用户口径）：用掉一次代偿 → 回到常规；或者<b>成功击杀</b> → 也回到常规。
- **显示**：技能栏在三种情况下显示不同的名字——
  `代偿已就绪` → 【隐匿行踪·代偿】；否则 `正被高亮照着` → 【隐匿行踪·急行】（**仅改名**）；
  否则 → 【隐匿行踪】。优先级：**代偿 > 急行**。

### 实现要点

| 环节 | 做法 |
| --- | --- |
| 判定"这一枪有没有打死人" | `resolveChain` 现在返回<b>击杀数</b>：每次 `resolveHit` 之后用 `GameUtils.isPlayerAliveAndSurvival` 复查——被护盾/免死挡下的不算击杀（这正是口径里"被护盾挡下也算未命中"） |
| 状态账本 | `BadSoyokokodaLogic` 里的 `compensationArmed`（已就绪）与 `compensationUsed`（本次施法走了代偿，只活到 announce 那一下），开局/结算一起清 |
| 冷却分档 | 走 announce：宿主的 `markSkillUsed` 先按注册时的固定值写一次冷却，`customAnnounce` 随后覆盖——所以"这次算哪档"的记号要留到那一刻再读（`takeCompensationUse`，读到即清） |
| 抹掉高亮后恢复 | `suppressHighlight` 记下原定剩余刻数，`BadSoyokokodaRole#serverTick` 逐刻推进 `tickPendingHighlight`，到点原样挂回去 |
| 技能名换键 | 服务端只在<b>状态变化</b>时单发本人 `SoyokokodaCompensationPayload`（代偿）；"急行"这一档客户端直接看自己身上有没有 `GLOWING`（高亮本体就是原版发光），不必再发包。客户端 mixin `SoyokokodaCompensationNameMixin` 在 `RoleSkill$Definition#nameKey` 的 RETURN 上换键，且只对普通凑so 生效 |

## 十、1.14.0.0-alpha.78：【隐匿行踪·急行】返还击杀冷却（第 270 项）

> 用户口径："击杀后的【隐匿行踪·急行】新增效果，返还击杀冷却的 50%，可配置。"

- **场景**：用狙击枪打死人 → 枪进 `badSoyokokodaKillCooldownSeconds`（默认 60 秒）冷却，
  同时自身被高亮 3 秒 —— 这 3 秒里技能栏显示的就是【隐匿行踪·急行】（第九节那张表）。
  此时按技能脱身（短隐身 + 加速）之外，**再把那份击杀冷却的剩余时间按百分比抹掉**。
- **配置**：`badSoyokokodaHasteKillCooldownReturnPct`（0~100，默认 **50**；0 = 关掉这条效果，
  100 = 直接清空冷却）。
- **实现**：`BadSoyokokodaSkill` 的"高亮脱身"分支里调 `refundKillCooldown(player, pct)` ——
  读 `CooldownQueryDuck#mozzarella$remainingTicks(TMMItems.SNIPER_RIFLE)` 拿剩余刻数，
  再 `addCooldown` 一个 `剩余 − 剩余×pct%` 的值（写法与 `PigBoAttack`、`SansiRole` 那两条同类功能一致）。
- **无击杀冷却时是空操作**（比如这一枪没打死人、或亡命凑so——它击杀后本来就没冷却），
  所以不需要额外判定"是不是刚杀完人"。

## 十一、1.14.0.0-alpha.78：爆破马格南（第 271 项，与第 270 项同批）

> 用户原话："商店新增「爆破马格南」，射击命中墙体或玩家后爆炸，其价格与手榴弹一致，
> 爆炸效果也与手榴弹一致。爆破马格南的外观为灰色的马格南子弹。"

第六种弹药 `mozzarella:explosive_magnum`。它是**凑so 商店专属**（亡命凑so 的商店不列）。

| 项 | 值 |
|---|---|
| 价格 | **与宿主手榴弹一致**——上架时现读 `SREConfig.instance().grenadePrice`（默认 **330**），不写死、不加配置项 |
| 爆炸 | **与宿主手榴弹逐项一致**：半径 4、爆心 5 层采样、爆炸击杀、音效与粒子（见下） |
| 命中玩家 | **直接击杀 + 原地爆炸**（击杀口径与其它马格南一样是"命中即杀"） |
| 命中墙体 | 在**弹着点**爆炸 |
| 打空（既没打到人也没打到方块） | **不爆**——朝天放的那一枪不会在半空中开花 |
| 高亮 | **与穿墙马格南同档**（`badSoyokokodaPiercingHighlightSeconds`，默认 8 秒；用户 10/2 追加口径） |
| 枪声 | 全图（与普通马格南同一档音量） |
| 串人 / 穿墙 | 都不——链长 1、射线仍是宿主那条会被墙挡住的 |

### 爆炸照抄的是宿主哪一处

宿主手榴弹**不是**"生成 TNT 再引爆"，也**不是**原版 `Level#explode`（那会破坏地形），
而是投掷物命中时自己走一遍结算：

`io.wifi.starrailexpress.content.entity.GrenadeEntity#onHit`
（源码 `StarRailExpress-master/src/main/java/io/wifi/starrailexpress/content/entity/GrenadeEntity.java`
第 **68~158** 行）。逐项照抄进 `role/BadSoyokokodaExplosion#detonate`：

| 项 | 宿主出处 | 我们做的 |
|---|---|---|
| 半径 4 | 第 50 行 `EXPLOSION_RADIUS = 4f`（private，只抄数值） | `BadSoyokokodaExplosion.RADIUS = 4.0f` |
| 爆心 5 层采样 `{0,±0.5,±1.0}` | 第 85 行 | 同一组偏移 |
| 谁能被炸到 | 第 188 行 `getPlayersAffectedByExplosion`（包围盒 26+ 采样点的视线模拟，可见率 ≥ 0.15） | **直接调宿主这个 public static**，不重写算法 |
| 击杀 | 第 129 行 `killPlayer(受害者, true, 投掷者, DeathReasons.GRENADE)` | 相同 |
| 击杀数上限 | 第 111 行 `grenadeMaxHurtPlayers` | 相同 |
| 肉汁独处保护 | 第 91~128 行 | 相同 |
| 傀儡身体 | 第 132 行 `PuppeteerBodyEntity#playerHurt` | 相同 |
| 收益结算 | 第 141~155 行（击杀数 × `grenadeMoneyPerKill`，上限 `grenadeMaxMoneyReward`） | 相同，但**账在前一次击杀之后重新快照**（见下） |
| 音效 | 第 73~74 行 `TMMSounds.ITEM_GRENADE_EXPLODE`，`PLAYERS`，音量 5 | 相同 |
| 粒子 | 第 75~78 行 `BIG_EXPLOSION` ×1 + `SMOKE` ×100 + 手榴弹碎屑 ×100 | 相同（碎屑也用手榴弹本体） |
| 破坏方块 | 全程没有任何方块操作 | **不破坏方块** |
| 伤到自己 | 宿主不排除投掷者 | **照旧会伤到自己**——贴脸打墙连自己一起送走 |

两处刻意差异（都写在类注释里）：

1. **命中者集合用 `LinkedHashSet`**：宿主把 `getPlayersAffectedByExplosion` 排好序的返回值塞进了
   `HashSet`，"击杀名额优先给近处"那句注释在超员时其实不成立。我们用有序集合把宿主**注释里的意图**
   落实；半径 / 伤害 / 上限等参数一个没动。
2. **收益结算的范围**：子弹直接命中的那名玩家是先经 `resolveHit`（正常狙击击杀）再起爆的，
   所以账要在爆炸前重新快照，只结算"被炸死的这几个人"——否则会把那一枪的狙击击杀收益一起抹平。
   手榴弹没有这个问题（它只有爆炸这一条伤害路径）。

### 命中墙体这条路径怎么拿到弹着点

客户端的 `SniperShootPayload` 只带**命中方块那一格的坐标**（宿主 `SniperRifleItem#shoot` 把
`BlockHitResult.getBlockPos()` 发过来），没有精确命中点。所以服务端从开枪者的眼睛往那一格中心
补一次 `level.clip`，取到的就是**朝向开枪者那一面**上的精确交点，再沿该面法线往外挪 0.1 格
（免得爆心正贴在墙面上、把身边的人全判成"看不见"）。射线打不到就退回格子中心。

客户端那条穿墙射线（`BadSoyokokodaTargeting`）**只有穿墙弹走**，爆破弹刻意留在"原样返回"这一侧——
它要的正是"打到墙上时拿到那一格方块"，穿墙射线会把墙穿过去、永远打不到墙。

### 外观

自己的贴图 `assets/mozzarella/textures/item/explosive_magnum.png` + 模型
`models/item/explosive_magnum.json`（与其它三种弹同款 `item/generated`）。
做法是把宿主那张 `starrailexpress:item/magnum_bullet` **整图去色**（HSV 里 S=0、V 原样保留）：
形状与明暗层次一点没动，只是从橄榄色变成中性灰（主要灰阶 `#1B1B1B` / `#535353` / `#585858` / `#C9C9C9`）。

走**物品自带的模型/贴图**而不是客户端着色：联机时别人看到的也是同一个灰，
不吃"客户端硬编码"那一套。

### 与其它弹的关系

| | 串几个 | 墙 | 额外效果 |
|---|---|---|---|
| 普通 | 1 | 挡 | — |
| 消音 | 1 | 挡 | 枪声 6 格、不高亮 |
| 贯穿 | 2 | 挡 | — |
| 穿墙 | 全部 | 不挡 | 高亮 8 秒 |
| 亡命 | 全部 | 挡 | — |
| **爆破** | **1** | **挡** | **弹着点爆炸（同手榴弹）**、高亮 8 秒（同穿墙） |

