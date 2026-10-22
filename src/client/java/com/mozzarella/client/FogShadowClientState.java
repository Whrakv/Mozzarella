package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.role.FogShadowLogic;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 雾影在本地客户端上的状态，由服务端的 {@code FogShadowStatePayload} 广播维护。
 *
 * <p>三处要用：<b>隐形</b>（{@code FogShadowInvisibleMixin} 改 {@code Entity#isInvisible}）、
 * <b>刀枪射线剔除</b>（三个 {@code FogShadow*TargetMixin}）、<b>纯黑皮肤</b>
 * （{@code OnGettingPlayerSkin} 监听）。这些判定全都跑在<b>观察者自己</b>的客户端上，
 * 而原版 MobEffect 只同步给持有者本人，所以状态必须自己广播。</p>
 *
 * <p>另外还管着显形时的<b>强制转头</b>：被抓住的人在这几秒里视线被钉在雾影身上。</p>
 *
 * <p>放在 {@code com.mozzarella.client} 而不是 mixin 包——mixins.json 声明的包禁止被普通类引用
 * （踩过一次运行时 {@code IllegalClassLoadError}）。</p>
 */
public final class FogShadowClientState {

    /** 雾影 UUID → 当前形态。表里没有 = 不是雾影 / 本相还没显现。 */
    private static final Map<UUID, Entry> fogShadows = new HashMap<>();

    private record Entry(boolean manifest, int skinVariant) {
    }

    /** 强制转头：目标实体 id 与剩余刻数。 */
    private static int stareEntityId = -1;
    private static int stareTicks = 0;

    private FogShadowClientState() {
    }

    // ==================== 收包入口 ====================

    public static void set(UUID player, boolean active, boolean manifest, int skinVariant) {
        if (!active) {
            fogShadows.remove(player);
        } else {
            fogShadows.put(player, new Entry(manifest, skinVariant));
        }
    }

    public static void setStare(int entityId, int ticks) {
        if (ticks <= 0) {
            stareEntityId = -1;
            stareTicks = 0;
        } else {
            stareEntityId = entityId;
            stareTicks = ticks;
        }
    }

    // ==================== 查询 ====================

    /** 该玩家是不是本局的雾影（本相已显现）。 */
    public static boolean isFogShadow(UUID player) {
        return fogShadows.containsKey(player);
    }

    /** 该玩家此刻是否处于<b>隐匿</b>态。 */
    public static boolean isHidden(UUID player) {
        Entry entry = fogShadows.get(player);
        return entry != null && !entry.manifest();
    }

    /**
     * 这个实体现在是不是"隐匿中的雾影"——本地玩家看不见、也打不到他。
     *
     * <p>雾影<b>自己</b>不受影响（他得看得见自己），旁观者与已出局的玩家也放行（他们看得见一切）。</p>
     */
    public static boolean isHiddenFrom(Entity entity, Player viewer) {
        if (!(entity instanceof Player target) || viewer == null) {
            return false;
        }
        if (target == viewer) {
            return false;
        }
        if (viewer.isSpectator()) {
            return false;
        }
        return isHidden(target.getUUID());
    }

    /** 本地玩家看这个实体时，是不是隐匿中的雾影。 */
    public static boolean isHiddenFromLocal(Entity entity) {
        return isHiddenFrom(entity, Minecraft.getInstance().player);
    }

    /** 该雾影现在该用哪张皮肤；不是雾影则返回 null。 */
    public static ResourceLocation skinTexture(UUID player) {
        Entry entry = fogShadows.get(player);
        if (entry == null) {
            return null;
        }
        return textureFor(entry.skinVariant());
    }

    /**
     * 皮肤变体 → 材质路径。本相两张（{@code shadow_a} / {@code shadow_b}，显形时五五开），
     * 外加一张彩蛋（{@code egg}）。取不到就退回本相 A，免得万一少了张图就满屏紫黑格子。
     */
    private static ResourceLocation textureFor(int variant) {
        String name = switch (variant) {
            case FogShadowLogic.SKIN_SHADOW_B -> "shadow_b";
            case FogShadowLogic.SKIN_EGG -> "egg";
            default -> "shadow_a";
        };
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                "textures/entity/fog_shadow/" + name + ".png");
        if ("shadow_a".equals(name)) {
            return texture;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.getResourceManager().getResource(texture).isPresent()) {
            return texture;
        }
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                "textures/entity/fog_shadow/shadow_a.png");
    }

    public static boolean isStaring() {
        return stareTicks > 0;
    }

    /**
     * 被"抓住"期间的视野拉近倍率（1.0 = 不拉近）。
     *
     * <p>与伪造家盯脸惩罚共用 {@code FakerStareFovMixin} 那个注入点——
     * 两条 {@code @Inject} 挂同一个 RETURN 没问题（会冲突的是 {@code @Redirect}）。</p>
     */
    public static float stareZoom() {
        if (stareTicks <= 0) {
            return 1.0f;
        }
        return Math.max(1.0f, com.mozzarella.config.MozzarellaConfig.get().fogShadowStareZoomPercent / 100.0f);
    }

    // ==================== 每客户端 tick ====================

    /** 倒计时 + 把本地玩家的视线钉在雾影身上。 */
    public static void clientTick(Minecraft mc) {
        if (stareTicks <= 0) {
            return;
        }
        stareTicks--;
        if (mc.player == null || mc.level == null) {
            setStare(-1, 0);
            return;
        }
        Entity target = mc.level.getEntity(stareEntityId);
        if (target == null || !target.isAlive()) {
            setStare(-1, 0);
            return;
        }
        lookAt(mc, target);
    }

    /** 把本地玩家的 yaw/pitch 直接对准目标。 */
    private static void lookAt(Minecraft mc, Entity target) {
        Vec3 eye = mc.player.getEyePosition();
        Vec3 face = new Vec3(target.getX(), target.getEyeY(), target.getZ());
        Vec3 delta = face.subtract(eye);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yHeadRot = yaw;
        mc.player.yBodyRot = yaw;
        mc.player.setYHeadRot(yaw);
    }

    /** 退出世界 / 开新局时清干净。 */
    public static void reset() {
        fogShadows.clear();
        setStare(-1, 0);
    }
}
