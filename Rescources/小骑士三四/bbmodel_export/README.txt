BlockBench 打开方式：File -> Open（或直接拖入）选 *.bbmodel —— 材质已内嵌（打开即有贴图）。

对应关系：
- greatsword.bbmodel        → 大剑（贴图：追踪者大剑.png）
- greatsword_flame.bbmodel  → 冒火大剑（蓄满切换模型；贴图：追踪者大剑（冒火）.png）
- grapple_hook.bbmodel      → 钩索（出手态 grapple_hook_cast 同用这份 display；贴图：追踪者钩索.png）

只调整 display（thirdperson_righthand/lefthand、firstperson_righthand/lefthand 的
rotation/translation/scale）即可；elements 是占位几何，勿改。
改完保存 .bbmodel 放回本目录发我，我会把新 display 合并回
src/main/resources/assets/mozzarella/models/item/ 的正式模型（保留原 parent/overrides）。