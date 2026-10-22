package com.mozzarella.role;

import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.data.RoleData;
import io.wifi.starrailexpress.api.data.RoleDataContext;
import io.wifi.starrailexpress.api.impl.SimpleRoleData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 二阶堂希罗的职业数据：【死亡回溯·既视感】的全部对外状态
 * （1.14.0.0-alpha.34 第 127~129 项重做）。
 *
 * <p>分三块：</p>
 * <ul>
 *   <li><b>显示态</b> {@link #phase}：0 无 / 1 既视感（紧张）/ 2 警告（不安）；</li>
 *   <li><b>内心状态</b> {@link #mood}：0 无 / 1 放松 / 2 紧张 / 3 不安——右下角 HUD 读它；</li>
 *   <li><b>资源与进度</b>：两条冷却（宽容等级）、被动是否可用（标准等级）、
 *       本局是否触发过（严苛等级与 HUD 的"已触发"文本）、回人群进度。</li>
 * </ul>
 *
 * <p>全部同步给客户端（HUD 完全靠它渲染）；只有蓄力计数是纯服务端运行期状态。</p>
 */
public class HiroDejaVuData extends SimpleRoleData {

    // —— 显示态 ——
    public static final int PHASE_NONE = 0;
    public static final int PHASE_WARN = 1;
    public static final int PHASE_STRONG = 2;

    // —— 内心状态（第 129 项）——
    /** 无（常规）。 */
    public static final int MOOD_NONE = 0;
    /** 放松（在人群中恢复中）。 */
    public static final int MOOD_RELAX = 1;
    /** 紧张（既视感触发 / 整段冷却中且上次是紧张）。 */
    public static final int MOOD_TENSE = 2;
    /** 不安（警告触发 / 整段冷却中且上次是不安）。 */
    public static final int MOOD_UNEASY = 3;

    /** 当前显示态。 */
    public int phase = PHASE_NONE;

    /** 当前内心状态。 */
    public int mood = MOOD_NONE;

    /**
     * 上一次的"非放松"内心状态（第 149 项，用户 9/30）：脱离人群之后应当落回<b>上次的紧张/不安</b>，
     * 而不是把"放松（0/10 秒）"继续挂着——旧实现回退到 {@code mood} 自己，于是一旦显示过放松就再也掉不下来。
     */
    public int lastMood = MOOD_NONE;

    /** 本局是否触发过既视感（严苛等级据此锁死；HUD 据此显示"已触发"）。 */
    public boolean triggeredNormal = false;

    /** 本局是否触发过警告。 */
    public boolean triggeredWall = false;

    /** 标准等级：被动当前是否可用（触发并脱离后被禁用，回到人群中恢复）。 */
    public boolean passiveEnabled = true;

    /**
     * 宽容等级：整段既视感的冷却（刻）。
     *
     * <p>第 145 项（用户 9/30）：警告不再单独计时——只有整段落回"无"时才进这一段冷却。</p>
     */
    public int dejaVuCooldown = 0;

    /** 标准等级：回到人群的累计进度（刻），HUD 用它画 {@code 0/Xs}。 */
    public int crowdTicks = 0;

    /** 本局已过去的刻数（窗口与倒计时）。 */
    public int elapsedTicks = 0;

    /** 运行期：蓄力计数（不同步）。 */
    public transient int sustainTicks = 0;

    /**
     * 运行期：**警告**那条 1.5 秒窗口的计数（第 197 项，不同步）。
     *
     * <p>与 {@link #sustainTicks} 同一套节拍：提醒触发过之后，只要"附近有人 + 隔墙"
     * 一直成立就累加，一断就清零；累够 {@code hiroDejaVuSustainTicks} 才升到 2 级。</p>
     */
    public transient int wallSustainTicks = 0;

    /** 运行期：此刻是否还在"人群"里（第 201 项：内心状态里的"放松"只在此时显示）。 */
    public transient boolean crowdNow = false;

    /** 运行期：标准等级的"墙后只喊一次"锁（不同步）。 */
    public transient boolean wallLocked = false;

    /** 第 154 项：冷却同步节拍（每 2 刻 = 0.1 秒推一次，让 HUD 倒计时按 0.1 秒跳）。 */
    private transient int cooldownSyncTick = 0;

    /** 第 258 项：回人群进度的同步节拍（与冷却同一套：每 2 刻 = 0.1 秒推一次）。 */
    private transient int crowdSyncTick = 0;

    /**
     * 第 154 项（用户 9/30）：冷却<b>每刻</b>递减一次，并按 0.1 秒同步给客户端。
     *
     * <p>旧实现把递减塞在 10 刻一次的判定里（每跳 0.5 秒），HUD 的 {@code %.1f} 形同虚设。</p>
     */
    public void tickCooldowns() {
        if (dejaVuCooldown <= 0) {
            return;
        }
        dejaVuCooldown = Math.max(0, dejaVuCooldown - 1);
        if ((cooldownSyncTick++ & 1) == 0) {
            sync();
        }
    }

    /**
     * 第 258 项（用户 2026/10/2 复核）：回人群进度<b>每刻</b>推进，并按 0.1 秒同步给客户端。
     *
     * <p>用户实测："那个就是，你把步长改为 0.1，0.5 太别扭了，显示也不太准"——旧实现把这个进度
     * 塞在 10 刻一次的判定里（{@code crowdTicks += 10}），所以 HUD 的「放松（0/X 秒）」
     * 只能半秒半秒地跳，看着既别扭又不准。现在与 {@link #tickCooldowns()}（第 154 项）完全同一套节拍：
     * 每刻 +1、每 2 刻 sync 一次。</p>
     *
     * <p><b>只改显示精度，不改机制</b>：累计语义照旧（第 150 项：中途离开人群不清零），
     * 阈值（{@code hiroDejaVuResetSeconds}）也是按刻比对的，速率一 tick 一 tick 完全一样。</p>
     *
     * @param counting 此刻该不该累加（标准档 + 被动被禁用 + 此刻确实在人群里），由调用方每刻判
     */
    public void tickCrowd(boolean counting) {
        if (!counting) {
            return;
        }
        // 封顶在"恢复所需时长"上：攒满之后由判定拍（10 刻一次）去恢复，
        // 不封顶的话 HUD 会短暂显示成 10.4/10 这种越界值。
        int cap = Math.max(0, MozzarellaConfig.get().hiroDejaVuResetSeconds) * 20;
        if (crowdTicks >= cap) {
            return;
        }
        crowdTicks++;
        if ((crowdSyncTick++ & 1) == 0) {
            sync();
        }
    }

    public HiroDejaVuData(RoleDataContext context) {
        super(context);
    }

    @Nullable
    public static HiroDejaVuData of(Player player) {
        return RoleData.getNullable(HiroDejaVuData.class, player);
    }

    /** 既视感窗口还剩多少秒。 */
    public int windowLeftSeconds() {
        int window = Math.max(1, MozzarellaConfig.get().hiroDejaVuWindowSeconds) * 20;
        return Math.max(0, window - elapsedTicks) / 20;
    }

    /** 窗口是否还开着（窗口结束后右下角一个字都不显示）。 */
    public boolean windowOpen() {
        int window = Math.max(1, MozzarellaConfig.get().hiroDejaVuWindowSeconds) * 20;
        return elapsedTicks <= window;
    }

    /** 人群判定半径（标准等级）。 */
    public static int crowdRadius() {
        return Math.max(1, MozzarellaConfig.get().hiroDejaVuCrowdRadiusBlocks);
    }

    public void set(int newPhase) {
        if (phase != newPhase) {
            phase = newPhase;
            sync();
        }
    }

    public void setMood(int newMood) {
        if (mood != newMood) {
            mood = newMood;
            sync();
        }
    }

    /**
     * 第 141 项（用户 9/30）：把"本局已过去的刻数"写成<b>全服统一的对局时钟</b>
     * （{@code SREGameTimeComponent#getTicksFromGameStart()}，宿主开局归零）。
     *
     * <p>不再由玩家自己累加：那样窗口是"她拿到这份职业之后 4 分钟"，中后期才变成希罗的人
     * 也能从头享受一整个窗口。改成对局时钟后，窗口一律是"开局后 4 分钟"，
     * 中途接手的人只会拿到剩余的那点时间（符合用户口径）。</p>
     */
    public void setRoundElapsed(int elapsed) {
        if (elapsedTicks == elapsed) {
            return;
        }
        elapsedTicks = elapsed;
        // HUD 只显示整秒，按秒同步就够
        if (elapsed % 20 == 0) {
            sync();
        }
    }

    public void reset() {
        phase = PHASE_NONE;
        mood = MOOD_NONE;
        lastMood = MOOD_NONE;
        triggeredNormal = false;
        triggeredWall = false;
        passiveEnabled = true;
        dejaVuCooldown = 0;
        crowdTicks = 0;
        crowdSyncTick = 0;
        elapsedTicks = 0;
        sustainTicks = 0;
        wallSustainTicks = 0;
        crowdNow = false;
        wallLocked = false;
        sync();
    }

    @Override
    public void writeToSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        tag.putInt("phase", phase);
        tag.putInt("mood", mood);
        tag.putInt("lastMood", lastMood); // 第 149 项：脱离人群要落回它，客户端 HUD 也得知道
        tag.putBoolean("trigNormal", triggeredNormal);
        tag.putBoolean("trigWall", triggeredWall);
        tag.putBoolean("passiveOn", passiveEnabled);
        tag.putInt("cdDejaVu", dejaVuCooldown);
        tag.putInt("crowd", crowdTicks);
        tag.putInt("elapsed", elapsedTicks);
    }

    @Override
    public void readFromSyncNbt(@NotNull CompoundTag tag, HolderLookup.Provider registryLookup) {
        phase = tag.contains("phase") ? tag.getInt("phase") : PHASE_NONE;
        mood = tag.contains("mood") ? tag.getInt("mood") : MOOD_NONE;
        lastMood = tag.contains("lastMood") ? tag.getInt("lastMood") : MOOD_NONE;
        triggeredNormal = tag.getBoolean("trigNormal");
        triggeredWall = tag.getBoolean("trigWall");
        passiveEnabled = !tag.contains("passiveOn") || tag.getBoolean("passiveOn");
        dejaVuCooldown = tag.contains("cdDejaVu") ? tag.getInt("cdDejaVu") : 0;
        crowdTicks = tag.contains("crowd") ? tag.getInt("crowd") : 0;
        elapsedTicks = tag.contains("elapsed") ? tag.getInt("elapsed") : 0;
    }
}
