package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.entity.LivestreamEntity;
import com.mozzarella.item.ModItems;
import com.mozzarella.role.CocoRole;
import com.mozzarella.role.KoishiVision;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import org.agmas.noellesroles.client.event.RoleHudRenderCallback;

/**
 * 【千里眼魔法】——屏幕右侧列出正在<b>看可可自拍照</b>的人，按人数均分右侧纵向区域，
 * 保留原案"两个人各占 1/2、三个各占 1/3"的分区观感。
 *
 * <p>照片就是她铺在地图上的眼睛：贴在哪，哪里就成了监控点。注视她本人<b>不</b>触发，
 * 她自己看自己的照片也不算。</p>
 *
 * <p>原案要的是在右侧实时渲染每个注视者的<b>视角画面</b>。那需要每帧把世界额外渲染 N 遍到离屏
 * 缓冲，开销随注视人数成倍增长；而且客户端只加载自己周围的区块，别人视角里的东西本地往往没有
 * 数据，会渲染成空洞。经确认改为信息等价的面板：谁在看、几个人在看、离那张照片多远。</p>
 *
 * <p>判定包含<b>遮挡检测</b>：隔着墙看不算，面板只列真正能看到照片的人。</p>
 *
 * <p>全部在客户端本地算完，不需要网络包：展示框实体与其他玩家的朝向本来就随实体同步。
 * 每 {@value #REFRESH_INTERVAL} tick 重算一次并缓存，避免逐帧做射线检测。</p>
 */
public final class CocoGazeHud {


    /** 重算间隔（tick）。射线检测不便逐帧做。 */
    private static final int REFRESH_INTERVAL = 5;

    /** 面板占据右侧纵向区域的起止比例。 */
    private static final float BAND_TOP = 0.25F;
    private static final float BAND_BOTTOM = 0.75F;

    private static List<Watcher> cached = List.of();
    private static long lastRefreshTick = Long.MIN_VALUE;

    /** 本人是否处于魔女化：由服务端同步（{@code CocoWitchStatePayload}）。 */
    private static boolean witchActive;

    public static void setWitchActive(boolean active) {
        witchActive = active;
        lastRefreshTick = Long.MIN_VALUE; // 状态一变立刻重算，不等下一个刷新周期
    }

    /** 一名注视者：本人 + 他离那张照片（或直播设备）的距离（格）。 */
    public record Watcher(AbstractClientPlayer player, int distance) {
        public String name() {
            return player.getGameProfile().getName();
        }
    }

    /**
     * 当前计入千里眼的人，供【千里眼·凝视】的选人界面使用。
     * 名单本就在客户端算出，不必再走一次网络。
     */
    public static List<Watcher> currentWatchers() {
        Minecraft client = Minecraft.getInstance();
        if (client != null && client.level != null && client.player != null) {
            refreshIfDue(client);
        }
        return cached;
    }

    private CocoGazeHud() {
    }

    public static void register() {
        RoleHudRenderCallback.EVENT.register(CocoRole.ID, (context, tickCounter) -> {
            Minecraft client = Minecraft.getInstance();
            if (client == null || client.player == null || client.level == null
                    || client.player.isSpectator()) {
                return;
            }
            refreshIfDue(client);
            if (cached.isEmpty()) {
                return;
            }

            var font = client.font;
            int width = context.guiWidth();
            int height = context.guiHeight();
            int bandTop = (int) (height * BAND_TOP);
            int bandHeight = (int) (height * (BAND_BOTTOM - BAND_TOP));
            int slot = Math.max(font.lineHeight * 2, bandHeight / cached.size());

            Component title = Component.translatable("hud.mozzarella.coco.gaze", cached.size());
            context.drawString(font, title, width - font.width(title) - 8,
                    bandTop - font.lineHeight - 4, CocoRole.COLOR);

            for (int i = 0; i < cached.size(); i++) {
                Watcher w = cached.get(i);
                int y = bandTop + slot * i + (slot - font.lineHeight) / 2;
                Component line = Component.translatable("hud.mozzarella.coco.gaze_entry",
                        w.name(), w.distance());
                // 名单顺序与凝视选人界面一致，方便对照。
                context.drawString(font, line, width - font.width(line) - 8, y, CocoRole.COLOR);
            }
        });
    }

    private static void refreshIfDue(Minecraft client) {
        long now = client.level.getGameTime();
        if (now - lastRefreshTick < REFRESH_INTERVAL && now >= lastRefreshTick) {
            return;
        }
        lastRefreshTick = now;
        cached = collectWatchers(client);
    }

    /**
     * 收集所有计入千里眼的其他玩家：正在看任意一张自拍照的人，以及——出镜直播时——
     * 正在看直播设备的人。同一人只记一次，取最近的那个目标。
     */
    private static List<Watcher> collectWatchers(Minecraft client) {
        // 魔女化时全场都在她的千里眼里，不再需要照片当眼睛。
        if (witchActive) {
            List<Watcher> all = new ArrayList<>();
            for (AbstractClientPlayer other : client.level.players()) {
                if (other == client.player || !other.isAlive() || other.isSpectator()) {
                    continue;
                }
                all.add(new Watcher(other, (int) client.player.distanceTo(other)));
            }
            all.sort((a, b) -> Integer.compare(a.distance(), b.distance()));
            return all;
        }

        List<Entity> targets = new ArrayList<>(findPhotoFrames(client));
        // 出镜时，直播设备等同于一张"活的照片"：看它的人也算在看她。
        for (Entity e : client.level.entitiesForRendering()) {
            if (e instanceof LivestreamEntity device && device.isOnCamera()) {
                targets.add(device);
            }
        }
        if (targets.isEmpty()) {
            return List.of();
        }
        List<Watcher> watchers = new ArrayList<>();
        for (AbstractClientPlayer other : client.level.players()) {
            if (other == client.player || !other.isAlive() || other.isSpectator()) {
                continue;
            }
            double best = -1;
            for (Entity target : targets) {
                double d = gazeDistance(client, other, target);
                if (d >= 0 && (best < 0 || d < best)) {
                    best = d;
                }
            }
            if (best >= 0) {
                watchers.add(new Watcher(other, (int) best));
            }
        }
        return watchers;
    }

    /** 场上所有装着自拍照的展示框。 */
    private static List<ItemFrame> findPhotoFrames(Minecraft client) {
        List<ItemFrame> photos = new ArrayList<>();
        for (Entity e : client.level.entitiesForRendering()) {
            if (e instanceof ItemFrame frame && frame.getItem().is(ModItems.COCO_PHOTO)) {
                photos.add(frame);
            }
        }
        return photos;
    }

    /**
     * 判断某人是否正看着某个目标（照片或出镜中的直播设备）。
     *
     * <p>判定口径直接复用古明地恋的 {@link KoishiVision#canSee}：前方 145° 锥
     * （{@code FACING_DOT = 0.3}）+ {@code Block.VISUAL} 射线（玻璃等透明方块不挡）。
     * 早先自己写的 60° 锥 + {@code COLLIDER} 太苛刻——要准星几乎正对照片才算，实战中面板几乎
     * 一直是空的。两边共用同一套口径，以后改一处即可。</p>
     *
     * @return 看得到则返回他到目标的距离（格），否则返回 -1
     */
    private static double gazeDistance(Minecraft client, AbstractClientPlayer viewer, Entity photo) {
        if (!KoishiVision.canSee(viewer, photo)) {
            return -1;
        }
        return viewer.distanceTo(photo);
    }
}
