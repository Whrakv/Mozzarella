package com.mozzarella.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * 自定义玩家玩偶模型。UV 数据来自 Blockbench 导出的 plush_model_finish.json。
 */
public class MozzarellaPlushModel {
    private static final float TEX_SIZE = 64f;

    private record FaceUV(Direction dir, float u0, float v0, float u1, float v1, int rotation) {}
    private record Elem(float x0, float y0, float z0, float x1, float y1, float z1,
            float pivotX, float pivotY, float pivotZ,
            Direction.Axis axis, float angleDeg, FaceUV[] faces) {}

    private static FaceUV f(Direction dir, float u0, float v0, float u1, float v1, int rot) {
        return new FaceUV(dir, u0 * 4f, v0 * 4f, u1 * 4f, v1 * 4f, rot);
    }

    private static Elem e(float x0, float y0, float z0, float x1, float y1, float z1,
            Float pivotX, Float pivotY, Float pivotZ,
            Direction.Axis axis, float angle, FaceUV... faces) {
        return new Elem(x0, y0, z0, x1, y1, z1,
                pivotX == null ? 0 : pivotX, pivotY == null ? 0 : pivotY, pivotZ == null ? 0 : pivotZ,
                axis, angle, faces);
    }

    private static final Elem[] ELEMENTS = new Elem[] {
            e(3.4f, -0.1f, 7f, 12.6f, 2.1f, 12.45f, null, null, null, null, 0f,
                    f(Direction.NORTH, 5, 7, 7, 8, 0), f(Direction.EAST, 4, 7, 5, 8, 0),
                    f(Direction.SOUTH, 8, 7, 10, 8, 0), f(Direction.WEST, 7, 7, 8, 8, 0),
                    f(Direction.UP, 5, 8, 7, 7, 0), f(Direction.DOWN, 7, 7, 5, 8, 0)),
            e(9.01f, 0.01f, 5.01f, 10.99f, 1.99f, 7.99f, 10f, 0f, 7f, Direction.Axis.Y, -22.5f,
                    f(Direction.NORTH, 2, 5, 3, 4, 0), f(Direction.EAST, 0, 5, 1, 8, 270),
                    f(Direction.SOUTH, 2, 5, 1, 4, 0), f(Direction.WEST, 3, 8, 2, 5, 270),
                    f(Direction.UP, 2, 5, 1, 8, 180), f(Direction.DOWN, 3, 5, 4, 8, 0)),
            e(9f, 0f, 5f, 11f, 2f, 8f, 10f, 0f, 7f, Direction.Axis.Y, -22.5f,
                    f(Direction.NORTH, 2, 9, 3, 8, 0), f(Direction.EAST, 0, 9, 1, 12, 270),
                    f(Direction.SOUTH, 2, 9, 1, 8, 0), f(Direction.WEST, 3, 12, 2, 9, 270),
                    f(Direction.UP, 2, 9, 1, 12, 180), f(Direction.DOWN, 3, 9, 4, 12, 0)),
            e(8.5f, 0f, 3f, 11.5f, 3f, 5f, 10f, 0f, 7f, Direction.Axis.Y, -22.5f,
                    f(Direction.NORTH, 2, 5, 3, 4, 0), f(Direction.EAST, 0, 7.25f, 1, 8, 270),
                    f(Direction.SOUTH, 2, 5, 1, 4, 0), f(Direction.WEST, 2, 7.25f, 3, 8, 90),
                    f(Direction.UP, 2, 7.25f, 1, 8, 180), f(Direction.DOWN, 3, 7.25f, 4, 8, 0)),
            e(5.01f, 0.01f, 5.01f, 6.99f, 1.99f, 7.99f, 6f, 0f, 7f, Direction.Axis.Y, 22.5f,
                    f(Direction.NORTH, 6, 13, 7, 12, 0), f(Direction.EAST, 4, 13, 5, 16, 270),
                    f(Direction.SOUTH, 6, 13, 5, 12, 0), f(Direction.WEST, 6, 16, 7, 13, 270),
                    f(Direction.UP, 6, 13, 5, 16, 180), f(Direction.DOWN, 7, 13, 8, 16, 0)),
            e(5f, 0f, 5f, 7f, 2f, 8f, 6f, 0f, 7f, Direction.Axis.Y, 22.5f,
                    f(Direction.NORTH, 2, 13, 3, 12, 0), f(Direction.EAST, 0, 13, 1, 16, 270),
                    f(Direction.SOUTH, 2, 13, 1, 12, 0), f(Direction.WEST, 2, 16, 3, 13, 270),
                    f(Direction.UP, 2, 13, 1, 16, 180), f(Direction.DOWN, 3, 13, 4, 16, 0)),
            e(4.5f, 0f, 3f, 7.5f, 3f, 5f, 6f, 0f, 7f, Direction.Axis.Y, 22.5f,
                    f(Direction.NORTH, 6, 13, 7, 12, 0), f(Direction.EAST, 4, 15.25f, 5, 16, 270),
                    f(Direction.SOUTH, 6, 13, 5, 12, 0), f(Direction.WEST, 6, 15.25f, 7, 16, 90),
                    f(Direction.UP, 6, 15.25f, 5, 16, 180), f(Direction.DOWN, 7, 15.25f, 8, 16, 0)),
            e(9.9f, 3.9f, 8.4f, 15.1f, 6.1f, 10.6f, 11f, 5f, 9.5f, Direction.Axis.Z, -22.5f,
                    f(Direction.NORTH, 11, 5, 11.75f, 8, 90), f(Direction.EAST, 11.75f, 4, 12.5f, 5, 90),
                    f(Direction.SOUTH, 12.75f, 5, 13.5f, 8, 270), f(Direction.WEST, 11.75f, 5, 11, 4, 270),
                    f(Direction.UP, 10, 8, 11, 5, 270), f(Direction.DOWN, 11.75f, 5, 12.75f, 8, 270)),
            e(0.9f, 3.9f, 8.4f, 6.1f, 6.1f, 10.6f, 5f, 5f, 9.5f, Direction.Axis.Z, 22.5f,
                    f(Direction.NORTH, 9, 13, 9.75f, 16, 270), f(Direction.EAST, 9.75f, 13, 9, 12, 90),
                    f(Direction.SOUTH, 10.75f, 13, 11.5f, 16, 90), f(Direction.WEST, 9.75f, 12, 10.5f, 13, 270),
                    f(Direction.UP, 9.75f, 16, 10.75f, 13, 90), f(Direction.DOWN, 8, 13, 9, 16, 90)),
            e(5.5f, 0.25f, 7.5f, 10.5f, 6.25f, 11.5f, null, null, null, null, 0f,
                    f(Direction.NORTH, 5, 5, 7, 8, 0), f(Direction.EAST, 4, 5, 5, 8, 0),
                    f(Direction.SOUTH, 8, 5, 10, 8, 0), f(Direction.WEST, 7, 5, 8, 8, 0),
                    f(Direction.UP, 7, 5, 5, 4, 0), f(Direction.DOWN, 9, 4, 7, 5, 0)),
            e(5.25f, 0f, 7.25f, 10.75f, 6.5f, 11.75f, null, null, null, null, 0f,
                    f(Direction.NORTH, 5, 9, 7, 12, 0), f(Direction.EAST, 4, 9, 5, 12, 0),
                    f(Direction.SOUTH, 8, 9, 10, 12, 0), f(Direction.WEST, 7, 9, 8, 12, 0),
                    f(Direction.UP, 7, 9, 5, 8, 0), f(Direction.DOWN, 9, 8, 7, 9, 0)),
            e(3.5f, 6f, 5f, 12.5f, 15f, 14f, 8f, 6f, 9f, Direction.Axis.Y, 0f,
                    f(Direction.NORTH, 2, 2, 4, 4, 0), f(Direction.EAST, 0, 2, 2, 4, 0),
                    f(Direction.SOUTH, 6, 2, 8, 4, 0), f(Direction.WEST, 4, 2, 6, 4, 0),
                    f(Direction.UP, 4, 0, 2, 2, 180), f(Direction.DOWN, 4, 2, 6, 0, 180)),
            e(3.25f, 5.75f, 4.75f, 12.75f, 15.25f, 14.25f, 8f, 6f, 9f, Direction.Axis.Y, 0f,
                    f(Direction.NORTH, 10, 2, 12, 4, 0), f(Direction.EAST, 8, 2, 10, 4, 0),
                    f(Direction.SOUTH, 14, 2, 16, 4, 0), f(Direction.WEST, 12, 2, 14, 4, 0),
                    f(Direction.UP, 12, 0, 10, 2, 180), f(Direction.DOWN, 12, 2, 14, 0, 180)),
    };

    public static void render(PoseStack poseStack, VertexConsumer buffer, int light, int overlay) {
        for (Elem el : ELEMENTS) {
            poseStack.pushPose();
            if (el.axis() != null && el.angleDeg() != 0f) {
                poseStack.translate(el.pivotX() / 16f, el.pivotY() / 16f, el.pivotZ() / 16f);
                switch (el.axis()) {
                    case X -> poseStack.mulPose(Axis.XP.rotationDegrees(el.angleDeg()));
                    case Y -> poseStack.mulPose(Axis.YP.rotationDegrees(el.angleDeg()));
                    case Z -> poseStack.mulPose(Axis.ZP.rotationDegrees(el.angleDeg()));
                }
                poseStack.translate(-el.pivotX() / 16f, -el.pivotY() / 16f, -el.pivotZ() / 16f);
            }
            renderElement(poseStack, buffer, el, light, overlay);
            poseStack.popPose();
        }
    }

    /**
     * 复用的几何缓冲（1.13.2.24）。
     *
     * <p>原来 {@code renderElement} 每个面都现建 {@code float[][]}（角点 + UV）与两个 {@code Vector3f}，
     * 单面约 17 个短命对象、12 个 Elem × 6 面 ≈ <b>1200+ 个对象/只/帧</b>——玩偶拿在手上、摆在地上、
     * 放在展示框里都会每帧重算。这里改成静态复用缓冲，数学与写出结果逐位不变。</p>
     */
    private static final float[][] SCRATCH_POS = new float[4][3];
    private static final float[][] SCRATCH_UV = new float[4][2];
    private static final float[] SCRATCH_NORMAL = new float[3];
    private static final Vector3f SCRATCH_VEC = new Vector3f();
    private static final Vector3f SCRATCH_NORM = new Vector3f();

    private static void renderElement(PoseStack poseStack, VertexConsumer buffer, Elem el, int light, int overlay) {
        float x0 = el.x0() / 16f, y0 = el.y0() / 16f, z0 = el.z0() / 16f;
        float x1 = el.x1() / 16f, y1 = el.y1() / 16f, z1 = el.z1() / 16f;
        Matrix4f pose = poseStack.last().pose();
        Matrix3f normalMat = poseStack.last().normal();
        for (FaceUV face : el.faces()) {
            cornersFor(face.dir(), x0, y0, z0, x1, y1, z1, SCRATCH_POS);
            normalFor(face.dir(), SCRATCH_NORMAL);
            uvFor(face, SCRATCH_UV);
            Vector3f norm = SCRATCH_NORM
                    .set(SCRATCH_NORMAL[0], SCRATCH_NORMAL[1], SCRATCH_NORMAL[2]).mul(normalMat);
            for (int i = 0; i < 4; i++) {
                float[] p = SCRATCH_POS[i];
                // 与原来的 new Vector3f(...).mulPosition(pose) 等价（同一个 JOML 变换），只是不再分配
                Vector3f v = pose.transformPosition(p[0], p[1], p[2], SCRATCH_VEC);
                buffer.addVertex(v.x(), v.y(), v.z())
                        .setColor(1f, 1f, 1f, 1f)
                        .setUv(SCRATCH_UV[i][0] / TEX_SIZE, SCRATCH_UV[i][1] / TEX_SIZE)
                        .setOverlay(overlay).setLight(light)
                        .setNormal(norm.x(), norm.y(), norm.z());
            }
        }
    }

    /** 把某个朝向的四个角点写进 out（不再新建数组，见 {@link #SCRATCH_POS}）。 */
    private static void cornersFor(Direction dir, float x0, float y0, float z0, float x1, float y1,
            float z1, float[][] out) {
        switch (dir) {
            case NORTH -> {
                set(out[0], x1, y1, z0); set(out[1], x0, y1, z0);
                set(out[2], x0, y0, z0); set(out[3], x1, y0, z0);
            }
            case SOUTH -> {
                set(out[0], x0, y1, z1); set(out[1], x1, y1, z1);
                set(out[2], x1, y0, z1); set(out[3], x0, y0, z1);
            }
            case EAST -> {
                set(out[0], x1, y1, z1); set(out[1], x1, y1, z0);
                set(out[2], x1, y0, z0); set(out[3], x1, y0, z1);
            }
            case WEST -> {
                set(out[0], x0, y1, z0); set(out[1], x0, y1, z1);
                set(out[2], x0, y0, z1); set(out[3], x0, y0, z0);
            }
            case UP -> {
                set(out[0], x1, y1, z0); set(out[1], x0, y1, z0);
                set(out[2], x0, y1, z1); set(out[3], x1, y1, z1);
            }
            case DOWN -> {
                set(out[0], x0, y0, z0); set(out[1], x1, y0, z0);
                set(out[2], x1, y0, z1); set(out[3], x0, y0, z1);
            }
        }
    }

    private static void set(float[] row, float x, float y, float z) {
        row[0] = x;
        row[1] = y;
        row[2] = z;
    }

    private static void normalFor(Direction dir, float[] out) {
        switch (dir) {
            case NORTH -> set(out, 0, 0, -1);
            case SOUTH -> set(out, 0, 0, 1);
            case EAST -> set(out, 1, 0, 0);
            case WEST -> set(out, -1, 0, 0);
            case UP -> set(out, 0, 1, 0);
            case DOWN -> set(out, 0, -1, 0);
        }
    }

    /** 与原来"建 base 表再按 shift 取项"完全等价，只是不建中间数组。 */
    private static void uvFor(FaceUV face, float[][] out) {
        int rot = face.rotation() / 90;
        int shift = (4 - rot % 4) % 4; // Blockbench 顺时针旋转
        for (int i = 0; i < 4; i++) {
            switch ((i + shift) % 4) {
                case 0 -> { out[i][0] = face.u0(); out[i][1] = face.v0(); }
                case 1 -> { out[i][0] = face.u1(); out[i][1] = face.v0(); }
                case 2 -> { out[i][0] = face.u1(); out[i][1] = face.v1(); }
                default -> { out[i][0] = face.u0(); out[i][1] = face.v1(); }
            }
        }
    }
}
