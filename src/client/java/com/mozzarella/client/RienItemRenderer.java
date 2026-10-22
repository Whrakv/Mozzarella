package com.mozzarella.client;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Vector3f;
import org.slf4j.LoggerFactory;

/** Solid mesh parts preserve forged blade bevels, cylindrical hafts and open chain links. */
public final class RienItemRenderer {
    private static final Map<String, Mesh> MODELS = new HashMap<>();
    private static final ResourceLocation TEXTURE = RienLogic.id("textures/item/rien/materials.png");
    private static final class Mesh { float[][] vertices = new float[0][]; Face[] faces = new Face[0]; }
    private static final class Face { int[] v; int material; }
    private RienItemRenderer() {}

    public static void register() {
        // Draw the supplied non-square image directly, without forcing the shared item atlas to mip level zero.
        BuiltinItemRendererRegistry.INSTANCE.register(com.mozzarella.item.RienFuriosoItem.INSTANCE,
                (stack, context, poses, buffers, light, overlay) -> {
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(
                    RienLogic.id("textures/item/rien/furioso.png")));
            var pose = poses.last();
            float left = .032f, right = .968f;
            out.addVertex(pose, left, 0, .5f).setColor(255,255,255,255).setUv(0,1).setOverlay(overlay).setLight(light).setNormal(pose,0,0,1);
            out.addVertex(pose, right, 0, .5f).setColor(255,255,255,255).setUv(1,1).setOverlay(overlay).setLight(light).setNormal(pose,0,0,1);
            out.addVertex(pose, right, 1, .5f).setColor(255,255,255,255).setUv(1,0).setOverlay(overlay).setLight(light).setNormal(pose,0,0,1);
            out.addVertex(pose, left, 1, .5f).setColor(255,255,255,255).setUv(0,0).setOverlay(overlay).setLight(light).setNormal(pose,0,0,1);
        });
        register(RienWeaponItem.STAFF, "staff");
        register(RienWeaponItem.FORMS[RienRules.SCYTHE], "scythe");
        register(RienWeaponItem.FORMS[RienRules.SPOON], "spoon");
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            public ResourceLocation getFabricId() { return RienLogic.id("rien_meshes"); }
            public void onResourceManagerReload(ResourceManager manager) { MODELS.clear(); }
        });
    }
    private static void register(RienWeaponItem item, String name) {
        BuiltinItemRendererRegistry.INSTANCE.register(item, (stack, context, poses, buffers, light, overlay) -> {
            Mesh mesh = MODELS.computeIfAbsent(name, RienItemRenderer::load);
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
            PoseStack.Pose pose = poses.last();
            for (Face face : mesh.faces) {
                float[] a = mesh.vertices[face.v[0]], b = mesh.vertices[face.v[1]], c = mesh.vertices[face.v[2]];
                Vector3f normal = new Vector3f(b[0]-a[0], b[1]-a[1], b[2]-a[2])
                        .cross(c[0]-a[0], c[1]-a[1], c[2]-a[2]);
                if (normal.lengthSquared() < 1e-10f) continue;
                normal.normalize();
                float u = ((face.material % 4) * 8 + 4) / 32f;
                float v = ((face.material / 4) * 8 + 4) / 32f;
                for (int i = 0; i < 4; i++) {
                    float[] point = mesh.vertices[face.v[Math.min(i, face.v.length - 1)]];
                    out.addVertex(pose, point[0]/16f, point[1]/16f, point[2]/16f)
                            .setColor(255, 255, 255, 255).setUv(u, v).setOverlay(overlay).setLight(light)
                            .setNormal(pose, normal.x, normal.y, normal.z);
                }
            }
        });
    }
    private static Mesh load(String name) {
        try (Reader reader = Minecraft.getInstance().getResourceManager()
                .getResourceOrThrow(RienLogic.id("models/rien/" + name + ".json")).openAsReader()) {
            return new Gson().fromJson(reader, Mesh.class);
        } catch (Exception ex) {
            LoggerFactory.getLogger("mozzarella/rien").error("Unable to load Rien mesh {}", name, ex);
            return new Mesh();
        }
    }
}
