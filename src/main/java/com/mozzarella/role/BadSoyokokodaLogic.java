package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.SniperAmmo;
import com.mozzarella.network.InstinctImmunityPayload;
import com.mozzarella.network.LooseHasteWindowPayload;

import io.wifi.starrailexpress.cca.SREArmorPlayerComponent;
import io.wifi.starrailexpress.content.item.SniperRifleItem;
import io.wifi.starrailexpress.event.IsShootBackFire;
import io.wifi.starrailexpress.event.OnShieldBroken;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.network.PacketTracker;
import io.wifi.starrailexpress.network.original.ShootMuzzleS2CPayload;
import io.wifi.starrailexpress.network.original.SniperShootPayload;
import io.wifi.starrailexpress.util.HorseDamageUtil;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import org.agmas.noellesroles.content.block.scene.TrainTargetBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.entity.projectile.ProjectileUtil;

/**
 * 凑so 的服务端逻辑：开火、装填、暴露（高亮）与那一分钟的杀后冷却。
 *
 * <p><b>为什么要把开火整条流程接管过来</b>：宿主的狙击枪是<b>客户端算射线、服务端收一条
 * {@code SniperShootPayload} 结算</b>，而那条结算里写死了太多我们要改的东西——
 * 弹药只认普通马格南、枪声固定一个音量、命中平民必掉左轮并把理智清零（那是给<b>特警</b>
 * 定的误杀惩罚，凑so 是杀手，杀平民正是他的活）。逐条去 mixin 反而比整段重写更碎，
 * 所以照古明地恋改刀冷却的老路子：{@code @Inject(HEAD, cancellable)} 判定是凑so 就自己走完、
 * {@code ci.cancel()}。见 {@code BadSoyokokodaSniperMixin}。</p>
 *
 * <p>重写时<b>刻意保留</b>的宿主行为：4 秒射击冷却、枪口火光、列车标靶、
 * 远距离无视护盾（阈值可配 {@code badSoyokokodaShieldBypassRange}，默认 50，
 * 与宿主狙击枪一致；含 {@code OnShieldBroken} 事件）、{@code IsShootBackFire} 走火判定、
 * 打马。<b>刻意去掉</b>的只有那条掉左轮 + 清理智的误杀惩罚。</p>
 *
 * <p><b>第 271 项</b>新增的【爆破马格南】只在本类里加了一条分叉：命中玩家 / 墙体后调一次
 * {@link BadSoyokokodaExplosion#detonate}（爆炸那套参数照抄宿主手榴弹，见那个类）。
 * 除此之外它和普通弹走的是同一条路——不串人、不穿墙；高亮按<b>穿墙马格南那一档</b>（8 秒，用户 10/2 追加口径），
 * 枪声按普通弹那一档（全图可闻）。</p>
 */
public final class BadSoyokokodaLogic {

    /** 与宿主狙击枪一致的最远结算距离。 */
    private static final double SNIPER_RANGE = 200.0;

    /** 贯穿马格南一枪串几个人——<b>就两个</b>，用户裁定，不做成可配。 */
    private static final int PENETRATING_TARGETS = 2;

    /** 穿墙马格南串几个人——<b>枪线上的全部</b>，实际由场上人数封顶。 */
    private static final int PIERCING_TARGETS = Integer.MAX_VALUE;

    /** 亡命马格南（Bug 修复 186）串几个人——<b>无上限</b>，实际由场上人数封顶（同穿墙弹）。 */
    private static final int DESPERADO_TARGETS = Integer.MAX_VALUE;

    /**
     * 第 271 项：命中墙体时，弹着点沿方块表面法线往外挪多少格（爆破马格南的爆心）。
     * 见 {@link #impactPoint}——目的是别让爆心贴在墙面上。
     */
    private static final double IMPACT_POINT_NUDGE = 0.1;

    /** 玩家 → 高亮结束的游戏刻。只记我们自己打上去的那份，别人给的发光不算。 */
    private static final Map<UUID, Long> highlightUntil = new HashMap<>();

    /**
     * Bug 172：亡命凑so 技能【隐匿行踪】平时路径的"不被直觉透视"状态——玩家 UUID →
     * 免疫结束的游戏刻。免疫判定跑在观察者的客户端上（直觉着色在别人机器里算），
     * 所以这份账本服务端只负责记 + 广播，真正生效靠 {@code InstinctImmunityPayload} +
     * 客户端 {@code ALIVE_COMMON_BEFORE_EVENT} 短路。
     */
    private static final Map<UUID, Long> instinctImmuneUntil = new HashMap<>();

    /**
     * Bug 187：亡命凑so 射击后的【隐匿行踪·急行】窗口——玩家 UUID → 窗口结束的游戏刻。
     * 每次开枪都重置（onShot 里重新置顶）。判定与施加都在服务端，客户端只被通知窗口
     * 是否存在（{@code LooseHasteWindowPayload}，单发本人），用于技能栏名字换键。
     */
    private static final Map<UUID, Long> looseHasteUntil = new HashMap<>();

    /**
     * 第 134 项：**【隐匿行踪·代偿】已就绪**的凑so（玩家 UUID）。
     *
     * <p>规则：上一次射击<b>没打死任何玩家</b>（射空、被护盾/免死挡下、打尸体、打马都算）
     * → 记进来；此后<b>成功击杀</b>或<b>用掉一次代偿</b> → 移出去。只服务普通凑so
     * （亡命凑so 不走代偿，它有自己的急行窗口）。</p>
     */
    private static final Map<UUID, SniperCompensationState> compensationStates = new HashMap<>();

    /**
     * 本次施法走了【代偿】的玩家——只活到 {@code customAnnounce} 那一下，用来决定
     * "这一次该按哪档冷却算"（代偿 60 秒 / 常规 120 秒）。见
     * {@code BadSoyokokodaSkill} 里的 announce 回调：宿主的 {@code markSkillUsed} 会先按
     * 注册时的固定冷却写一次值，announce 随后覆盖，所以判定要留到那一刻再读。
     */
    private static final java.util.Set<UUID> compensationUsed = new java.util.HashSet<>();

    /**
     * 代偿用掉之后要<b>接着走完的高亮</b>：玩家 UUID → {恢复时刻, 剩余刻数}。
     *
     * <p>口径点名的"消除高亮时间降低至 2.5 秒，此后按剩余时间恢复高亮"就是这条：
     * 抹掉高亮时把原定剩下的刻数记下来，静默 2.5 秒后再照原样续上。</p>
     */
    private static final Map<UUID, long[]> pendingHighlight = new HashMap<>();

    private BadSoyokokodaLogic() {
    }

    // ==================== 开火 ====================

    /**
     * 接管宿主的 {@code SHOOT} 分支。
     *
     * @return 恒为 true——调用方据此 {@code ci.cancel()}；中途任何一步不满足都只是"这一枪没打出去"，
     *         同样不能再让宿主跑一遍。
     */
    public static boolean handleShoot(ServerPlayer player, SniperShootPayload payload) {
        ItemStack rifle = player.getMainHandItem();
        // 狙击枪诊断（配置 sniperDiagnostics）：服务端这一枪为什么没打出去 / 打出去后战果如何
        boolean diag = com.mozzarella.config.MozzarellaConfig.get().sniperDiagnostics;
        // 亡命凑so（1.13）：狙击枪没有射击冷却——开火前检查与开火后冷却一并跳过
        if (!LooseSoyokokodaRole.isLooseSoyokokoda(player)
                && player.getCooldowns().isOnCooldown(rifle.getItem())) {
            if (diag) {
                com.mozzarella.MozzarellaMod.LOGGER.info(
                        "[SniperDiag] SRV shoot dropped: 服务端冷却中（{} tick）",
                        ((com.mozzarella.role.CooldownQueryDuck) player.getCooldowns())
                                .mozzarella$remainingTicks(rifle.getItem()));
            }
            return true;
        }
        SniperAmmo.reconcile(rifle);
        if (SniperRifleItem.getAmmoCount(rifle) <= 0) {
            if (diag) {
                com.mozzarella.MozzarellaMod.LOGGER.info("[SniperDiag] SRV shoot dropped: 服务端这边膛里没弹");
            }
            return true;
        }

        int ammoType = SniperAmmo.pop(rifle);
        SniperRifleItem.consumeAmmo(rifle);
        player.inventoryMenu.broadcastChanges();

        if (!player.isCreative() && !LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            player.getCooldowns().addCooldown(rifle.getItem(),
                    GameConstants.ITEM_COOLDOWNS.getOrDefault(rifle.getItem(), 80));
        }

        ServerLevel level = player.serverLevel();
        playShotSound(player, level, ammoType);
        for (ServerPlayer tracking : PlayerLookup.tracking(player)) {
            PacketTracker.sendToClient(tracking, new ShootMuzzleS2CPayload(player.getId()));
        }
        onShot(player, ammoType);

        if (!LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            compensationState(player).beginShot();
        }

        // 列车标靶（宿主原样保留）
        BlockPos hitBlock = payload.hitBlockPos();
        if (hitBlock != null && level.getBlockState(hitBlock).getBlock() instanceof TrainTargetBlock) {
            TrainTargetBlock.onHit(level, hitBlock);
        }

        Entity hitEntity = level.getEntity(payload.targetOrShooterId());
        int hitRequests = 0;
        boolean backfired = false;
        // 第 271 项（爆破马格南）：命中玩家就在受害者原地起爆，命中墙体就在弹着点起爆。
        // 两条路径都只在伤害结算之后动手，且只在开枪的人还活着时执行：
        // 走火（IsShootBackFire）会先把开枪的人自己带走，那时候再炸等于把一片击杀记给一个死者
        //（宿主手榴弹没有这个分支——它唯一的伤害路径就是爆炸）。
        Vec3 blastAt = null;
        if (hitEntity instanceof Player victim && victim.distanceTo(player) < SNIPER_RANGE) {
            if (ammoType == SniperAmmo.EXPLOSIVE) {
                // 先量后杀：击杀会把人变成旁观者，位置未必还留在原地（同 resolveChain 的第一行）
                blastAt = victim.getBoundingBox().getCenter();
            }
            ChainResult result = resolveChain(player, victim, ammoType);
            hitRequests = result.hitRequests();
            backfired = result.backfired();
        } else {
            HorseDamageUtil.tryDamageHorse(hitEntity, player, 20.0f, SNIPER_RANGE);
            // 打空（既没打到人也没打到方块）不炸——用户口径是"命中墙体或玩家后爆炸"，
            // 朝天放的那一枪不该在半空中开花。
            if (ammoType == SniperAmmo.EXPLOSIVE && payload.hitBlockPos() != null) {
                blastAt = impactPoint(player, payload.hitBlockPos());
            }
        }
        // 只在这名开枪的人<b>还没出局</b>时起爆：走火（IsShootBackFire）会先把开枪的人自己
        // 变成旁观者，那时候再炸等于把一片击杀记给一个已经出局的人。
        // 这里刻意<b>不</b>用 GameUtils.isPlayerAliveAndSurvival —— 那个把创造模式也一并排除，
        // 地图作者拿创造模式试枪时就永远炸不出来（宿主手榴弹不做这个判定）。
        if (blastAt != null && !backfired && !player.isSpectator() && player.isAlive()) {
            // 这里只统计命中请求供日志使用，代偿与收益等实际死亡事件确认。
            hitRequests += BadSoyokokodaExplosion.detonate(player, level, blastAt);
        }
        // 2.4.6：击杀冷却按"这一枪总共放倒几人"结算 = 基础 + 每多杀 1 人的追加（默认 30 + 10×n）。
        // 原先是在 resolveHit 里每杀一个人调一次 addCooldown —— 多杀时后一次会把前一次覆盖掉，
        // 于是串/炸死三个和杀一个的冷却完全一样。现在挪到整枪结算之后按总数算一次。
        if (hitRequests > 0 && !player.isCreative() && !LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            MozzarellaConfig killCfg = MozzarellaConfig.get();
            int base = Math.max(0, killCfg.badSoyokokodaKillCooldownSeconds);
            int bonus = Math.max(0, killCfg.badSoyokokodaMultiKillCooldownBonusSeconds)
                    * Math.max(0, hitRequests - 1);
            int cooldown = base + bonus;
            if (cooldown > 0) {
                player.getCooldowns().addCooldown(TMMItems.SNIPER_RIFLE, cooldown * 20);
            }
        }
        // Only FINAL_EVENT confirms a kill. The host can settle death after killPlayer returns,
        // and its alive predicate also includes special spectator states; neither is a shot result.
        if (!LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            SniperCompensationState state = compensationState(player);
            boolean wasArmed = state.isReady();
            state.finishShot();
            publishCompensation(player, wasArmed);
        }
        if (diag) {
            com.mozzarella.MozzarellaMod.LOGGER.info(
                    "[SniperDiag] SRV shoot fired: ammoType={} target={} 命中方块={} 命中请求数={}",
                    ammoType, payload.targetOrShooterId(), payload.hitBlockPos(), hitRequests);
        }
        return true;
    }

    /**
     * 第 271 项：把"命中墙体"的弹着点还原出来（爆破马格南用）。
     *
     * <p>客户端的 {@code SniperShootPayload} 只带<b>命中方块那一格的坐标</b>
     * （宿主 {@code SniperRifleItem#shoot} 把 {@code BlockHitResult.getBlockPos()} 发了过来），
     * 没带精确的命中位置。所以在服务端从开枪者的眼睛往那一格的中心补一次 {@code level.clip}：
     * 拿到的就是这个格子<b>朝向开枪者那一面</b>上的精确交点——也就是子弹真正停下的地方。</p>
     *
     * <p>再沿该面的法线往外挪 {@value #IMPACT_POINT_NUDGE} 格：宿主那套爆炸判定是从爆心往外打射线
     * 数可见率，爆心正贴在方块表面上时近处射线容易先撞到墙自己，白白把身边的人判成"看不见"。</p>
     *
     * <p>射线打不到（例如眼睛已经埋进方块里）就退回格子中心——宁可炸得偏半格，也不要不出效果。</p>
     */
    private static Vec3 impactPoint(ServerPlayer player, BlockPos hitBlockPos) {
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 blockCenter = Vec3.atCenterOf(hitBlockPos);
        BlockHitResult precise = level.clip(new ClipContext(eye, blockCenter,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (precise.getType() == HitResult.Type.MISS) {
            return blockCenter;
        }
        return precise.getLocation()
                .add(Vec3.atLowerCornerOf(precise.getDirection().getNormal()).scale(IMPACT_POINT_NUDGE));
    }

    /**
     * 结算这一枪打中的人。普通弹与消音弹到此为止；<b>贯穿</b>和<b>穿墙</b>会顺着枪线继续往后串。
     *
     * <p>枪线的方向取"眼睛 → 第一个人的身体中心"——客户端只把命中者的实体 id 发过来，
     * 没有射线本身，但两点定一线，这已经足够准。</p>
     *
     * <p>几种弹走的是<b>同一条链</b>，只差两个参数：</p>
     * <ul>
     *   <li><b>贯穿</b>：串到两个人为止，<b>会被墙挡住</b>——它穿的是人不是墙。</li>
     *   <li><b>穿墙</b>：串<b>整条枪线上的所有人</b>，且墙拦不住。地形本来就不在它眼里，
     *       再让墙把链掐断说不通。</li>
     *   <li><b>亡命</b>（Bug 修复 186）：串<b>整条枪线上的所有人</b>（无上限），
     *       但<b>墙照挡</b>——它和贯穿一样穿的是人不是墙，只是不再限两发。</li>
     *   <li><b>爆破</b>（第 271 项）：<b>不串人</b>，就是普通弹的一枪一命，
     *       额外在弹着点炸一下（见 {@code handleShoot} 末尾那次 {@code detonate}）。</li>
     * </ul>
     */
    private record ChainResult(int hitRequests, boolean backfired) {}

    private static ChainResult resolveChain(ServerPlayer player, Player firstVictim, int ammoType) {
        // 枪线必须在人死之前量好：击杀会把人变成旁观者，位置未必还留在原地。
        Vec3 from = firstVictim.getBoundingBox().getCenter();
        Vec3 dir = from.subtract(player.getEyePosition());

        if (!resolveHit(player, firstVictim)) {
            return new ChainResult(0, true); // 走火已经确定，不等待排队中的自身死亡。
        }
        int hitRequests = 1;

        int limit = switch (ammoType) {
            // 第 271 项：爆破弹不串人——它换的是"这一枪带一片"，不是"一枪串一串"，
            // 所以链长与普通弹一样是 1（写在 case 里而不是吃 default，免得以后加弹种时走错档）
            case SniperAmmo.EXPLOSIVE -> 1;
            case SniperAmmo.PENETRATING -> PENETRATING_TARGETS;
            // Bug 修复 186：亡命马格南串到没人可串为止（场上人数天然封顶），与穿墙弹同为无上限
            case SniperAmmo.PIERCING -> PIERCING_TARGETS;
            case SniperAmmo.DESPERADO -> DESPERADO_TARGETS;
            default -> 1;
        };
        // Bug 修复 186：只有穿墙弹无视地形；亡命马格南穿人不穿墙，墙会掐断枪线。
        // 第 271 项爆破弹同样吃宿主那条会被墙挡住的射线（穿墙判定也不该算上它）。
        boolean throughWalls = ammoType == SniperAmmo.PIERCING;
        if (limit <= 1 || dir.lengthSqr() < 1.0e-6) {
            return new ChainResult(hitRequests, false);
        }
        dir = dir.normalize();

        java.util.Set<java.util.UUID> hit = new java.util.HashSet<>();
        hit.add(firstVictim.getUUID());

        // 循环一定会停：每轮都往 hit 里加一个人，而 nextOnLine 跳过 hit 里的人，
        // 场上人数就是天然的上界（穿墙弹的 limit 是 MAX_VALUE，靠的正是这一点）。
        int count = 1;
        while (count < limit) {
            Player next = nextOnLine(player, from, dir, hit, throughWalls);
            if (next == null) {
                return new ChainResult(hitRequests, false);
            }
            hit.add(next.getUUID());
            from = next.getBoundingBox().getCenter(); // 同样先量后杀
            count++;
            if (!resolveHit(player, next)) {
                return new ChainResult(hitRequests, true);
            }
            hitRequests++;
        }
        return new ChainResult(hitRequests, false);
    }

    /**
     * 沿着枪线找下一个人。
     *
     * @param throughWalls true = 地形不拦（穿墙马格南）；false = 中间隔着方块就断链（贯穿马格南）
     */
    private static Player nextOnLine(ServerPlayer shooter, Vec3 from, Vec3 dir,
            java.util.Set<java.util.UUID> skip, boolean throughWalls) {
        ServerLevel level = shooter.serverLevel();
        Vec3 to = from.add(dir.scale(SNIPER_RANGE));
        AABB box = new AABB(from, to).inflate(2.0);
        EntityHitResult found = ProjectileUtil.getEntityHitResult(level, shooter, from, to, box,
                entity -> entity instanceof Player p
                        && GameUtils.isPlayerAliveAndSurvival(p)
                        && !p.getUUID().equals(shooter.getUUID())
                        && !skip.contains(p.getUUID()));
        if (found == null || !(found.getEntity() instanceof Player next)) {
            return null;
        }
        if (next.distanceTo(shooter) >= SNIPER_RANGE) {
            return null;
        }
        if (!throughWalls) {
            BlockHitResult wall = level.clip(new ClipContext(from, found.getLocation(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
            if (wall.getType() != HitResult.Type.MISS) {
                return null;
            }
        }
        return next;
    }

    /**
     * 命中一个人：护盾判定 → 走火判定 → 击杀 → 杀后冷却。
     *
     * @return 这一枪还能不能继续往后串（走火把开枪的人自己打死了就是 false）
     */
    private static boolean resolveHit(ServerPlayer player, Player victim) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        double distance = player.distanceTo(victim);

        // 远距离无视护盾——宿主狙击枪自带的规则，投稿也点名了。
        // 阈值走配置 badSoyokokodaShieldBypassRange（默认 50，即宿主那个数），改完即时生效。
        //
        // 必须走 setArmor(0, true) 而不是直接把 armor 字段清零：SRE 4.3.6 起限时护盾是<b>独立的一池</b>
        // （SREArmorPlayerComponent.timedArmor），getArmor() 返回的是两池之和。只清常驻那一池的话，
        // 顶着临时盾的人会硬吃下这一枪——第二个参数 true 正是"连限时盾一起清"。
        if (distance >= cfg.badSoyokokodaShieldBypassRange) {
            SREArmorPlayerComponent armor = SREArmorPlayerComponent.KEY.get(victim);
            if (armor != null && armor.getArmor() > 0) {
                armor.setArmor(0, true);
                OnShieldBroken.EVENT.invoker().onShieldBroken(victim, player);
            }
        }

        // 走火：某些修饰符会让开枪的人自己死，这条留着才和别的枪一致。
        if (IsShootBackFire.EVENT.invoker().isShootBackFire(player, victim)) {
            GameUtils.killPlayer(player, true, null, GameConstants.DeathReasons.SNIPER_RIFLE_BACKFIRE);
            return false;
        }

        // 这里<b>不</b>走宿主那条"打中平民就掉左轮 + 理智清零"——那是特警的误杀惩罚，
        // 凑so 是杀手，杀平民正是他的活。
        GameUtils.killPlayer(victim, true, player, GameConstants.DeathReasons.SNIPER_RIFLE);
        return true;
    }

    /**
     * 开完一枪的代价：现形 + 暴露。
     *
     * <p>不管有没有命中都算——投稿原文写死了"（不管有没有命中玩家）"。</p>
     */
    private static void onShot(ServerPlayer player, int ammoType) {
        // 隐身期间开枪立刻现形。消音弹也一样：消音管的是"别人听不听得见"，
        // 不是"人还在不在"，枪一响身形就露了。
        if (player.hasEffect(MobEffects.INVISIBILITY)) {
            player.removeEffect(MobEffects.INVISIBILITY);
        }
        // Bug 修复 138：亡命凑so 开枪不再全图高亮暴露自己（消音弹本就不高亮，其余弹也跳过）。
        if (LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
            // Bug 172：亡命凑so 在【隐匿行踪】免疫期内开枪 → 免疫立即失效
            // （用户定稿："持续期间内射击会令无法被透视失效"）。没在免疫期就是空操作。
            cancelInstinctImmunity(player);
            // Bug 187：每次开枪后开启（并重置）【隐匿行踪·急行】窗口——时长走亡命凑so
            // 独立配置 looseSoyokokodaHasteWindowSeconds，窗口只单发通知本人。
            MozzarellaConfig cfg = MozzarellaConfig.get();
            startLooseHasteWindow(player, Math.max(0, cfg.looseSoyokokodaHasteWindowSeconds));
            return;
        }
        if (ammoType == SniperAmmo.SILENCED) {
            return; // 消音马格南唯一的特权：不高亮
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int seconds = switch (ammoType) {
            // 第 271 项（用户 2026/10/2 追加口径）：爆破马格南的高亮与穿墙马格南同档，
            // 所以它和 PIERCING 一起读 badSoyokokodaPiercingHighlightSeconds（默认 8 秒）。
            case SniperAmmo.PIERCING, SniperAmmo.EXPLOSIVE -> cfg.badSoyokokodaPiercingHighlightSeconds;
            case SniperAmmo.PENETRATING -> cfg.badSoyokokodaPenetratingHighlightSeconds;
            // Bug 修复 186：亡命马格南只发给亡命凑so（loose 开枪本就跳过本方法的高亮），
            // 此分支只为理论场景兜底，时长按贯穿同级处理。
            case SniperAmmo.DESPERADO -> cfg.badSoyokokodaPenetratingHighlightSeconds;
            // 显式写出来是为了以后加弹种时不会悄悄落到 default 上。
            default -> cfg.badSoyokokodaShotHighlightSeconds;
        };
        highlight(player, seconds);
    }

    /**
     * 枪声。普通 / 穿墙 / 贯穿 / 亡命 / <b>爆破</b>（第 271 项）全图听得见，消音只在自己身边六格。
     *
     * <p>这里不是 switch 而是二选一：爆破弹要"全图听得见"这一档，与普通马格南完全一致，
     * 所以它落在 else 分支里——和普通弹同一档音量（{@code badSoyokokodaShotSoundVolume}）。</p>
     */
    private static void playShotSound(ServerPlayer player, ServerLevel level, int ammoType) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        float volume;
        if (ammoType == SniperAmmo.SILENCED) {
            // 客户端的可听半径 ≈ 16 × 音量，所以想要 6 格就传 6/16。
            volume = Math.max(0.05f, Math.max(0, cfg.badSoyokokodaSilencedRadius) / 16.0f);
        } else {
            volume = Math.max(1.0f, cfg.badSoyokokodaShotSoundVolume);
        }
        // 分类跟宿主的狙击枪一致用 MASTER：这一枪是要"全图听得见"的，
        // 挂在 PLAYERS 上会被玩家自己的音量条按下去。
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                TMMSounds.ITEM_SNIPER_RIFLE_SHOOT, SoundSource.MASTER,
                volume, 1.0f + player.getRandom().nextFloat() * 0.1f - 0.05f);
    }

    // ==================== 装填 ====================

    /**
     * 接管宿主的 {@code RELOAD} 分支——宿主那份只认普通马格南，装不了我们这几种。
     *
     * <p>装哪一种见 {@link SniperAmmo#findAmmo}：副手拿着什么就装什么，副手空着才扫物品栏。</p>
     */
    public static boolean handleReload(ServerPlayer player) {
        ItemStack rifle = player.getMainHandItem();
        // 凑so/警方：装填路上撞冷却就挡掉；亡命凑so 不挡（Bug 修复 163：装填后给 2.5 秒冷却）
        if (!LooseSoyokokodaRole.isLooseSoyokokoda(player)
                && player.getCooldowns().isOnCooldown(rifle.getItem())) {
            return true;
        }
        SniperAmmo.reconcile(rifle);
        if (SniperRifleItem.getAmmoCount(rifle) >= SniperRifleItem.MAX_AMMO) {
            return true;
        }
        ItemStack ammo = SniperAmmo.findAmmo(player);
        if (ammo == null) {
            return true;
        }
        int type = SniperAmmo.typeOf(ammo);
        ammo.shrink(1);
        SniperRifleItem.setAmmoCount(rifle, SniperRifleItem.getAmmoCount(rifle) + 1);
        SniperAmmo.push(rifle, type);
        player.inventoryMenu.broadcastChanges();

        // 装弹音效用的是<b>左轮手枪那把德林杰的装填音</b>（`item.derringer.reload`），
        // 不是宿主那条 `item.sniper_rifle.reload`——用户 2026/10/3 报"装弹没声音"，
        // 根因在宿主 sre-lib 的 `assets/starrailexpress/sounds.json` 里写错了文件路径：
        //   item.sniper_rifle.reload → "wathe:item/derringer/reload"   ← 这个文件不存在
        //   item.derringer.reload    → "wathe:item/derringer_reload"   ← 真正的文件（下划线）
        // 于是那条事件是空的，客户端只会打印 "Unable to play empty soundEvent"。
        // 两边本来指的就是同一个 ogg，所以直接播德林杰那条事件：它人人都有定义
        // （sre-lib 自带），连没装本模组的玩家也听得到。
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(),
                TMMSounds.ITEM_DERRINGER_RELOAD, SoundSource.NEUTRAL, 0.5f, 1.0f);
        player.displayClientMessage(Component.translatable("message.mozzarella.bad_soyokokoda.loaded",
                Component.translatable(ammoNameKey(type))).withStyle(ChatFormatting.GRAY), true);

        // 装填冷却（按 R 装填一发后狙击枪进入的冷却，与射击/杀后冷却是两回事）：
        // 亡命凑so = 2.5 秒（Bug 修复 163）；凑so 维持宿主口径的 6 秒。
        if (!player.isCreative()) {
            player.getCooldowns().addCooldown(rifle.getItem(),
                    LooseSoyokokodaRole.isLooseSoyokokoda(player) ? 50 : 120);
        }
        return true;
    }

    private static String ammoNameKey(int type) {
        return switch (type) {
            case SniperAmmo.SILENCED -> "item.mozzarella.silenced_magnum";
            case SniperAmmo.PIERCING -> "item.mozzarella.piercing_magnum";
            case SniperAmmo.PENETRATING -> "item.mozzarella.penetrating_magnum";
            case SniperAmmo.DESPERADO -> "item.mozzarella.desperate_magnum"; // Bug 修复 186
            case SniperAmmo.EXPLOSIVE -> "item.mozzarella.explosive_magnum"; // 第 271 项
            default -> "item.trainmurdermystery.magnum_bullet";
        };
    }

    // ==================== 不被直觉透视（Bug 172，亡命凑so 专属） ====================

    /**
     * 施加"不被直觉透视"免疫并<b>广播给全场</b>。
     *
     * <p>直觉高亮是在观察者自己的客户端算的（宿主 {@code InstinctManager}），服务端不发
     * 广播的话，别人那台机器根本不知道他在免疫——所以这里每施加 / 撤销一次都整场发一条
     * {@code InstinctImmunityPayload}，客户端据此短路各自的直觉渲染。</p>
     */
    public static void applyInstinctImmunity(ServerPlayer player, int seconds) {
        if (seconds <= 0) {
            return;
        }
        long ticks = seconds * 20L;
        instinctImmuneUntil.put(player.getUUID(), player.level().getGameTime() + ticks);
        broadcastInstinctImmunity(player, (int) ticks);
    }

    /** 免疫是否仍在生效（服务端读；客户端那份在 {@code InstinctImmunityClientState}）。 */
    public static boolean isInstinctImmune(ServerPlayer player) {
        Long until = instinctImmuneUntil.get(player.getUUID());
        return until != null && until > player.level().getGameTime();
    }

    /** 使免疫提前失效（亡命凑so 开枪即触发，Bug 172）；没在免疫期则什么都不做。 */
    public static void cancelInstinctImmunity(ServerPlayer player) {
        if (instinctImmuneUntil.remove(player.getUUID()) != null) {
            broadcastInstinctImmunity(player, 0);
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.loose_soyokokoda.instinct_broken")
                            .withStyle(ChatFormatting.DARK_GRAY),
                    true);
        }
    }

    private static void broadcastInstinctImmunity(ServerPlayer player, int remainingTicks) {
        if (player.getServer() == null) {
            return;
        }
        InstinctImmunityPayload payload = new InstinctImmunityPayload(player.getUUID(), remainingTicks);
        for (ServerPlayer p : player.getServer().getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    // ==================== 急行窗口（Bug 187，亡命凑so 专属） ====================

    /**
     * 开启（或重置）亡命凑so 的【隐匿行踪·急行】窗口并<b>单发本人</b>。
     *
     * <p>窗口只改本地玩家技能栏的名字（客户端 mixin 换键），所以不需要像 Bug 172 的
     * 免疫那样广播全场；服务端这份账本只服务技能 handler 的"窗口内按技能 = 加速"分流。</p>
     */
    public static void startLooseHasteWindow(ServerPlayer player, int seconds) {
        if (seconds <= 0) {
            return;
        }
        long ticks = seconds * 20L;
        looseHasteUntil.put(player.getUUID(), player.level().getGameTime() + ticks);
        if (player.getServer() != null) {
            ServerPlayNetworking.send(player,
                    new LooseHasteWindowPayload(player.getUUID(), (int) ticks));
        }
    }

    /** 亡命凑so 此刻是否正处急行窗口（服务端读；客户端那份在 {@link LooseHasteWindowClientState}）。 */
    public static boolean isLooseHasteWindow(ServerPlayer player) {
        Long until = looseHasteUntil.get(player.getUUID());
        return until != null && until > player.level().getGameTime();
    }

    // ==================== 高亮（暴露） ====================

    /**
     * 全场穿墙看得见的轮廓。
     *
     * <p>用的是原版<b>发光</b>：它天生就"不管隔不隔墙、所有人都看得见"，
     * 正是投稿要的那句"你会被全图玩家透视轮廓"。自己看不见自己的轮廓，
     * 所以另发一条 actionbar 告诉他这几秒是裸奔。</p>
     */
    public static void highlight(ServerPlayer player, int seconds) {
        if (seconds <= 0) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, seconds * 20, 0, false, false, true));
        highlightUntil.put(player.getUUID(), player.level().getGameTime() + seconds * 20L);
        player.displayClientMessage(Component.translatable("message.mozzarella.bad_soyokokoda.exposed", seconds)
                .withStyle(ChatFormatting.RED), true);
    }

    /** 此刻是不是正被我们的高亮照着（技能的"脱身窗口"就看这个）。 */
    public static boolean isHighlighted(ServerPlayer player) {
        Long until = highlightUntil.get(player.getUUID());
        return until != null && until > player.level().getGameTime();
    }

    public static void clearHighlight(ServerPlayer player) {
        highlightUntil.remove(player.getUUID());
        player.removeEffect(MobEffects.GLOWING);
    }

    /** 开局 / 结算：把上一局的高亮记账、"不被直觉透视"免疫记账与急行窗口记账一起清干净。 */
    public static void clearAll(MinecraftServer server) {
        highlightUntil.clear();
        instinctImmuneUntil.clear();
        looseHasteUntil.clear(); // Bug 187：急行窗口跨局清理
        compensationStates.clear(); // 第 134 项：代偿状态跨局清理
        compensationUsed.clear();
        pendingHighlight.clear();
    }

    // ==================== 【隐匿行踪·代偿】（第 134 项，凑so 专属） ====================

    /**
     * 这个人的【代偿】是否已就绪（上一次射击没打死任何玩家）。
     *
     * <p>技能 handler 拿它决定"这一次按技能算不算代偿"，客户端 mixin 拿它决定技能栏名字
     * （服务端在状态变化时单发本人 {@code SoyokokodaCompensationPayload}）。</p>
     */
    public static boolean isCompensationArmed(ServerPlayer player) {
        SniperCompensationState state = player == null ? null : compensationStates.get(player.getUUID());
        return state != null && state.isReady();
    }

    private static SniperCompensationState compensationState(ServerPlayer player) {
        return compensationStates.computeIfAbsent(player.getUUID(), ignored -> new SniperCompensationState());
    }

    /** The final host event runs only after shields, immunity and death cancellation have passed. */
    public static void onConfirmedKill(Player victim, Player killer,
            net.minecraft.resources.ResourceLocation reason) {
        if (!(killer instanceof ServerPlayer player) || victim == killer
                || !BadSoyokokodaRole.isBadSoyokokoda(player)) {
            return;
        }
        SniperCompensationState state = compensationState(player);
        boolean wasArmed = state.isReady();
        state.confirmKill();
        publishCompensation(player, wasArmed);
    }

    /** 记下 / 撤销"代偿已就绪"，只在变化时通知本人。 */
    private static void publishCompensation(ServerPlayer player, boolean wasArmed) {
        boolean armed = isCompensationArmed(player);
        if (armed == wasArmed) {
            return;
        }
        if (armed) {
            player.displayClientMessage(
                    Component.translatable("message.mozzarella.bad_soyokokoda.compensation_ready")
                            .withStyle(ChatFormatting.DARK_GRAY),
                    true);
        }
        notifyCompensation(player, armed);
    }

    /**
     * 用掉一次【代偿】：撤销状态 + 通知客户端把技能名换回【隐匿行踪】，
     * 并留下"这次施法走的是代偿"的记号给 {@code customAnnounce} 读（决定 60 秒冷却）。
     */
    public static void consumeCompensation(ServerPlayer player) {
        compensationState(player).consume();
        notifyCompensation(player, false);
        compensationUsed.add(player.getUUID());
    }

    /** 这一次施法是不是走了【代偿】（announce 回调里读，读到即清）。 */
    public static boolean takeCompensationUse(ServerPlayer player) {
        return player != null && compensationUsed.remove(player.getUUID());
    }

    private static void notifyCompensation(ServerPlayer player, boolean armed) {
        if (player.getServer() == null
                || !ServerPlayNetworking.canSend(player,
                        com.mozzarella.network.SoyokokodaCompensationPayload.TYPE)) {
            return;
        }
        ServerPlayNetworking.send(player,
                new com.mozzarella.network.SoyokokodaCompensationPayload(player.getUUID(), armed));
    }

    /**
     * 代偿：隐身 + <b>抹掉高亮</b>这么多刻，之后原来的高亮<b>按剩余时间接着走完</b>。
     *
     * <p>高亮那部分不是"直接不算了"：记下原定剩下的刻数，{@code ticks} 刻之后再原样续上——
     * 这就是口径里那句"消除高亮时间降低至 2.5 秒，此后按剩余时间恢复高亮"。</p>
     *
     * <p><b>第 162 项（用户 9/30 实测口径）</b>：返还的是「原剩余 − 静默时长」，不是原剩余。
     * 例：高亮还剩 4 秒时开代偿 → 2.5 秒静默期过去后只剩 4 − 2.5 = 1.5 秒。</p>
     */
    public static void suppressHighlight(ServerPlayer player, int ticks) {
        long now = player.level().getGameTime();
        Long until = highlightUntil.get(player.getUUID());
        long remaining = until == null ? 0L : until - now;
        clearHighlight(player);
        long left = remaining - ticks;
        if (left > 0) {
            pendingHighlight.put(player.getUUID(), new long[] { now + ticks, left });
        }
    }

    /**
     * 每刻推进"被代偿压住的高亮"：静默期一过就把剩下的刻数原样挂回去。
     * 由 {@code BadSoyokokodaRole#serverTick} 逐玩家调用（只有抱着这个职业的人才会欠这笔账）。
     */
    public static void tickPendingHighlight(ServerPlayer player) {
        long[] pending = pendingHighlight.get(player.getUUID());
        if (pending == null) {
            return;
        }
        if (player.level().getGameTime() < pending[0]) {
            return;
        }
        pendingHighlight.remove(player.getUUID());
        if (pending[1] <= 0) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.GLOWING, (int) pending[1], 0, false, false, true));
        highlightUntil.put(player.getUUID(), player.level().getGameTime() + pending[1]);
    }

    /** 代偿给的那几颗马格南。背包塞不下就丢在脚下——和宿主发默认物品一个路子。 */
    public static void giveMagnum(ServerPlayer player, int count) {
        ItemStack bullets = new ItemStack(TMMItems.MAGNUM_BULLET, Math.max(0, count));
        if (bullets.isEmpty()) {
            return;
        }
        if (!player.getInventory().add(bullets.copy())) {
            player.drop(bullets.copy(), false);
        }
        player.inventoryMenu.broadcastChanges();
    }

}
