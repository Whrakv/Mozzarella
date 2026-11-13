# 噬影者（原「堕化犹大」）改版方案 — PLAN（A 阶段）

> 项目：`C:\MinecraftMods\Mozzarella`　平台：**Fabric 1.21.1 / loom 1.17.13 / officialMojangMappings / JDK 21**
> 宿主：StarRailExpress **4.5.0**（编译 `libs/star_rail_express-4.5.0.jar`；运行取 `发布\` 下最新宿主 jar）
> 方案日期：2026-11-11　范围：**只改 `tainted_judas` 一个职业，其它职业零影响**
> 核实手段与限制：本会话**没有 shell**（无法执行 `javap`/`gradlew`），且 `F:\` 盘不可达（宿主源码不在本会话可见）。
> 因此本方案里的宿主 API 结论分两档：
> **(V)** = 由本仓库**现役可编译代码的真实调用点**反证存在（等价于对 4.5.0 jar 的编译期核对，并已随 2.3.0 出过包）；
> **(U)** = **未核实**，给出待核对的 `javap` 命令行与降级路径，D 阶段必须先跑再落 mixin。
> 下文所有 `V` 条目都把**调用点原文**抄了进来，作为"签名原文"依据。

---

## 1. 目标与验收标准

改完后：

1. 职业显示名 = **噬影者**（role id 仍是 `mozzarella:tainted_judas`，`JudasRole.ID` 不动、类名不动）。
2. 开局目标文案 = 「遁入暗影，吞噬影子」。
3. 简介按新能力重写（十六项里第 3 项给的原文口径），保持既有 `§` 色码 / `§6【技能】` / `§d<状态>` / `·` 列表排版。
4. 术语 `<暗影标记>` 在**所有用户可见文案**里改为 `<噬影>`（代码注释可留旧名）。
5. 手持「暗仪刺刀」时该玩家皮肤替换为「里犹大」；刺刀描述末尾新增一行提示。
6. 遁影时**视角高度 ≈ 站姿的 75%**（可配），**判定箱继续贴地 0.6 高不变**。
7. 物品栏里的刺刀贴图 = 手持那张贴图（`shadow_bayonet.json` 换 `layer0`）。
8. 遁影自绘影子**被墙挡住就不画**（深度测试），且**不引入"看不见 = 打不到/全隐身"的漏洞**。
9. 遁影新增拖尾（客户端视觉）。
10. 被禁锢（被噬影、无法行动）的玩家脚下持续冒黑色粒子，直到该噬影者解除遁影。
11. 被禁锢者**不能说话、不能使用物品**，直到遁影解除。
12. 遁影三个事件音的**传播半径**变小（且与现有音量配置串联，语义写清楚）。
13. 遁影收尾冷却**动态浮动**：本次噬影人数 < 3 → −5s；> 4 → +5s；场上没有其他杀手 → −5s（叠加规则见 §4-13，全部可配）。
14. 噬影层数 debuff：1 层 → 永久缓慢 I + 体力上限 −20%；2 层 → 永久缓慢 II + 体力上限 −40%；3 层仍致死。
    体力上限削减**服务端与客户端 HUD 都生效**，且**跨局干净**。
15. 长子名分：删黑烟、删"2 层致死"、新增"遁影中自身 15 格内玩家失明"、新增"每噬影 1 人游戏时间 +10 秒"。
16. 上述所有新数值走 `MozzarellaConfig`（`@ConfigEntry.Category("judas")` + `@ConfigSync` + `Gui.Tooltip` +
    `BoundedDiscrete`），中英 lang 各补齐 `option.*` 与 `.@Tooltip`。

**验收口径**：`gradlew build` 通过 + 四项审计脚本 0 问题 + 进游戏实测清单（§10.4）全过 + 其它职业无回归。

---

## 2. 现状核对（自己读过的结论，含与委派说明的差异）

| 结论 | 依据 |
| --- | --- |
| 时代：Fabric 1.21.1，`loom 1.17.13`，`officialMojangMappings`，`release 21` | `build.gradle:2,39,93` |
| 主/客户端分源集（`splitEnvironmentSourceSets()`），mixin 配置两份 | `build.gradle:14`；`src/main/resources/mozzarella.mixins.json`、`src/client/resources/mozzarella.client.mixins.json` |
| 现有版本号 `mod_version=2.3.0`，宿主 `sre_version=4.5.0` | `gradle.properties:13,18` |
| **两张刺刀贴图都是 32×32**（不是 16×16） | `read_image`：`shadow_bayonet.png` 32×32 / 593B；`shadow_bayonet_held.png` 32×32 / 698B |
| 皮肤素材是 **64×64 PNG**（宽臂 classic），只读 | 附件 `…\88\88e7…45c8` 读图结果 64×64 / 612B |
| 遁影状态机全在 `JudasShadow`：`touched`（judas→本次接触集合，同时充当 `isInShadow` 表）、`PENDING_USE`、`marks`、`smokes`、`speedBefore`、`toggleEndAt` | `JudasShadow.java:58-88` |
| 冷却写入点只有一个：`ShadowBayonetItem.finishShadow`（同时写物品冷却 + 技能栏冷却） | `ShadowBayonetItem.java:204-238` |
| **`exitShadow` 在 `addMark` 之前就把 `touched` 删了** | `JudasShadow.java:317`（`Set<UUID> victims = touched.remove(...)`）⇒ 冷却调参要么先取人数、要么改 `exitShadow` 返回值 |
| 黑烟只在"持有长子名分 + 遁影收尾"一处生成，减速判定在 `tickSmokes` | `JudasShadow.java:368-370,593-642` |
| 客户端也有"长子名分 2 层致死"的判据（直觉黄色预警） | `MozzarellaClient.java:1602-1605` ⇒ 15b 要**两端一起改**，否则预警颜色和实际致死层数分叉 |
| 客户端只收到"谁是遁影者 + 是否带长子名分 + 剩余时长"，**没有"谁被禁锢"** | `JudasShadowStatePayload.java:26-28` |
| 标记层数**只发给犹大本人**（被标记者本人收不到） | `JudasShadow.syncMarks` 只发 `isJudasRole` 的玩家（`JudasShadow.java:696-707`）⇒ 14 的"客户端 HUD 生效"必须补发本人 |
| 皮肤替换现成范式：`getSkin` HEAD 返回 `new PlayerSkin(texture,null,null,null,WIDE,true)`，PigBo 用 `priority = 2000` | `RienSkinMixin.java:11-18`、`PigBoSkinMixin.java:13-23` |
| 物品栏/手持模型替换走 `ItemRenderer#render` + 唯一模型 id（`mozzarella:item/shadow_bayonet_held`） | `ShadowBayonetHeldModel.java:35-36`、`ShadowBayonetHeldModelMixin.java:31-50` |
| 影子自绘：`AFTER_TRANSLUCENT` + `depthMask(false)`，**没有显式 `enableDepthTest()`** | `JudasShadowRenderer.java:95-117` |
| 音效是 `createVariableRangeEvent`（传播半径 = 音量 × 16 格） | `ModSounds.java:52-56` |
| 局内时钟：`SREGameTimeComponent.KEY.get(level).getTime()/setTime(int)` 本仓库已在用 | `CocoRewind.java:157-158`、`MischiefMakerSkills.java:493-502` |
| 局结束事件可用：`OnGameEnd.EVENT.register((serverLevel, gameCCA) -> …)` | `MozzarellaMod.java:134,176,691` |
| 跨局重置入口：`OnGameStarted.EVENT → JudasShadow::reset` | `MozzarellaMod.java:597-598` |
| Fabric 事件范式已在本仓库大量使用：`UseItemCallback` / `UseBlockCallback` / `AttackEntityCallback` | `MeituanDelivery.java:218-221`、`TonoHannaFloat.java:135`、`JudasBayonetKnockback.java:30` |

---

## 3. 平台与版本决策

- **不改平台/版本**：继续 Fabric 1.21.1 + mojmap + JDK 21 + loom。宿主保持 4.5.0（`libs/` 与 `发布/` 同一份）。
- 不动 `gradle.properties` 的 `sre_version`；不动 `mod_version`（发版时由交付流程 +1）。
- 不改任何 `mixin` 的 `compatibilityLevel`（保持 `JAVA_21`）。
- 不动 role id / 类名 / 物品 id：`tainted_judas`、`JudasRole`、`mozzarella:shadow_bayonet`、`mozzarella:birthright`
  —— 配置键、`lang` 键、存档兼容、宿主权重表（`harpymodloader.json` 里按 id 记权重）全部依赖这些 id。

---

## 4. 十六项逐项设计

> 记法：**改** = 改现有文件；**新** = 新文件；**配** = 新增 `MozzarellaConfig` 字段；
> **路** = 服务端→客户端的数据路径。

### 4-1 中文名改为「噬影者」（显示名，id 不变）
- **改** `lang/zh_cn.json`、`lang/en_us.json`：`announcement.star.role.tainted_judas` → `噬影者` / `Shadow Devourer`。
- **改**（建议同批）：`text.autoconfig.mozzarella.category.judas` → `噬影者`；其余 tooltip 里以"堕化犹大"自称的地方
  一律换"噬影者"（清单见 §8.3）。
- 代码零改动（`JudasRole` 里没有硬编码显示名；名字全部来自 lang / 宿主 `SRERole#getDisplayName`）。
- `star.story.role.tainted_judas`（路加福音引文）**建议保留**——它讲的是设计来源，不随显示名走；是否替换留用户定（§13）。

### 4-2 职业目标
- **改** lang 两个文件：`announcement.star.goals.tainted_judas` → `遁入暗影，吞噬影子` / `Slip into the dark; devour the shadows`。
- 无代码。

### 4-3 简介重写（两个 key）
- **改** `info.screen.roleid.tainted_judas` 与 `info.screen.roleid.tainted_judas.simple`（建议稿见 §8.1）。
- 占位符只许用**已 `@ConfigSync` 的字段名**（`ConfigText.fill` 只认这些，见 `ConfigText.java:90-99`）：
  `${judasBayonetCooldownSeconds}` `${judasBayonetChargeSeconds}` `${judasShadowOpenDoorRadius}`
  `${judasShadowNoCollideLingerSeconds}` `${judasMarksToKill}` `${judasMarkStaminaPenaltyPercentPerMark}`
  `${judasMarkMaxStaminaPenaltyPercent}` `${judasBirthrightBlindRadius}` `${judasBirthrightMarkTimeBonusSeconds}`
  `${judasCooldownSoloKillerSeconds}` `${judasCooldownFewVictimsSeconds}` `${judasCooldownManyVictimsSeconds}`
  `${key:use}` `${key:ability}`；后缀 `/20` 也支持（`TOKEN` 正则第 4 组，`ConfigText.java:66-70`）。
- **删掉**的段落只能在两键里同时删；`——职业设计：三四丶` 与末尾「相关配置」块**保留**，只更新名单。
  判断说明：这套设计仍是三四丶投稿的改版，署名不动；`.simple` 本来就没有署名段，维持原状。
- 纯文本，无代码。

### 4-4 术语 `<暗影标记>` → `<噬影>`
- **改** zh（必须）与 en（建议同步）：所有出现"暗影标记/标记/暗影沾染"的用户可见值（清单 §8.2）。
- **改**（可选，用户定）`src/main/java/com/mozzarella/poll/PollRoles.java:631` —— 投票简介里也写着"堕化犹大标记"，
  那是**用户可见文本**（投票系统的说明串），属"文案"而非 lang。**建议改**，但它不在 lang 里，按 §4-4 的字面口径
  可留；本方案把它列为"待确认"（§13），不擅自改。
- 代码注释里的旧名保留（`JudasShadow` 等多处），不影响用户。

### 4-5 手持刺刀换肤「里犹大」+ 刺刀描述加一行
- **新**（资源，字节级复制，只读源不可改）：
  `src/main/resources/assets/mozzarella/textures/entity/judas/tainted_judas.png`
  ← `C:\Users\Administrator\.dsh\attachments\v1\objects\88\88e7fbc6f18…c845c8`（64×64，612B）。
  资源 id：`mozzarella:textures/entity/judas/tainted_judas.png`（与 `textures/entity/rien/rien.png` 同级惯例）。
- **新**（客户端）`src/client/java/com/mozzarella/client/JudasSkin.java`：
  `public static final ResourceLocation TEXTURE`；`public static @Nullable PlayerSkin skinFor(AbstractClientPlayer p)`
  —— 判据：`SREClient.gameComponent != null && SREClient.gameComponent.getRole(p)?.identifier().equals(JudasRole.ID)`
  且（主手或副手）`is(ModItems.SHADOW_BAYONET)` 且 `MozzarellaConfig.get().judasSkinReplacementEnabled`。
- **新**（客户端 mixin）`src/client/java/com/mozzarella/client/mixin/JudasSkinMixin.java`：
  `@Mixin(value = AbstractClientPlayer.class, priority = 1500)`，
  `@Inject(method = "getSkin", at = @At("HEAD"), cancellable = true, require = 1)` +
  `CallbackInfoReturnable<PlayerSkin>`；返回 `new PlayerSkin(TEXTURE, null, null, null, PlayerSkin.Model.WIDE, true)`。
  - **优先级**：`PigBoSkinMixin` 是 2000（被转化者优先）、`RienSkinMixin`/`FakerSkinSwapMixin` 是默认 1000。
    1500 让"被转化 > 噬影者 > 里恩/伪造"这个顺序成立，且彼此角色互斥（一个人不可能同时是里恩与被转化）。
  - **不加 `@Unique` 状态**（纯查表，无重入）。
- **改**（服务端 lang）`item.mozzarella.shadow_bayonet.desc` 末尾追加一行（见 §8.1）。
- **路**：**无网络**。职业由宿主同步、手持物走实体装备同步，各客户端本地判定即可（`getSkin` 在渲染线程跑）。
- 注意：遁影中玩家模型整体被 `JudasPlayerRenderMixin` 取消，所以换肤表现为"非遁影时手持刺刀露里犹大的皮"——
  与需求一致；第一人称手部走 `ItemInHandRenderer`，不受影响。

### 4-6 遁影视角高度 ≈ 75%
- **改** `src/main/java/com/mozzarella/mixin/JudasEyeHeightMixin.java`：
  现在 `withEyeHeight(Player.STANDING_DIMENSIONS.eyeHeight())`；改成
  `withEyeHeight(Player.STANDING_DIMENSIONS.eyeHeight() * (cfg.judasShadowEyeHeightPercent / 100f))`。
  **配** `judasShadowEyeHeightPercent`（10~100，默认 75）。
- **不动** `JudasPoseMixin`（`Pose.SWIMMING` 贴地判定箱保持不变）——这是需求 6 的硬约束，改动只在 eyeHeight 一个数上。
- **两端都要拦**（现有 mixin 已按 `level().isClientSide` 分支读各自状态表，保持原样）。
- 相关：`src/main/resources/mozzarella.mixins.json:53` 已有登记，无需改。

### 4-7 物品栏贴图 = 手持贴图
- **改** `assets/mozzarella/models/item/shadow_bayonet.json`：`layer0` 从 `mozzarella:item/shadow_bayonet`
  → `mozzarella:item/shadow_bayonet_held`（`parent` 保持 `minecraft:item/handheld`）。
- **核实结论（回答需求里的"16×16"疑问）**：两张 PNG **都是 32×32**，同为方图、同为 2 的幂。
  物品模型的 UV 是 0~16 归一化到 sprite，与源分辨率无关，**换引用不会画错**；`shadow_bayonet_held.png`
  是斜放构图，背包里会呈现"斜着的刀"，这正是需求要的效果。
- **保留** `textures/item/shadow_bayonet.png`（不删：可能是用户留的素材，且"不删未跟踪/既有文件"是项目红线）。
- **不动** `ShadowBayonetHeldModel` / `ShadowBayonetHeldModelMixin`（手持仍走那张专用模型，与换层引用互不冲突）。

### 4-8 遁影影子"无法被隔墙目击"
- **改** `src/client/java/com/mozzarella/client/JudasShadowRenderer.java#drawShadow`：
  - 新增 `RenderSystem.enableDepthTest()` 与 `RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL)`，
    仍保留 `depthMask(false)`（贴地片不写深度，免得遮挡其后半透明物与粒子），结束处补 `RenderSystem.enableDepthTest()`
    把深度测试还原成原版默认的"开"。
  - **不做**射线视线判定：深度测试就是"被墙挡住就不画"的精确判据；射线判定会因吸附点/方块形状产生假阴性，
    一旦假阴性就变成"人看不见但能被打"→ 正是需求点名的漏洞。这一条要写进代码注释。
  - **配** `judasShadowOccludedByWalls`（默认 true；关掉 = 回到旧的"透视可看"，仅调试用）。
- **不改粒子**：`spawnWisps` 走 `level.addParticle`，原版粒子渲染本身带深度测试，天然被墙挡。
  这同时是 Sodium/Iris 不调 `WorldRenderEvents` 时的兜底（既有注释已说明该风险），所以"被墙挡"不会退化成全隐身。
- **配**：见上。**路**：纯客户端。

### 4-9 遁影拖尾
- **新**（客户端）`src/client/java/com/mozzarella/client/JudasShadowTrail.java`：
  `register()` 挂 `ClientTickEvents.END_CLIENT_TICK`。每 tick 对每个"遁影中"的 `AbstractClientPlayer`：
  取上次位置（`Map<UUID, Vec3>`），若本 tick 位移 > 0.05 则按 `judasShadowTrailDensity` 在
  `last→now` 之间插值撒 `ParticleTypes.SQUID_INK`（少量 `SMOKE` 点缀），`dx=dy=dz=0`。
  退出遁影（`JudasShadowClientState.isInShadow` false）/断线时清表。
- **配** `judasShadowTrailEnabled`（默认 true）、`judasShadowTrailDensity`（1~12，默认 4，每 tick 采样点）。
- **改** `MozzarellaClient.register()` 里加一行 `JudasShadowTrail.register();`（照 `JudasShadowRenderer.register()` 的位置）。
- **路**：纯客户端，复用既有 `JudasShadowStatePayload`（谁在遁影已经同步）。

### 4-10 被禁锢者脚下黑色粒子
- **改** `src/main/java/com/mozzarella/network/JudasShadowStatePayload.java`：record 增加
  `java.util.List<UUID> captives`，`CODEC` 里 `writeVarInt(size)` + 逐个 `writeUUID`（decode 侧 `new ArrayList<>`）。
  广播时机天然够用：进影、每次"新噬影一人"（`extendCharge` 里已 `broadcastState`）、收尾。
- **改** `JudasShadowClientState`：新增 `Map<UUID, Set<UUID>> captivesByJudas` + `boolean isCaptive(UUID)` +
  `Set<UUID> allCaptives()`；`set(...)` 收尾时清该 judas 的名单；`clear()` 一并清。
- **改** `MozzarellaClient` 的 payload 接收处（`MozzarellaClient.java:425-433`）把 captives 塞进本地表。
- **新/改** 客户端粒子：放进 `JudasShadowRenderer`（同一个 `ClientTickEvents` 循环里）或新的
  `JudasCaptiveParticles.register()`；对每个 captive 每 tick 撒 `judasCaptiveParticleRate` 颗 `SQUID_INK`
  （脚部 `y+0.05`），偶发 `SMOKE`。
- **配** `judasCaptiveParticlesEnabled`（默认 true）、`judasCaptiveParticleRate`（0~8，默认 2）。
- **路**：服务端 `touched`（权威）→ `JudasShadowStatePayload.captives` → 全体客户端 → 粒子。

### 4-11 被禁锢者不能说话 / 不能使用物品
- **新** `src/main/java/com/mozzarella/role/JudasCaptiveLock.java`（服务端 + 两端共用的判定）：
  - `public static boolean isCaptive(ServerPlayer p)` → `JudasShadow.isCaptive(p)`（新方法：在 `touched` 的任一集合里）。
  - `UseItemCallback.EVENT`：captive → `TypedActionResult.fail(held)`（范式见 `TonoHannaFloat.java:135`、`MeituanDelivery.java:221`）。
  - `UseBlockCallback.EVENT`：captive → `InteractionResult.FAIL`（范式见 `CocoWitchDoor.java:30`）。
  - `AttackEntityCallback.EVENT`：captive → `InteractionResult.FAIL`（顺手堵住"被禁锢还能捅人"，范式见
    `JudasBayonetKnockback.java:30`）。
  - **说话**：`net.fabricmc.fabric.api.message.v1.ServerMessageEvents.ALLOW_CHAT_MESSAGE`
    → sender 是 captive 则 `return false`（并在快捷栏提示，可复用一条新 lang 键）。
    **（U）**：该 API 属 `fabric-message-api-v1`，`fabric_api_version=0.116.13+1.21.1` 应当包含，但本会话无法打开
    Gradle 缓存核对；**降级路径**：改 mixin `net.minecraft.server.network.ServerGamePacketListenerImpl`
    的聊天入口（`handleChat(...)`，描述符 **(U)**），或退一步只做"不能使用物品"并在汇报里如实说明。
    编译期就会暴露（import 失败），成本很低。
  - **不改** `freeze()` / `holdFrozen()`（`MOVE_BANED`+`TURN_BANED`+缓慢 X+速度归零照旧）。
  - 只拦**被噬影者**，**绝不拦噬影者本人**（`isCaptive` 只看受害者集合）。
- **配** `judasCaptiveBlockChat`（默认 true）、`judasCaptiveBlockItems`（默认 true）。
- **改** `MozzarellaMod.registerJudas()` 里 `JudasCaptiveLock.register();`。
- **路**：纯服务端（Fabric 事件两端都会触发，服务端返回 FAIL 即权威拒绝）。

### 4-12 音效传播范围变小
- **改** `JudasShadow.playBayonetSound`：
  ```java
  float range = Math.max(0, cfg.judasSoundRangeBlocks);          // 新配置，单位＝格
  float volume = (range / 16.0F) * (Math.max(0, cfg.judasBayonetSoundVolume) / 100.0F);
  ```
  依据：`ModSounds` 三个事件都是 `SoundEvent.createVariableRangeEvent`，原版可变范围音效的
  传播半径 = `16 × volume`（**V**：`ModSounds.java:52-56` + 原版语义）。
- **配** `judasSoundRangeBlocks`（1~32，默认 8 = 原 16 格的一半；仍受既有 `judasBayonetSoundVolume` 百分比二次缩放）。
- **折中**：音量与范围在 `Level#playSound` 里是同一个旋钮，**做不到"范围变小但响度不变"**。
  真要做到得逐人发 `ClientboundSoundPacket`（构造签名 **(U)**，见 §5）；本方案不做，列为已知折中（§12）。

### 4-13 冷却动态调整
- **改** `src/main/java/com/mozzarella/item/ShadowBayonetItem.java#finishShadow`：
  ```java
  int victims = JudasShadow.victimCount(judas);      // 新方法，必须在 exitShadow 之前取（touched 会被 remove）
  int cooldown = JudasShadow.dynamicCooldownSeconds(judas, victims);  // 新方法，纯函数式
  JudasShadow.exitShadow(judas);
  judas.getCooldowns().addCooldown(ModItems.SHADOW_BAYONET, cooldown * 20);
  ability.setSkillCooldown(JudasShadowSkill.SKILL_ID, cooldown * 20);
  ```
- **新**（`JudasShadow` 内）`public static int victimCount(ServerPlayer judas)`、
  `public static int dynamicCooldownSeconds(ServerPlayer judas, int victims)`。
- **叠加规则（写死，便于实测与复查）**：
  ```
  base = judasBayonetCooldownSeconds
  if (judasCooldownDynamicEnabled):
      delta = 0
      if (victims < judasCooldownFewThreshold) delta -= judasCooldownFewVictimsSeconds     // 默认 <3 → −5
      if (victims > judasCooldownManyThreshold) delta += judasCooldownManyVictimsSeconds   // 默认 >4 → +5
      if (noOtherKillerOnField(judas))          delta -= judasCooldownSoloKillerSeconds    // 默认 −5
      cooldown = max(0, base + delta)
  ```
  - 两档人数**互斥**（<3 与 >4 不可能同时成立），所以只有"人数档 + 独狼档"两组会叠加，
    最坏叠加 = `−5（人数过少） −5（独狼）`；最好叠加 = `+5（人数过多） −5（独狼）`。
  - **"场上不存在其他杀手"** 的判定：遍历 `level.players()`，排除自己、`GameUtils.isPlayerAliveAndSurvival` 为真、
    `SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(p))` 为真者存在即"有其他杀手"（**V**：同一静态方法
    在 `JudasShadow.java:501,614,738` 已在用）。语义上**杀手方中立也算"杀手"**——与"自己人不噬影"的口径一致；
    若用户要"只算杀手阵营"，改成 `gw.isKillerTeam(role)`（**V**：`src/main/java/com/mozzarella/skill/DestinyEchoSkill.java:96`）。
  - 结果写进物品冷却与技能栏冷却两处（既有 `Bug 171` 口径），技能面板会直接显示新时长。
- **配** `judasCooldownDynamicEnabled`(bool)、`judasCooldownFewThreshold`(1~10，3)、`judasCooldownManyThreshold`(1~10，4)、
  `judasCooldownFewVictimsSeconds`(0~60，5)、`judasCooldownManyVictimsSeconds`(0~60，5)、`judasCooldownSoloKillerSeconds`(0~60，5)。
- **路**：纯服务端；客户端看到的冷却由宿主同步（不需要新包）。

### 4-14 噬影层数 debuff（缓慢 + 体力上限）
- **新**（服务端）`src/main/java/com/mozzarella/role/JudasMarkDebuff.java`：
  - `public static int penaltyPercent(int marks)` = `min(marks,2) * judasMarkStaminaPenaltyPercentPerMark`，
    上限 `judasMarkMaxStaminaPenaltyPercent`（这样 1 层 20%、2 层 40%，与需求一致且可配）。
  - `public static void apply(ServerPlayer victim, int marks)`：
    `victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20*60*60, marks-1, true, true, true))`
    （**永久**用"1 小时有限时长"实现，规避 `INFINITE_DURATION` 常量在本映射集里的可用性不确定性；
    每层补偿时重刷，局内必然覆盖整局）+ 服务端把当前体力钳到新上限并用 `StaminaS2CPacket` 补发本人
    （**V**：`TonoHannaFloat.java:437-459`）。
  - `public static void clear(ServerPlayer victim)`：移除我们自己那份缓慢（判据：`duration` 接近我们给的常量，
    或专门记 `UUID→applied` 表，**推荐后者**，避免误删别人给的缓慢）。
- **改** `JudasShadow.addMark`：在"now < threshold"分支里（层数记上之后）调 `JudasMarkDebuff.apply(victim, now)`；
  破盾/致死分支先 `JudasMarkDebuff.clear(victim)`。
- **客户端 HUD 侧（关键）**：新增 mixin 让**体力上限**在两端都变小 —— 见 §6 与 §7。首选挂
  `io.wifi.starrailexpress.api.SRERole#getMaxSprintTime(Player)`（返回 int，**(V) 返回类型已确证**，
  参数类型 **(U)**），回调里对"被噬影者"按 `1 - penalty/100` 缩放返回值。
  - 两端取值：`level().isClientSide ? JudasShadowClientState.marksOn(uuid) : JudasShadow.markCount(uuid)`（同
    `JudasEyeHeightMixin` 的双端范式）。
  - **因此必须把标记层数也发给被标记者本人**：**改** `JudasShadow.syncMarks`，收件人从"所有犹大"扩为
    "所有犹大 **+ 目标本人**"（`JudasMarkSyncPayload` 格式不变）。这不算情报泄露：本人本来就会收到
    `message.mozzarella.judas.marked` 提示。
- **跨局清理（两处都做）**：
  1. `JudasShadow.reset(level)`（`OnGameStarted` 已挂，`MozzarellaMod.java:597-598`）：清 `marks`、
     并对 `JudasMarkDebuff` 记过的每个在线玩家 `clear()`（移除我们那份缓慢）。
  2. **新增** `OnGameEnd.EVENT` 注册（范式 `MozzarellaMod.java:176`）：同样 `clear()` 一遍，
     这样"对局结束但是下一局没开"期间也不残留（结算界面里还看得到玩家）。
  3. 客户端：`JudasMarkSyncPayload(0)` 会随 reset 广播清表；`JudasShadowClientState.clear()` 在断线时已清。
- **配** `judasMarkSlowEnabled`(bool，true)、`judasMarkStaminaPenaltyPercentPerMark`(0~50，20)、
  `judasMarkMaxStaminaPenaltyPercent`(0~100，40)。

### 4-15 长子名分
- **(a) 删黑烟**：
  - **改** `JudasShadow.exitShadow` 删掉 `if (hasBirthright) releaseSmoke(...)`；
  - **改** `JudasShadow`：删 `smokes` 表、`Smoke` record、`tickSmokes`、`releaseSmoke`、`serverTick` 里的调用、
    `CreateClientSmokeAreaPacket` import（该 import 是**宿主的包**，删掉可少一条 host_ref 引用）；
  - **配** `judasSmokeSeconds` / `judasSmokeRadius` **保留字段**但加 `@Deprecated` + tooltip 注明"已不起作用"。
    理由：删字段会让 4 个 lang 键失去对应字段（`apply_zhedit` 的键集核对与用户编辑稿都会拉扯），
    且本项目规矩是"不替用户删文案"。若用户要求彻底删，再单独一轮连 lang 一起删。
- **(b) 删"致死层数降至 2"**：
  - **改** `JudasShadow.addMark`：`threshold` 恒取 `judasMarksToKill`；
  - **改** `MozzarellaClient.judasInstinctColor`（`:1602-1605`）：预警阈值恒取 `judasMarksToKill`（否则客户端预警比实际早起一层）；
  - **配** `judasBirthrightMarksToKill` 同样保留字段 + `@Deprecated` + tooltip 说明。
- **(c) 长子名分 → 遁影中 15 格内失明**：
  - **改** `JudasShadow.tickShadows`：对每个"遁影中且持长子名分"的犹大，每 tick（或每 10 tick 节流）遍历
    `level.players()`，排除自己、排除死亡者，距离 ≤ `judasBirthrightBlindRadius`（默认 15）者
    `addEffect(new MobEffectInstance(MobEffects.BLINDNESS, judasBirthrightBlindSeconds*20, 0, true, false, true))`
    （**V**：`MobEffects.BLINDNESS` 就是原版失明，`JudasShadow.applyBlind` 已在用）。
  - **口径决策**：默认**不**作用于杀手阵营（`isKillerTeamRoleStatic` 跳过，与"自己人不噬影"一致），
    由 `judasBirthrightBlindIncludeKillerTeam`（默认 false）放开。这条要用户点头（§13）。
  - **配** `judasBirthrightBlindEnabled`(true)、`judasBirthrightBlindRadius`(0~32，15)、
    `judasBirthrightBlindSeconds`(1~10，2)、`judasBirthrightBlindIncludeKillerTeam`(false)。
- **(d) 每噬影 1 名玩家，游戏时间 +10 秒**：
  - **改** `JudasShadow.addMark` 的成功分支（层数记上、非破盾、非致死）：
    ```java
    if (hasBirthright(judas)) {
        SREGameTimeComponent clock = SREGameTimeComponent.KEY.get(level);
        clock.setTime((int) (clock.getTime() + cfg.judasBirthrightMarkTimeBonusSeconds * 20L));
    }
    ```
    （**V**：`CocoRewind.java:157-158`、`MischiefMakerSkills.java:493-502` 完全同款写法；`getTime()` 返回可赋给
    `long` 的量、`setTime(int)` 收 int）
  - 守卫：只在 `clock.getTime() > 0`（对局已开钟）时加；避免大厅/轮抽阶段把 0 抬成 200。
  - **配** `judasBirthrightMarkTimeBonusSeconds`(0~60，10)。
- **改** `BirthrightItem` 的类注释与 `item.mozzarella.birthright.desc`（文案，§8.1）。

### 4-16 配置项与 lang
- 全部新字段集中在 `MozzarellaConfig` 的 **judas 段**（`MozzarellaConfig.java:1348-1591` 与 `2530-2554` 两块），
  统一 `@ConfigEntry.Category("judas") @ConfigSync @ConfigEntry.Gui.Tooltip`（数值再加 `BoundedDiscrete`）。
- 字段与 lang 键清单见 §8；**新键必须中英两份**，否则 `node tools\check_lang.js` 会报差异。

---

## 5. API 核实表

> 说明：**(V)** 来自本仓库现役代码的真实调用点（编译通过 = 对 4.5.0 jar 存在且可解析）；
> **(U)** 需 D 用 `javap` 复核后再写 mixin。**本会话无法执行 javap**，不冒充已核实。

### 5.1 已确证（V）

| 用途 | 调用点原文（抄自本仓库） | 结论 |
| --- | --- | --- |
| 体力上限（宿主口径） | `return max * ModEffects.getStaminaCapacityMultiplier(player);`（`TonoHannaFloat.java:468`） | `org.agmas.noellesroles.init.ModEffects#getStaminaCapacityMultiplier(?)` 存在；返回值参与 float 运算 |
| 角色体力上限（逐玩家） | `int max = current == null ? 0 : current.getMaxSprintTime(player);`（`TonoHannaFloat.java:464`） | `io.wifi.starrailexpress.api.SRERole#getMaxSprintTime(Player)` **返回 int**、**带玩家参数** |
| 服务端体力读写 | `((PlayerStaminaGetter) player).starrailexpress$getStamina();` / `…$setStamina(value);`（`TonoHannaFloat.java:437,441`） | `io.wifi.starrailexpress.util.PlayerStaminaGetter` 两个访问器 |
| 体力单发本人 | `new io.wifi.starrailexpress.network.packet.StaminaS2CPacket(value)`（`TonoHannaFloat.java:458`） | 存在，`float` 构造 |
| 局内时钟 | `SREGameTimeComponent.KEY.get(level).getTime()` / `clock.setTime(gameTimeAtWitch);`（`CocoRewind.java:77,157-158`） | `getTime()`→`long` 可赋 / `setTime(int)` |
| 失明效果 | `new MobEffectInstance(MobEffects.BLINDNESS, ticks, 0, true, false, true)`（`JudasShadow.java:381`） | 原版 `minecraft:blindness` |
| 缓慢效果 | `new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, hold, 9, …)`（`JudasShadow.java:586`） | 原版 `minecraft:slowness` |
| 杀手阵营判定 | `SREGameWorldComponent.isKillerTeamRoleStatic(gw.getRole(p))`（`JudasShadow.java:501` 等 3 处） | 静态方法，`SRERole` 入参 |
| 存活判定 | `GameUtils.isPlayerAliveAndSurvival(p)`（多处） | 静态 |
| 处死（保留） | `GameUtils.killPlayer(victim, true, judas, SHADOW_DEATH_REASON)`（`JudasShadow.java:687`） | 4 参重载 |
| 护盾 | `SREArmorPlayerComponent.KEY.get(victim).consumeArmor()/sync()/hasArmor()`（`JudasShadow.java:668-677`） | 4.5.0 现状 |
| Fabric 交互事件 | `UseItemCallback.EVENT` / `UseBlockCallback.EVENT` / `AttackEntityCallback.EVENT`（`MeituanDelivery.java:218-221`、`CocoWitchDoor.java:30`、`JudasBayonetKnockback.java:30`） | 已在用 |
| 选项帧：Pose 维度 | `@Inject(method = "getDefaultDimensions", at = @At("RETURN"), cancellable = true)` + `CallbackInfoReturnable<EntityDimensions>`（`JudasEyeHeightMixin.java:28-29`） | 目标 `Player#getDefaultDimensions(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;` |
| 皮肤 | `@Inject(method = "getSkin", …)` + `CallbackInfoReturnable<PlayerSkin>`（`RienSkinMixin.java:13-16`） | `AbstractClientPlayer#getSkin()Lnet/minecraft/client/resources/PlayerSkin;` |
| 效果查询（参考） | `method = "hasEffect(Lnet/minecraft/core/Holder;)Z"` / `getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;`（`PenaltyBlindnessAliasMixin.java:32,43`） | 描述符原文可直接抄 |
| 文案占位符 | `${judasBayonetChargeBonusTicks/20}`（`en_us.json:314`）、`${sum:a+b}`、`${key:use}` | `ConfigText` 支持 |

### 5.2 需 D 先 `javap` 复核（U）

```powershell
# 1) 体力上限钩子（首选）：确认返回 int、确认参数类型
javap -p -cp libs\star_rail_express-4.5.0.jar io.wifi.starrailexpress.api.SRERole | findstr /i "getMaxSprintTime maxSprintTime"
# 2) 备选钩子：名与签名（可能是 float；也可能参数是 Player/LivingEntity）
javap -p -cp libs\star_rail_express-4.5.0.jar org.agmas.noellesroles.init.ModEffects | findstr /i "StaminaCapacity StaminaRecovery"
# 3) 局内时钟（顺带确认 setTime 是否 sync）
javap -p -cp libs\star_rail_express-4.5.0.jar io.wifi.starrailexpress.cca.SREGameTimeComponent
# 4) 杀手阵营/职业数据（确认 getRole/isKillerTeam 名字）
javap -p -cp libs\star_rail_express-4.5.0.jar io.wifi.starrailexpress.cca.SREGameWorldComponent | findstr /i "getRole isKillerTeam"
# 5) 体力访问器（确认两个方法名）
javap -p -cp libs\star_rail_express-4.5.0.jar io.wifi.starrailexpress.util.PlayerStaminaGetter
```

如果第 1 条的输出里 `getMaxSprintTime` 是 `static` 或参数不是 `Player`，**回调参数改用
`@Coerce Object player`**（Mixin 允许以超类型收参，见 AGENTS「回调参数逐字相等」条目的 `@Coerce` 例外），
并在回调里自行 `instanceof Player` 判定；返回类型若为 `int` 则 `CallbackInfoReturnable<Integer>`。

### 5.3 明确未核实、且会影响方案的点

| 项 | 现状（U） | 影响 | 处置 |
| --- | --- | --- | --- |
| `SRERole#getMaxSprintTime(Player)` 的**参数类型** | 只知道"能收 ServerPlayer" | 回调签名写错 = **启动即崩** | 用 `@Coerce Object` 兜住；D 跑 javap 确认后落地 |
| 宿主**客户端**是否也用 `getMaxSprintTime` 算体力条上限 | 未见证据 | HUD 可能只显示数值不显示比例 | 备用方案 C（§7），先实测 |
| `ModEffects.getStaminaCapacityMultiplier` 是否在"上限"路径里 | 只见我们在用 | 若只用于恢复速度，则钩它无效 | 方案 A 降级到 B/C |
| `ServerMessageEvents.ALLOW_CHAT_MESSAGE` 是否在 `fabric-api 0.116.13` 里 | 本仓库没用过 | 编译期即可发现 | 编译失败 → 换 mixin（§6 备选行） |
| `ClientboundSoundPacket` 构造（"只缩范围不降响度"用） | 没用过 | 仅影响 §4-12 的完美方案 | 不做，走音量折算 |

---

## 6. Mixin / 注入清单（含描述符与风险）

> 项目 `injectors.defaultRequire = 0`（两份配置都是），**目标找不到是静默的**；
> 改完必须跑 `python -X utf8 tools\mixin_inject_audit.py`（它会按 Mixin 规则算回调应有签名）。

| # | Mixin 类（文件） | 目标（`@Mixin`） | 方法 / 描述符 | 回调签名 | 端 | `@Unique` | 备注 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| M1 | 改 `JudasEyeHeightMixin`（main） | `net.minecraft.world.entity.player.Player` | `getDefaultDimensions` / `(Lnet/minecraft/world/entity/Pose;)Lnet/minecraft/world/entity/EntityDimensions;`（**建议写全**，现在只写方法名） | `(Pose, CallbackInfoReturnable<EntityDimensions>)` | **两端** | 否 | 只改返回值里的 eyeHeight 数值；`RETURN` + `cancellable` |
| M2 | **新** `JudasStaminaCapMixin`（main） | `io.wifi.starrailexpress.api.SRERole`，**`remap = false`** | `getMaxSprintTime` / `(Lnet/minecraft/world/entity/player/Player;)I` —— **(U) 参数类型待 javap** | `(@Coerce Object player, CallbackInfoReturnable<Integer>)` | **两端**（main 源集的 mixin 在客户端也应用） | 否（纯查表） | `RETURN` + `cancellable`；**返回类型 int 已确证**；参数写错会崩，`@Coerce` 兜底 |
| M3 | **新** `JudasSkinMixin`（client） | `net.minecraft.client.player.AbstractClientPlayer` | `getSkin` / `()Lnet/minecraft/client/resources/PlayerSkin;` | `(CallbackInfoReturnable<PlayerSkin>)` | 客户端 | 否 | `HEAD` + `cancellable`；`priority = 1500`（PigBo 2000 / 其它 1000） |
| M4 | **备选** `JudasChatBlockMixin`（main，仅在 §4-11 的 Fabric 事件不可用时启用） | `net.minecraft.server.network.ServerGamePacketListenerImpl` | `handleChat` / **(U)** 具体描述符 | `(ServerboundChatPacket, CallbackInfo)` | 服务端 | 否 | 先跑 `javap`；本方案默认**不写** |

**不需要新 mixin 的部分**：§4-8（渲染逻辑，`RenderSystem` 调用即可）、§4-9/§4-10（客户端 tick 事件 + 粒子）、
§4-11（Fabric 交互事件）、§4-13（`finishShadow` 纯 Java）、§4-15（服务端逻辑）。

**没有 `@ModifyConstant` / `@ModifyArg` / `@ModifyVariable`** —— 本方案刻意避开这三类，
因为它们不做签名核对、常量类型漂移会静默失效（`KnifeItem#getKnifeTarget` 的 double/float 前科）。
如果后续有人想用 `@ModifyConstant` 改体力数值常量，**必须先 `javap -c` 抄 `ldc*` 那一行**。

**注册**：
- M1 已登记（`mozzarella.mixins.json:53`），只改代码。
- **改** `src/main/resources/mozzarella.mixins.json` 的 `mixins` 数组加 `"JudasStaminaCapMixin"`（+ 可选 `"JudasChatBlockMixin"`）。
- **改** `src/client/resources/mozzarella.client.mixins.json` 的 `client` 数组加 `"JudasSkinMixin"`。

---

## 7. 体力上限削减：三条路对比与跨局清理

| 方案 | 钩子 | 优点 | 缺点/风险 | 结论 |
| --- | --- | --- | --- | --- |
| **A** `ModEffects.getStaminaCapacityMultiplier` | 宿主静态方法，`RETURN` 乘 `(1-pct/100)` | 一行覆盖"所有用这个倍率的地方"，两端共享 | 若该方法只用于"恢复速度"而非"上限"，**静默无效**；返回值 **float？int？未核实** | 备选 |
| **B** `SRERole#getMaxSprintTime(Player)` | 宿主逐玩家 getter，`RETURN` 缩放 int | **返回类型已确证是 int**；带玩家参数 ⇒ 天然逐人；宿主 `TonoHannaFloat` 就是拿它算上限（"与宿主 PlayerEntityMixin 同一口径"），说明它就在上限路径上 | 参数类型未核实（`@Coerce` 兜）；若宿主把该值缓存在别处则不生效；`Integer.MAX_VALUE` 哨兵会被缩放（受害者不会是杀手，风险低） | **首选** |
| **C** 服务端每 tick 钳制 + `StaminaS2CPacket` + 客户端 HUD 覆写 | 只动我们自己的代码 | 零宿主签名风险 | 客户端 HUD 的比例仍需改渲染；工作量大、易与宿主 UI 打架；"体力上限"在别处（如疾跑判定）仍按老上限 ⇒ 语义不完整 | 兜底 |

**决定**：先做 **B**；D 报告 G1 实测不生效（被噬影者体力条上限没变）时，切 **A**；再不行才退 **C**，
并在 `版本调整记录.md` 里如实写明"降级实现"。

**跨局清理（三处，缺一不可）**：
1. `JudasShadow.reset(level)`（`OnGameStarted`）：清 `marks` + `JudasMarkDebuff.clearAll(level)`。
2. **新增** `OnGameEnd.EVENT` 注册 → `JudasMarkDebuff.clearAll(level)`（结算界面期间不残留）。
3. 客户端：`JudasMarkSyncPayload(target,0)` 广播（reset 时发）+ `JudasShadowClientState.clear()`（断线已有）。
   另外 M2 的勾子只读这两张表，表清空 = 上限自动恢复，**不需要持久化任何状态**。

---

## 8. lang 键清单（中文最终稿由用户定，这里只给建议值）

> 规矩提醒：**值里不能出现裸 ASCII 双引号**（用「」或 `\"`）；中英键集合必须一致（`node tools\check_lang.js`）。
> 新增键走 `tools\gen_zhedit.ps1 -NewKeys`（**只动新键稿**）→ 用户填 → `apply_zhedit.ps1 -NewKeys` 合并；
> **不要**跑不带参数的 `gen_zhedit.ps1`（会整份重写主编辑稿，无护栏）。

### 8.1 修改现有键（建议稿）

**zh_cn**（`\n` 在 JSON 里是转义，下面按"显示效果"排版）

1. `announcement.star.role.tainted_judas` → `噬影者`
2. `announcement.star.goals.tainted_judas` → `遁入暗影，吞噬影子`
3. `info.screen.roleid.tainted_judas`（建议稿，约 16 行，比现稿短一半）：
```
§c§l杀手阵营§r

§6主动技能【遁影】§r§2（冷却：${judasBayonetCooldownSeconds} 秒，随战况浮动）§r
 · 手持§b「暗仪刺刀」§r时，长按 [${key:use}] 或点按 [${key:ability}] 进入§d<遁影状态>§r。
 · 松开 [${key:use}] 或再次点按 [${key:ability}] 退出§d<遁影状态>§r，并进入冷却。

§d<遁影状态>§r
 · 化作暗影：模型消失、无碰撞体积、移动速度提升并强制疾跑；仅命中暗影才能造成伤害。
 · 接触他人的影子即可§d<噬影>§r；正在被§d<噬影>§r的玩家无法进行任何行动，亦无法说话与使用物品。
 · 初始持续 ${judasBayonetChargeSeconds} 秒，每§d<噬影>§r 1 位玩家延长 0.5 秒。
 · 解除时，打开半径 ${judasShadowOpenDoorRadius} 格内所有未上锁的门。

§d<噬影>§r
 · 目标逐渐虚弱：第 1 次永久缓慢 I、体力上限降低 ${judasMarkStaminaPenaltyPercentPerMark}%；第 2 次缓慢 II、上限降低至 ${judasMarkMaxStaminaPenaltyPercent}%。
 · 被§d<噬影>§r ${judasMarksToKill} 次的玩家死亡；有护盾者改为消耗全部层数击碎护盾。
 · 杀手阵营与杀手方中立阵营不会被§d<噬影>§r；再补 1 次即致死的玩家在噬影者的直觉中显示为黄色。
 · 单次遁影§d<噬影>§r人数少于 ${judasCooldownFewThreshold} 人时冷却缩短，多于 ${judasCooldownManyThreshold} 人时冷却延长；场上没有其他杀手时冷却缩短。

§7持有§b「长子名分」§r：§r
 · 遁入暗影时，半径 ${judasBirthrightBlindRadius} 格内的其他玩家陷入失明。
 · 每§d<噬影>§r 1 位玩家，本局游戏时间增加 ${judasBirthrightMarkTimeBonusSeconds} 秒。

——
职业设计：三四丶

——
§7相关配置：§r
<遁影状态>期间强制开启疾跑：${judasShadowForceSprint}
<遁影状态>期间屏幕边框变红：${judasShadowBorderEnabled}
<遁影状态>期间显示受击判定箱：${judasShadowHitboxDebug}
<遁影状态>结束后施加失明：${judasBlindEnabled}
<遁影状态>结束后施加黑暗：${judasDarknessEnabled}
<遁影状态>结束后打开附近未上锁的门：${judasShadowOpenDoors}
<遁影状态>结束后，无碰撞体积延迟结束：${judasShadowNoCollideLinger}§r
```
（署名段与「相关配置」段保留；`——` 分隔符沿用。若用户嫌长，可整段删掉「相关配置」。）

4. `info.screen.roleid.tainted_judas.simple`（建议稿）：
```
§c§l杀手阵营§r
§6主动技能【遁影】§r§2（冷却：${judasBayonetCooldownSeconds} 秒，随战况浮动）§r
 · 手持§b「暗仪刺刀」§r，长按 [${key:use}] 或点按 [${key:ability}] 进入§d<遁影状态>§r。
§d<遁影状态>§r
 · 化作暗影，模型消失，强制疾跑，无碰撞体积，仅命中暗影时才会受到伤害。
 · 接触他人影子即可§d<噬影>§r，被§d<噬影>§r者无法行动、说话与使用物品。
 · 每§d<噬影>§r 1 位玩家延长 0.5 秒；解除时打开 ${judasShadowOpenDoorRadius} 格内未上锁的门。
§d<噬影>§r
 · 每§d<噬影>§r 1 次，目标永久缓慢且体力上限降低；${judasMarksToKill} 次死亡，护盾会代替层数被击碎。
§7持有§b「长子名分」§r：遁影时 ${judasBirthrightBlindRadius} 格内玩家失明，每§d<噬影>§r 1 人本局时间 +${judasBirthrightMarkTimeBonusSeconds} 秒。§r
```
5. `item.mozzarella.shadow_bayonet.desc` → 末尾加一行：
   中文：`长按右键遁入暗影。\n期间穿过其他玩家可施加噬影。\n手持暗仪刺刀时，「噬影者」将被暗影裹身，他人无法看出自己的原貌。`
   英文：`Hold right-click to slip into shadow, up to %ss.\nPass through others to inflict Devour.\nWhile held, the Shadow Devourer is cloaked in shadow and others cannot see his true appearance.`
6. `item.mozzarella.birthright.desc`（去掉 2 层与黑烟）：
   中文：`持有即生效：接触范围更大、遁影时附近玩家失明、每噬影 1 人本局时间增加 10 秒。`
   英文：`Passive while held: wider contact range, nearby players are blinded while you are shadowed, and each Devour adds 10s to the round timer.`
7. `subtitles.mozzarella.judas_mark`：中文 `噬影缠身`；英文 `Shadow devours`。
8. `text.autoconfig.mozzarella.category.judas` → `噬影者` / `Shadow Devourer`。

### 8.2 术语替换（`暗影标记` → `噬影`）

| 键 | 现值（中） | 建议 |
| --- | --- | --- |
| `message.mozzarella.judas.marked` | 你受到暗影沾染（%1$s / %2$s） | 你被噬影（%1$s / %2$s） |
| `message.mozzarella.judas.shield_broken` | 暗影吞噬你的护盾 | 噬影吞噬你的护盾 |
| `message.mozzarella.judas.broke_shield` | 暗影吞噬 %s 的护盾 | 噬影吞噬 %s 的护盾 |
| `message.mozzarella.judas.ally_kill_bounty` | 被标记的 %1$s 死于同伙… | 被噬影的 %1$s 死于同伙… |
| `text.autoconfig.mozzarella.option.judasMarksToKill` | 暗影标记：致死层数 | 噬影：致死层数 |
| `…judasMarksToKill.@Tooltip` | 累计多少层暗影标记后致死… | 累计多少层噬影后致死… |
| `…judasAllyKillCoin.@Tooltip` | 身上还有暗影标记的人… | 身上还有噬影的人… |
| `…judasSmokeSeconds/Radius`（@Tooltip） | 见 §4-15a | 加一句"（已不再生效）" |
| `…judasBirthrightMarksToKill`（名称+@Tooltip） | 长子名分：致死层数 | 加一句"（已不再生效）" |
| `info.screen.roleid.*` 两键 | 多处 | 见 8.1 建议稿 |
| en（可选同步） | `Shadow Mark` / `marks` | `Devour` / `Devours` |

**代码注释**里的旧名（`JudasShadow.java` 多处、`MozzarellaClient.java:1456,1578` 等）保留 —— 需求允许。

### 8.3 新增配置键（中英各 2 条：`option.X` 与 `option.X.@Tooltip`）

| 字段 | 中文名（≤12 字） | 中文 tooltip（三段式） | 英文名 / tooltip 要点 |
| --- | --- | --- | --- |
| `judasShadowEyeHeightPercent` | 遁影：视角高度 | 遁影期间视线高度相对站姿的百分比。\n受击判定箱保持贴地不变。\n范围：10~100。默认：75。 | "Shadow: eye height (%)" |
| `judasShadowOccludedByWalls` | 遁影：影子被遮挡 | 遁影影子是否被墙体遮挡。\n开：被墙挡住时不绘制。\n关：可隔墙看到影子。\n默认：开。 | "Shadow: occluded by walls" |
| `judasShadowTrailEnabled` | 遁影：拖尾 | 遁影期间是否在身后留下暗影拖尾。\n默认：开。 | "Shadow: trail" |
| `judasShadowTrailDensity` | 遁影：拖尾密度 | 每刻沿移动轨迹生成的粒子数。\n范围：1~12。默认：4。 | "Shadow: trail density" |
| `judasCaptiveParticlesEnabled` | 噬影：禁锢粒子 | 被噬影的玩家脚下是否持续生成黑色粒子。\n默认：开。 | "Devour: captive particles" |
| `judasCaptiveParticleRate` | 噬影：粒子密度 | 每刻为每名被噬影者生成的粒子数。\n范围：0~8。默认：2。 | "Devour: captive particle rate" |
| `judasCaptiveBlockChat` | 噬影：禁止说话 | 被噬影期间是否禁止发送聊天消息。\n默认：开。 | "Devour: mute captives" |
| `judasCaptiveBlockItems` | 噬影：禁止用物 | 被噬影期间是否禁止使用物品与攻击。\n默认：开。 | "Devour: block item use" |
| `judasSoundRangeBlocks` | 遁影：音效半径 | 遁影三个事件音的传播半径（格）。\n实际响度按半径÷16 折算。\n范围：1~32。默认：8。 | "Shadow: sound radius (blocks)" |
| `judasCooldownDynamicEnabled` | 冷却：动态调整 | 遁影冷却是否随战况浮动。\n默认：开。 | "Cooldown: dynamic" |
| `judasCooldownFewThreshold` | 冷却：人数下限 | 本次噬影人数少于该值时缩短冷却。\n范围：1~10。默认：3。 | "Cooldown: few-victim threshold" |
| `judasCooldownManyThreshold` | 冷却：人数上限 | 本次噬影人数多于该值时延长冷却。\n范围：1~10。默认：4。 | "Cooldown: many-victim threshold" |
| `judasCooldownFewVictimsSeconds` | 冷却：人数过少减免 | 人数少于下限时缩短的秒数。\n范围：0~60。默认：5。 | "Cooldown: few-victim bonus (s)" |
| `judasCooldownManyVictimsSeconds` | 冷却：人数过多追加 | 人数多于上限时延长的秒数。\n范围：0~60。默认：5。 | "Cooldown: many-victim penalty (s)" |
| `judasCooldownSoloKillerSeconds` | 冷却：独狼减免 | 场上没有其他杀手时缩短的秒数。\n范围：0~60。默认：5。 | "Cooldown: lone-killer bonus (s)" |
| `judasMarkSlowEnabled` | 噬影：虚弱缓慢 | 被噬影者是否永久获得缓慢。\n默认：开。 | "Devour: slowness" |
| `judasMarkStaminaPenaltyPercentPerMark` | 噬影：每层削体力 | 每层噬影削减的体力上限百分比。\n范围：0~50。默认：20。 | "Devour: stamina cap cut per layer (%)" |
| `judasMarkMaxStaminaPenaltyPercent` | 噬影：削减上限 | 体力上限削减的最大百分比。\n范围：0~100。默认：40。 | "Devour: max stamina cap cut (%)" |
| `judasBirthrightBlindEnabled` | 长子：失明光环 | 持有长子名分且遁影时，附近玩家是否失明。\n默认：开。 | "Birthright: blindness aura" |
| `judasBirthrightBlindRadius` | 长子：失明半径 | 失明光环的作用半径（格）。\n范围：0~32。默认：15。 | "Birthright: blindness radius (blocks)" |
| `judasBirthrightBlindSeconds` | 长子：失明时长 | 每次刷新给予的失明秒数。\n范围：1~10。默认：2。 | "Birthright: blindness refresh (s)" |
| `judasBirthrightBlindIncludeKillerTeam` | 长子：失明含同伙 | 失明是否也作用于杀手阵营与杀手方中立。\n默认：关。 | "Birthright: blindness hits allies" |
| `judasBirthrightMarkTimeBonusSeconds` | 长子：噬影加时 | 每噬影 1 位玩家增加的本局时间（秒）。\n范围：0~60。默认：10。 | "Birthright: round-time bonus per Devour (s)" |
| `judasSkinReplacementEnabled` | 外观：持刀换肤 | 手持暗仪刺刀时是否替换为「里犹大」皮肤。\n默认：开。 | "Skin: bayonet disguise" |

另加 1 条消息键（§4-11 用）：`message.mozzarella.judas.captive_mute` →
中文 `无法行动` / 英文 `You cannot act`（如需提示；也可不新增、静默拦截）。

---

## 9. 分片建议（4 片，**顺序 S1 → S2 → S3 → S4**）

> 每片单独 `gradlew build` 可过；片间共享符号在表里标明"谁先写、谁依赖"。

### S1 — 文本、资源与配置（前置片，其它片都依赖它）
- 范围：需求 **1、2、3、4、7** + **5 的资源/文案部分** + **16 的全部配置字段与 lang**。
- 文件：
  - `src/main/java/com/mozzarella/config/MozzarellaConfig.java`（judas 段：新增 **24** 个字段 + 3 个 `@Deprecated` 标注）
  - `src/main/resources/assets/mozzarella/lang/zh_cn.json`、`en_us.json`（§8 全部键）
  - `src/main/resources/assets/mozzarella/models/item/shadow_bayonet.json`
  - `src/main/resources/assets/mozzarella/textures/entity/judas/tainted_judas.png`（**字节级复制**附件）
- 输出符号：**全部 `judasXxx` 配置字段**（S2/S3/S4 都读它）。
- 验收：`node tools\check_lang.js`（中英键集合一致）、`ConvertFrom-Json` 通过、`gradlew build` 通过。
- ⚠️ 新增键先跑 `tools\gen_zhedit.ps1 -NewKeys` 并**把键名+提示交给用户**；中文由用户定稿。

### S2 — 遁影形态与视听（依赖 S1 的配置字段）
- 范围：需求 **5（代码）、6、8、9、10、12**。
- 文件：`mixin/JudasEyeHeightMixin.java`（改）、`client/JudasShadowRenderer.java`（改：深度测试 + 拖尾 + 禁锢粒子）、
  `client/JudasShadowTrail.java`（新）、`client/JudasSkin.java`（新）、`client/mixin/JudasSkinMixin.java`（新）、
  `network/JudasShadowStatePayload.java`（改：`captives`）、`role/JudasShadowClientState.java`（改：captive 表）、
  `client/MozzarellaClient.java`（注册 trail + payload 落表）、`role/JudasShadow.java`（改：`playBayonetSound` 半径、
  `broadcastState` 带 captives）、两份 mixins json。
- 引入符号（后续片会用）：`JudasShadow.isCaptive(ServerPlayer)`（S3 依赖）、`JudasShadowClientState.isCaptive(UUID)`。
- 验收：`mixin_inject_audit.py`（M1/M3 签名）、进游戏看影子/拖尾/皮肤。

### S3 — 禁锢与噬影层数 debuff（依赖 S1 配置 + S2 的 `isCaptive`）
- 范围：需求 **11、14**。
- 文件：`role/JudasCaptiveLock.java`（新）、`role/JudasMarkDebuff.java`（新）、
  `mixin/JudasStaminaCapMixin.java`（新）+ `mozzarella.mixins.json`、
  `role/JudasShadow.java`（改：`addMark` 调 debuff、`syncMarks` 补发本人、`reset` 清理、`freeze/holdFrozen` 不动）、
  `MozzarellaMod.java`（注册 `JudasCaptiveLock` + `OnGameEnd` 清理）。
- 依赖 S2：`isCaptive`。依赖 S1：`judasMark*` 配置。
- 验收：被禁锢时不能说话/用物品；体力条上限随层数下降（**G1 关键实测点**）。

### S4 — 冷却与长子名分（依赖 S1 配置 + S3 的 `JudasMarkDebuff.clear`）
- 范围：需求 **13、15**。
- 文件：`item/ShadowBayonetItem.java`（改 `finishShadow`）、`role/JudasShadow.java`（改：`victimCount`、
  `dynamicCooldownSeconds`、删黑烟、`addMark` 恒定阈值 + 加时、失明光环、`@Deprecated` 字段的引用清理）、
  `client/MozzarellaClient.java`（改 `judasInstinctColor` 恒定阈值）、`item/BirthrightItem.java`（注释）。
- 验收：单次噬影 0/3/5 人与"独狼"四种组合的冷却数值；失明光环；+10 秒时钟。

**共享符号表**

| 符号 | 引入片 | 消费片 |
| --- | --- | --- |
| 全部 `judasXxx` 新配置字段 | S1 | S2 / S3 / S4 |
| `JudasShadowStatePayload.captives` + `JudasShadowClientState.isCaptive` | S2 | （S2 自用；S3 服务端另有 `JudasShadow.isCaptive`） |
| `JudasShadow.isCaptive(ServerPlayer)` | S2 | S3 |
| `JudasMarkDebuff.clearAll(ServerLevel)` | S3 | S4（`addMark` 致死/破盾时调用）+ `reset` |
| `JudasShadow.victimCount/dynamicCooldownSeconds` | S4 | — |

`JudasShadow.java` 会被 S2/S3/S4 依次改：**必须按序、不要并行**（同文件分片并行会互相覆盖）。

---

## 10. D 阶段的构建与验证步骤

### 10.1 先用 javap 把 §5.2 跑完
把输出贴进汇报；`getMaxSprintTime` 的参数类型决定 M2 回调的写法。

### 10.2 构建（用项目自己的 wrapper）
```
mc_gradle: projectDir=C:\MinecraftMods\Mozzarella  task=build  args=["--no-daemon"]  timeoutMs=1800000
```
- JDK 21 由 foojay/环境提供；本机按 AGENTS 是 `JAVA_HOME=D:\Java\Java 21`。若 `mc_gradle` 报 Java 版本错，
  那是**环境问题**，如实报告，不要改代码绕过。
- 首次构建含依赖下载，给足 30 分钟；增量构建 2~5 分钟。

### 10.3 四项只读审计（全跑）
```
node tools\check_lang.js
python -X utf8 tools\host_ref_audit.py build\libs\mozzarella-<新版本>.jar
python -X utf8 tools\mixin_target_audit.py
python -X utf8 tools\mixin_inject_audit.py
```
- **`mixin_inject_audit.py` 是硬门槛**（本次新增 M2/M3，M1 改了注入点）。
- `host_ref_audit.py` 基线是 1756 条 0 缺失；本次若删了 `CreateClientSmokeAreaPacket` 引用，条数会**略降**，
  这是预期的（不是回归）。
- 另跑 `javap -v -p -cp build\libs\mozzarella-<ver>.jar com.mozzarella.mixin.JudasStaminaCapMixin`，
  确认 `remap = false` 的宿主名（`SRERole` / `getMaxSprintTime`）**没有被 Loom 改名**，
  而 MC 参数类型是 `net/minecraft/...`。

### 10.4 进游戏实测清单（写进汇报，逐条勾）
G1 被噬影者：缓慢 I→II、**体力条上限肉眼可见变短**（M2 是否生效的判据）。
G2 被噬影者：不能聊天、不能右键用物品、不能攻击；解除遁影后立刻恢复。
G3 被禁锢者脚下有黑粒子，解除后立刻停。
G4 遁影：第三人称有拖尾；躲在墙后时别人看不到地上的影子；站开阔处能看见。
G5 视角高度：遁影时视线变矮；**判定箱仍是贴地 0.6**（开 `judasShadowHitboxDebug` 看）。
G6 手持刺刀时皮肤变里犹大（自己与别人都要看），放回背包恢复。
G7 物品栏里刺刀显示为斜放贴图。
G8 冷却：0 人 / 3 人 / 5 人 / 场上只剩自己 四种情况的冷却秒数。
G9 长子名分：无黑烟、2 层不再致死、15 格内失明、每噬影 1 人时钟 +10 秒。
G10 其它职业：随便开两局确认无回归（重点：`getMaxSprintTime` 钩子是否影响别人体力）。

### 10.5 交付流程（照 AGENTS 三节）
`mod_version` 末位 +1 → `clean build` → 本体 + sources jar 两处复制 → `_archive/commit_msg_*.txt`
→ `git add <具体路径>`（**别 `git add -A`**）→ commit → 追记 `版本调整记录.md`（LF 行尾）→ amend。

---

## 11. 风险清单

| # | 风险 | 触发方式 | 处置 |
| --- | --- | --- | --- |
| R1 | **mixin 回调签名差一个字 → 启动即崩**（不是静默） | M2 的参数类型写错（`Player` vs `LivingEntity`） | 参数用 `@Coerce Object`；D 先 javap；构建后跑 `mixin_inject_audit.py` |
| R2 | **`defaultRequire = 0` 下目标漂移是静默的** | M1 方法名/描述符在 4.5.0 变了 | M1 描述符写全 + `require = 1`；跑 `mixin_target_audit.py` |
| R3 | `@ModifyConstant` 常量类型（double/float）漂移 | 本方案**不用**这三类 | 若未来要用，先 `javap -c` 抄 `ldc*` |
| R4 | **lang 值里出现裸 ASCII 双引号 → 整个文件解析失败** | §8.1 新文案里的「噬影者」引号 | 一律用「」；改完 `ConvertFrom-Json` + `check_lang.js` |
| R5 | **不要删未跟踪文件/既有素材** | `textures/item/shadow_bayonet.png` 换引用后"看着没用" | 保留；只增不删 |
| R6 | **不要跑会整份重写用户稿的生成器** | `tools\gen_zhedit.ps1`（无护栏）、`playtext*.py` | 只用 `gen_zhedit.ps1 -NewKeys`；并先问用户是否在改稿 |
| R7 | 体力上限钩子不生效（宿主在别处缓存 cap） | G1 实测失败 | 降级 A → C（§7），并在版本记录里写明 |
| R8 | `getMaxSprintTime` 被宿主当"无限"哨兵比较 | 缩放 `Integer.MAX_VALUE` | 只对"有噬影层数"的玩家缩放；受害者不可能是杀手（噬影跳过杀手阵营） |
| R9 | 皮肤 mixin 与 PigBo/Faker 抢 `getSkin` HEAD | 同一个人同时满足两种条件 | `priority = 1500` + 判据互斥；若被转化者优先属预期 |
| R10 | `ServerMessageEvents` 不存在（Fabric API 版本差异） | 编译失败 | 换 M4 mixin（先 javap）或砍掉"禁止说话"并如实说明 |
| R11 | Sodium/Iris 不调 `WorldRenderEvents` → 自绘影子不出现 | 用户装了渲染优化 | 粒子是兜底（既有设计），拖尾同样走客户端 tick + 粒子，不依赖该事件 |
| R12 | 每 tick 遍历全场玩家（失明光环 / 禁锢续期 / 粒子） | 人数多时开销 | 失明光环按 10 tick 节流；粒子在客户端且已用 `judasCaptiveParticleRate` 限制 |
| R13 | payload 结构变更（`captives`）导致旧版本客户端解析失败 | 只对同版本发布 | 本模组本体+客户端同包发布，无兼容负担；但**不要**在 2.3.0 的旧 jar 与新 jar 混用下测试 |
| R14 | 时钟 +10 秒在大厅/轮抽阶段把 0 抬成 200 | `addMark` 在非对局路径被调 | 守卫 `clock.getTime() > 0` |
| R15 | `judasSmoke*` / `judasBirthrightMarksToKill` 保留成"空转配置" | 用户看到配置项没效果 | tooltip 注明"已不再生效"；要不要彻底删由用户定（§13） |
| R16 | 中文文案被 AI 定稿 | 用户要自己改 | 本方案只给建议稿；走 新键稿 → 用户填 → apply 流程 |

---

## 12. 哪些做不到 / 明显折中（一句话版）

1. **音效"只缩范围、不降响度"做不到**：原版 `playSound` 的可变范围音效把音量当唯一旋钮（半径=音量×16），
   所以"传播范围变小"必然同时变小声；要分离只能逐人发 `ClientboundSoundPacket`（构造签名未核实，本方案不做）。
2. **体力上限削减依赖宿主一个未核实的钩子**（`SRERole#getMaxSprintTime(Player)`）：它是最优解（逐玩家、两端共享、
   就在上限路径上），但若宿主把上限缓存到别处，就只剩"服务端钳制+同步、HUD 只显示数值"的降级形态。
3. **换肤只覆盖玩家模型**：第一人称手部/手持物不在 `getSkin` 语义内；且与 `PigBoSkinMixin`（2000）/`FakerSkinSwapMixin`（1000）
   按优先级共存，一个人只会显示其中一种。
4. **被禁锢者"不能说话"若 Fabric 事件缺失就变成只能拦物品**（会如实汇报，不悄悄砍需求）。

---

## 13. 待用户点头的三件事（不阻塞开工，但会影响文案/手感）

1. `star.story.role.tainted_judas`（路加福音犹大引文）保留还是换？（建议保留）
2. 长子名分失明光环**是否也糊同伙**（杀手阵营）？默认**不糊**。
3. `judasSmokeSeconds/Radius`、`judasBirthrightMarksToKill` 三个配置项：留作"已不再生效"的灰条，还是彻底删（连 lang 一起）？
   默认**留灰条**（避免动用户稿）。
