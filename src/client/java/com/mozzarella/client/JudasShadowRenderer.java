package com.mozzarella.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mozzarella.role.JudasShadowClientState;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * 遁影中的堕化犹大脚下那道影子：一块深色椭圆 + 一圈黑雾。
 *
 * <p>玩家模型被 {@code JudasInvisibleMixin} 隐去后，这道影子是他<b>唯一</b>的可见标识，
 * 也是别人唯一能瞄的目标，所以必须保证看得见。</p>
 *
 * <p><b>为什么同时用自绘和粒子</b>：自绘椭圆轮廓清晰，但它走 {@code WorldRenderEvents}，
 * 在 Sodium / Iris 接管渲染管线时未必被调用；粒子走的是原版实体渲染路径，兼容性最好但形状糊。
 * 两条腿一起上，任一条生效都不至于变成全隐身。</p>
 *
 * <p>粒子生成挂在<b>客户端 tick</b> 而不是渲染事件里——渲染事件每帧都调，
 * 按 {@code tickCount} 取模会在同一 tick 内反复命中，粒子量随帧率飘。</p>
 */
public final class JudasShadowRenderer {

    /** 椭圆的分段数，够圆即可。 */
    private static final int SEGMENTS = 24;
    /** 椭圆半径（格）。 */
    private static final float RADIUS = 0.75F;
    /** 持有【长子名分】时影子放大的倍率——接触范围变大了，影子也该更唬人。 */
    private static final float BIRTHRIGHT_SCALE = 1.5F;
    /** 离地高度，压过地面避免 z-fighting。 */
    private static final double LIFT = 0.05;

    private JudasShadowRenderer() {
    }

    public static void register() {
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            if (JudasShadowClientState.all().isEmpty()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null || context.matrixStack() == null) {
                return;
            }
            Vec3 cam = context.camera().getPosition();
            float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
            for (AbstractClientPlayer p : mc.level.players()) {
                if (JudasShadowClientState.isInShadow(p.getUUID())) {
                    drawShadow(context.matrixStack(), p, cam, partialTick);
                }
            }
        });

        // 粒子按 tick 生成，与帧率无关。
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null || JudasShadowClientState.all().isEmpty()) {
                return;
            }
            for (AbstractClientPlayer p : mc.level.players()) {
                if (JudasShadowClientState.isInShadow(p.getUUID())) {
                    spawnWisps(mc, p);
                }
            }
        });
    }

    /** 该人此刻影子的半径。 */
    private static float radiusOf(AbstractClientPlayer judas) {
        return JudasShadowClientState.hasBirthright(judas.getUUID())
                ? RADIUS * BIRTHRIGHT_SCALE
                : RADIUS;
    }

    private static void drawShadow(PoseStack poseStack, AbstractClientPlayer judas, Vec3 cam, float partialTick) {
        double x = judas.xo + (judas.getX() - judas.xo) * partialTick - cam.x;
        double y = judas.yo + (judas.getY() - judas.yo) * partialTick - cam.y + LIFT;
        double z = judas.zo + (judas.getZ() - judas.zo) * partialTick - cam.z;
        float radius = radiusOf(judas);

        poseStack.pushPose();
        poseStack.translate(x, y, z);
        Matrix4f mat = poseStack.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        // 2.4.0【不可隔墙目击】：影子是贴地的一片，必须让<b>深度测试</b>挡住它——
        // 墙、地板、列车门挡在前面时这片就不该出现。只关深度写入（depthMask=false），
        // 因为一片半透明贴地面的东西写深度会把它后面的水/烟/粒子剔掉。
        //
        // 刻意<b>不用</b>射线视线判定：射线会被方块形状与吸附点搞出假阴性，而假阴性意味着
        // "人看不见但他仍能被打"——那正是需求点名的漏洞。深度测试是"看得见"与"能不能被看见"
        // 天然一致的判据，且与 Sodium/Iris 无关（那是 GL 状态，不走它们的事件）。
        boolean occluded = com.mozzarella.config.MozzarellaConfig.get().judasShadowOccludedByWalls;
        if (occluded) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        } else {
            RenderSystem.disableDepthTest();
        }
        // 半透明贴地面片：不写深度，免得和地面互相剔除。
        RenderSystem.depthMask(false);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);

        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN,
                DefaultVertexFormat.POSITION_COLOR);
        // 圆心不透明、边缘淡出，成一团化开的影子而非硬边圆盘。
        buffer.addVertex(mat, 0, 0, 0).setColor(0.02F, 0.02F, 0.02F, 0.9F);
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = (Math.PI * 2) * i / SEGMENTS;
            float dx = (float) (Math.cos(angle) * radius);
            float dz = (float) (Math.sin(angle) * radius);
            buffer.addVertex(mat, dx, 0, dz).setColor(0.02F, 0.02F, 0.02F, 0.0F);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    /** 贴地黑雾：墨汁铺底、烟做点缀，保证任何渲染环境下都看得见。 */
    private static void spawnWisps(Minecraft mc, AbstractClientPlayer judas) {
        if (mc.level == null) {
            return;
        }
        float radius = radiusOf(judas);
        for (int i = 0; i < 3; i++) {
            double angle = mc.level.random.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(mc.level.random.nextDouble()) * radius;
            mc.level.addParticle(ParticleTypes.SQUID_INK,
                    judas.getX() + Math.cos(angle) * r,
                    judas.getY() + 0.06,
                    judas.getZ() + Math.sin(angle) * r,
                    0, 0.0, 0);
        }
        double angle = mc.level.random.nextDouble() * Math.PI * 2;
        mc.level.addParticle(ParticleTypes.SMOKE,
                judas.getX() + Math.cos(angle) * radius,
                judas.getY() + 0.05,
                judas.getZ() + Math.sin(angle) * radius,
                0, 0.01, 0);
    }
}
