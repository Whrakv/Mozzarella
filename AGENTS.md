# 项目约定

本文件是给我（AI 助手）读的项目记忆，动手前先看这里。

## 一、中文文本（zh_cn.json）由用户调整

- 文本源：`src/main/resources/assets/mozzarella/lang/zh_cn.json`。**用户的工作副本有两份，都在仓库根**：
  - **`zh_cn-编辑稿.md`**：全部键（1741 个）的编辑稿；
  - **`zh_cn-新键稿.md`**：**只装新键**（第 240 项起，用户 2026/10/1 的口径）。
- **我只负责**：新增 lang 键、把键接进代码、以及每次更新 `zh_cn.json` 时**告知用户需要编辑哪些键**
  （列出键名 + 提示该写什么）。**不替用户改中文文案。**
- **格式（第 240 项改版，最简纯文本）**：一行 `### 键名`，**它下面的文字就是这个键的值**——
  真实换行＝游戏里的换行，可以多行、可以有空行。没有代码围栏、没有折行标记（旧的 `\` 与 76 列折行已废除）、
  没有 `---` 分隔。解析时**只有键名真的存在于 json 才算键名行**，所以值里出现 `### xxx` 也不会被误判。
- 用户在值里**只写纯文本**；需要转换时他会**在值的第一行写一句要求**（如「职业介绍，首行阵营色」
  「按键写成 {key:技能键}」「淡灰不要斜体」），**转换由我做**（补 `§` 色码、把"G 键/C 键/右键"
  换成 `${key:...}`、把配置项名换成配置键等）——这是第 240 项明确的长期分工。
  ⚠️ **转换时必须把那一行批注删掉**：它是写给我们的，留在值里会原样显示到游戏里。
- 流程：
  - **用户改完主编辑稿交回** → `powershell -NoProfile -ExecutionPolicy Bypass -File tools\apply_zhedit.ps1`
    （想先核对加 `-DryRun`）。脚本会先核对**键名集合与 json 完全一致**，不一致就拒绝写入并列出缺哪些键；
    写之前打印"哪些键的值变了"。
  - **本版本又冒出新键**（2.0.0 之前难免）→ 跑
    `tools\gen_zhedit.ps1 -NewKeys`：**只生成/更新 `zh_cn-新键稿.md`，主编辑稿一个字都不动**；
    用户填完新键稿 → `tools\apply_zhedit.ps1 -NewKeys` 把这些键**按原位置**并进 json（其它键不动）。
  - **只有需要整体重排时才**跑不带参数的 `tools\gen_zhedit.ps1`（会整体重写主编辑稿）。
- 自查（改过 lang 后必跑）：`node tools\check_lang.js`（中英键集合 / 键数），
  以及 `tools\apply_zhedit.ps1 -DryRun`（应打印 `ROUND TRIP OK`——这是编辑稿与 json 完全一致的意思）。
- 编辑稿开头的说明来自模板 `tools\zhedit_header.md`（主稿）与 `tools\zhedit_newkeys_header.md`（新键稿）；
  要改说明改模板（重新生成会覆盖编辑稿头部）。
- **三个脚本必须保持纯 ASCII 源码**：PowerShell 5.1 会把无 BOM 的 `.ps1` 按 ANSI 读，
  源码里写中文会直接解析失败；文件名里的中文用码点拼（形如 `[char]0x7F16`）。
  中文只允许出现在 `.md` 模板里（用 `[System.IO.File]::ReadAllText(path, UTF8)` 读）。
- 文本规范见 `docs/文本风格规范.md`。不要再维护排版稿或第二份副本。
- ⛔ **用户在手改稿子时，绝不运行"整份重写"的生成器**（2026/10/2 连踩两次，把用户改了一半的
  《校对稿/01-职业.md》整份盖掉）：
  - 会整份重写稿子的：`tools\playtext_review.py`（校对稿 5 份）、`tools\playtext.py gen`（游玩/物品/提示稿）、
    `tools\gen_zhedit.ps1`（编辑稿 / 新键稿）。
  - **`playtext_review.py` 与 `playtext.py` 现在有护栏** `tools\draftguard.py`：磁盘上的稿子既不是
    我们上次写下的、也不是这次要写的内容时，**拒绝覆盖**并打印"这份稿子被手改过"；
    确认要覆盖才加 `--force`。`gen_zhedit.ps1` **没有护栏**，更别乱跑。
  - 判定口径：`tools\.draftguard.json` 记着每次写下的内容哈希（比之前统一把行尾归一成 `\n`）。
  - 真被盖了怎么救：**VS Code 本地历史**在 `%APPDATA%\Code\User\History\<hash>\`——
    `entries.json` 里 `resource` 指向本仓库、`entries[]` 每项是一次保存（文件名 + 毫秒时间戳），
    最后一项就是用户最后一次保存的版本（先整份 `copy` 出来再动仓库）。MarkText 的缓冲区在
    `%APPDATA%\marktext\editorStates\*_editor_buffer_store.json`（旧路线）。
- `en_us.json` 不是必须同步，但**新增键时两边都加**。
- **待办（用户 2026/10/1 的口径）**：这一批之后**基本不再有新键**。等用户把游戏内"更新公告"
  （`assets/mozzarella/texts/update_logs.md`，`/mzrl:news`）统一更新完，再把 `en_us.json` 里
  **目前仍是中文**的那批条目（里恩的职业介绍、物品工具提示、字幕、死因、部分预览提示等）
  统一英译，并重新核对中英键集合一致。在那之前不用管它们。
- **ID 系统正在重构，别擅自动它**（用户 2026/10/1）：用户说现实现"太多了、和预期不一致"，
  会**从 0 开始逐条口述需要哪些部分**。需求清单累积在 **`docs/ID系统-重构需求.md`**——
  用户每说一条就追加进去（编号 `ID-N`），**他没说"开始做"之前不要改 `/mzrl:id` 的代码**，
  也不要把第 217 / 232 轮的旧口径当成最终口径。

## 二、版本调整记录

- `版本调整记录.md`（仓库根）记录每个版本做了什么，格式见文件内「固定格式」一节：
  一版一节，表格 `# | 分类 | 调整内容 | 状态`，状态符号 √ / ○ / × / ? / 空。
- **分工（用户已确认）**：每轮发版后由我按固定格式预备一节——`版本号 · 日期 · 一句话主题` + 改动项，
  「调整内容」写结果、不写过程；**「状态」列一律留空**，等用户实测后自己填 √ / ○ / × / ?。
  新版本追加在文件末尾（按版本升序，不插到最前面）。日期用系统当天日期。
- 只改文档与工具、没动代码与资源的轮次不新开版本号：改动项并入当前版本那一节，
  并在节末补一行 `- 说明：…只改文档与工具，jar 未重建…`。
- ⚠️ **追加这一节时必须写成 LF（和库里的存储一致）**（2026/10/14 踩到）：仓库开着
  `core.autocrlf=true`（库内存 LF、工作区 CRLF），而这个文件在库里是 LF —— 而 git 有一条
  "index 里没有 CRLF、工作区却有"的**往返保护**：这种情况下它**不做转换**，于是工作区那份 CRLF
  会被原样存进库，提交里就冒出"整份 4391 行重写"的假 diff（当轮 2.1.0-alpha.2 真发生了，
  用 `git commit --amend` 修掉：把文件整份归一成 LF 再 add，diff 立刻回到 26 行）。
  安全写法：读进来 `\r\n`→`\n`、写完保持 LF；**别在同一个文件里混着写 CRLF 和 LF**（更早那轮就是混了：
  正文是 CRLF、我追加的那段是 LF）。

## 三、交付流程（每轮改动都照此走）

1. 改代码后构建：`$env:JAVA_HOME='D:\Java\Java 21'; .\gradlew.bat clean build --no-daemon`。
2. `gradle.properties` 的 `mod_version` 末位 +1（旧的 1.13.2.NN → NN+1）。
3. 生成的 `build\libs\mozzarella-<版本>.jar` **连同 `mozzarella-<版本>-sources.jar`** 一起复制到
   `F:\Mozzarella\发布\` 与 `F:\Mozzarella\Mozzarella\发布\`；上一版的这两个文件一起移到两处
   `_archive\旧版发布\`。**源码 jar 是 GPL 的硬要求，不能只发本体**（见下"授权"）。
4. 提交说明写进 `_archive/commit_msg_<版本末段>.txt`，然后 `git add -A && git commit -F <该文件>`。
   - 版本调整记录那一节的末尾追加通常在这之后做；本仓库没有远端，追记完可以直接
     `git add 版本调整记录.md && git commit --amend --no-edit` 合进同一个提交（历史上一版一提交）。
5. 汇报：改动文件、jar 路径／字节数／sha256 前缀、提交号、工作区是否干净。

### 发布前的四项检查（都只读、不改仓库）

- `node tools\check_lang.js`：中英键集合差异与键数。**动过 lang 就必须跑。**
- `python -X utf8 tools\host_ref_audit.py build\libs\mozzarella-<版本>.jar`：把产物里对宿主包
  （`io/wifi`、`org/agmas`、`net/exmo`）的**每一条成员引用连父类链**拿到运行期宿主 jar 里核对。
  **2026/10/16 起宿主是 `4.5.0`**：`sre_version=4.5.0`，`libs\star_rail_express-4.5.0.jar` 与
  `发布\star_rail_express-4.5.0.jar` 逐字节相同（21,677,925 字节，sha256 `0E77AF9E4C1C2577…`，
  4585 个类），**两边都是我们自己从 `F:\Mozzarella\StarRailExpress-master-NEW`（用户 2026/10/16 换上的新源码）
  本地构建出来的**（这份是**第二次**构建：第一次 `E61B3CC6…` 进游戏启动即崩，因为宿主源码里
  新增的 `CommandBlockRolePoolMixin` 自己把 `@Inject` 描述符写错了——见下面的新检查项）。构建步骤：
  先按下面的"LFS 坑"把 `libs\` 与 `gradle\wrapper\` 的指针文件补成真文件，再
  `cd StarRailExpress-master-NEW; .\gradlew.bat build` → 产物 `build\libs\starrailexpress.jar` →
  改名成 `star_rail_express-4.5.0.jar` 放进 `Mozzarella\libs\`（编译用）与 `发布\`（运行期核对用）。
  ⚠️ **版本号怎么来**：`StarRailExpressID.modPacketVersion` 这次**没跟着涨**（仍是 `"4.4.5"`，
  源码 `gradle.properties` 的 `mod_version` 也还是 4.4.0，都不能当版本号用）。真正的判据是
  `ModRoles` 里新内容的 `setAddedVersion("4.5")` 标记（14 处；上一版源码里最新是 `"4.4"`）⇒ 这一份是 **4.5**。
  换宿主源码时先跑一次 `setAddedVersion` 分布统计再定版本号。
  检查照跑——它的价值在于"产物引用的宿主成员在运行期 jar 里是否真的存在"。**当前基线：1756 条引用、0 缺失**
  （2.1.0-beta.1，对 4.5.0；对 4.4.5 时是 1755，维蕾塔那一版 1754，换 4.4.5 前的 2.0.2 是 1707）。
  旧的 `star_rail_express-4.4.5.jar`（sha256 `2ACB5303…`）已移入 `_archive\旧版发布\`。
  ⚠️ **宿主源码里的 Git LFS 指针坑**（2026/10/16 换 `StarRailExpress-master-NEW` 时踩到）：
  用户从仓库里拷出来的新源码，凡是 LFS 管的文件都还是**指针文本**（100 多字节，内容以
  `version https://git-lfs.github.com/spec/v1` 开头），`libs\*.jar`（sre-lib / wathe / ratatouille /
  exposure / carpet）与 `gradle\wrapper\gradle-wrapper.jar` 全中招——直接 `gradlew` 会报
  `Invalid or corrupt jarfile … gradle-wrapper.jar`。**做法**：拿旧源码 `StarRailExpress-master` 里的
  同名真文件覆盖回去（指针里写着 `oid sha256:` 与 `size`，逐个核对大小与哈希即可，通常完全一致）；
  `src\main\resources\**\*.ogg` 若也是指针而旧源码没有，就**只能如实报告**（用户得自己 `git lfs pull`），
  那会让宿主 jar 里那几个音效变成文本文件（本次 4.5.0 有 13 个 spear/sword/tomato 音效如此）。
- `python -X utf8 tools\mixin_target_audit.py`：核对全部 mixin 的宿主目标类与 `method=`/`field=` 成员
  是否还在运行期宿主里（`defaultRequire = 0` 下这类漂移是**静默**的）。
- `python -X utf8 tools\mixin_inject_audit.py`（**2026/10/3 那次启动即崩之后补的**）：核对**注入签名**——
  上面那个只核"名字在不在"，核不出签名错（那次就是这么崩的）。它会按 Mixin 自己的规则
  （源码 `CallbackInjector.Callback#checkDescriptor`）算出每个 `@Inject` 回调**应有的签名**再比对，
  另核 `@Redirect` 的被调用成员、`@Overwrite`、`@Shadow`、以及所有 `method="名字(签名)"` 里的**签名**。
  目标类不在类路径里的第三方 mod（EMF 之类）会如实跳过。**改过任何 mixin 就一定要跑**，
  宿主 jar 现在自动取 `发布\` 下版本号最大的那个（**2026/10/10 起不再写死版本号**，写死会拿旧宿主核对、漏掉真实漂移）。
  基线：`@Inject 139 / @Redirect 32 / @Shadow 19 / method= 带签名 82`、0 问题（2.1.0-beta.1，对宿主 4.5.0；
  换 4.4.5 时是 131）。
  ⚠️ **宿主源码里可能有"宿主自己写错描述符"的 mixin**（2026/10/16 的 beta.1 启动即崩就是这条）：
  新增的 `CommandBlockRolePoolMixin` 把 `@Inject` 目标写成 `getAllRoles(IIII…)`（四个 int），
  而同一份源码里的 `SREMurderGameMode#getAllRoles` 开头是**五个** int ⇒ Mixin 在 APPLY 阶段抛
  `InvalidInjectionException: could not find any targets matching …`，那个类一被加载就崩
  （崩溃栈全指向宿主，极容易误判成本模组的锅）。**换宿主源码后必跑**
  `python -X utf8 tools\host_mixin_descriptor_audit.py`：它把宿主源码里所有 mixin 的
  `method="名字(描述符)返回值"` 与宿主类上的 `@At(target="L包/类;…")` 抽出来，逐条到运行期宿主 jar 里核对
  （含 MC 包名的跳过，那部分由 Loom 在 remapJar 统一改）。修法就是补/改那个描述符，然后重新构建宿主 jar。
- `python -X utf8 tools\host_mixin_descriptor_audit.py`（**2026/10/16 那次启动即崩之后补的**，
  同样只读）：见上一条。默认读 `F:\Mozzarella\StarRailExpress-master-NEW` 与 `发布\` 下最新的宿主 jar，
  也可以带参数指定源码根与 jar。

### 授权（GPL-3.0-only）

- 宿主 StarRailExpress 是 GPL/LGPL 系（源码头写 GPL-3.0，jar 里 `fabric.mod.json` 写 LGPL-3.0），
  本模组作为其附属与衍生，**整体按 `GPL-3.0-only` 发布**：
  - `src/main/resources/fabric.mod.json` 的 `license` 必须是 `GPL-3.0-only`；
  - 仓库根的 `LICENSE.txt` 是 GPL-3.0 原文（**逐字节照搬，GPL 明文禁止修改许可证文本**）；
  - **每轮发布必须同时交付 `-sources.jar`**（GPL 第 6 条的 Corresponding Source）；
  - 对外文案（公告／免责声明）里**不得添加 GPL 之外的限制**：不能写"禁止转载／禁止二次分发／禁止商用"，
    只能要求"再分发时同样以 GPL-3.0-only 开源并保留声明"。
- 第三方素材（皮肤、音效）不适用 GPL，保留各自许可与署名要求，见 `发布\第三方素材来源.txt`
  与 `Rescources\波奇\第三方*来源.md`。

## 四、动手前必看的坑

- **不要在别人正在改文件的时候 `git add -A`**（2026/10/1 踩过）：子代理/用户正在编辑时，
  `git add -A` 会把**半成品**一起提交（当时把 ID 重构做了一半的三个文件塞进了标着 `docs:` 的提交，
  已用 `git reset --soft HEAD~1` 回退）。规矩：**等所有编辑停下来再 add**；
  只想提交文档时用 `git add <具体路径>`，别用 `-A`。
- **不要删用户的东西**（2026/10/1 踩过）：仓库里**任何未跟踪的文件都不要删**，哪怕它是 0 字节——
  MarkText 打开新文件时会先建一个空占位，用户"正在写、还没保存"的草稿在磁盘上就长这样。
  当时删掉 `docs\新命令树.md`（0 字节）后，用户保存的 282 字节版本被我随后写回的内容覆盖过一次。
  遇到可疑的空文件/临时文件：**问一句**，或在汇报里列出来让用户决定；清理只做自己本轮产生的临时文件。
  补救经验：MarkText 的未保存缓冲区在 `%APPDATA%\marktext\editorStates\<hash>_editor_buffer_store.json`
  （`tabs[].pathname/filename/markdown/isSaved`），能据此把草稿取回来；恢复时注意行尾要和原文件一致
  （用户那份是 CRLF，写回用 LF 会让字节数变化）。

- **mixin 注入有返回值的方法，回调必须是 `CallbackInfoReturnable<T>`**（`T` = 目标方法返回类型）。
  写错**不是"注入失败被跳过"，而是 Mixin APPLY 直接抛异常、当场崩服**
  （1.14.0.0-alpha.8 事故：`RoleAssignmentPool#createInternal` 返回 `RoleAssignmentPool`，
  却写了 `CallbackInfo`，游戏在建杀手池加载该类时崩在 `InvalidInjectionException: … CallbackInfoReturnable is required!`）。
  这个错误**编译期查不出来**（`injectors.defaultRequire = 0` 只管"找不到目标"，管不了签名错），
  所以新增/修改注入前先确认目标方法的返回值：
  `javap -p -cp libs/star_rail_express-<ver>.jar <目标类>`；
  构建后再抽查一次产物：`javap -p -c build/libs/mozzarella-<ver>.jar` 里解出来的 mixin class。
  **现在有自动核对了：`tools\mixin_inject_audit.py`（改过 mixin 必跑）。**
- **回调的参数类型必须与目标方法"逐字相等"，差一个类型就是启动即崩**（2026/10/3 事故：
  beta.4/5 全版一启动就 `BootstrapMethodError: Mixin transformation of net.minecraft.class_268 failed`，
  看着像跟本模组无关，真身是 `PlayerIdTeamFormatMixin` 把第一个参数写成了 `PlayerTeam`
  而原版签名是 `static MutableComponent formatNameForTeam(Team, Component)`）。
  三条要点，都是从 Mixin 源码 `CallbackInjector.Callback#checkDescriptor` 读出来的：
  1. 回调签名 = **目标参数 + `CallbackInfo`/`CallbackInfoReturnable`**（返回 `void`），**逐类型严格相等**
     ——`getAllVanillaPartsEMF` 那个 `@Shadow` 之类的"父类/接口也行"在这里**不成立**，
     真想收窄/放宽只能在参数上挂 `@Coerce`；
  2. 或者回调**只写一个 `CallbackInfo`**（Mixin 的 simple callback descriptor，此时拿不到目标参数）——
     `@Inject(method = "<init>")` 那种只写 `(CallbackInfo ci)` 的写法是合法的，别当成 bug；
  3. 目标与回调的 **static 与否不要求一致**（Mixin 两种都支持），别为这个改签名。
  ⚠️ **最容易踩的是"第一个参数"**：目标方法若是 `static`，第一个参数就是它的真实参数
  （如 `formatNameForTeam` 的 `Team`）——**不是**宿主目标类本身；Mixin 回调**不带显式 this**。
  核对办法就是 `javap -p -cp <运行期 jar>` 把那一行签名**原样抄下来**，
  或直接跑 `tools\mixin_inject_audit.py`（它会算出应有签名并比对，已用坏 jar 自测过能报出这条）。
- `injectors.defaultRequire = 0` 下"目标方法不存在"是**静默**的：所以凡是有兜底路径的注入，
  代码里要自带"钩子没跑到"的日志（参考 `ClusterSpawnControl` 的 `hookFired` WARN）。
- **宿主升级后，`@ModifyConstant` / `@ModifyArg` / `@ModifyVariable` 要人工核一遍**（2026/10/10 换 4.4.5 时踩到）：
  这三类注入 `mixin_inject_audit.py` **不做签名核对**（它会如实打印"未做签名核对：ModifyArg N 处…"），
  而它们有两种静默失效/崩溃方式：
  1. **`@ModifyConstant` 按"常量类型 + 值"匹配**：`KnifeItem#getKnifeTarget` 里的范围常量
     **double / float 来回改过两次**——4.4.5 是 `4f`（float）、4.5.0 又变回 `4.0d`（double）。
     类型不对就再也匹配不上，而该注入没写 `require`（defaultRequire = 0）⇒ **静默失效**
     （大地之鞭右键范围配置悄悄不起作用）。**换宿主时用 `javap -c` 把那一行 `ldc*` 抄下来核对**，
     现在（4.5.0）是 `@Constant(doubleValue = 4.0)` + 回调收发 `double`。
  2. **`@Inject` 回调签名差一个参数会崩**：宿主给 `ShortShotgunItem#applyFanEffect` 多加了 `Vec3 aim`
     （1 个 Vec3 → 2 个），回调签名必须逐字相等，否则 Mixin APPLY 直接抛异常、开局即崩。
     `mixin_inject_audit.py` **能报出这一条**（它会算出应有签名），换宿主后必跑、必看输出。
  核对办法：`javap -p -cp libs/star_rail_express-<ver>.jar <目标类>` 把宿主那一行原样抄下来比对。
- **换宿主大版本时，"编译期报错"往往只有一两处，真正的坑在审计里**（2026/10/16 换 4.5.0 实测：
  编译只报一处 `DynamicShopComponent` 的键类型，其余全靠人工核 `@ModifyConstant`）：
  - `DynamicShopComponent` 的购买计数 / 折扣 API 从 `ResourceLocation` 改成了 `String`
    （4.5.0）：`getPurchaseCount(key)` / `setPercentDiscount(key, pct)` / `recordPurchase(key)`，
    键统一用 `DynamicShopComponent.keyOf(ItemStack)` 取（宿主自己的 `KillerKnifeShopEntry` /
    `ThrowingAxeShopEntry` / `ToxinShopEntry` 都这么写），别再自己拼 `BuiltInRegistries.ITEM.getKey(...)`。
- **"编译对的那版宿主"与"运行的那版"必须是同一个文件**：
  4.4.5 起两边都是本地构建的同一份（见上），但**换宿主时务必再核一次**：宿主删/改一个方法时，编译照样过，
  进游戏才炸 `NoSuchMethodError` / `NoClassDefFoundError`（或 mixin 静默失效）。发布前跑
  `tools\host_ref_audit.py`、`tools\mixin_target_audit.py` 与 `tools\mixin_inject_audit.py` 把这条堵住——
  尤其**整包合并外部职业**（如 1.14.0.0-alpha.63 的里恩）与**换宿主大版本**之后必跑。
- mixin 的 `method = "xxx"` 写的是**源码名**，Loom 会在产物里把它重映射成 `method_XXXX`
  （校验方法：`javap -v -p -cp build\libs\mozzarella-<版本>.jar <mixin 类>`，看注解常量是不是 `method_` 开头）。
  写成宿主那一版已经删掉的名字时，`defaultRequire = 0` 只会让它失效；另外**很旧的宿主包名**
  （`net.exmo.sre.loading.*`）在 4.4.5 里仍然存在，别看到 `Cannot remap … because it does not exist`
  就以为目标没了——先 `python -c "import zipfile;print([n for n in zipfile.ZipFile(jar).namelist() if …])"` 查一眼。
- **不要用 PowerShell 的文本 cmdlet 改 UTF-8 源码**（`Get-Content`/`Set-Content`/`-replace` 那一套）：
  PS 5.1 遇到无 BOM 的 UTF-8 文件会**按 ANSI 解码**，再 `Set-Content -Encoding UTF8` 写回去，
  中文就变成二次乱码（1.14.0.0-alpha.21 期间在 `TonoHannaRole.java` 上踩过，靠 `git checkout --` 救回来）。
  改源码一律用编辑工具；万不得已要在脚本里处理文本，
  必须 `[System.IO.File]::ReadAllText($p, (New-Object System.Text.UTF8Encoding($false)))` 显式指定编码，
  写回同理。
- **"模型替换"类注入里，替换表一旦成对，就会自我递归**（1.14.0.0-alpha.22/23 客户端崩溃）：
  `OilCanApplesItemSkinMixin` 在 `ItemModelShaper#getItemModel(ItemStack)` 的 HEAD 里
  把汽油桶换成苹果、苹果又换回汽油桶，而取替身模型时再次调用了 `getItemModel` →
  A→B→A→B 无限递归，崩在 `StackOverflowError: Rendering Block Entity`。
  修法是加一个 `@Unique` 的 `ThreadLocal<Boolean>` 重入标记：置位期间的调用直接放行给原版查表。
  凡是"用 `getItemModel` 取另一件物品的模型"的写法，先想清楚会不会绕回自己。
- **lang JSON 的值里不能出现裸的 ASCII 双引号**（`"`）：它会被当成结构引号，整个文件立刻解析失败
  （1.14.0.0-alpha.53/54 期间在 `en_us.json` 的职业介绍与 `zh_cn.json` 的配置提示里各踩过一次，
  两次都是靠 `ConvertFrom-Json` 才发现的）。中文引号「」『』和 `“”` 都没问题；
  真要用 ASCII 引号就写成 `\"`。**每次动过 lang 文件都要跑一遍校验**：
  `ConvertFrom-Json` + 键数/唯一性（重复键是静默丢一个的）。
- **服务端解析出来的文本不能直接发给客户端显示**（1.14.0.0-alpha.51/54 的 179 类 bug）：
  宿主的职业名 / 修饰符名 / 物品名都是 `Component.translatable(...)`，而
  `getString()` 在专用服务端只会给出**服务端语言**（默认 en_us），中文玩家的界面就冒英文。
  凡是"跨网络传名字"的地方，一律用 `util/DisplayText.keyOf(...)` 带上**翻译键**，
  客户端用 `client/ClientText.label(key, text)` 按本机语言解析、键不存在才退回服务端文本
  （已用在希罗的手机与外卖员接单机上）。
- **"开局按职业做一次"的逻辑不能只挂 `OnGameStarted`**（用户 2026/9/30 的检查引出）：
  宿主的闪电轮抽 / 单选轮抽 / 自定义职业 / 志愿者四种模式在 `initializeGame` 里先给全员塞占位角色
  `SpecialGameModeRoles.CUSTOM_PENDING`、轮选或选择结束才发真职业，而 `OnGameStarted` 在**发职业之前**
  触发（房间号那时已经分好），所以那时"按职业查人"一个都查不到。这四种模式发完真职业后会手动触发
  `OnGameTrueStarted`；**普通模式的同名事件是"安全时间结束"**（`GameMode#tickServerSafeTimeChecker`），
  而且它在轮选类模式里还会再触发一次，所以补做动作必须自带"本局只做一次"的口子。
  判定统一走 `util/GamePhase`：`rolesPending(server)` / `clockFrozen(server)` 是原始信号，
  `draftLikeStart()` 表示"本局开局那一刻职业还没发下来"（在 `OnGameStarted` 里记的账）。
  已经这样修过的：希罗的手机快照、外卖员接单机、小骑士三四初始刀冷却、集群队伍登记；
  命运少女开局金币不需要（挂在 `ModdedRoleAssigned` 上且自带去重）。
- **"等地基稳了再记账"**（2026/10/2 用户报的"轮选模式下手机发放了但信息不全"）：那两扇门（占位角色 / 冻结时钟）
  是**在发真职业的同一刻**解开的，而**修饰符往往跟在职业后面一会儿才贴上去**，所以"门一开就拍快照"会拍到
  "职业有了、修饰符空着"的残名单。`HiroIntel` 现在的口径是：门开后先等 `SETTLE_MIN_TICKS`（2 秒），
  之后每 20 刻拍一次、**连续 2 拍逐字段一致**（按 UUID 排序后比名字/房间号/职业/修饰符）才定稿，
  另有 `CAPTURE_DEADLINE` 兜底。同类的"按开局算一次"的动作，都值得照这个思路加一层"稳定探测"，
  另外**别把带随机性的东西放进快照**（"谁显示修饰符"的抽签原来每拍重摇，导致两次快照永远不相等）。

## 五、诊断时直接读游戏目录（用户已授权并鼓励）

判断"游戏里到底发生了什么"时**不要只靠推理**，去读用户本机的日志与配置——这比反复猜省事得多，
用户 2026/9/28 明确说这是好行为。

- 游戏目录：`F:\Minecraft\.minecraft\versions\残月列车4.3.6-花菜列车1.11.16.0\`
  —— **版本文件夹名会随整合包更新变化，每次都从崩溃报告里的 `启动脚本.bat`（`cd /D "…"` 那行）现取**，
  别硬记。用户实际装的是哪一版，看 `mods\mozzarella-<版本>.jar` 的文件名+时间戳。
- 先看这几处：

  | 位置 | 能回答什么 |
  | --- | --- |
  | `logs\latest.log` | **实时**日志（游戏运行时也在写）：本模组日志行、崩溃栈、`[CHAT]` 里的对局回放 |
  | `logs\<日期>-<序号>.log.gz` | 历史会话（gzip，解压后搜）；能确认"哪些版本真的跑起来过""某功能从哪一版开始坏" |
  | `config\harpymodloader.json` | 宿主权重表 `roleWeights`、禁用名单 `disabled`、`useCustomRoleWeights`
    → 判断我们的临时改写有没有被写脏／还原是不是真的生效 |
  | `config\starrailexpress-spawninfo.json` | 各职业 `spawn_info`（`enable_chance` / `min_player` / `max_count` / `maps`） |
  | `config\mozzarella.json` / `starrailexpress.json` / `noellesroles.json` | 本模组与宿主的其它配置 |
  | `crash-reports\`、用户发来的 `错误报告-*` 文件夹 | 崩溃报告；里面的 `PCL 启动器日志.txt`、`游戏崩溃前的输出.txt` 常有关键上下文 |

- 手法备忘（PowerShell 5.1）：`latest.log` 直接 `Select-String` 搜；
  `.log.gz` 用 `[System.IO.Compression.GZipStream]` + `StreamReader` 解压再搜（没有 `zcat`）；
  用 `Get-Process java` 判断游戏是否在跑——在跑就说明 `latest.log` 是实时数据，能读到"刚刚那几局"。
- **权限边界**：游戏目录**只读**，绝不写；所有写入只发生在 `F:\Mozzarella`。
  跨盘大范围搜索（如整个 `F:\Minecraft` 递归找第二份配置）只在需要排除"还有第二个实例在跑"时做，
  并在汇报里说明搜了什么、为什么。

## 六、宿主（StarRailExpress / noellesroles）机制速查

> 这一节是给"接手的新会话"看的：宿主源码在 `F:\Mozzarella\StarRailExpress-master-NEW`
> （2026/10/16 换上的 **4.5** 源码；旧的那份 `StarRailExpress-master` 是 4.4.5，留着当 LFS 真文件的来源），
> 运行时 jar 在 `发布\star_rail_express-4.5.0.jar`（本地从 `StarRailExpress-master-NEW` 构建）；
> 下面每条都是**踩过坑之后确认过**的结论，比读一遍源码省事得多。改宿主相关行为前，先在这里对一眼。

### 6.1 技能框架（RoleSkill）

- 注册：`RoleSkill.register(role, RoleSkill.skill(id, nameKey, ctx -> ...).XXX().build(), ...)`；
  可链：`cooldownTicks/cooldownSeconds/charges/continuous(holdInterval)/shifted(true)/modeSwitch(true)/
  toggleable(true)/showOnHud(true)/noAnnouncement()/customAnnounce(...)/withTarget()/recordReplay()`。
- **键位**：技能键 = `key.noellesroles.ability`（G）；**切换键 = `key.noellesroles.next_ability`（Y）**
  → `ClientAbilityHandler#selectNextSkill`。角色有 ≥2 个"非 shifted、非 modeSwitch"定义时，
  切换键走"选中项 +1"循环；带 `.modeSwitch(true)` 的定义会被切换键**直接触发**
  （宿主自家会计/小偷那套写法，此时其它定义不再被切换键循环）。
- **handler 返回 false 的后果**：`RoleSkill#useUnified` **当场 return**——不调 `markSkillUsed`、
  也不调 announce 回调。所以"技能失败了但也要进冷却"这种做法**不能**写在 handler 里：
  要么返回 true 再在 `customAnnounce(Consumer)`（`AnnounceType.CUSTOM_CONSUMER`，只做副作用、不显示公告）
  里 `SREAbilityPlayerComponent#setSkillCooldown(id, ticks)`，要么之后自己补几拍重发。
- 技能栏（`UnifiedSkillHud`）读的是 `SREAbilityPlayerComponent.SkillState#cooldown`（客户端同步的那份），
  只有 >0 才显示"冷却 X.X"，否则显示"就绪"；`ensureSkills` 不会重置它。
  `RolePassive` 注册的被动会出现在技能栏的"被动"行里——**用户不想要那行时要自己挂 tick，别用 RolePassive**。
- 施法公告：`SkillCastAnnounce` 只播**平民阵营 + showOnHud** 的技能；用户配置里
  `enableSkillCastAnnounceHud=false` 时全静音（改"欺骗类"职业前先看这条）。

### 6.2 职业数据 / 配置文本

- 职业数据一律走 `SRERole#setRoleData(X::new)` + `SimpleRoleData`（项目约定，不要用 CCA），
  同步靠覆写 `writeToSyncNbt/readFromSyncNbt`；**按秒同步就够，别每刻 sync**。
- 配置项：`@ConfigEntry.Category("...")` + `@ConfigSync` + `@ConfigEntry.Gui.Tooltip`
  （数值再加 `@ConfigEntry.BoundedDiscrete(min,max)`）。分类与字段都要 lang：
  `text.autoconfig.mozzarella.category.<分类>`、`text.autoconfig.mozzarella.option.<字段>`（+`.@Tooltip`）。
- 职业介绍等文案里的占位符由**我们自己的** `ConfigText.fill` 解析（挂在 `RoleDescriptionMixin`）：
  `${字段名}`（只认 `@ConfigSync` 字段）、`${sum:a+b}`、`${key:名字}`（客户端注册的键位显示名）、
  `${snip:名字}`（`registerSnippet` 注册的整段文本，用来让静态 lang 键随配置换段落）。
- 我们的配置界面是自研的（`MozzarellaConfigScreen`）：数值框**输入中不校正、结束才校正**；
  任何"重置"都必须**先落新值、再对齐输入框文本**（顺序反了会被归一化写回旧值）。
  想按条件禁用某些字段，用 `rowWidgets` 的"新增尾巴"法（见 `gatedOff`）。

### 6.3 直觉（Instinct）

- 颜色在**观察者自己的客户端**算：`InstinctManager#getInstinctHighlight(Entity)`。
  它**先算颜色、后判"直觉开关"**，所以自定义实现必须自己判 `SREClient.isInstinctEnabled()`。
- 只有 `SREClient#isInstinctHighlightCandidate` 白名单里的实体才会被缓存并画轮廓
  ——自定义实体要加进白名单（mixin 那个方法返回 true）。
- 轮廓最终由 `Minecraft#shouldEntityAppearGlowing`（宿主 OR 上"缓存里有高亮"）+ 渲染器的
  `getRenderType` 返回 `RenderType.outline` 决定；**`shouldRender` 是整具实体的开关，
  不能用来做"只给某个人看"**（会把轮廓那趟一起挡掉）。
- 想知道"**这名观察者眼中的普通平民**该是什么颜色"（各职业有专属配色：纵火犯看未泼油的人是灰、
  小丑/古明地恋各有自己的那套），最省事的做法是**拿一个玩家目标去调
  `InstinctManager.getInstinctHighlight(那个玩家)`**——一次调用把旁观/创造、专属配色全包了，
  别自己拼颜色。
- `setCanUseInstinctAndNightVision(true)` 会把"直觉"和"夜视"绑在一起；只要透视就在后面补
  `setInstinctNightVision(false)`。
- 隐形（`InstinctImmunityPayload` + 客户端 `InstinctImmunityClientState`）是我们自己那套：
  服务端广播、客户端短路（`MozzarellaClient#registerLooseInstinctImmunity`）——汉娜的飘浮、
  被连带的人、雾影都用它。

### 6.4 渲染 / 实体

- 覆写 `getRenderType`、`shouldShowName` 这类**有返回值的 protected 方法**是可行的：
  Loom 会把桥接方法改成 intermediary 名（`method_XXXX`），我们写的那份保留原名字符串，
  运行期由桥接调用（已用 `javap` 在产物上验证过）。
- 客户端 HUD 回调拿到的是宿主的 **`FakeGuiGraphics`**，不是原版 `GuiGraphics`（类型不对会编译不过）。
- `isPickable()==false` 能让刀/枪/箭都打不到，但**我们自己的射线兜底也要显式排除**
  （例如 `FakerDummyManager#raycastDummy` 里的 `!isTrace()`）。
- 想"某实体只给某人渲染"：在渲染器里按 `Minecraft.getInstance().player` 判断，
  再决定返回本体渲染类型还是 `null`/轮廓——别动服务端的实体追踪。

### 6.5 宿主数据源（常用）

| 要什么 | 怎么拿 |
| --- | --- |
| 住宿房间号 | `GameUtils.roomToPlayer`（开局分配房间时写入，UUID → 号） |
| 修饰符 | `WorldModifierComponent.KEY.get(level).getModifiers(uuid)` → `getDisplayName()`（**别用 `getName()`，常常是空**）+ `color()` |
| 职业与职业色 | `SREGameWorldComponent.KEY.get(level).getRole(player)` → `getDisplayName()` / `color()` |
| 存活判定 | `GameUtils.isPlayerAliveAndSurvival(player)` |
| 处死 | `GameUtils.killPlayer(victim, spawnBody, killer, reasonRL, forceDeath)` |
| 局内金币 | `SREPlayerShopComponent.KEY.get(p).balance`（**不是** `PlayerEconomyManager`，那是网站币） |
| 商店上架 | 覆写 `SRERole#getShopEntries(Player)`；"买下即生效"用 `ModShopEntries.instantAction`，冷却挂图标物品 |

### 6.6 语音（Simple Voice Chat）

- SVC 源码在 `F:\Mozzarella\simple-voice-chat-1.21.1`，用户整合包里**已装** SVC。
- "无视距离的频道"用 **SVC 分组（group）**实现，参考宿主广播员那条频道：
  组内互相无视距离，**不影响**组外的正常距离判定（除非职业本身有"别人听不见"的限制）。
