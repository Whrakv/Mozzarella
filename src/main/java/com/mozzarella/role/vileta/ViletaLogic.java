package com.mozzarella.role.vileta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mozzarella.role.ViletaRole;
import com.mozzarella.util.Coins;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.util.BrokenGunDropUtils;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.agmas.harpymodloader.modifiers.SREModifier;

/**
 * 维蕾塔的六套机制（用户 2026/10/10 口径）。
 *
 * <p><b>数值一律走 {@code MozzarellaConfig} 的 {@code vileta} 分类</b>（用户要求"记得做相关配置项"）：
 * 见下面那组"取值方法"——名字沿用旧常量名，改配置即时生效。</p>
 */
public final class ViletaLogic {

    // ==================== 数值（一律读 MozzarellaConfig 的 vileta 分类） ====================
    //
    // 这些"常量"其实是取值方法：每次调用都从配置里拿当前生效值，配置项名一一对应
    // （方法名沿用原来的常量名，调用点读起来仍像常量，改动面最小）。
    // 秒 → 刻：x20；百分比 → 倍率：/100。

    /** 当前生效的配置（宿主的 @ConfigSync 会把服务端的值同步到客户端）。 */
    private static com.mozzarella.config.MozzarellaConfig cfg() {
        return com.mozzarella.config.MozzarellaConfig.get();
    }

    /** 「迷魇水晶」售价（金币）。 */
    public static int CRYSTAL_PRICE() {
        return cfg().viletaCrystalPrice;
    }

    /** 水晶使用后的冷却（用户口径 60 秒）。 */
    public static int CRYSTAL_COOLDOWN_TICKS() {
        return cfg().viletaCrystalCooldownSeconds * 20;
    }

    /** <厄运缭绕> 持续（用户口径 20 秒）。 */
    public static int CURSE_TICKS() {
        return cfg().viletaCurseSeconds * 20;
    }

    /** 同一名玩家单局内至多被指定的次数。 */
    public static int DESIGNATION_MAX() {
        return cfg().viletaDesignationMax;
    }

    /** <厄运缭绕> 的光环半径（其余玩家在这个范围内才会被雷劈）。 */
    public static double CURSE_RADIUS() {
        return cfg().viletaAuraRadius;
    }

    /** 光环触发需要的持续刻数（3 秒）。 */
    public static int AURA_TRIGGER_TICKS() {
        return cfg().viletaAuraTriggerSeconds * 20;
    }

    /** 雷劈后的发光时长（5 秒）。 */
    public static int GLOW_TICKS() {
        return cfg().viletaGlowSeconds * 20;
    }

    /** <厄运缭绕> 结束时给受影响者物品加的冷却（20 秒）。 */
    public static int END_ITEM_COOLDOWN_TICKS() {
        return cfg().viletaCurseEndItemCooldownSeconds * 20;
    }

    /** <厄运缭绕> 结束时扣的金币。 */
    public static int END_COIN_PENALTY() {
        return cfg().viletaCurseEndCoinPenalty;
    }

    /** 【沉沦迷魇】花费与冷却。 */
    public static int SKILL_COST() {
        return cfg().viletaSkillCost;
    }

    public static int SKILL_COOLDOWN_TICKS() {
        return cfg().viletaSkillCooldownSeconds * 20;
    }

    public static int XRAY_TICKS() {
        return cfg().viletaXraySeconds * 20;
    }

    public static double XRAY_RADIUS() {
        return cfg().viletaXrayRadius;
    }

    /** 【靡咒失地】的参数。 */
    public static int FIELD_COOLDOWN_TICKS() {
        return cfg().viletaFieldCooldownSeconds * 20;
    }

    public static double FIELD_RADIUS() {
        return cfg().viletaFieldRadius;
    }

    public static int FIELD_MIN_PLAYERS() {
        return cfg().viletaFieldMinPlayers;
    }

    /** 理智损失：配置里是"占上限的百分比"，这里换成 {@code addMood} 的浮点量。 */
    public static float FIELD_MOOD_LOSS() {
        return cfg().viletaFieldMoodPercent / 100.0f;
    }

    public static int FIELD_COIN_LOSS() {
        return cfg().viletaFieldCoinLoss;
    }

    public static int FIELD_COIN_GAIN() {
        return cfg().viletaFieldCoinGain;
    }

    /** 【迷魇之主】：好人阵营存活人数大于这个值时不能碰左轮。 */
    public static int INNOCENT_THRESHOLD() {
        return cfg().viletaRevolverInnocentThreshold;
    }

    /** 【迷魇缚茧】：凶手被施加的 <厄运缭绕> 时长（10 秒）与掉枪不可拾取时长（60 秒）。 */
    public static int KILLER_CURSE_TICKS() {
        return cfg().viletaKillerCurseSeconds * 20;
    }

    public static int GUN_LOCK_TICKS() {
        return cfg().viletaGunLockSeconds * 20;
    }

    /** 【晦夜囚魇】：受厄运者能看见维蕾塔的距离。 */
    public static double CURSED_SEES_VILEta_RADIUS() {
        return cfg().viletaCursedSeesViletaRadius;
    }

    /** 受厄运者的移速惩罚（乘算，配置里给的是"降低百分之几"）。 */
    public static double CURSE_MOVE_SPEED_PENALTY() {
        return -cfg().viletaCurseMoveSpeedPercent / 100.0;
    }

    /** 受厄运者的可视距离倍率（客户端按它压本地视距）。 */
    public static double CURSE_VIEW_DISTANCE_FACTOR() {
        return cfg().viletaCurseViewDistancePercent / 100.0;
    }

    /** 【靡咒失地】是否把维蕾塔自己也算进"范围内的玩家"。 */
    public static boolean FIELD_INCLUDES_SELF() {
        return cfg().viletaFieldIncludesSelf;
    }

    private static final ResourceLocation MOOD_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "vileta_curse_slow");
    private static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath("mozzarella", "vileta_drown");
    private static final String[] EXCLUDED_MODIFIER_HINTS =
            { "refugee", "split_personality", "twin", "sibling" };

    // ==================== 状态 ====================

    /** 受厄运者 → 剩余刻数。 */
    private static final Map<UUID, Integer> CURSE = new HashMap<>();
    /** 受厄运者 → (范围内其他玩家 → 已持续刻数)，用于"持续 3 秒才劈雷"。 */
    private static final Map<UUID, Map<UUID, Integer>> AURA = new HashMap<>();
    /** 被指定过的玩家 → 次数（单局内每名玩家至多 {@link #DESIGNATION_MAX()} 次）。 */
    private static final Map<UUID, Integer> DESIGNATIONS = new HashMap<>();
    /** 维蕾塔 → 【靡咒失地】下次可用的游戏刻。 */
    private static final Map<UUID, Long> FIELD_READY = new HashMap<>();
    /** 凶手 → 其掉落的坏枪要锁到哪个游戏刻（不可拾取）。 */
    private static final Map<UUID, Long> GUN_LOCK_UNTIL = new HashMap<>();

    private static SRERole role;

    /** 「迷魇水晶」物品本体（在这里登记，和里恩的双蛇杖同一套写法，不必再去动 ModItems）。 */
    public static final com.mozzarella.item.ViletaCrystalItem CRYSTAL =
            new com.mozzarella.item.ViletaCrystalItem();

    private ViletaLogic() {
    }

    public static SRERole role() {
        return role;
    }

    // ==================== 注册 ====================

    /**
     * 注册维蕾塔各自的那套东西。
     *
     * <p><b>2026/10/16（用户："默认禁用维蕾塔，当前未测试完毕，不开放使用"）</b>：
     * 传 {@code null} 表示"角色不注册"（配置 {@code viletaEnabled=false} 时走这条）——
     * 这时仍然要登记 payload 类型与「迷魇水晶」物品：客户端的接收器与资源包是无条件挂的，
     * 两边注册表必须一致；只有<b>角色本体</b>与她的<b>技能</b>不登记，于是任何模式都分配不到她。</p>
     */
    public static void register(SRERole viletaRole) {
        role = viletaRole;

        PayloadTypeRegistry.playS2C().register(ViletaCursePayload.TYPE, ViletaCursePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ViletaXrayPayload.TYPE, ViletaXrayPayload.CODEC);

        net.minecraft.core.Registry.register(BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath("mozzarella", com.mozzarella.item.ViletaCrystalItem.NAME), CRYSTAL);

        if (viletaRole != null) {
            // 主动技能【沉沦迷魇】：花费 300 金币、冷却 30 秒，透视 5 秒半径 5 格内具备杀人能力的玩家。
            RoleSkill.register(viletaRole,
                    RoleSkill.skill(SKILL_ID, "skill.mozzarella.vileta.drown", ctx -> useSkill(ctx.player()))
                            .cooldownTicks(SKILL_COOLDOWN_TICKS()).showOnHud(true).build());
        }

        ServerTickEvents.END_SERVER_TICK.register(ViletaLogic::tick);
        ServerLifecycleEvents.SERVER_STARTING.register(server -> excludeModifiersFromEveryone());

        // 开局清掉上一局的残留（都按 UUID + 游戏刻记账，跨局必须清空）
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> resetAll(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> resetAll(level.getServer()));

        // 【迷魇缚茧】：死亡结算（宿主的死亡事件带凶手，里恩已在用同一个）
        io.wifi.starrailexpress.event.OnPlayerDeathWithKiller.FINAL_EVENT
                .register(ViletaLogic::onDeathWithKiller);
    }

    private static void resetAll(MinecraftServer server) {
        CURSE.clear();
        AURA.clear();
        DESIGNATIONS.clear();
        FIELD_READY.clear();
        GUN_LOCK_UNTIL.clear();
        if (server != null) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(p, new ViletaCursePayload(ViletaCursePayload.NONE, 0,
                        ViletaCursePayload.CLEAR, 0));
                ServerPlayNetworking.send(p, ViletaXrayPayload.clear());
            }
        }
    }

    /**
     * 把本职业加进"难民 / 双重人格 / 双生之子"这三个修饰符的 {@code cannotBeAppliedTo} 黑名单。
     *
     * <p>宿主是<b>修饰符侧</b>声明黑名单（{@code SREModifier#cannotBeAppliedTo}，按职业对象），
     * 而且修饰符注册时机晚于我们 ⇒ 必须在服务器启动时才拿得到（宿主自己的
     * {@code NRModifiers.excludeLeonFromAllModifiers()} 也是这个时机）。
     * 这只是第一层：强制修饰符会绕过黑名单，所以 {@link #stripExcludedModifiers(Set)} 才是兜底。</p>
     */
    private static void excludeModifiersFromEveryone() {
        for (SREModifier modifier : org.agmas.harpymodloader.modifiers.HMLModifiers.MODIFIERS) {
            if (modifier == null || !isExcludedModifier(modifier)) {
                continue;
            }
            if (modifier.cannotBeAppliedTo == null) {
                modifier.cannotBeAppliedTo = new HashSet<>();
            }
            modifier.cannotBeAppliedTo.add(role);
        }
    }

    /** 修饰符是不是"难民 / 双重人格 / 双生之子"（按 id 路径模糊匹配，避免写死命名空间）。 */
    private static boolean isExcludedModifier(SREModifier modifier) {
        String path = modifier.identifier() == null ? "" : modifier.identifier().getPath().toLowerCase();
        for (String hint : EXCLUDED_MODIFIER_HINTS) {
            if (path.contains(hint)) {
                return true;
            }
        }
        return false;
    }

    /** 兜底层：把不该拿的修饰符直接摘掉（{@code onAssignedModifiers} 里调用）。 */
    public static void stripExcludedModifiers(Set<SREModifier> modifiers) {
        if (modifiers == null || modifiers.isEmpty()) {
            return;
        }
        modifiers.removeIf(ViletaLogic::isExcludedModifier);
    }

    // ==================== 【迷魇之主】 ====================

    /**
     * 场上好人阵营存活人数 > {@link #INNOCENT_THRESHOLD()} 时不能碰左轮（"不能捡起"那半在拾取 mixin 里）。
     */
    public static boolean canUseRevolver(Player p) {
        if (p == null || p.level() == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
        if (game == null) {
            return true;
        }
        int aliveInnocents = 0;
        for (ServerPlayer other : p.getServer() == null ? List.<ServerPlayer>of()
                : p.getServer().getPlayerList().getPlayers()) {
            if (other != p && GameUtils.isPlayerAliveAndSurvival(other) && game.isInnocent(other)) {
                aliveInnocents++;
            }
        }
        return aliveInnocents <= INNOCENT_THRESHOLD();
    }

    // ==================== 「迷魇水晶」 ====================

    /** 水晶右键玩家：对目标与维蕾塔自己施加 20 秒 <厄运缭绕>。 */
    public static InteractionResult useCrystal(Player player, net.minecraft.world.entity.LivingEntity target,
            ItemStack stack) {
        if (!(player instanceof ServerPlayer self) || !ViletaRole.isVileta(self)) {
            return InteractionResult.PASS;
        }
        if (!(target instanceof ServerPlayer victim) || victim == self) {
            return InteractionResult.PASS;
        }
        if (!GameUtils.isPlayerAliveAndSurvival(self) || !GameUtils.isPlayerAliveAndSurvival(victim)) {
            return InteractionResult.PASS;
        }
        Item crystal = stack.getItem();
        if (self.getCooldowns().isOnCooldown(crystal)) {
            self.displayClientMessage(Component.translatable("message.mozzarella.vileta.cooling"), true);
            return InteractionResult.FAIL;
        }
        int used = DESIGNATIONS.getOrDefault(victim.getUUID(), 0);
        if (used >= DESIGNATION_MAX()) {
            self.displayClientMessage(Component.translatable("message.mozzarella.vileta.designated_out",
                    victim.getDisplayName()), true);
            return InteractionResult.FAIL;
        }
        DESIGNATIONS.put(victim.getUUID(), used + 1);
        applyCurse(self, victim, CURSE_TICKS());
        applyCurse(self, self, CURSE_TICKS());
        self.getCooldowns().addCooldown(crystal, CRYSTAL_COOLDOWN_TICKS());
        return InteractionResult.SUCCESS;
    }

    // ==================== <厄运缭绕> ====================

    /** 施加/刷新厄运缭绕（并入移速惩罚；深紫轮廓由客户端 {@code ViletaCurseGlowMixin} 画）。 */
    public static void applyCurse(ServerPlayer source, ServerPlayer target, int ticks) {
        CURSE.put(target.getUUID(), ticks);
        setMovePenalty(target, true);
        broadcastCurse(target, new ViletaCursePayload(target.getUUID(), ticks, ViletaCursePayload.SYNC,
                DESIGNATIONS.getOrDefault(target.getUUID(), 0)));
        if (source != null) {
            // 维蕾塔本人施加时也提示一下（自己的那份状态同样进 HUD）
            source.displayClientMessage(Component.translatable("message.mozzarella.vileta.curse_on",
                    target.getDisplayName()), true);
        }
        AURA.computeIfAbsent(target.getUUID(), k -> new HashMap<>());
    }

    /** 解除厄运缭绕；{@code endEffects} 为真时结算"物品 +20 秒冷却、金币 −50"。 */
    public static void clearCurse(ServerPlayer target, boolean endEffects) {
        if (CURSE.remove(target.getUUID()) == null) {
            return;
        }
        AURA.remove(target.getUUID());
        setMovePenalty(target, false);
        target.setGlowingTag(false);
        broadcastCurse(target, new ViletaCursePayload(target.getUUID(), 0, ViletaCursePayload.CLEAR,
                DESIGNATIONS.getOrDefault(target.getUUID(), 0)));
        if (!endEffects) {
            return;
        }
        for (int i = 0; i < target.getInventory().getContainerSize(); i++) {
            ItemStack stack = target.getInventory().getItem(i);
            if (!stack.isEmpty()) {
                target.getCooldowns().addCooldown(stack.getItem(), END_ITEM_COOLDOWN_TICKS());
            }
        }
        Coins.deductUpTo(target, END_COIN_PENALTY());
        target.displayClientMessage(Component.translatable("message.mozzarella.vileta.curse_end"), true);
    }

    public static boolean isCursed(Player p) {
        return p != null && CURSE.containsKey(p.getUUID());
    }

    private static void setMovePenalty(ServerPlayer p, boolean on) {
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        if (on) {
            if (speed.getModifier(MOOD_MODIFIER_ID) == null) {
                speed.addTransientModifier(new AttributeModifier(MOOD_MODIFIER_ID,
                        CURSE_MOVE_SPEED_PENALTY(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        } else {
            speed.removeModifier(MOOD_MODIFIER_ID);
        }
    }

    private static void broadcastCurse(ServerPlayer source, ViletaCursePayload payload) {
        MinecraftServer server = source.getServer();
        if (server == null) {
            return;
        }
        for (ServerPlayer viewer : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(viewer, payload);
        }
    }

    // ==================== 【沉沦迷魇】 ====================

    /** 主动技能：花 300 金币，透视 5 秒半径 5 格内具备杀人能力的玩家。 */
    public static boolean useSkill(Player player) {
        if (!(player instanceof ServerPlayer p) || !ViletaRole.isVileta(p)
                || !GameUtils.isPlayerAliveAndSurvival(p)) {
            return false;
        }
        var shop = SREPlayerShopComponent.KEY.get(p);
        if (shop == null || shop.balance < SKILL_COST()) {
            p.displayClientMessage(Component.translatable("message.mozzarella.vileta.no_coin"), true);
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(p.level());
        List<Integer> ids = new ArrayList<>();
        for (ServerPlayer other : p.serverLevel().players()) {
            if (other == p || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            double distance = other.position().distanceTo(p.position());
            if (distance > XRAY_RADIUS()) {
                continue;
            }
            SRERole otherRole = game == null ? null : game.getRole(other);
            if (otherRole != null && otherRole.canUseKiller()) {
                ids.add(other.getId());
            }
        }
        shop.addToBalance(-SKILL_COST());
        int[] arr = new int[ids.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = ids.get(i);
        }
        ServerPlayNetworking.send(p, new ViletaXrayPayload(arr, XRAY_TICKS()));
        p.displayClientMessage(Component.translatable("message.mozzarella.vileta.drown", arr.length), true);
        return true;
    }

    // ==================== 【靡咒失地】 + 光环 + 掉枪锁 ====================

    private static void tick(MinecraftServer server) {
        ServerLevel level = server.overworld();
        long now = level.getGameTime();

        // 1) 厄运倒计时 + 光环雷劈
        for (UUID id : new ArrayList<>(CURSE.keySet())) {
            ServerPlayer cursed = server.getPlayerList().getPlayer(id);
            if (cursed == null) {
                CURSE.remove(id);
                AURA.remove(id);
                continue;
            }
            int left = CURSE.getOrDefault(id, 0) - 1;
            if (left <= 0) {
                clearCurse(cursed, true);
                continue;
            }
            CURSE.put(id, left);
            tickAura(cursed, now);
        }

        // 2) 【靡咒失地】：半径 10 格内至少 4 名玩家时自动结算（冷却 60 秒）
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!ViletaRole.isVileta(p) || !GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            if (FIELD_READY.getOrDefault(p.getUUID(), 0L) > now) {
                continue;
            }
            tickCurseField(p, now);
        }

        // 3) 发光到期（雷劈的 5 秒发光）
        tickGlowOff(server, now);

        // 4) 【迷魇缚茧】：凶手的小脑掉枪在锁定期内不可拾取
        //    口径：原版 pickupDelay 每 tick 自减、到点自动恢复 ⇒ 只要在锁定期内持续把它压住，
        //    60 秒一到就自动能捡（不需要自己写计时器、也不需要 playerTouch mixin）。
        if (!GUN_LOCK_UNTIL.isEmpty()) {
            for (UUID id : new ArrayList<>(GUN_LOCK_UNTIL.keySet())) {
                ServerPlayer killer = server.getPlayerList().getPlayer(id);
                if (killer == null || GUN_LOCK_UNTIL.getOrDefault(id, 0L) <= now) {
                    GUN_LOCK_UNTIL.remove(id);
                    continue;
                }
                AABB box = killer.getBoundingBox().inflate(6.0);
                for (ItemEntity item : killer.serverLevel().getEntitiesOfClass(ItemEntity.class, box)) {
                    // 小脑那一下掉出来的是**普通左轮**（无任何标记，见 GameMode#killPlayer 的掉落循环），
                    // 所以按"是不是枪"判，而不是只看坏枪（坏枪反而只是其中一种可能）。
                    if (item.getItem().is(io.wifi.starrailexpress.index.tag.TMMItemTags.GUNS)) {
                        // 1.21 的方法名是 setPickUpDelay（大写 U）；直接把"还剩多久"整段压上去，
                        // 这样即使这把枪下一刻滚出扫描范围，锁也照样有效，到点由原版自动恢复。
                        int remain = (int) Math.max(1, GUN_LOCK_UNTIL.getOrDefault(id, now) - now);
                        item.setPickUpDelay(remain);
                    }
                }
            }
        }
    }

    /** 光环：其余玩家在受厄运者半径 5 格内持续 3 秒 ⇒ 雷劈（纯视觉）+ 发光 5 秒。 */
    private static void tickAura(ServerPlayer cursed, long now) {
        Map<UUID, Integer> dwell = AURA.computeIfAbsent(cursed.getUUID(), k -> new HashMap<>());
        for (ServerPlayer other : cursed.serverLevel().players()) {
            if (other == cursed || !GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (other.position().distanceTo(cursed.position()) > CURSE_RADIUS()) {
                dwell.remove(other.getUUID());
                continue;
            }
            int ticks = dwell.merge(other.getUUID(), 1, Integer::sum);
            if (ticks < AURA_TRIGGER_TICKS()) {
                continue;
            }
            dwell.put(other.getUUID(), 0);
            strike(other);
        }
    }

    /** 纯视觉雷劈（用户已定不造成伤害）+ 发光 5 秒。 */
    private static void strike(ServerPlayer victim) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(victim.serverLevel());
        if (bolt != null) {
            bolt.moveTo(victim.position());
            bolt.setVisualOnly(true);
            victim.serverLevel().addFreshEntity(bolt);
        }
        victim.setGlowingTag(true);
        victim.serverLevel().playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.6f, 1.4f);
        victim.displayClientMessage(Component.translatable("message.mozzarella.vileta.struck"), true);
        // 发光 5 秒后关掉（用物品冷却之外的单次调度：直接借 ServerTick 的倒计时表）
        GLOW_OFF.put(victim.getUUID(), victim.level().getGameTime() + GLOW_TICKS());
    }

    /** 发光到期表（避免为一次发光引入调度器）。 */
    private static final Map<UUID, Long> GLOW_OFF = new HashMap<>();

    private static void tickGlowOff(MinecraftServer server, long now) {
        if (GLOW_OFF.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(GLOW_OFF.keySet())) {
            if (GLOW_OFF.getOrDefault(id, 0L) > now) {
                continue;
            }
            GLOW_OFF.remove(id);
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && !CURSE.containsKey(id)) {
                p.setGlowingTag(false);
            }
        }
    }

    /** 【靡咒失地】：范围内的玩家理智 −25%（按上限）、金币 −25；维蕾塔 +50 金币。 */
    private static void tickCurseField(ServerPlayer vileta, long now) {
        List<ServerPlayer> inRange = new ArrayList<>();
        for (ServerPlayer other : vileta.serverLevel().players()) {
            if (!GameUtils.isPlayerAliveAndSurvival(other)) {
                continue;
            }
            if (other == vileta && !FIELD_INCLUDES_SELF()) {
                continue;
            }
            if (other.position().distanceTo(vileta.position()) <= FIELD_RADIUS()) {
                inRange.add(other);
            }
        }
        if (inRange.size() < FIELD_MIN_PLAYERS()) {
            return;
        }
        FIELD_READY.put(vileta.getUUID(), now + FIELD_COOLDOWN_TICKS());
        for (ServerPlayer victim : inRange) {
            if (victim == vileta) {
                continue;
            }
            // 理智 = 宿主的 mood（0.0~1.0，满值 1f），"上限的 25%" 就是 addMood(-0.25f)。
            // 用 addMood 而不是 setMood(getMood()-x)：getMood() 对假心情 / 未开局 / 满理智锁定
            // 恒返回 1，拿它当基数会算出假差值（我们的 FakeFoodItem 与海清创伤都踩过这条）。
            var mood = io.wifi.starrailexpress.cca.SREPlayerMoodComponent.KEY.get(victim);
            if (mood != null) {
                mood.addMood(-FIELD_MOOD_LOSS());
            }
            Coins.deductUpTo(victim, FIELD_COIN_LOSS());
            victim.displayClientMessage(Component.translatable("message.mozzarella.vileta.field"), true);
        }
        SREPlayerShopComponent.KEY.get(vileta).addToBalance(FIELD_COIN_GAIN());
    }

    // ==================== 【迷魇缚茧】 ====================

    private static void onDeathWithKiller(Player victim, Player killer, ResourceLocation reason) {
        if (!(victim instanceof ServerPlayer dead) || !ViletaRole.isVileta(dead)) {
            return;
        }
        MinecraftServer server = dead.getServer();
        if (server == null) {
            return;
        }
        clearCurse(dead, false); // 死了不再挂着自己的厄运

        if (!(killer instanceof ServerPlayer murderer)) {
            playTrapSound(server, dead);
            return;
        }
        if (CURSE.containsKey(murderer.getUUID())) {
            // 凶手已处于厄运缭绕：解除、不结算、不播全场音效
            clearCurse(murderer, false);
            return;
        }
        playTrapSound(server, dead);
        applyCurse(dead, murderer, KILLER_CURSE_TICKS());
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(dead.level());
        if (game != null && game.isInnocent(murderer)) {
            // 好人凶手：小脑惩罚掉出来的左轮 60 秒内不可拾取（tick 里逐帧压 pickupDelay）
            GUN_LOCK_UNTIL.put(murderer.getUUID(),
                    dead.level().getGameTime() + GUN_LOCK_TICKS() + 20);
        }
    }

    /** 向所有玩家播放陷阱触发音效（宿主绊线触发用的就是这一声）。 */
    private static void playTrapSound(MinecraftServer server, ServerPlayer at) {
        var holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.TRIPWIRE_CLICK_ON);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                    holder, SoundSource.PLAYERS, at.getX(), at.getY(), at.getZ(), 1.0f, 0.8f,
                    p.getRandom().nextLong()));
        }
    }

    /** 调试/文档用：当前受厄运的玩家列表。 */
    public static Set<UUID> cursedPlayers() {
        return CURSE.keySet();
    }
}
