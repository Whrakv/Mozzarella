package com.mozzarella.client;

import com.mozzarella.network.DarkMoonNamelessPayload;
import com.mozzarella.particle.ModParticles;
import com.mozzarella.role.DarkMoon;
import com.mozzarella.role.SansiRole;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/**
 * 【黑月大剑】客户端：两种粒子的外观，以及「不得其名」彩蛋的开关。
 *
 * <p>外观照用户给的两张截图：剑气是一面由大量<b>蓝白四芒星</b>（横向光芒更长、全亮、会闪）
 * 组成的墙，夹着<b>紫色烟雾</b>；附着黑夜气息时剑身周围也是这种星光，少数偏暖金色。</p>
 *
 * <p>用户 2026/10/24 嫌太亮，整体压暗——星光颜色约降到原来的六成、最高不透明度 0.8，紫雾更深更淡。</p>
 */
@Environment(EnvType.CLIENT)
public final class DarkMoonClient {

    private DarkMoonClient() {
    }

    public static void register() {
        ParticleFactoryRegistry.getInstance().register(ModParticles.DARK_MOON_STAR, StarProvider::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.DARK_MOON_MIST, MistProvider::new);

        ClientPlayNetworking.registerGlobalReceiver(DarkMoonNamelessPayload.TYPE,
                (payload, context) -> context.client().execute(() -> DarkMoon.setNamelessClient(payload.nameless())));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> DarkMoon.setNamelessClient(false));

        // 查阅/猜测职业的界面里照常显示「小骑士三四」，好让人搜得到、选得中
        SansiRole.namelessSuppressed = DarkMoonClient::isRoleLookupScreen;
    }

    private static boolean isRoleLookupScreen() {
        Screen screen = Minecraft.getInstance().screen;
        if (screen == null) {
            return false;
        }
        return screen instanceof org.agmas.noellesroles.client.screen.ConspiratorScreen
                || screen instanceof org.agmas.noellesroles.client.screen.GuessRoleScreen
                || screen instanceof org.agmas.noellesroles.client.screen.DictatorBookScreen
                || screen instanceof org.agmas.noellesroles.client.screen.ReasonerCompassScreen
                || screen instanceof org.agmas.noellesroles.client.screen.RoleIntroduceScreen;
    }

    // ==================== 四芒星 ====================

    /** 星光最高不透明度（压暗用）。 */
    private static final float STAR_MAX_ALPHA = 0.8f;
    /** 紫雾最高不透明度。 */
    private static final float MIST_MAX_ALPHA = 0.42f;

    static final class StarParticle extends TextureSheetParticle {
        private final float baseSize;
        private final float phase;

        StarParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, 0, 0, 0);
            this.xd = vx;
            this.yd = vy;
            this.zd = vz;
            this.friction = 0.9f;
            this.gravity = 0f;
            this.hasPhysics = false;
            this.lifetime = 14 + random.nextInt(18);
            this.baseSize = 0.10f + random.nextFloat() * 0.16f;
            this.quadSize = baseSize;
            this.phase = random.nextFloat() * Mth.TWO_PI;
            float roll = random.nextFloat();
            if (roll < 0.10f) {
                // 少数暖金色
                setColor(0.66f, 0.55f, 0.38f);
            } else if (roll < 0.45f) {
                setColor(0.56f, 0.62f, 0.78f);
            } else if (roll < 0.80f) {
                setColor(0.32f, 0.42f, 0.74f);
            } else {
                setColor(0.38f, 0.32f, 0.72f);
            }
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float life = (float) age / lifetime;
            // 闪烁：大小随正弦起伏，后段渐隐
            float twinkle = 0.65f + 0.35f * Mth.sin(phase + age * 0.9f);
            this.quadSize = baseSize * twinkle * (life < 0.15f ? life / 0.15f : 1f);
            this.alpha = STAR_MAX_ALPHA * (life > 0.6f ? 1f - (life - 0.6f) / 0.4f : 1f);
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return 0xF000F0; // 全亮
        }
    }

    static final class StarProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        StarProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double vx, double vy, double vz) {
            return new StarParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }

    // ==================== 紫雾 ====================

    static final class MistParticle extends TextureSheetParticle {
        private final float baseSize;

        MistParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
            super(level, x, y, z, 0, 0, 0);
            this.xd = vx + (random.nextDouble() - 0.5) * 0.02;
            this.yd = vy + 0.01;
            this.zd = vz + (random.nextDouble() - 0.5) * 0.02;
            this.friction = 0.94f;
            this.gravity = -0.004f;
            this.hasPhysics = false;
            this.lifetime = 24 + random.nextInt(20);
            this.baseSize = 0.45f + random.nextFloat() * 0.45f;
            this.quadSize = baseSize;
            this.roll = random.nextFloat() * Mth.TWO_PI;
            this.oRoll = roll;
            float shade = random.nextFloat();
            setColor(0.20f + 0.10f * shade, 0.09f + 0.05f * shade, 0.42f + 0.14f * shade);
            pickSprite(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            float life = (float) age / lifetime;
            this.quadSize = baseSize * (1f + life * 0.8f);
            this.alpha = MIST_MAX_ALPHA * (life < 0.2f ? life / 0.2f : 1f - (life - 0.2f) / 0.8f);
            this.oRoll = roll;
            this.roll += 0.02f;
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return 0xF000F0;
        }
    }

    static final class MistProvider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        MistProvider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                double vx, double vy, double vz) {
            return new MistParticle(level, x, y, z, vx, vy, vz, sprites);
        }
    }
}
