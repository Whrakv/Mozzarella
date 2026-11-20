# 方块躲猫猫 —— 定稿裁定（2026/11/13）

- 模式投票列表按**方案 A**：保留"可见但不可计票"的展示项（客户端 `VoteModeInjectMixin`
  追加 `mozzarella:block_hide_and_seek` 与 `mozzarella:loose_koishi`）。
  原因是 `VoteCastC2SPacket` 传的是**选项下标**，服务端没有对应项就永远不计票；
  要真正可投票，必须注入服务端 `VoteManager.builder(...).addOption(...)` 的调用点（尚未定位）。
- 实际开局指令：`/tmm:start mozzarella:block_hide_and_seek 6`
- 版本号自此回归主线：**2.8.1**（方块躲猫猫定稿）。
