package com.mozzarella.entity;

import com.mozzarella.MozzarellaMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/**
 * 实体注册表：钩锁抛射物（三四用，见 {@link GrappleHookEntity}）、“镜头”小车（见 {@link RcCarEntity}）。
 */
public class ModEntities {

    public static final EntityType<GrappleHookEntity> GRAPPLE_HOOK = register("grapple_hook",
            EntityType.Builder.<GrappleHookEntity>of(GrappleHookEntity::new, MobCategory.MISC)
                    .sized(0.25f, 0.25f)
                    .clientTrackingRange(4)
                    .updateInterval(10)
                    .build("grapple_hook"));

    /**
     * 【“镜头”小车】——可遥控/骑乘的四轮侦察机器人。跟踪参数与船一致（要被远处遥控者看到）。
     * eyeHeight 抬到镜头中心（模型头部镜头 ≈ 0.94 格），遥控视角从镜头处看出去。
     */
    public static final EntityType<RcCarEntity> RC_CAR = register("rc_car",
            EntityType.Builder.<RcCarEntity>of(RcCarEntity::new, MobCategory.MISC)
                    .sized(0.9f, 0.95f)
                    .eyeHeight(0.94f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("rc_car"));

    /**
     * 【直播设备】——泽渡可可的摄像机。观众视角会切到它这里，所以跟踪范围要足够大，
     * eyeHeight 抬到镜头高度。
     */
    public static final EntityType<LivestreamEntity> LIVESTREAM = register("livestream",
            EntityType.Builder.<LivestreamEntity>of(LivestreamEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.2f)
                    .eyeHeight(1.1f)
                    .clientTrackingRange(16)
                    .updateInterval(10)
                    .build("livestream"));

    /**
     * 【假玩家】——伪造家的赝品人。尺寸与玩家一致（要被当成真人），
     * 跟踪范围给足，不然远处的人看不见它在游荡就骗不到人。
     */
    public static final EntityType<FakerDummyEntity> FAKER_DUMMY = register("faker_dummy",
            EntityType.Builder.<FakerDummyEntity>of(FakerDummyEntity::new, MobCategory.MISC)
                    .sized(0.6f, 1.8f)
                    .eyeHeight(1.62f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("faker_dummy"));

    /**
     * 【彩虹蛆】/【Bug蛆】——移植自《细雨无声定格》，本模组里是【蛆】修饰符的死后化身。
     * 两种只差一张贴图，行为完全一样，生成时随机一种。跟踪范围给足：操控者的视角就挂在它身上。
     */
    public static final EntityType<WormEntity> RAINBOW_WORM = register("rainbow_worm",
            EntityType.Builder.<WormEntity>of(WormEntity::new, MobCategory.CREATURE)
                    .sized(0.6f, 0.45f)
                    .eyeHeight(0.4f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("rainbow_worm"));

    public static final EntityType<WormEntity> BUG_WORM = register("bug_worm",
            EntityType.Builder.<WormEntity>of(WormEntity::new, MobCategory.CREATURE)
                    .sized(0.6f, 0.45f)
                    .eyeHeight(0.4f)
                    .clientTrackingRange(16)
                    .updateInterval(2)
                    .build("bug_worm"));

    /**
     * 【外卖摩托】——外卖员商店购买后放置的坐骑，比玩家疾跑快。骑乘/伤害逻辑见
     * {@link MotorcycleEntity}。跟踪范围给足（骑手视野内要流畅）。
     */
    public static final EntityType<MotorcycleEntity> MOTORCYCLE = register("motorcycle",
            EntityType.Builder.<MotorcycleEntity>of(MotorcycleEntity::new, MobCategory.MISC)
                    .sized(0.9f, 1.2f)
                    .eyeHeight(1.05f)
                    .clientTrackingRange(10)
                    .updateInterval(3)
                    .build("motorcycle"));

    private static <T extends Entity> EntityType<T> register(String id, EntityType<T> type) {
        return Registry.register(BuiltInRegistries.ENTITY_TYPE,
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, id), type);
    }

    /** 触发本类静态初始化，确保实体在 mod 初始化早期完成注册。 */
    public static void init() {
        // 假玩家是 PathfinderMob，没有属性表会在生成时直接崩
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry
                .register(FAKER_DUMMY, FakerDummyEntity.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry
                .register(RAINBOW_WORM, WormEntity.createAttributes());
        net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry
                .register(BUG_WORM, WormEntity.createAttributes());
    }
}
