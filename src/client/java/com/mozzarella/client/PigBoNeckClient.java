package com.mozzarella.client;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mozzarella.network.PigBoNeckPayload;
import com.mozzarella.role.PigBoNeck;

import net.exmo.sre.camera.client.AdvancedCameraDirector;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 波奇【辘轳首·伸长】的客户端：收状态、逐 tick 推长度、本人接管相机、所有人画那根长条头。
 *
 * <ul>
 *   <li><b>长度</b>：服务端只在"开始伸 / 开始收 / 结束"时发包，中间由这里按同一套规则
 *       （见 {@code PigBoNeck#advance}）自己推，两边每 tick 走同样的步长。</li>
 *   <li><b>相机</b>：复用宿主的 {@link AdvancedCameraDirector#setFixedOverride}（幽露自由视角同款）：
 *       自带两 tick 间的插值、接管期间宿主自己会藏掉手持物。朝向取本体视角，鼠标照常转。
 *       它会把视角临时切到第三人称、清除时切回原样。</li>
 *   <li><b>长条</b>：用玩家自己的皮肤把头部方块沿伸出方向拉长画一根（{@code WorldRenderEvents.AFTER_ENTITIES}），
 *       原本的头和帽子层由 {@code PigBoNeckHeadMixin} 藏起来。贴图跟着 {@code getSkin()} 走，
 *       所以「那个」、米莉亚换皮之类的效果照样生效。</li>
 * </ul>
 */
public final class PigBoNeckClient {

    /** 头部方块半边长（格）：原版头是 8 像素 = 0.5 格。 */
    private static final float HALF = 0.25f;
    /** 帽子层比头大半个像素。 */
    private static final float HAT_GROW = 0.5f / 16f;
    /** 头的中心比眼睛高一点（原版眼高 1.62，头方块中心约 1.72）；服务端量距离用同一个数。 */
    private static final double HEAD_LIFT = PigBoNeck.HEAD_LIFT;
    /**
     * 本人那根长条比实际长度短这么多：相机就在最前端，不缩短的话正前方那张脸会糊在镜头上。
     * 缩短后往回看能看到自己的脖子，往前看是干净的。
     */
    private static final float SELF_TRIM = 0.6f;

    private static final class Entry {
        float yaw;
        float pitch;
        float maxLen;
        float speed;
        float length;
        float prevLength;
        boolean retracting;
    }

    private static final Map<UUID, Entry> ENTRIES = new HashMap<>();
    private static boolean cameraTaken;

    private PigBoNeckClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(PigBoNeckPayload.TYPE,
                (payload, context) -> context.client().execute(() -> accept(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(PigBoNeckClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(context -> {
            if (ENTRIES.isEmpty() || context.matrixStack() == null || context.consumers() == null) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            Vec3 cam = context.camera().getPosition();
            float partialTick = context.tickCounter().getGameTimeDeltaPartialTick(true);
            for (AbstractClientPlayer p : mc.level.players()) {
                Entry e = ENTRIES.get(p.getUUID());
                if (e != null && !p.isInvisible()) {
                    drawNeck(context.matrixStack(), context.consumers(), mc, p, e, cam, partialTick);
                }
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        PigBoNeck.clientTip = PigBoNeckClient::tipOf;
    }

    /**
     * 客户端这名玩家此刻的头尖（与相机同一处）；没伸头返回 null。
     * 供 {@link PigBoNeck#eyeOverride} 在客户端把"眼睛"挪过来——每帧被调很多次，先判空。
     */
    private static Vec3 tipOf(net.minecraft.world.entity.Entity e, float partialTick) {
        if (ENTRIES.isEmpty()) {
            return null;
        }
        Entry en = ENTRIES.get(e.getUUID());
        if (en == null) {
            return null;
        }
        float length = Mth.lerp(partialTick, en.prevLength, en.length);
        return PigBoNeck.rawEye(e, partialTick).add(direction(en).scale(length));
    }

    /** 该玩家此刻是否伸着头（供藏头的 mixin 用）。 */
    public static boolean isExtended(UUID player) {
        return ENTRIES.containsKey(player);
    }

    public static void clear() {
        ENTRIES.clear();
        releaseCamera();
    }

    private static void accept(PigBoNeckPayload payload) {
        if (payload.phase() == PigBoNeckPayload.PHASE_NONE) {
            ENTRIES.remove(payload.player());
            return;
        }
        Entry e = ENTRIES.get(payload.player());
        if (e == null) {
            e = new Entry();
            e.prevLength = payload.length();
            ENTRIES.put(payload.player(), e);
        }
        e.yaw = payload.yaw();
        e.pitch = payload.pitch();
        e.maxLen = payload.maxLen();
        e.speed = payload.speed();
        e.length = payload.length();
        e.retracting = payload.phase() == PigBoNeckPayload.PHASE_RETRACT;
    }

    // ==================== 逐 tick ====================

    private static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (!ENTRIES.isEmpty() || cameraTaken) {
                clear();
            }
            return;
        }
        Iterator<Entry> it = ENTRIES.values().iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            e.prevLength = e.length;
            if (e.retracting) {
                e.length = Math.max(0f, e.length - e.speed);
            } else {
                e.length = Math.min(e.maxLen, e.length + e.speed);
            }
        }

        Entry self = ENTRIES.get(mc.player.getUUID());
        if (self != null) {
            // 必须用身体的眼睛：getEyePosition 在"道具从视角处发出"时已被改成头尖，再加一遍长度就翻倍了
            Vec3 tip = PigBoNeck.rawEye(mc.player, 1.0f).add(direction(self).scale(self.length));
            AdvancedCameraDirector.setFixedOverride(tip, mc.player.getYRot(),
                    Mth.clamp(mc.player.getXRot(), -89.0f, 89.0f), 0.0f);
            cameraTaken = true;
        } else {
            releaseCamera();
        }
    }

    private static void releaseCamera() {
        if (cameraTaken) {
            cameraTaken = false;
            AdvancedCameraDirector.clearFixedOverride();
        }
    }

    /** 与服务端 {@link PigBoNeck#direction} 同一公式（服务端拿它量"到头的距离"）。 */
    private static Vec3 direction(Entry e) {
        return PigBoNeck.direction(e.yaw, e.pitch);
    }

    // ==================== 头算本体的一部分 ====================

    /** 射线离头的中轴线这么近就算擦中（头半宽再放宽一点，和打身体的手感接近）。 */
    private static final double HIT_RADIUS = HALF + 0.05;

    /**
     * 武器瞄准修正链的一环（挂在 {@code FakerDummyGunTargetMixin} / {@code FakerDummyKnifeTargetMixin} 里）：
     * 这一下的射线如果先擦到某人伸出去的头，就把命中换成<b>那个人本身</b>。
     * 宿主随后照常发"打中了他"的包；服务端那头的距离由 {@code PigBoNeckGunReachMixin} /
     * {@code PigBoNeckKnifeReachMixin} 改成量到头，于是一切照"打中本人"结算。
     *
     * <p>射程同 {@code FakerDummyTargeting}：原结果到眼睛的距离就是这一下的有效射程，打在墙上就到墙为止
     * （头可以穿墙，但子弹不行，墙那边的那段头打不到）。</p>
     */
    public static HitResult adjustTarget(Player user, HitResult original) {
        if (ENTRIES.isEmpty() || user == null || original == null || !user.level().isClientSide()) {
            return original;
        }
        Vec3 eye = user.getEyePosition();
        double range = original.getLocation().distanceTo(eye);
        if (range <= 0.0) {
            return original;
        }
        Vec3 end = eye.add(user.getViewVector(1.0f).scale(range));
        Player best = null;
        double bestS = 2.0;
        for (Player p : user.level().players()) {
            Entry e = ENTRIES.get(p.getUUID());
            if (e == null || p == user || !p.isAlive() || p.isSpectator()) {
                continue;
            }
            Vec3 dir = direction(e);
            Vec3 base = PigBoNeck.rawEye(p, 1.0f).add(0, PigBoNeck.HEAD_LIFT, 0);
            Vec3 a = base.subtract(dir.scale(HALF));
            Vec3 b = base.add(dir.scale(e.length + HALF));
            double[] st = closestParams(eye, end, a, b);
            Vec3 onRay = eye.add(end.subtract(eye).scale(st[0]));
            Vec3 onNeck = a.add(b.subtract(a).scale(st[1]));
            if (onRay.distanceTo(onNeck) <= HIT_RADIUS && st[0] < bestS) {
                bestS = st[0];
                best = p;
            }
        }
        if (best == null) {
            return original;
        }
        // 打中原目标（身体本身）的距离不比头远时，交回原结果
        if (original instanceof EntityHitResult hit && hit.getEntity() == best) {
            return original;
        }
        return new EntityHitResult(best, eye.add(end.subtract(eye).scale(bestS)));
    }

    /** 两条线段 p1-q1、p2-q2 上最近点的参数 (s, t)，各在 [0,1]。（Ericson《实时碰撞检测》5.1.9） */
    private static double[] closestParams(Vec3 p1, Vec3 q1, Vec3 p2, Vec3 q2) {
        Vec3 d1 = q1.subtract(p1);
        Vec3 d2 = q2.subtract(p2);
        Vec3 r = p1.subtract(p2);
        double a = d1.dot(d1);
        double e = d2.dot(d2);
        double f = d2.dot(r);
        double s;
        double t;
        if (a <= 1.0e-9 && e <= 1.0e-9) {
            return new double[] {0, 0};
        }
        if (a <= 1.0e-9) {
            s = 0;
            t = Mth.clamp(f / e, 0, 1);
        } else {
            double c = d1.dot(r);
            if (e <= 1.0e-9) {
                t = 0;
                s = Mth.clamp(-c / a, 0, 1);
            } else {
                double b = d1.dot(d2);
                double denom = a * e - b * b;
                s = denom > 1.0e-9 ? Mth.clamp((b * f - c * e) / denom, 0, 1) : 0;
                t = (b * s + f) / e;
                if (t < 0) {
                    t = 0;
                    s = Mth.clamp(-c / a, 0, 1);
                } else if (t > 1) {
                    t = 1;
                    s = Mth.clamp((b - c) / a, 0, 1);
                }
            }
        }
        return new double[] {s, t};
    }

    // ==================== 渲染 ====================

    private static void drawNeck(PoseStack poses, MultiBufferSource buffers, Minecraft mc,
            AbstractClientPlayer player, Entry e, Vec3 cam, float partialTick) {
        float length = Mth.lerp(partialTick, e.prevLength, e.length);
        if (player == mc.player) {
            length -= SELF_TRIM;
            if (length <= 0f) {
                return; // 头还没伸出去多少，镜头几乎就在本体头里，不画
            }
        }
        Vec3 eye = PigBoNeck.rawEye(player, partialTick);
        int light = mc.getEntityRenderDispatcher().getPackedLightCoords(player, partialTick);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(player.getSkin().texture()));

        poses.pushPose();
        poses.translate(eye.x - cam.x, eye.y + HEAD_LIFT - cam.y, eye.z - cam.z);
        // 本地 +Z 转到伸出方向（与原版实体朝向同一套：先绕 Y 转 -yaw，再绕 X 转 pitch）
        poses.mulPose(Axis.YP.rotationDegrees(-e.yaw));
        poses.mulPose(Axis.XP.rotationDegrees(e.pitch));
        PoseStack.Pose pose = poses.last();
        box(vc, pose, HALF, -HALF, length + HALF, 0, light);
        box(vc, pose, HALF + HAT_GROW, -HALF - HAT_GROW, length + HALF + HAT_GROW, 32, light);
        poses.popPose();
    }

    /**
     * 画一个沿 +Z 拉长的头部方块。本地坐标：+Z 是脸朝的方向、+Y 是头顶，
     * 角色的右手边是 -X、左手边是 +X。贴图取 64×64 皮肤的头部区域（{@code u0} = 0 为头，32 为帽子层），
     * 四个侧面沿长度方向整张拉伸。
     */
    private static void box(VertexConsumer vc, PoseStack.Pose pose, float h, float zBack, float zFront,
            int u0, int light) {
        // 正面（脸）：观察者从前方看，图左边是角色的右脸（-X）
        quad(vc, pose, light, 0, 0, 1,
                -h, h, zFront, u0 + 8, 8,
                -h, -h, zFront, u0 + 8, 16,
                h, -h, zFront, u0 + 16, 16,
                h, h, zFront, u0 + 16, 8);
        // 背面（后脑勺）
        quad(vc, pose, light, 0, 0, -1,
                h, h, zBack, u0 + 24, 8,
                h, -h, zBack, u0 + 24, 16,
                -h, -h, zBack, u0 + 32, 16,
                -h, h, zBack, u0 + 32, 8);
        // 角色右侧（-X）：图左边是后脑、右边接脸
        quad(vc, pose, light, -1, 0, 0,
                -h, h, zBack, u0, 8,
                -h, -h, zBack, u0, 16,
                -h, -h, zFront, u0 + 8, 16,
                -h, h, zFront, u0 + 8, 8);
        // 角色左侧（+X）：图左边接脸、右边是后脑
        quad(vc, pose, light, 1, 0, 0,
                h, h, zFront, u0 + 16, 8,
                h, -h, zFront, u0 + 16, 16,
                h, -h, zBack, u0 + 24, 16,
                h, h, zBack, u0 + 24, 8);
        // 头顶：图上边是后脑、下边接脸
        quad(vc, pose, light, 0, 1, 0,
                -h, h, zBack, u0 + 8, 0,
                -h, h, zFront, u0 + 8, 8,
                h, h, zFront, u0 + 16, 8,
                h, h, zBack, u0 + 16, 0);
        // 下巴
        quad(vc, pose, light, 0, -1, 0,
                -h, -h, zFront, u0 + 16, 0,
                -h, -h, zBack, u0 + 16, 8,
                h, -h, zBack, u0 + 24, 8,
                h, -h, zFront, u0 + 24, 0);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, int light, float nx, float ny, float nz,
            float x0, float y0, float z0, float u0, float v0,
            float x1, float y1, float z1, float u1, float v1,
            float x2, float y2, float z2, float u2, float v2,
            float x3, float y3, float z3, float u3, float v3) {
        vertex(vc, pose, light, nx, ny, nz, x0, y0, z0, u0, v0);
        vertex(vc, pose, light, nx, ny, nz, x1, y1, z1, u1, v1);
        vertex(vc, pose, light, nx, ny, nz, x2, y2, z2, u2, v2);
        vertex(vc, pose, light, nx, ny, nz, x3, y3, z3, u3, v3);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, int light, float nx, float ny, float nz,
            float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x, y, z)
                .setColor(-1)
                .setUv(u / 64f, v / 64f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }
}
