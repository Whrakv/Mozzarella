package com.mozzarella.role;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.entity.ModEntities;
import com.mozzarella.network.FakerDummyActivePayload;
import com.mozzarella.network.FakerSkinStatePayload;
import com.mozzarella.network.FakerStarePayload;

import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.game.GameUtils;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 假玩家的服务端总管：标记、生成、手持物选择、挨打惩罚、跨局清理。
 *
 * <p>技能是两段式的，中间态（"标记已埋下、假人还没出来"）就存在这里。
 * 冷却由 {@link FakerSkills} 通过 handler 返回值控制——第一段返回 {@code false} 不进冷却，
 * 第二段返回 {@code true} 才开始走 20 秒，正好还原投稿备注"技能释放第二段后才开始进入 CD"。</p>
 */
public final class FakerDummyManager {

    /** 伪造家 UUID → 埋下的标记坐标。存在即表示技能处于"第二段待发"状态。 */
    private static final Map<UUID, Vec3> marks = new HashMap<>();

    /** 伪造家 UUID → 下一具假人的手持物（HELD_* 常量）。跨假人保留，方便连着放同样的。 */
    private static final Map<UUID, Integer> heldChoice = new HashMap<>();

    /** 死于恐惧的死因（对应 lang 键 {@code death_reason.mozzarella.fear}）。 */
    public static final ResourceLocation FEAR_DEATH =
            ResourceLocation.fromNamespaceAndPath(com.mozzarella.MozzarellaMod.MOD_ID, "fear");

    /** 动手者 UUID → 他一共打碎了几具假人。跨假人累计，一局一清。 */
    private static final Map<UUID, Integer> smashCounts = new HashMap<>();

    /** 已经吓到头的人 → 还剩几刻断气。等的就是那具假人消散的同一刻。 */
    private static final Map<UUID, Integer> fearCountdown = new HashMap<>();

    /**
     * 伪造家 → 他事先挑好的皮肤来源（背包界面里点的那颗头像）。
     * 不在表里 = 没指定，放假人时随机挑一名存活玩家。
     */
    private static final Map<UUID, UUID> preferredSkin = new HashMap<>();

    private FakerDummyManager() {
    }

    // ==================== 第一段：埋标记 ====================

    /**
     * 在脚下埋一个标记。已经有标记就挪到新位置（裁定 6：无有效期、无距离限制、可挪位）。
     *
     * @return 永远 {@code false}——第一段不进冷却
     */
    public static boolean placeMark(ServerPlayer faker) {
        Vec3 pos = faker.position();
        boolean moved = marks.containsKey(faker.getUUID());
        marks.put(faker.getUUID(), pos);
        faker.serverLevel().playSound(null, faker.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.4F, 1.6F);
        actionbar(faker, moved ? "message.mozzarella.faker.mark_moved" : "message.mozzarella.faker.mark_placed");
        return false;
    }

    // ==================== 第二段：选脸 → 放假人 ====================

    /**
     * 按下【伪造】：还没埋标记就先埋，已经埋好就<b>当场</b>把假人放出来。
     *
     * <p>顶谁的脸是<b>事先在背包界面里挑好</b>的（{@code FakerRoleScreenExtension}），
     * 没挑就随机。1.11.8.0 以前这一下是弹一个选脸窗口，为此技能得返回 {@code false} 不进冷却、
     * 再在回包里手写一份 {@code setSkillCooldown}；改成事先选之后那一整段都不需要了，
     * 冷却重新交回 {@link FakerSkills} 的返回值。</p>
     *
     * @return 假人真的放出来了没有（true 才进冷却）
     */
    public static boolean requestSpawn(ServerPlayer faker) {
        // Bug 修复 120：场上有假人时技能<b>完全不可用</b>（连埋标记也不行），actionbar 提示。
        if (findDummy(faker) != null) {
            actionbar(faker, "message.mozzarella.faker.dummy_active");
            return false;
        }
        if (!marks.containsKey(faker.getUUID())) {
            return placeMark(faker);
        }
        UUID skin = MozzarellaConfig.get().fakerSkinPickerEnabled
                ? preferredSkin.get(faker.getUUID())
                : null;
        return spawnDummy(faker, skin);
    }

    // ==================== 事先挑脸 ====================

    /**
     * 收到背包界面里那一下点击：记下"下一具假人顶谁的脸"，然后回执。
     *
     * <p>点已经选中的那个人 = 取消（退回随机）；{@code skinUuid} 为 null 同样是取消。
     * 这里<b>不校验目标是否存活</b>——伪造家很可能提前几分钟就想好了顶谁的脸，
     * 那会儿人还活着。真到放假人的时候由 {@link #resolveSkinOwner} 复核，不合格才退回随机。</p>
     */
    public static void onSkinPreference(ServerPlayer faker, UUID skinUuid) {
        if (faker == null || !FakerRole.isFaker(faker)) {
            return;
        }
        UUID self = faker.getUUID();
        if (skinUuid == null || skinUuid.equals(preferredSkin.get(self))) {
            preferredSkin.remove(self);
            syncSkinChoice(faker);
            actionbar(faker, "message.mozzarella.faker.skin_cleared");
            return;
        }
        if (!MozzarellaConfig.get().fakerDummySelfSkinEnabled && skinUuid.equals(self)) {
            syncSkinChoice(faker);
            return;
        }
        preferredSkin.put(self, skinUuid);
        syncSkinChoice(faker);
        ServerPlayer target = faker.getServer().getPlayerList().getPlayer(skinUuid);
        faker.displayClientMessage(Component.translatable("message.mozzarella.faker.skin_prepicked",
                target == null ? "?" : target.getName().getString()), true);
    }

    /** 把"下一具假人顶谁的脸"推给他自己。背包界面的头像高亮全看这一份。 */
    public static void syncSkinChoice(ServerPlayer faker) {
        if (faker == null || faker.connection == null) {
            return;
        }
        ServerPlayNetworking.send(faker, new FakerSkinStatePayload(preferredSkin.get(faker.getUUID())));
    }

    /**
     * 在标记处生成假玩家。没有标记就什么也不做。
     *
     * @param requestedSkin 指定的皮肤来源；{@code null} = 随机
     * @return 是否真的放出来了
     */
    private static boolean spawnDummy(ServerPlayer faker, UUID requestedSkin) {
        Vec3 mark = marks.get(faker.getUUID());
        if (mark == null) {
            return false;
        }
        ServerLevel level = faker.serverLevel();

        // 裁定 7 + Bug 修复 120：同时只允许一具——有假人在场时 requestSpawn 已拒绝，
        // 这里不再静默替换旧假人（旧实现 existing.disappear() 会误触发"消失进 CD"）。

        ServerPlayer skinOwner = resolveSkinOwner(faker, requestedSkin);
        if (skinOwner == null) {
            actionbar(faker, "message.mozzarella.faker.no_skin_source");
            return false;
        }

        FakerDummyEntity dummy = ModEntities.FAKER_DUMMY.create(level);
        if (dummy == null) {
            return false;
        }
        dummy.moveTo(mark.x, mark.y, mark.z, faker.getYRot(), 0.0F);
        dummy.initialize(faker, skinOwner, heldOf(faker));
        level.addFreshEntity(dummy);
        // Bug 修复 143：假人成功生成 → 告诉主人技能已被锁（【伪造】此时被 requestSpawn 拦死）。
        sendDummyActive(faker, true);
        level.playSound(null, dummy.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 0.4F, 1.2F);

        marks.remove(faker.getUUID());
        actionbar(faker, "message.mozzarella.faker.dummy_spawned");
        // Bug 修复 120：释放成功<b>不进冷却</b>（返回 false）——冷却等假人<b>消失</b>时
        // 才由 onDummyGone 启动，期间技能因场上有假人被 requestSpawn 拦死。
        return false;
    }

    /**
     * Bug 修复 120：假人消失时由 {@link FakerDummyEntity#disappear} 回调——开始【伪造】冷却。
     * 冷却在"假人没了"之后才开始走，存在假人期间技能由 {@link #requestSpawn} 拦死。
     *
     * @param fakerUuid 伪造家（假人主人）UUID；从假人所在 level 的服务端查玩家
     */
    public static void onDummyGone(net.minecraft.server.level.ServerLevel level, UUID fakerUuid) {
        if (fakerUuid == null || level == null || level.getServer() == null) {
            return;
        }
        ServerPlayer faker = level.getServer().getPlayerList().getPlayer(fakerUuid);
        if (faker == null) {
            return;
        }
        // Bug 修复 143：假人消散（自然到点 / 挨打后 / 主人倒下）→ 技能解锁。
        // 这里与 clearAllDummies 是假人唯二的两条收尾通道，两边都要发。
        sendDummyActive(faker, false);
        int cd = Math.max(1, MozzarellaConfig.get().fakerSkillCooldownSeconds);
        io.wifi.starrailexpress.cca.SREAbilityPlayerComponent.KEY.get(faker)
                .setSkillCooldown(FakerSkills.FORGE_ID, cd * 20);
    }

    /**
     * 定下这具假人顶谁的脸：指定了就用指定的，指定的人已经不合格（出局/掉线/是他自己）
     * 则退回随机，并说一声——技能已经开出去了，不能因为选错人就白废一次。
     */
    private static ServerPlayer resolveSkinOwner(ServerPlayer faker, UUID requested) {
        if (requested != null) {
            ServerPlayer chosen = faker.getServer().getPlayerList().getPlayer(requested);
            if (isEligibleSkin(chosen, faker)) {
                return chosen;
            }
            actionbar(faker, "message.mozzarella.faker.skin_fallback");
        }
        return pickSkinOwner(faker);
    }

    /**
     * 随机挑一名存活玩家当皮肤来源。裁定 15：<b>全部存活玩家</b>（含杀手队友）；
     * 伪造家本人算不算，见 {@link #isEligibleSkin}。
     */
    private static ServerPlayer pickSkinOwner(ServerPlayer faker) {
        List<ServerPlayer> candidates = new ArrayList<>();
        for (ServerPlayer p : faker.getServer().getPlayerList().getPlayers()) {
            if (isEligibleSkin(p, faker)) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        RandomSource random = faker.serverLevel().getRandom();
        return candidates.get(random.nextInt(candidates.size()));
    }

    /**
     * 能不能当皮肤来源：活着、在局内。
     *
     * <p>伪造家<b>自己</b>算不算，由 {@code fakerDummySelfSkinEnabled} 说了算（默认算）。
     * 放一个自己出去是有用的：别人看见"他"站在那边，就不会去别处找他。
     * 这条同时管着选脸窗口和随机那一路。</p>
     */
    private static boolean isEligibleSkin(ServerPlayer candidate, ServerPlayer faker) {
        if (candidate == null || !GameUtils.isPlayerAliveAndSurvival(candidate)) {
            return false;
        }
        if (candidate.getUUID().equals(faker.getUUID())) {
            return MozzarellaConfig.get().fakerDummySelfSkinEnabled;
        }
        return true;
    }

    // ==================== Shift+技能键：切换手持物 ====================

    /**
     * 循环切换下一具假人的手持物：空手 → 刀 → 枪 → 蓄力状态刀。
     * 裁定 9：假人已经放出来之后不能再改，此时只提示不改动。
     *
     * @return 永远 {@code false}——切换器不占冷却
     */
    public static boolean cycleHeld(ServerPlayer faker) {
        if (findDummy(faker) != null) {
            actionbar(faker, "message.mozzarella.faker.held_locked");
            return false;
        }
        int next = (heldOf(faker) + 1) % FakerDummyEntity.HELD_COUNT;
        heldChoice.put(faker.getUUID(), next);
        faker.displayClientMessage(Component.translatable("message.mozzarella.faker.held_switched",
                Component.translatable(heldNameKey(next))), true);
        faker.serverLevel().playSound(null, faker.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(),
                SoundSource.PLAYERS, 0.5F, 1.4F);
        return false;
    }

    public static int heldOf(ServerPlayer faker) {
        return heldChoice.getOrDefault(faker.getUUID(), FakerDummyEntity.HELD_EMPTY);
    }

    public static String heldNameKey(int held) {
        return switch (held) {
            case FakerDummyEntity.HELD_KNIFE -> "message.mozzarella.faker.held.knife";
            case FakerDummyEntity.HELD_GUN -> "message.mozzarella.faker.held.gun";
            case FakerDummyEntity.HELD_CHARGED_KNIFE -> "message.mozzarella.faker.held.charged_knife";
            case FakerDummyEntity.HELD_RUSH_KNIFE -> "message.mozzarella.faker.held.rush_knife";
            default -> "message.mozzarella.faker.held.empty";
        };
    }

    // ==================== 挨打：罚动手的人盯着那张脸 ====================

    /** 由 {@link FakerDummyEntity#markHit} 调用。 */
    public static void onDummyHit(FakerDummyEntity dummy, ServerPlayer attacker, int ticks) {
        ServerPlayNetworking.send(attacker, new FakerStarePayload(dummy.getId(), ticks));
        countSmash(attacker, ticks);
        // 1.13（伪造家调整 2）：假玩家被"其他玩家"攻击 → 假人主人获得一次免费【伪造食物】购买机会
        // （可叠加）。伪造家自己打自己的假人不算——那只是他自己在戳道具。
        if (attacker != null && !attacker.getUUID().equals(dummy.getOwnerUuid())) {
            FakerKillState.grantFreeFood(dummy.level().getServer(), dummy.getOwnerUuid());
        }
    }

    /**
     * <b>恐惧致死</b>：同一个人打碎的假人够数了，就在这一具散掉的同一刻断气。
     *
     * <p>次数跨假人累计、一局一清。之所以要等 {@code ticks}（也就是他被锁着视线盯脸的那段时间）
     * 而不是当场倒下：这条规则的分量全在最后那一眼上——先让他看完那张脸，再让他死。</p>
     *
     * <p>死因走自己的 {@link #FEAR_DEATH}，而且<b>不填击杀者</b>。填了伪造家，验尸就能顺着
     * 这条线把他挖出来，那这条规则本身反倒成了指认他的证据；而且这一下也确实不是他动的手，
     * 是这个人自己一次次去拆假人拆出来的。</p>
     */
    private static void countSmash(ServerPlayer attacker, int ticks) {
        int limit = MozzarellaConfig.get().fakerDummyFearKillHits;
        if (limit <= 0 || fearCountdown.containsKey(attacker.getUUID())) {
            return;
        }
        int count = smashCounts.merge(attacker.getUUID(), 1, Integer::sum);
        if (count >= limit) {
            fearCountdown.put(attacker.getUUID(), Math.max(1, ticks));
        } else {
            // 含糊其辞：既给出"再来就出事"的预感，又不把次数明说出来
            tip(attacker, "message.mozzarella.faker.fear_warning");
        }
    }

    /** 每 tick 走一遍恐惧倒计时。 */
    private static void tickFear(net.minecraft.server.MinecraftServer server) {
        if (fearCountdown.isEmpty()) {
            return;
        }
        for (Map.Entry<UUID, Integer> entry : new ArrayList<>(fearCountdown.entrySet())) {
            ServerPlayer victim = server.getPlayerList().getPlayer(entry.getKey());
            if (victim == null) {
                fearCountdown.remove(entry.getKey());
                continue;
            }
            int left = entry.getValue() - 1;
            if (left > 0) {
                fearCountdown.put(entry.getKey(), left);
                continue;
            }
            fearCountdown.remove(entry.getKey());
            smashCounts.remove(entry.getKey());
            if (GameUtils.isPlayerAliveAndSurvival(victim)) {
                GameUtils.killPlayer(victim, true, null, FEAR_DEATH);
            }
        }
    }

    /**
     * 客户端报上来的"我打中了假人"（{@code FakerDummyHitPayload}）。
     *
     * <p>宿主每把武器的攻击包都不一样，消防斧那条的接收端还是个匿名 lambda，钩不得；
     * 与其一把武器一条 mixin，不如让客户端在自己算出目标是假人时统一报一条。</p>
     *
     * <p>照例不全信客户端：狙击枪最远 200 格，就按它放宽到 210 格，再要求视线通畅。
     * 这不是什么值得防的攻击面——最坏也就是有人隔空点破一具本来就是给人拆穿的假人。</p>
     */
    public static void onReportedHit(ServerPlayer attacker, int dummyId) {
        if (attacker == null || !(attacker.level() instanceof ServerLevel level)) {
            return;
        }
        if (!(level.getEntity(dummyId) instanceof FakerDummyEntity dummy)) {
            return;
        }
        if (dummy.distanceTo(attacker) > 210.0 || !attacker.hasLineOfSight(dummy)) {
            return;
        }
        dummy.markHit(attacker);
    }

    /**
     * <b>挡枪</b>：射手和他报上来的那个目标之间，是不是横着一具假人。
     *
     * <p>假人是"人"，子弹当然该停在它身上。可宿主每把枪的命中目标都是<b>客户端</b>算完发上来的，
     * 而"让那些射线看得见假人"靠的是我方一条客户端 mixin——它一旦失效就是静默失灵：
     * 枪照常响，站在假人背后的人照常死，假人毫发无损，正是 1.9.12.0 修的那个毛病。
     * 服务端自己再判一次，这条才是权威的那条。</p>
     *
     * @param maxRange 这把枪的射程，判定不超出它
     * @return 挡在中间的假人；没挡住则 null
     */
    public static FakerDummyEntity blockingDummy(ServerPlayer shooter, Entity victim, double maxRange) {
        if (shooter == null || victim == null) {
            return null;
        }
        double victimDistance = shooter.distanceTo(victim);
        FakerDummyEntity dummy = raycastDummy(shooter, Math.min(victimDistance, maxRange));
        if (dummy == null) {
            return null;
        }
        // 射线长度是沿视线量的，victimDistance 是到目标脚底的直线距离，两者略有出入；
        // 再确认一次假人确实比目标近，免得把站在目标<b>背后</b>的假人也算成挡枪。
        return shooter.distanceTo(dummy) < victimDistance ? dummy : null;
    }

    /**
     * 服务端自己朝玩家视线方向射一条线，只找假人。
     *
     * <p>为什么要有这条：枪的命中目标是<b>客户端</b>算好了发上来的，而客户端那份筛选器
     * 得靠我方 mixin 去加白名单——万一那条 mixin 因为版本变动没生效，假人就永远打不中，
     * 而且是静默失败。服务端自己补射一次，这个机制就不再吊在一条 mixin 上。
     * 打空时客户端照样会发一个 {@code target = -1} 的包，所以这条路一定走得到。</p>
     */
    public static FakerDummyEntity raycastDummy(ServerPlayer shooter, double distance) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(shooter,
                // 宝生玛格的「痕迹」也是这个实体（{@link FakerDummyEntity#isTrace()}），
                // 但它打不中、也不该挡枪，所以从这条兜底射线里排掉。
                entity -> entity instanceof FakerDummyEntity dummy && !dummy.isTrace(), distance);
        if (hit instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof FakerDummyEntity dummy) {
            return dummy;
        }
        return null;
    }

    // ==================== 查询 / 清理 ====================

    /** 找场上属于这名伪造家的假人；没有则返回 null。 */
    public static FakerDummyEntity findDummy(ServerPlayer faker) {
        if (!(faker.level() instanceof ServerLevel level)) {
            return null;
        }
        for (FakerDummyEntity dummy : level.getEntities(ModEntities.FAKER_DUMMY,
                d -> faker.getUUID().equals(d.getOwnerUuid()) && !d.isTrace())) {
            if (!dummy.isRemoved()) {
                return dummy;
            }
        }
        return null;
    }

    /** 是否已经埋下标记（HUD/提示用）。 */
    public static boolean hasMark(Player faker) {
        return marks.containsKey(faker.getUUID());
    }

    /** 伪造家倒下时把他埋的标记和手持物选择一并抹掉，免得同局换职业后还留着。 */
    public static void clearPending(UUID faker) {
        marks.remove(faker);
        heldChoice.remove(faker);
    }

    /** 每 tick：给伪造家自己画出标记位置。裁定 6——只有他能看见，所以服务端就只发给他一个人。 */
    public static void serverTick(net.minecraft.server.MinecraftServer server) {
        tickFear(server);
        if (marks.isEmpty() || server.getTickCount() % 10 != 0) {
            return;
        }
        for (Map.Entry<UUID, Vec3> entry : new ArrayList<>(marks.entrySet())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey());
            if (owner == null) {
                marks.remove(entry.getKey());
                continue;
            }
            Vec3 pos = entry.getValue();
            owner.serverLevel().sendParticles(owner, ParticleTypes.SOUL_FIRE_FLAME, true,
                    pos.x, pos.y + 0.15, pos.z, 3, 0.15, 0.05, 0.15, 0.0);
        }
    }

    /** 开局重置：清掉上一局残留的标记与手持物选择，并抹掉场上所有假人。 */
    public static void reset(ServerLevel level) {
        marks.clear();
        preferredSkin.clear();
        heldChoice.clear();
        smashCounts.clear();
        fearCountdown.clear();
        clearAllDummies(level);
    }

    /** 抹掉全服所有假人（开局 / 结算都调）。 */
    public static void clearAllDummies(ServerLevel anyLevel) {
        if (anyLevel == null || anyLevel.getServer() == null) {
            return;
        }
        for (ServerLevel level : anyLevel.getServer().getAllLevels()) {
            for (FakerDummyEntity dummy : level.getEntities(ModEntities.FAKER_DUMMY, d -> true)) {
                dummy.discard();
                // Bug 修复 143：开局 / 结算清理也是假人的收尾路径——技能解锁。
                // 注意这里不走 disappear()（那个会误触发"消散进 CD"），所以得单独发。
                // 宝生玛格的「痕迹」同属这一类实体，但它与【伪造】的技能状态无关，不通知。
                if (dummy.isTrace()) {
                    continue;
                }
                sendDummyActive(
                        level.getServer().getPlayerList().getPlayer(dummy.getOwnerUuid()), false);
            }
        }
    }

    /**
     * 把「假人在场 / 已消失」推给假人主人本人（Bug 修复 143）。
     * 只发给还连着的——掉线那位的客户端已在断开时重置。
     */
    private static void sendDummyActive(ServerPlayer faker, boolean active) {
        if (faker == null || faker.connection == null
                || !ServerPlayNetworking.canSend(faker, FakerDummyActivePayload.TYPE)) {
            return;
        }
        ServerPlayNetworking.send(faker, new FakerDummyActivePayload(active));
    }

    private static void actionbar(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key)
                .withStyle(s -> s.withColor(FakerRole.COLOR)), true);
    }

    /** 供【欺诈】等处复用的统一提示色 actionbar。 */
    public static void tip(ServerPlayer player, String key) {
        actionbar(player, key);
    }
}
