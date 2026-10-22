package com.mozzarella.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.network.FogShadow2StatePayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * 雾影·改这一伙人在本地客户端上的样子，由服务端的 {@code FogShadow2StatePayload} 维护。
 *
 * <p>三件事都只能在<b>观察者自己的客户端</b>上判：</p>
 * <ul>
 *   <li><b>本相</b>：只有正被显形的那个人看得见雾影的黑色本相，别人眼里他还是原来的皮肤。</li>
 *   <li><b>残像</b>：除了雾影一伙，谁也看不见——除非雾影正在显形，那时残像一并现身。</li>
 *   <li><b>散形换皮</b>：雾影顶着最后打他那个人的皮，这个是给<b>所有人</b>看的。</li>
 * </ul>
 *
 * <p>放在 {@code com.mozzarella.client} 而不是 mixin 包——mixins.json 声明的包禁止被普通类引用。</p>
 */
public final class FogShadow2ClientState {

    /** 雾影 UUID → 正在对谁显露本相。 */
    private static final Map<UUID, UUID> manifests = new HashMap<>();

    /** 雾影 UUID → 顶着谁的皮。 */
    private static final Map<UUID, UUID> disguises = new HashMap<>();

    /** 谁是残像。 */
    private static final Set<UUID> afterimages = new HashSet<>();

    /** 残像此刻是否对全场可见。 */
    private static boolean afterimagesVisible = false;

    /** 强制转头：目标实体 id 与剩余刻数。 */
    private static int stareEntityId = -1;
    private static int stareTicks = 0;

    /** 取别人皮肤时置位，挡住递归（见 {@link FogShadowScrambledSkins} 里同样的坑）。 */
    private static boolean resolving = false;

    private FogShadow2ClientState() {
    }

    // ==================== 收包 ====================

    public static void accept(FogShadow2StatePayload payload) {
        manifests.clear();
        for (int i = 0; i < payload.manifestShadows().size() && i < payload.manifestTargets().size(); i++) {
            manifests.put(payload.manifestShadows().get(i), payload.manifestTargets().get(i));
        }
        disguises.clear();
        for (int i = 0; i < payload.disguiseShadows().size() && i < payload.disguiseSkins().size(); i++) {
            disguises.put(payload.disguiseShadows().get(i), payload.disguiseSkins().get(i));
        }
        afterimages.clear();
        afterimages.addAll(payload.afterimages());
        afterimagesVisible = payload.afterimagesVisible();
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

    public static void reset() {
        manifests.clear();
        disguises.clear();
        afterimages.clear();
        afterimagesVisible = false;
        setStare(-1, 0);
        resolving = false;
    }

    // ==================== 查询 ====================

    /**
     * 本地玩家是不是这一伙人（雾影或残像）——他们互相看得见。
     *
     * <p>直接问职业：客户端自己那份 {@code SREGameWorldComponent} 里有自己的职业，
     * 不必再单开一条广播（凑so 的穿墙弹判定也是这么读的）。</p>
     */
    private static boolean localIsInsider() {
        Player self = Minecraft.getInstance().player;
        if (self == null) {
            return false;
        }
        return com.mozzarella.role.FogShadow2Role.isFogShadow2(self)
                || com.mozzarella.role.FogShadowAfterimageRole.isAfterimage(self);
    }

    /**
     * 这个实体现在是不是"别人看不见的残像"。
     *
     * <p>残像自己、雾影一伙、旁观者与已出局的人都放行。</p>
     */
    public static boolean isHiddenFrom(Entity entity, Player viewer) {
        if (!(entity instanceof Player target) || viewer == null) {
            return false;
        }
        if (target == viewer || viewer.isSpectator()) {
            return false;
        }
        if (!afterimages.contains(target.getUUID())) {
            return false;
        }
        if (afterimagesVisible) {
            return false; // 雾影正在显形，残像一并现身
        }
        return !localIsInsider();
    }

    public static boolean isHiddenFromLocal(Entity entity) {
        return isHiddenFrom(entity, Minecraft.getInstance().player);
    }

    /**
     * 本地玩家看 {@code player} 时该用哪张皮肤；不用换则返回 null。
     *
     * <p>顺序要紧：<b>本相优先于散形的伪装</b>——正在被显形的那个人看到的必须是黑色本相，
     * 哪怕雾影同时顶着别人的皮。</p>
     */
    public static PlayerSkin skinFor(AbstractClientPlayer player) {
        if (resolving || player == null) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        Player self = mc.player;
        if (self == null || mc.level == null) {
            return null;
        }
        UUID id = player.getUUID();

        UUID target = manifests.get(id);
        if (target != null && target.equals(self.getUUID())) {
            return trueForm(player);
        }

        UUID skinOwner = disguises.get(id);
        if (skinOwner != null && !skinOwner.equals(id)) {
            if (!(mc.level.getPlayerByUUID(skinOwner) instanceof AbstractClientPlayer source)) {
                return null;
            }
            resolving = true;
            try {
                return source.getSkin();
            } finally {
                resolving = false;
            }
        }
        return null;
    }

    /** 黑色本相。沿用旧雾影那张 {@code shadow_a.png}，不另做素材。 */
    private static PlayerSkin trueForm(AbstractClientPlayer player) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
                "textures/entity/fog_shadow/shadow_a.png");
        PlayerSkin.Model model;
        resolving = true;
        try {
            model = player.getSkin().model();
        } finally {
            resolving = false;
        }
        return new PlayerSkin(texture, null, null, null, model, true);
    }

    // ==================== 强制转头 ====================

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
}
