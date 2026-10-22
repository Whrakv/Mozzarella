package com.mozzarella.role;

import java.util.LinkedHashSet;
import java.util.Set;
import com.mozzarella.util.KillSettlement;
import com.mozzarella.util.KillRewardBatch;
import com.mozzarella.util.DeferredKillTracker;

import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.entity.GrenadeEntity;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMParticles;
import io.wifi.starrailexpress.index.TMMSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import org.agmas.noellesroles.content.entity.PuppeteerBodyEntity;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 第 271 项：【爆破马格南】的爆炸——<b>照抄宿主手榴弹那一套</b>。
 *
 * <h3>照抄的是宿主哪一处</h3>
 * <p>宿主手榴弹不是"生成 TNT 再引爆"，也不是原版 {@code Level#explode}（那会破坏地形），
 * 而是<b>投掷物命中时自己走一遍结算</b>：
 * {@code io.wifi.starrailexpress.content.entity.GrenadeEntity#onHit}（源码
 * {@code StarRailExpress-master/src/main/java/io/wifi/starrailexpress/content/entity/GrenadeEntity.java}
 * 第 68~158 行）。它做的事逐条是：</p>
 * <ol>
 *   <li>音效 {@code TMMSounds.ITEM_GRENADE_EXPLODE}（{@code SoundSource.PLAYERS}，音量 5，音调 1±0.05）；</li>
 *   <li>粒子 {@code TMMParticles.BIG_EXPLOSION} ×1 + {@code ParticleTypes.SMOKE} ×100
 *       + 手榴弹物品碎屑 {@code ItemParticleOption(ParticleTypes.ITEM, 手榴弹)} ×100；</li>
 *   <li>半径 {@code EXPLOSION_RADIUS = 4f}（<b>private</b>，只能照数值抄）；
 *       在 <b>5 个高度层</b>（{@code {0, +0.5, -0.5, +1.0, -1.0}}）各调一次
 *       {@link GrenadeEntity#getPlayersAffectedByExplosion}，把结果并起来；</li>
 *   <li>受影响判定完全交给宿主那两个 public static 工具
 *       （包围盒 26+ 采样点的空间视线模拟，可见率 ≥ {@code MIN_VISIBILITY_THRESHOLD = 0.15}）——
 *       我们<b>不重写</b>这套算法，直接复用，所以"墙后的人吃不吃得到"与手榴弹逐点一致；</li>
 *   <li>命中者一律 {@code GameUtils.killPlayer(受害者, true, 投掷者, DeathReasons.GRENADE)}，
 *       击杀数上限 {@code SREConfig.grenadeMaxHurtPlayers}；</li>
 *   <li>肉汁独处保护：范围内同时有肉汁和好人时跳过肉汁；</li>
 *   <li>傀儡身体走 {@code PuppeteerBodyEntity#playerHurt}；</li>
 *   <li>收益结算：击杀数 × {@code grenadeMoneyPerKill}，上限 {@code grenadeMaxMoneyReward}。</li>
 * </ol>
 *
 * <p><b>不破坏方块</b>：宿主手榴弹全程没有 {@code level.explode(...)}，也没有任何方块操作，
 * 所以爆破马格南也不动地形（"爆炸效果与手榴弹一致"）。</p>
 *
 * <h3>与手榴弹的两处刻意差异（都写在注释里，便于对照）</h3>
 * <ul>
 *   <li><b>命中者集合用 {@link LinkedHashSet} 而不是宿主那个 {@code HashSet}</b>：宿主虽然把
 *       {@code getPlayersAffectedByExplosion} 的返回值按距离排好序，却塞进了 {@code HashSet}，
 *       于是"击杀名额优先给近处"的注释在超员时其实不成立（迭代顺序是哈希序）。我们用有序集合
 *       把宿主<b>注释里写的意图</b>落实——超员时近的人先算。半径/伤害/上限等参数一律没动。</li>
 *   <li><b>收益结算只在本次爆炸区间内做</b>：子弹直接命中的那名玩家是先经
 *       {@code resolveHit}（正常狙击击杀）再起爆的，所以账要在爆炸前重新快照一次余额，
 *       只结算"被炸死的这几个人"，否则会把那一枪的狙击击杀收益一起抹平。
 *       4.5.0 起对每个实际死亡任务分别采样余额，待全部完成后修正总收益；
 *       不再跨越整段异步排队时间采样，避免混入其他攻击和任务的金币。
 *       手榴弹没有这个问题（它只有爆炸这一条伤害路径）。</li>
 * </ul>
 *
 * <p><b>会伤到自己</b>：宿主手榴弹的 {@code getPlayersAffectedByExplosion} 不排除投掷者，
 * 站在 4 格内的投掷者自己也会被算进去。我们照旧——所以贴脸打墙会把自己一起送走。</p>
 */
public final class BadSoyokokodaExplosion {

    /**
     * 爆炸半径，照抄宿主 {@code GrenadeEntity.EXPLOSION_RADIUS}（private static final float = 4f）。
     *
     * <p>那个字段是 private，拿不到，只能把数值抄过来——宿主改半径时这里要跟着改。</p>
     */
    public static final float RADIUS = 4.0f;

    /** 宿主的 5 个采样高度层（{@code GrenadeEntity#onHit} 第 85 行）。 */
    private static final double[] Y_OFFSETS = { 0.0, 0.5, -0.5, 1.0, -1.0 };

    private BadSoyokokodaExplosion() {
    }

    /**
     * 在 {@code pos} 起一次"与手榴弹一致"的爆炸。
     *
     * @param attacker 开枪的人（击杀归属、收益结算、肉汁保护判定都用他；可为 null，那就不算收益）
     * @param level    服务端世界
     * @param pos      弹着点
     * @return 本次爆炸尝试命中的实体数（仅供诊断日志）。实际击杀、收益及代偿均等死亡事件结算。
     */
    public static int detonate(ServerPlayer attacker, ServerLevel level, Vec3 pos) {
        if (level == null || pos == null) {
            return 0;
        }
        // —— 1. 音效（GrenadeEntity#onHit 第 73~74 行）：PLAYERS 分类、音量 5、音调带 ±0.05 抖动 ——
        level.playSound(null, BlockPos.containing(pos), TMMSounds.ITEM_GRENADE_EXPLODE,
                SoundSource.PLAYERS, 5f, 1f + level.getRandom().nextFloat() * .1f - .05f);

        // —— 2. 粒子（第 75~78 行）：中心大爆炸 + 100 颗烟 + 100 片手榴弹碎屑 ——
        // 碎屑仍用手榴弹本体（TMMItems.GRENADE）而不是这颗子弹，为的是"粒子口径"与手榴弹逐项一致；
        // 想换成爆破马格南自己的碎屑，把下面第三个 sendParticles 的 item 换掉即可。
        level.sendParticles(TMMParticles.BIG_EXPLOSION, pos.x, pos.y + .1f, pos.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + .1f, pos.z, 100, 0, 0, 0, .2f);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, TMMItems.GRENADE.getDefaultInstance()),
                pos.x, pos.y + .1f, pos.z, 100, 0, 0, 0, 1f);

        // —— 3. 受影响的人：5 个高度层并集，判定算法整个借用宿主的 ——
        Set<Entity> affected = new LinkedHashSet<>();
        for (double yOff : Y_OFFSETS) {
            affected.addAll(GrenadeEntity.getPlayersAffectedByExplosion(level,
                    pos.x, pos.y + yOff, pos.z, RADIUS));
        }

        // —— 4. 肉汁独处保护（第 91~104 行） ——
        boolean meatballInRange = false;
        boolean hasInnocentInRange = false;
        for (Entity entity : affected) {
            if (entity instanceof Player player) {
                SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
                if (gameWorld.isRole(player, ModRoles.MEATBALL)) {
                    meatballInRange = true;
                } else if (gameWorld.isInnocent(player)) {
                    hasInnocentInRange = true;
                }
            }
        }

        // —— 5. 按请求记录宿主实际发的钱，等全部请求完成后统一应用爆炸收益上限。 ——
        SREPlayerShopComponent killerShop = attacker != null
                ? SREPlayerShopComponent.KEY.get(attacker) : null;
        KillRewardBatch rewards = new KillRewardBatch(SREConfig.instance().grenadeMoneyPerKill,
                SREConfig.instance().grenadeMaxMoneyReward,
                adjustment -> { if (killerShop != null) killerShop.addToBalance(adjustment); });

        // —— 6. 逐个击杀（第 113~139 行）：顺序即上面那个有序集合（近的在前） ——
        int maxKill = SREConfig.instance().grenadeMaxHurtPlayers;
        int count = 0;
        for (Entity entity : affected) {
            if (entity instanceof Player player) {
                if (meatballInRange && hasInnocentInRange) {
                    SREGameWorldComponent gameWorld = SREGameWorldComponent.KEY.get(player.level());
                    if (gameWorld.isRole(player, ModRoles.MEATBALL)) {
                        if (player instanceof ServerPlayer sp) {
                            sp.displayClientMessage(
                                    Component.translatable("message.noellesroles.meatball.protected")
                                            .withStyle(ChatFormatting.GREEN),
                                    true);
                        }
                        continue;
                    }
                }
                boolean eligible = com.mozzarella.config.MozzarellaConfig.get().pigBoConvertedDeathRewards
                        || !PigBoConversion.isConverted(player);
                rewards.addRequest();
                KillSettlement.request(player, true, attacker, GameConstants.DeathReasons.GRENADE, false,
                        outcome -> rewards.settle(new DeferredKillTracker.Outcome(
                                eligible && outcome.confirmed(), outcome.income())));
            }
            if (entity instanceof PuppeteerBodyEntity puppeteerBody) {
                Player owner = puppeteerBody.getOwner();
                if (owner != null) {
                    boolean eligible = com.mozzarella.config.MozzarellaConfig.get().pigBoConvertedDeathRewards
                            || !PigBoConversion.isConverted(owner);
                    rewards.addRequest();
                    KillSettlement.requestUsing(owner,
                            () -> puppeteerBody.playerHurt(attacker, GameConstants.DeathReasons.GRENADE),
                            outcome -> rewards.settle(new DeferredKillTracker.Outcome(
                                    eligible && outcome.confirmed(), outcome.income())));
                } else {
                    puppeteerBody.playerHurt(attacker, GameConstants.DeathReasons.GRENADE);
                }
            }
            count++;
            if (count >= maxKill) {
                break;
            }
        }

        // 同步宿主也必须先提交完整批次再结算；延迟宿主则由最后一个完成的请求触发。
        rewards.seal();
        return count;
    }
}
