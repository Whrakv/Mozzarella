package com.mozzarella.particle;

import com.mozzarella.MozzarellaMod;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** 本模组自己的粒子。贴图与客户端表现见 {@code client/DarkMoonParticles}。 */
public final class ModParticles {

    /** 黑月：蓝白四芒星闪光（全亮、会闪烁，少数为暖金色）。 */
    public static final SimpleParticleType DARK_MOON_STAR = register("dark_moon_star");
    /** 黑月：紫色烟雾，缓缓上飘、渐隐。 */
    public static final SimpleParticleType DARK_MOON_MIST = register("dark_moon_mist");

    private ModParticles() {
    }

    private static SimpleParticleType register(String name) {
        return Registry.register(BuiltInRegistries.PARTICLE_TYPE,
                ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, name),
                FabricParticleTypes.simple(true));
    }

    public static void init() {
        // 触发静态初始化
    }
}
