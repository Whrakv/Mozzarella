package com.mozzarella.client;

import java.util.HashMap;
import java.util.Map;

import com.mozzarella.modifier.TrainWineManager;
import com.mozzarella.network.TrainWinePayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * 【列车的酒】客户端：放 bgm、算果冻弹跳。
 *
 * <h3>弹跳从哪来</h3>
 * 用户给的示范视频（7 秒，60 帧）逐帧抠出角色轮廓、量高度与宽度，叠加平均成一拍的波形：
 * <ul>
 *   <li>一拍 0.4615 秒——正好是 bgm 的 130 BPM，示范里就是踩着鼓点弹的；</li>
 *   <li>脚始终贴地（以脚底为支点缩放）；压到最扁时高度 55%、宽度 121%，接近正弦，回弹比下压略快；</li>
 *   <li>压得最扁的那一刻比鼓点晚约 56 毫秒。</li>
 * </ul>
 * 每段 bgm 都是从鼓点处截起的整 24 拍，所以这里从 bgm 开播那一刻起按同一节拍推相位，弹跳就对着鼓点。
 *
 * <h3>只有附近听得见</h3>
 * 声音不用原版的距离衰减（原版至少 16 格开外才听不见，没法配置）：设成不衰减，
 * 每 tick 按"听者到喝酒那人的距离"自己算音量——{@code radius} 格内满音量、再往外 1.5 格内淡出。
 * 走近了就听见，走远了就听不见。
 */
public final class TrainWineClient {

    /** 一拍（秒），bgm 130 BPM。 */
    private static final float BEAT = 60f / 130f;
    /** 压得最扁比鼓点晚这么久（秒，示范视频实测）。 */
    private static final float SQUASH_DELAY = 0.056f;
    /** 下面两张表里压得最扁那一格的相位（第 13 / 24 格）。 */
    private static final float SQUASH_PHASE = 13f / 24f;
    /** 起势 / 收势各用多久（秒），免得一开始就从站直跳到压扁。 */
    private static final float EASE_IN = 0.12f;
    private static final float EASE_OUT = 0.2f;
    /** 听得见的范围外再淡出多远（格）。 */
    private static final float FADE_BAND = 1.5f;

    /** 一拍内的高度倍率，从站得最直开始，24 格（示范视频实测，叠加平均）。 */
    private static final float[] SCALE_Y = {
            1.000f, 0.986f, 0.963f, 0.926f, 0.876f, 0.825f, 0.776f, 0.720f, 0.688f, 0.645f, 0.637f, 0.610f,
            0.571f, 0.547f, 0.556f, 0.581f, 0.622f, 0.687f, 0.756f, 0.809f, 0.850f, 0.910f, 0.951f, 0.991f };
    /** 同一拍内的宽度倍率（水平两个方向一起）。 */
    private static final float[] SCALE_XZ = {
            1.000f, 1.010f, 1.019f, 1.043f, 1.057f, 1.075f, 1.100f, 1.118f, 1.148f, 1.153f, 1.192f, 1.188f,
            1.209f, 1.212f, 1.214f, 1.186f, 1.157f, 1.129f, 1.102f, 1.074f, 1.058f, 1.032f, 1.025f, 1.005f };

    private static final class Session {
        /** 从开始算起的总时长；延长时改大。跟着弹的人不用它（看领头那位的）。 */
        int durationTicks;
        int ticks;
        /** 放的是第几段 bgm；跟着弹的人为 0。 */
        final int clip;
        /** 跟着弹时领头那位的实体 id；自己上头为 -1。 */
        final int leaderId;
        BgmSound sound;

        Session(int durationTicks, int clip, int leaderId) {
            this.durationTicks = durationTicks;
            this.clip = clip;
            this.leaderId = leaderId;
        }

        boolean following() {
            return leaderId >= 0;
        }
    }

    /** 实体 id → 正在上头。 */
    private static final Map<Integer, Session> SESSIONS = new HashMap<>();

    private TrainWineClient() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(TrainWinePayload.TYPE,
                (payload, context) -> context.client().execute(() -> accept(payload)));
        ClientTickEvents.END_CLIENT_TICK.register(TrainWineClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
    }

    public static void clear() {
        for (Session s : SESSIONS.values()) {
            if (s.sound != null) {
                s.sound.finish();
            }
        }
        SESSIONS.clear();
    }

    private static void accept(TrainWinePayload payload) {
        Session current = SESSIONS.get(payload.entityId());
        // 同一人、同一段 bgm 再来一条开始包 = 延长：只改总时长，音乐和节拍接着走
        if (payload.clip() > 0 && current != null && !current.following() && current.clip == payload.clip()
                && payload.durationTicks() > 0) {
            current.durationTicks = payload.durationTicks();
            if (current.sound != null) {
                current.sound.durationTicks = payload.durationTicks();
            }
            return;
        }
        Session old = SESSIONS.remove(payload.entityId());
        if (old != null && old.sound != null) {
            old.sound.finish();
        }
        if (payload.clip() == TrainWinePayload.FOLLOW) {
            // 跟着领头那位的 bgm 弹，不放音乐；领头那段结束时一起停
            if (payload.leaderId() >= 0) {
                SESSIONS.put(payload.entityId(), new Session(0, 0, payload.leaderId()));
            }
            return;
        }
        if (payload.clip() <= 0 || payload.durationTicks() <= 0) {
            return; // 提前结束
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Entity drinker = mc.level.getEntity(payload.entityId());
        Session s = new Session(payload.durationTicks(), payload.clip(), -1);
        SESSIONS.put(payload.entityId(), s);
        if (drinker != null) {
            int clip = Mth.clamp(payload.clip(), 1, TrainWineManager.CLIP_COUNT);
            s.sound = new BgmSound(drinker, clip, payload.durationTicks(), payload.radius());
            mc.getSoundManager().play(s.sound);
        }
    }

    private static void tick(Minecraft mc) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        if (mc.level == null) {
            clear();
            return;
        }
        SESSIONS.values().removeIf(s -> {
            s.ticks++;
            if (s.following()) {
                Session leader = SESSIONS.get(s.leaderId);
                return leader == null || leader.following() || leader.ticks >= leader.durationTicks;
            }
            return s.ticks >= s.durationTicks;
        });
    }

    // ==================== 弹跳 ====================

    /**
     * 这名实体此刻的缩放：{@code [水平, 竖直]}；没在上头返回 null。
     * 由 {@code client/mixin/TrainWineJellyMixin} 在玩家渲染器缩放模型的那一步乘上去（以脚底为支点）。
     */
    public static float[] jellyScale(Entity entity, float partialTick) {
        if (SESSIONS.isEmpty()) {
            return null;
        }
        Session s = SESSIONS.get(entity.getId());
        if (s == null) {
            return null;
        }
        // 跟着弹：节拍与收势跟领头那位的 bgm，起势从自己喝下那一刻算
        Session clock = s;
        float sinceStart = (s.ticks + partialTick) / 20f;
        if (s.following()) {
            clock = SESSIONS.get(s.leaderId);
            if (clock == null || clock.following()) {
                return null;
            }
        }
        float t = (clock.ticks + partialTick) / 20f;
        float total = clock.durationTicks / 20f;
        float env = Math.min(smooth(sinceStart / EASE_IN), smooth((total - t) / EASE_OUT));
        if (env <= 0f) {
            return null;
        }
        float phase = SQUASH_PHASE + (t - SQUASH_DELAY) / BEAT;
        float y = sample(SCALE_Y, phase);
        float xz = sample(SCALE_XZ, phase);
        return new float[] { 1f + env * (xz - 1f), 1f + env * (y - 1f) };
    }

    private static float sample(float[] table, float phase) {
        float p = (phase - (float) Math.floor(phase)) * table.length;
        int i = (int) p;
        float f = p - i;
        return Mth.lerp(f, table[i % table.length], table[(i + 1) % table.length]);
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0f, 1f);
        return x * x * (3f - 2f * x);
    }

    // ==================== bgm ====================

    /** 跟着喝酒那人走、只在附近听得见的 bgm。24 拍一段，循环播放直到时长用完（节拍不断）。 */
    private static final class BgmSound extends AbstractTickableSoundInstance {
        private final Entity drinker;
        /** 总时长；延长时由 accept 改大。 */
        int durationTicks;
        private final float radius;
        private int age;

        BgmSound(Entity drinker, int clip, int durationTicks, float radius) {
            super(TrainWineManager.BGM[clip - 1], SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.drinker = drinker;
            this.durationTicks = durationTicks;
            this.radius = radius;
            this.looping = true;
            this.delay = 0;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.relative = false;
            follow();
            this.volume = audibility();
        }

        @Override
        public boolean canStartSilent() {
            return true; // 开播时听者可能在范围外，之后走近了要能听见
        }

        @Override
        public void tick() {
            if (drinker.isRemoved() || ++age >= durationTicks) {
                finish();
                return;
            }
            follow();
            float tail = Mth.clamp((durationTicks - age) / 4f, 0f, 1f); // 最后 4 tick 淡出，免得一刀切
            this.volume = audibility() * tail;
        }

        void finish() {
            stop();
        }

        private void follow() {
            this.x = drinker.getX();
            this.y = drinker.getEyeY();
            this.z = drinker.getZ();
        }

        /** 听者在 radius 内满音量，往外 FADE_BAND 格内线性淡出，再远就是 0。 */
        private float audibility() {
            Minecraft mc = Minecraft.getInstance();
            Vec3 ear = mc.gameRenderer.getMainCamera().getPosition();
            double d = ear.distanceTo(new Vec3(drinker.getX(), drinker.getEyeY(), drinker.getZ()));
            if (d <= radius) {
                return 1f;
            }
            return (float) Mth.clamp(1.0 - (d - radius) / FADE_BAND, 0.0, 1.0);
        }
    }
}
