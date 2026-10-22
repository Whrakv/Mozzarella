package com.mozzarella.block;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.item.DescBlockItem;
import com.mozzarella.item.ElevatorBindingItem;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Mozzarella 的方块与配套物品（1.13 计划第八/九节：电梯间 + 电梯绑定工具）。
 *
 * <p>原先这两件（连同禁止镶板）塞在原版<b>管理员用品（OP Blocks）</b>创造标签里——地图作者搭电梯用，
 * 无合成配方。第 230 项（用户 10/1）起改挂本模组自己的 <b>Mozzarella</b> 创造分类，
 * 所以本类不再注册任何创造标签条目（见类内那处 static 块的说明）。</p>
 */
public final class ModBlocks {

    /** 电梯间：站内跳跃/潜行在电梯组内上下传送。 */
    public static final Block ELEVATOR = register("elevator", new ElevatorBlock());

    /** 电梯间的方块物品。 */
    public static final Item ELEVATOR_ITEM = Registry.register(BuiltInRegistries.ITEM,
            id("elevator"), new DescBlockItem(ELEVATOR, new Item.Properties(),
                    "block.mozzarella.elevator.desc"));

    /** 电梯绑定工具：右键进入/加入绑定，左键完成绑定。 */
    public static final Item ELEVATOR_BINDING_TOOL = Registry.register(BuiltInRegistries.ITEM,
            id("elevator_binding_tool"), new ElevatorBindingItem(new Item.Properties().stacksTo(1)));

    /**
     * 禁止镶板（第 172 项）：碰到它的玩家会被送去最近的合法位置。
     * 与宿主那块【击杀镶板】同源（同为 {@code BarrierPanelBlock} 薄片、同样不可见）。
     */
    public static final Block FORBIDDEN_PANEL = register("forbidden_panel",
            new ForbiddenPanelBlock(Block.Properties.of()
                    .strength(-1.0f, 3600000.0f)
                    .noCollission()
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)));

    /** 禁止镶板的方块物品。 */
    public static final Item FORBIDDEN_PANEL_ITEM = Registry.register(BuiltInRegistries.ITEM,
            id("forbidden_panel"), new DescBlockItem(FORBIDDEN_PANEL, new Item.Properties(),
                    "block.mozzarella.forbidden_panel.desc"));

    /** 电梯间方块实体（存电梯组成员表，NBT 持久化）。 */
    public static final BlockEntityType<ElevatorBlockEntity> ELEVATOR_ENTITY = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE, id("elevator_entity"),
            BlockEntityType.Builder.of(ElevatorBlockEntity::new, ELEVATOR).build(null));

    // 第 230 项（用户 10/1）：这里原先有一个 static 块，用 ItemGroupEvents.modifyEntriesEvent
    // 把 ELEVATOR_ITEM / ELEVATOR_BINDING_TOOL / FORBIDDEN_PANEL_ITEM 塞进原版
    // 【管理员用品（OP Blocks）】分类。用户要求"我们新增的物品只在 Mozzarella 分类里出现、
    // 别处不要重复"，故整块移除——这三件现在由 MozzarellaMod 的 Mozzarella 分类发放
    //（顺序见 MozzarellaMod#registerAthleteAndItems）。

    private ModBlocks() {
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, name);
    }

    private static Block register(String name, Block block) {
        return Registry.register(BuiltInRegistries.BLOCK, id(name), block);
    }

    /** 触发本类静态初始化以完成注册。 */
    public static void init() {
    }
}
