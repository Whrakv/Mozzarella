package com.mozzarella.role.rien;

import java.util.*;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.RienGrenadeEntity;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.CooldownQueryDuck;
import com.mozzarella.network.RienStatePayload;
import com.mozzarella.network.RienVisualPayload;
import com.mozzarella.network.RienSlashPayload;
import com.mozzarella.role.RienRole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.cca.*;
import io.wifi.starrailexpress.game.GameConstants;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.content.item.api.SREItemProperties;
import io.wifi.starrailexpress.util.TrueFalseResult;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.content.effects.StatusAilmentHandler;
import org.agmas.noellesroles.utils.RoleUtils;
import org.joml.Vector3f;

/** Server-authoritative directives and one transaction per attack (including multi-tick attacks). */
public final class RienLogic {
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("mozzarella", path); }
    public static final ResourceLocation TARGET_SKILL = id("rien_target"), WEAPON_SKILL = id("rien_weapon");
    public static final ResourceLocation SPOON_DEATH = id("rien_spoon");
    public static final SoundEvent WINDUP = SoundEvent.createVariableRangeEvent(id("rien_windup"));
    public static final SoundEvent CHARGE_LOOP = SoundEvent.createVariableRangeEvent(id("rien_charge_loop"));
    public static final SoundEvent SLASH = SoundEvent.createVariableRangeEvent(id("rien_slash"));
    public static final SoundEvent SAIKAI = SoundEvent.createVariableRangeEvent(id("rien_saikai"));
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Client-only mirrors; separate from STATES for integrated servers. */
    public static final Map<UUID, Integer> CLIENT_KARMA = new HashMap<>();
    public static final Map<UUID, Long> CLIENT_FURIOSO_UNTIL = new HashMap<>();
    private static final DeferredAttackContext<AttackBatch> RESOLVING = new DeferredAttackContext<>();
    private RienLogic() {}

    public static final class State {
        public UUID target;
        /** 上一条指令的目标——【重抽·目标】"优先指定与上次不同的目标"用得到（同类于武器的 last/repeat）。 */
        public UUID lastTarget;
        public int weapon = RienRules.KNIFE, karma, completed, repeat, last = -1;
        public long cooldownEnd, furiosoEnd, revision, nextAttack;
        public boolean unlocked, unmasked, initialized, wasFurioso, refreshAfterAttack;
        public AttackBatch attack;
        public boolean locked() { return karma >= 20; }
    }
    public static final class AttackBatch {
        public final UUID owner, target;
        public final int weapon, orderWeapon;
        public final State state;
        public final long started;
        public final Set<UUID> attempted = new HashSet<>(), killed = new HashSet<>();
        public int addedKarma, extraCoins, dashTicks;
        public Vec3 direction, dashStart, dashEnd;
        public final List<Vec3> scytheContacts = new ArrayList<>(2);
        public boolean finished;
        private AttackBatch(ServerPlayer p, State s, int weapon) {
            owner = p.getUUID(); target = s.target; this.weapon = weapon; orderWeapon = s.weapon;
            state = s; started = p.level().getGameTime();
        }
    }
    public static int karma(Player p) {
        if (p == null || !RienRole.isRien(p)) return 0;
        return p.level().isClientSide ? CLIENT_KARMA.getOrDefault(p.getUUID(), 0)
                : Optional.ofNullable(STATES.get(p.getUUID())).map(s -> s.karma).orElse(0);
    }
    public static int scytheChargeTicks() {
        return Math.clamp(MozzarellaConfig.get().rienScytheChargeSeconds, 1, 30) * 20;
    }
    public static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), key -> new State()); }
    public static boolean hasPendingAttack(Player p) {
        State s = STATES.get(p.getUUID());
        return s != null && s.attack != null;
    }
    private static boolean furioso(Player p, State s) { return s.furiosoEnd > p.level().getGameTime(); }
    public static boolean inFurioso(Player p) {
        if (p == null || !RienRole.isRien(p)) return false;
        if (p.level().isClientSide)
            return CLIENT_FURIOSO_UNTIL.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime();
        State s = STATES.get(p.getUUID());
        return s != null && furioso(p, s);
    }
    public static boolean suppressesWeaponCooldown(Player p, Item item) {
        if (!inFurioso(p)) return false;
        if (item instanceof RienWeaponItem) return true;
        for (int form = RienRules.KNIFE; form <= RienRules.GRENADE; form++)
            if (item == RienWeaponItem.nativeItem(form)) return true;
        return item == TMMItems.STICKY_GRENADE || item == TMMItems.TIMED_GRENADE;
    }
    public static boolean isAttackItem(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof SREItemProperties.TrainWeapon || item instanceof SwordItem
                || item instanceof AxeItem || item instanceof BowItem || item instanceof CrossbowItem
                || item instanceof TridentItem;
    }
    public static boolean blocksKill(Player killer, Player victim, ResourceLocation reason) {
        // A kill batch is settled against its launch-time order; threshold effects are applied afterwards.
        return killer != null && karma(killer) >= 20
                && !(killer == victim && SPOON_DEATH.equals(reason));
    }
    public static void register() {
        RienWeaponItem.register();
        Registry.register(BuiltInRegistries.ITEM, id("rien_furioso"), com.mozzarella.item.RienFuriosoItem.INSTANCE);
        RienScythePreview.register();
        RienGrenadeEntity.register();
        for (SoundEvent sound : List.of(WINDUP, CHARGE_LOOP, SLASH, SAIKAI))
            Registry.register(BuiltInRegistries.SOUND_EVENT, sound.getLocation(), sound);
        PayloadTypeRegistry.playS2C().register(RienStatePayload.TYPE, RienStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RienVisualPayload.TYPE, RienVisualPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RienSlashPayload.TYPE, RienSlashPayload.CODEC);
        RienRole role = new RienRole();
        TMMRoles.registerRole(role);
        RoleSkill.register(role,
                RoleSkill.skill(TARGET_SKILL, "skill.mozzarella.rien.target", ctx -> useSkill(ctx.player(), false))
                        .cooldownSeconds(0).toggleable(true).showOnHud(true).customAnnounce(ctx -> { refreshCooldown(ctx.player()); }).build(),
                RoleSkill.skill(WEAPON_SKILL, "skill.mozzarella.rien.weapon", ctx -> useSkill(ctx.player(), true))
                        .cooldownSeconds(0).toggleable(true).showOnHud(true).customAnnounce(ctx -> { refreshCooldown(ctx.player()); }).build());
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> clear(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> clear(level.getServer()));
        io.wifi.starrailexpress.event.OnPlayerDeathWithKiller.FINAL_EVENT.register(RienLogic::onKill);
        io.wifi.starrailexpress.event.OnKillPlayerTriggered.EVENT.register((victim, body, killer, reason, force) ->
                blocksKill(killer, victim, reason) ? TrueFalseResult.FALSE : TrueFalseResult.PASS);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            for (var e : STATES.entrySet())
                ServerPlayNetworking.send(handler.player, new RienVisualPayload(e.getKey(), skin(e.getValue()), RienVisualPayload.STATE));
            if (RienRole.isRien(handler.player)) sync(handler.player);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            State s = STATES.get(handler.player.getUUID());
            if (s != null && s.attack != null) finish(handler.player, s.attack);
            RienScythePreview.stop(handler.player);
        });
        // Use the host's nonlethal punching gate, not LeftClickHurtable (which also kills puppet bodies).
        io.wifi.starrailexpress.event.AllowPlayerPunching.EVENT.register(p ->
                p.getMainHandItem().getItem() instanceof RienWeaponItem weapon
                        && weapon.form == RienRules.KNIFE && RienRole.isRien(p) && karma(p) < 20);
        AttackEntityCallback.EVENT.register((p, level, hand, entity, hit) -> {
            if (karma(p) >= 20) return InteractionResult.FAIL;
            if (!(p.getItemInHand(hand).getItem() instanceof RienWeaponItem weapon)) return InteractionResult.PASS;
            // Knife left click is the host's ordinary nonlethal attack (sound + knockback).
            // Only its native right-click release sends KnifeStabPayload.
            if (weapon.form == RienRules.KNIFE && RienRole.isRien(p)
                    && GameUtils.isPlayerAliveAndSurvival(p) && !p.hasEffect(ModEffects.USED_BANED)
                    && !StatusAilmentHandler.isIntellectLocked(p)) return InteractionResult.PASS;
            return InteractionResult.FAIL;
        });
        UseItemCallback.EVENT.register((p, level, hand) -> {
            ItemStack held = p.getItemInHand(hand);
            if (karma(p) >= 20 && isAttackItem(held) && !(held.getItem() instanceof RienWeaponItem))
                return InteractionResultHolder.fail(held);
            return InteractionResultHolder.pass(held);
        });
        ServerTickEvents.END_SERVER_TICK.register(RienLogic::tick);
    }
    public static void initialize(ServerPlayer p) { STATES.put(p.getUUID(), new State()); }
    public static void remove(ServerPlayer p) {
        RienScythePreview.stop(p);
        STATES.remove(p.getUUID());
        broadcast(p, 0, RienVisualPayload.STATE);
    }
    private static void clear(MinecraftServer server) {
        RienScythePreview.clear(server);
        STATES.clear();
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            ServerPlayNetworking.send(p, new RienVisualPayload(RienStatePayload.NONE, 0, RienVisualPayload.CLEAR));
    }
    private static int skin(State s) { return s.unmasked ? 2 : s.unlocked ? 1 : 0; }
    private static void broadcast(ServerPlayer p, int skin, int action) {
        for (ServerPlayer viewer : p.getServer().getPlayerList().getPlayers())
            ServerPlayNetworking.send(viewer, new RienVisualPayload(p.getUUID(), skin, action));
    }
    private static void tick(MinecraftServer server) {
        RienScythePreview.tick(server);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (RienScythePreview.enabled(p)) {
                State preview = state(p);
                if (preview.attack != null && preview.attack.direction != null) tickDash(p, preview.attack);
                continue;
            }
            if (!RienRole.isRien(p) || !SREGameWorldComponent.KEY.get(p.level()).isRunning()) continue;
            State s = state(p);
            if (s.wasFurioso && !furioso(p, s)) {
                s.wasFurioso = false; s.unmasked = true;
                broadcast(p, 2, RienVisualPayload.STATE);
                if (GameUtils.isPlayerAliveAndSurvival(p)) {
                    if (s.attack == null && !s.locked()) { chooseTarget(p, false); draw(p); changed(p); }
                    else s.refreshAfterAttack = true;
                }
            }
            if (!GameUtils.isPlayerAliveAndSurvival(p)) continue;
            if (!s.initialized) {
                s.initialized = true; chooseTarget(p, false); draw(p); changed(p);
            }
            if (s.attack != null && s.attack.direction != null) tickDash(p, s.attack);
            if (s.attack != null && p.level().getGameTime() - s.attack.started > 100) finish(p, s.attack);
            if (!s.locked() && s.attack == null && !validTarget(p, s.target)) {
                UUID old = s.target;
                chooseTarget(p, false);
                if (!Objects.equals(old, s.target)) { draw(p); changed(p); }
            }
            if (s.karma >= 5 && p.tickCount % 20 == 0)
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0, true, false, true));
            normalizeStaff(p, s);
            if (p.tickCount % 20 == 0) { sync(p); refreshCooldown(p); }
        }
    }
    private static List<ServerPlayer> candidates(ServerPlayer p) {
        var game = SREGameWorldComponent.KEY.get(p.level());
        return p.serverLevel().players().stream().filter(other -> other != p
                && GameUtils.isPlayerAliveAndSurvival(other) && game.getRole(other) != null
                && !game.isKillerTeam(other)).toList();
    }
    private static boolean validTarget(ServerPlayer p, UUID target) {
        return target != null && candidates(p).stream().anyMatch(other -> other.getUUID().equals(target));
    }
    /**
     * 抽一条指令目标。
     *
     * <p>{@code different = true}（=【重抽·目标】）时的口径是"<b>优先指定与上次不同的目标</b>"：
     * 先无条件排除<b>当前</b>目标，若排除后仍有<b>两个以上</b>人选，再把<b>上一次</b>那条指令的目标也排除，
     * 于是三个及以上目标时不会在两个熟人之间来回弹；人数不足时自动退化成"只要不是当前目标"
     * （只剩一个可选目标时保持原样，绝不把目标抽成空）。</p>
     *
     * <p>Bug 修复 33（用户 2026/10/3）：原来只有"排除当前目标"这一步，
     * 与武器那侧 {@link RienRules#weights} 的 last/repeat 不是一个口径，
     * 玩家实测"重抽·目标"经常抽回刚抽走的那位，看起来像没生效。</p>
     */
    private static boolean chooseTarget(ServerPlayer p, boolean different) {
        State s = state(p);
        var choices = new ArrayList<>(candidates(p));
        UUID previous = s.target;
        if (different) {
            choices.removeIf(other -> other.getUUID().equals(s.target));
            if (choices.size() > 1 && s.lastTarget != null)
                choices.removeIf(other -> other.getUUID().equals(s.lastTarget));
        }
        s.target = choices.isEmpty() ? null : choices.get(p.getRandom().nextInt(choices.size())).getUUID();
        if (different && s.target != null && !s.target.equals(previous)) s.lastTarget = previous;
        return s.target != null;
    }
    private static void draw(ServerPlayer p) {
        State s = state(p);
        if (s.locked()) return;
        var c = MozzarellaConfig.get();
        int[] base = {c.rienBaseKnife, c.rienBaseRevolver, c.rienLiberatedKnife, c.rienLiberatedRevolver,
                c.rienLiberatedShotgun, c.rienLiberatedGrenade, c.rienScythe};
        int[] slope = {c.rienBaseKnifeKarma, c.rienBaseRevolverKarma, c.rienLiberatedKnifeKarma,
                c.rienLiberatedRevolverKarma, c.rienLiberatedShotgunKarma, c.rienLiberatedGrenadeKarma, c.rienScytheKarma};
        s.weapon = RienRules.draw(RienRules.weights(s.karma, s.completed >= 2, s.unlocked, base, slope, s.last, s.repeat),
                p.getRandom().nextDouble());
        s.repeat = s.last == s.weapon ? s.repeat + 1 : 1;
        s.last = s.weapon;
        if (furioso(p, s)) resetWeaponCooldowns(p);
    }
    private static void resetWeaponCooldowns(ServerPlayer p) {
        state(p).nextAttack = 0;
        for (RienWeaponItem form : RienWeaponItem.FORMS) {
            p.getCooldowns().removeCooldown(form);
            Item nativeItem = RienWeaponItem.nativeItem(form.form);
            if (nativeItem != null) p.getCooldowns().removeCooldown(nativeItem);
        }
        // Native grenades share these three cooldown keys.
        p.getCooldowns().removeCooldown(TMMItems.STICKY_GRENADE);
        p.getCooldowns().removeCooldown(TMMItems.TIMED_GRENADE);
    }
    private static void changed(ServerPlayer p) {
        State s = state(p); s.revision++;
        normalizeStaff(p, s);
        sync(p);
    }
    public static void sync(ServerPlayer p) {
        State s = state(p);
        ServerPlayer target = s.target == null ? null : p.getServer().getPlayerList().getPlayer(s.target);
        ServerPlayNetworking.send(p, new RienStatePayload(s.target == null ? RienStatePayload.NONE : s.target,
                target == null ? "" : target.getGameProfile().getName(), s.weapon, s.karma, s.completed,
                (int) Math.max(0, s.furiosoEnd - p.level().getGameTime()), s.unlocked, s.revision));
    }
    private static int findStaff(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).getItem() instanceof RienWeaponItem) return i;
        return -1;
    }
    private static void normalizeStaff(ServerPlayer p, State s) {
        boolean found = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!(stack.getItem() instanceof RienWeaponItem weapon)) continue;
            if (found) { p.getInventory().setItem(i, ItemStack.EMPTY); continue; }
            found = true;
            if (weapon.form != s.weapon || stack.getCount() != 1)
                p.getInventory().setItem(i, new ItemStack(RienWeaponItem.FORMS[s.weapon]));
        }
        if (!found && s.locked() && !giveStaff(p)) {
            int slot = p.getInventory().selected;
            ItemStack displaced = p.getInventory().getItem(slot);
            p.getInventory().setItem(slot, new ItemStack(RienWeaponItem.FORMS[RienRules.SPOON]));
            if (!displaced.isEmpty()) p.drop(displaced, false);
        }
    }
    private static boolean giveStaff(ServerPlayer p) {
        if (findStaff(p) >= 0) return false;
        return RoleUtils.insertStackInFreeSlot(p, new ItemStack(RienWeaponItem.FORMS[state(p).weapon]));
    }
    public static boolean buyStaff(Player player) {
        if (!(player instanceof ServerPlayer p) || !RienRole.isRien(p)) return false;
        State s = state(p);
        if (s.locked() || s.attack != null || findStaff(p) >= 0) return false;
        return giveStaff(p);
    }
    public static boolean startFurioso(Player player) {
        if (!(player instanceof ServerPlayer p) || !RienRole.isRien(p) || !GameUtils.isPlayerAliveAndSurvival(p)) return false;
        State s = state(p);
        if (s.locked() || furioso(p, s) || p.getCooldowns().isOnCooldown(TMMItems.PSYCHO_MODE)) return false;
        s.unlocked = true; s.wasFurioso = true; s.furiosoEnd = p.level().getGameTime() + 800;
        resetWeaponCooldowns(p);
        SREArmorPlayerComponent.KEY.get(p).addTimedArmor(1, 800);
        // Exact host purchase cooldown path, including other living killers' global cooldown.
        p.getCooldowns().addCooldown(TMMItems.PSYCHO_MODE, GameConstants.ITEM_COOLDOWNS.getOrDefault(TMMItems.PSYCHO_MODE, 0));
        SREPlayerShopComponent.addGlobalPsychoCooldown(p);
        broadcast(p, skin(s), RienVisualPayload.MUSIC);
        changed(p);
        return true;
    }
    /**
     * 技能的发动手感（用户 2026/10/3："里恩切换目标……没生效"）：<b>任何一次"按了没反应"都要说出来</b>。
     *
     * <p>宿主的 {@code RoleSkill#useUnified} 只在 handler 返回 true 之后才播报（{@code announceInfo}），
     * 而我们的 handler 在冷却中／攻击未结算／目标池为空时返回 false —— 那是一条<b>完全静默</b>的失败，
     * 玩家看到的只是"技能坏了"。这里补一条红色快捷栏提示，复用纵火犯那一支同款的宿主键。</p>
     */
    private static void notUsable(ServerPlayer p) {
        p.displayClientMessage(Component.translatable(
                "message.stupid_express.generic.skill_not_available").withStyle(ChatFormatting.RED), true);
    }
    private static boolean useSkill(ServerPlayer p, boolean weapon) {
        if (!RienRole.isRien(p) || !GameUtils.isPlayerAliveAndSurvival(p)) return false;
        State s = state(p); var c = MozzarellaConfig.get();
        if (s.locked() || s.attack != null || s.cooldownEnd > p.level().getGameTime()) {
            notUsable(p);
            return false;
        }
        boolean missing = findStaff(p) < 0;
        if (weapon && missing && !hasFreeSlot(p)) { notUsable(p); return false; }
        if (!weapon && candidates(p).isEmpty()) { notUsable(p); return false; }
        if (weapon) {
            int previousWeapon = s.weapon, previousLast = s.last, previousRepeat = s.repeat;
            draw(p);
            if (missing && !giveStaff(p)) {
                s.weapon = previousWeapon; s.last = previousLast; s.repeat = previousRepeat;
                notUsable(p);
                return false;
            }
        }
        else chooseTarget(p, true);
        addKarma(p, weapon ? Math.max(0, c.rienWeaponKarma) + (missing ? Math.max(0, c.rienMissingStaffKarma) : 0)
                : Math.max(0, c.rienTargetKarma));
        s.cooldownEnd = p.level().getGameTime() + 20L * Math.max(0, c.rienSkillCooldownSeconds);
        changed(p);
        return true;
    }
    private static boolean hasFreeSlot(Player p) {
        // Host inventory insertion accepts the inventory's available normal slots.
        return p.getInventory().getFreeSlot() >= 0;
    }
    private static void refreshCooldown(ServerPlayer p) {
        State s = state(p);
        int ticks = (int) Math.max(0, s.cooldownEnd - p.level().getGameTime());
        var ability = SREAbilityPlayerComponent.KEY.get(p);
        ability.setSkillCooldown(TARGET_SKILL, ticks);
        ability.setSkillCooldown(WEAPON_SKILL, ticks);
    }
    private static void addKarma(ServerPlayer p, int amount) {
        State s = state(p);
        if (furioso(p, s) || amount <= 0) return;
        applyKarma(p, amount);
    }
    private static void applyKarma(ServerPlayer p, int amount) {
        if (amount <= 0) return;
        State s = state(p);
        int old = s.karma;
        s.karma = Math.min(20, s.karma + amount);
        if (old < 15 && s.karma >= 15) SREPlayerMoodComponent.KEY.get(p).setMood(0);
        if (s.locked()) {
            s.weapon = RienRules.SPOON; s.target = p.getUUID();
            p.stopUsingItem();
            normalizeStaff(p, s);
        }
    }
    public static boolean canUse(Player p, RienWeaponItem item) {
        // A self-use spoon is independent of role directives, combat cooldowns and safe time.
        if (item.form == RienRules.SPOON)
            return GameUtils.isPlayerAliveAndSurvival(p) && SREGameWorldComponent.KEY.get(p.level()).isRunning()
                    && !p.hasEffect(ModEffects.USED_BANED) && !StatusAilmentHandler.isIntellectLocked(p);
        if (RienScythePreview.enabled(p)) {
            if (item.form != RienRules.SCYTHE) return false;
            if (p.level().isClientSide) return true;
            State s = state((ServerPlayer) p);
            return s.attack == null && s.nextAttack <= p.level().getGameTime();
        }
        Item nativeItem = RienWeaponItem.nativeItem(item.form);
        boolean free = inFurioso(p);
        if (!free && (p.getCooldowns().isOnCooldown(item) || (nativeItem != null && p.getCooldowns().isOnCooldown(nativeItem)))) return false;
        if (!free && item.form == RienRules.GRENADE && io.wifi.starrailexpress.content.item.GrenadeItem.isAnyGrenadeOnCooldown(p)) return false;
        if (!GameUtils.isPlayerAliveAndSurvival(p) || !SREGameWorldComponent.KEY.get(p.level()).isRunning()
                || p.hasEffect(ModEffects.SAFE_TIME) || p.hasEffect(ModEffects.USED_BANED)
                || StatusAilmentHandler.isIntellectLocked(p)) return false;
        if (!RienRole.isRien(p)) return item.form == RienRules.SPOON || !p.level().isClientSide;
        if (p.level().isClientSide) return karma(p) < 20 || item.form == RienRules.SPOON;
        State s = state((ServerPlayer) p);
        return s.attack == null
                && item.form == s.weapon && (!s.locked() || item.form == RienRules.SPOON);
    }
    public static void release(ServerPlayer p, ItemStack stack, int charged) {
        if (!(stack.getItem() instanceof RienWeaponItem item) || !canUse(p, item)) return;
        if (!RienRole.isRien(p) && item.form != RienRules.SPOON) return;
        int form = item.form;
        if (form == RienRules.SPOON) {
            if (charged >= 40) GameUtils.forceKillPlayer(p, true, p, SPOON_DEATH);
            return;
        }
        if (form < 0 || form == RienRules.KNIFE || form == RienRules.REVOLVER
                || charged < (form == RienRules.SCYTHE ? scytheChargeTicks() : form == RienRules.SHOTGUN ? 4 : 0)) return;
        AttackBatch batch = begin(p, form);
        if (batch == null) return;
        if (form == RienRules.SCYTHE) {
            Vec3 look = p.getLookAngle();
            batch.direction = new Vec3(look.x, 0, look.z).normalize();
            if (batch.direction.lengthSqr() < .5) batch.direction = Vec3.directionFromRotation(0, p.getYRot());
            batch.dashStart = p.position();
            batch.dashEnd = batch.dashStart;
            broadcast(p, skin(state(p)), RienVisualPayload.SLASH);
            p.serverLevel().playSound(null, p.blockPosition(), SLASH, SoundSource.PLAYERS, 1.0f, 1.0f);
            return;
        }
        if (form == RienRules.GRENADE) {
            // Native throw sound, charge-dependent velocity and shared grenade cooldown.
            Item nativeGrenade = TMMItems.GRENADE;
            resolveNative(p, batch, () -> nativeGrenade.releaseUsing(stack, p.level(), p,
                    nativeGrenade.getUseDuration(stack, p) - charged));
            return;
        }
        if (form == RienRules.SHOTGUN) {
            // Preserve the host's charged 2–4 block fan, outer knockback and weapon sound.
            var nativeShotgun = org.agmas.noellesroles.init.ModItems.SHORT_SHOTGUN;
            resolveNative(p, batch, () -> nativeShotgun.releaseUsing(stack, p.level(), p,
                    nativeShotgun.getUseDuration(stack, p) - charged));
            finish(p, batch);
            return;
        }
        finish(p, batch);
    }
    private static AttackBatch begin(ServerPlayer p, int form) {
        State s = state(p);
        if (s.attack != null || s.locked()) return null;
        AttackBatch batch = new AttackBatch(p, s, form);
        s.attack = batch;
        // Each form owns its cooldown. A scythe interval must never block a newly drawn gun/knife.
        if (form == RienRules.SCYTHE) {
            if (RienScythePreview.enabled(p)) s.nextAttack = p.level().getGameTime() + 10;
            else p.getCooldowns().addCooldown(RienWeaponItem.FORMS[RienRules.SCYTHE], 10);
        }
        return batch;
    }
    public static AttackBatch resolvingAttack() { return RESOLVING.get(); }

    /** Keep the exact attack alive until the host executes this specific death request. */
    public static Runnable bindKillRequest(Player victim, Player killer, Runnable task) {
        AttackBatch batch = RESOLVING.get();
        if (batch == null) return RESOLVING.capture(task);
        if (killer != null && victim != killer && batch.owner.equals(killer.getUUID())) {
            return RESOLVING.capture(task);
        }
        // A reflected/foreign kill scheduled during an attack must not borrow its weapon.
        RESOLVING.remove();
        try { return RESOLVING.capture(task); }
        finally { RESOLVING.set(batch); }
    }
    public static void nativeCooldown(ItemCooldowns cooldowns, Item item, int ticks) {
        cooldowns.addCooldown(item, ticks);
        AttackBatch batch = RESOLVING.get();
        if (batch == null) return;
        Item nativeItem = RienWeaponItem.nativeItem(batch.weapon);
        if (item == nativeItem) cooldowns.addCooldown(RienWeaponItem.FORMS[batch.weapon], ticks);
        else if (item == RienWeaponItem.FORMS[batch.weapon] && nativeItem != null) cooldowns.addCooldown(nativeItem, ticks);
    }
    /** 一个形态在宿主那边共用的全部冷却键（手榴弹是三件共用，与 {@link #resetWeaponCooldowns} 同一口径）。 */
    private static List<Item> pairedCooldownItems(int form) {
        Item nativeItem = RienWeaponItem.nativeItem(form);
        if (nativeItem == null) return List.of();
        if (form == RienRules.GRENADE)
            return List.of(nativeItem, TMMItems.STICKY_GRENADE, TMMItems.TIMED_GRENADE);
        return List.of(nativeItem);
    }
    /**
     * 把"返还武器冷却"同步到双蛇杖的<b>配对物品</b>上（Bug 修复 33，用户 2026/10/3）。
     *
     * <p>"食指用枪打小骑士三四后，枪冷却好了也无法使用"的成因：双蛇杖每个形态都有一件配对的宿主物品
     * （左轮／短管霰弹枪／手榴弹／刀），宿主加冷却时 {@link #nativeCooldown} 会把同一份冷却
     * <b>同时挂到两边</b>，而 {@link #canUse} 只要有一边没到期就算"冷却中"。
     * 小骑士三四的第六感免死会返还攻击者武器冷却的配置百分比，但那份返还只写进了<b>手上那件</b>
     * （快捷栏冷却条读的正是它）——于是条子早早转完，配对那件还在冷却，玩家看到的就是
     * "冷却好了却开不了火"。这里让返还走同一个口径：两边一起缩，且<b>只缩短、绝不延长</b>。</p>
     */
    public static void mirrorRefund(ServerPlayer p, Item item, int ticks) {
        if (!(item instanceof RienWeaponItem staff) || ticks <= 0) return;
        ItemCooldowns cooldowns = p.getCooldowns();
        if (!(cooldowns instanceof CooldownQueryDuck duck)) return;
        for (Item paired : pairedCooldownItems(staff.form)) {
            if (paired == item) continue;
            if (duck.mozzarella$remainingTicks(paired) > ticks) cooldowns.addCooldown(paired, ticks);
        }
    }
    public static boolean resolvingRevolver(Player p) {
        AttackBatch batch = RESOLVING.get();
        return batch != null && batch.owner.equals(p.getUUID()) && batch.weapon == RienRules.REVOLVER;
    }
    /** Wrap the original packet receiver so every host hit gate, sound and effect still executes. */
    public static void nativePacket(ServerPlayer p, int form, Runnable original) {
        if (!(p.getMainHandItem().getItem() instanceof RienWeaponItem item)) { original.run(); return; }
        AttackBatch nested = RESOLVING.get();
        if (nested != null && nested.owner.equals(p.getUUID()) && nested.weapon == form) {
            original.run(); return;
        }
        if (item.form != form) {
            // 手上这一拍还是"上一条指令"的形态（服务端刚重抽完、还没同步过来）：先按当前指令梳理一遍再判，
            // 免得这一炮被静默丢掉——丢包时既没有声音也没有提示，玩家只会觉得"武器卡住了"（Bug 修复 33）。
            normalizeStaff(p, state(p));
            if (!(p.getMainHandItem().getItem() instanceof RienWeaponItem refreshed)
                    || refreshed.form != form) return;
            item = refreshed;
        }
        if (!canUse(p, item)) return;
        AttackBatch batch = begin(p, form);
        if (batch == null) return;
        try { resolveNative(p, batch, original); }
        finally { finish(p, batch); }
    }
    public static boolean validBatch(ServerPlayer p, AttackBatch batch) {
        return batch != null && !batch.finished && STATES.get(p.getUUID()) == batch.state
                && batch.state.attack == batch && RienRole.isRien(p)
                && (RienScythePreview.enabled(p) || (GameUtils.isPlayerAliveAndSurvival(p)
                    && SREGameWorldComponent.KEY.get(p.level()).isRunning()));
    }
    public static void resolveNative(ServerPlayer p, AttackBatch batch, Runnable action) {
        if (!validBatch(p, batch)) return;
        AttackBatch previous = RESOLVING.get();
        RESOLVING.set(batch);
        try { action.run(); }
        finally { if (previous == null) RESOLVING.remove(); else RESOLVING.set(previous); }
    }
    /** Called before host immunity/armor gates, so an intercepted hit still transforms the staff. */
    public static void recordNativeAttempt(Player victim, Player killer) {
        AttackBatch batch = RESOLVING.get();
        if (batch != null && killer != null && batch.owner.equals(killer.getUUID())
                && victim != killer && GameUtils.isPlayerAliveAndSurvival(victim)) batch.attempted.add(victim.getUUID());
    }
    public static void hit(ServerPlayer p, ServerPlayer target, AttackBatch batch) {
        if (RienScythePreview.enabled(p)) return;
        if (!validBatch(p, batch) || target == p || !GameUtils.isPlayerAliveAndSurvival(target)
                || !batch.attempted.add(target.getUUID())) return;
        if (batch.weapon == RienRules.SCYTHE && batch.scytheContacts.size() < 2)
            batch.scytheContacts.add(target.position().add(0, target.getBbHeight()*.55, 0));
        RESOLVING.set(batch);
        ResourceLocation reason = switch (batch.weapon) {
            case RienRules.KNIFE -> GameConstants.DeathReasons.KNIFE;
            case RienRules.REVOLVER -> GameConstants.DeathReasons.REVOLVER;
            case RienRules.SHOTGUN -> GameConstants.DeathReasons.SHORT_SHOTGUN;
            case RienRules.GRENADE -> GameConstants.DeathReasons.GRENADE;
            default -> id("rien_scythe");
        };
        try { GameUtils.killPlayer(target, true, p, reason); }
        finally { RESOLVING.remove(); }
    }
    private static void onKill(Player victim, Player killer, ResourceLocation reason) {
        if (!(killer instanceof ServerPlayer p) || victim == killer || !RienRole.isRien(p)) return;
        State s = STATES.get(p.getUUID());
        if (s == null || !SREGameWorldComponent.KEY.get(p.level()).isRunning()) return;
        AttackBatch batch = RESOLVING.get();
        if (batch != null && !batch.owner.equals(p.getUUID())) batch = null;
        // Role removal/reassignment may replace the state while the host request is queued.
        if (batch != null && batch.state != s) return;
        if (batch != null && !batch.killed.add(victim.getUUID())) return;

        UUID orderTarget;
        boolean correctWeapon;
        String how;
        if (batch != null) {
            orderTarget = batch.target;
            correctWeapon = batch.weapon == batch.orderWeapon;
            how = batch.finished ? "bound" : "batch";
        } else {
            // No staff attack issued this request; never infer its weapon from a recent shot.
            orderTarget = s.target;
            correctWeapon = false;
            how = "foreign";
        }
        boolean correctTarget = victim.getUUID().equals(orderTarget);
        boolean free = furioso(p, s);
        if (correctTarget) s.completed++;
        int bonus = RienRules.bonus(correctTarget, correctWeapon, free);
        if (bonus > 0 && batch != null && !batch.finished) batch.extraCoins += bonus;
        else if (bonus > 0) SREPlayerShopComponent.KEY.get(p).addToBalance(bonus);
        var config = MozzarellaConfig.get();
        int amount = RienRules.killKarma(correctTarget, correctWeapon, free,
                config.rienWrongTargetKarma, config.rienWrongWeaponKarma, config.rienBothWrongKarma);
        if (config.rienDiagnostics) {
            MozzarellaMod.LOGGER.info(
                    "[RienDiag] kill victim={} killer={} how={} correctTarget={} correctWeapon={} karma+={} "
                            + "(orders: attackTarget={} attackWeapon={} attackOrderWeapon={} attackFinished={} directiveTarget={} directiveWeapon={})",
                    victim.getGameProfile() == null ? victim.getUUID() : victim.getGameProfile().getName(),
                    p.getGameProfile().getName(), how, correctTarget, correctWeapon, amount,
                    batch == null ? "-" : batch.target, batch == null ? "-" : batch.weapon,
                    batch == null ? "-" : batch.orderWeapon, batch == null ? "-" : batch.finished,
                    s.target, s.weapon);
        }
        if (batch != null && !batch.finished) batch.addedKarma += amount;
        else { addKarma(p, amount); changed(p); }
    }
    public static void finish(ServerPlayer p, AttackBatch batch) {
        if (batch.finished) return;
        batch.finished = true;
        State s = batch.state;
        if (STATES.get(p.getUUID()) != s || s.attack != batch) return;
        s.attack = null;
        if (batch.dashStart != null) {
            // Use only positions accepted by dash collision checks, never a later teleport or facing offset.
            Vec3 from = batch.dashStart, to = batch.dashEnd;
            var cut = RienRiftProfile.cut(from.x, from.y, from.z, to.x, to.y, to.z);
            if (cut != null) {
                var effect = new RienSlashPayload(new Vec3(cut.sx(), cut.sy(), cut.sz()),
                        new Vec3(cut.ex(), cut.ey(), cut.ez()), batch.scytheContacts);
                for (ServerPlayer observer : p.serverLevel().players())
                    if (ServerPlayNetworking.canSend(observer, RienSlashPayload.TYPE)) ServerPlayNetworking.send(observer, effect);
            }
        }
        if (RienScythePreview.enabled(p)) return;
        if (!RienRole.isRien(p) || !GameUtils.isPlayerAliveAndSurvival(p)) return;
        boolean hit = !batch.attempted.isEmpty();
        if (hit) {
            // Native grenades settle their normal income first. Keep the +50 directive reward separate.
            if (batch.extraCoins > 0) SREPlayerShopComponent.KEY.get(p).addToBalance(batch.extraCoins);
            applyKarma(p, batch.addedKarma);
            if (!s.locked()) {
                if (!validTarget(p, s.target) || s.refreshAfterAttack) chooseTarget(p, false);
                draw(p);
            }
        } else if (batch.weapon == RienRules.SHOTGUN || batch.weapon == RienRules.GRENADE) {
            int slot = findStaff(p);
            if (slot >= 0) p.getInventory().setItem(slot, ItemStack.EMPTY);
        }
        boolean refreshed = s.refreshAfterAttack;
        if (refreshed && !hit && !s.locked()) { chooseTarget(p, false); draw(p); }
        s.refreshAfterAttack = false;
        if (hit || refreshed || !validTarget(p, s.target)) changed(p); else sync(p);
    }
    private static void tickDash(ServerPlayer p, AttackBatch batch) {
        if (!validBatch(p, batch)) { finish(p, batch); return; }
        // Quarter-block collision steps prevent tunnelling through thin walls at dash speed.
        boolean wall = false;
        for (int step = 0; step < 20; step++) {
            Vec3 from = p.position();
            Vec3 movement = RienDashCollision.advance(p.level(), p, p.getBoundingBox(), batch.direction.scale(.25));
            if (movement.horizontalDistanceSqr() < 1.0e-8) {
                wall = true; break;
            }
            Vec3 next = from.add(movement);
            p.setPos(next);
            batch.dashEnd = next;
            // Resolve each accepted terrain segment, not a straight chord through the stairs.
            hitDashSegment(p, batch, from, next);
            // A reflected kill or round end during a contact must stop the remaining movement.
            if (!validBatch(p, batch)) { wall = true; break; }
        }
        Vec3 end = p.position();
        p.connection.teleport(end.x, end.y, end.z, p.getYRot(), p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.setOnGround(RienDashCollision.grounded(p.level(), p, p.getBoundingBox()));
        p.serverLevel().sendParticles(new DustParticleOptions(new Vector3f(.15f, .8f, 1f), 1.4f),
                end.x, end.y + 1, end.z, 14, .45, .65, .45, 0);
        if (++batch.dashTicks >= 2 || wall) {
            // The same reach applies at the actual endpoint, including a fully blocked release.
            if (validBatch(p, batch)) hitDashEndpoint(p, batch, end);
            finish(p, batch);
        }
    }
    private static void hitDashSegment(ServerPlayer p, AttackBatch batch, Vec3 start, Vec3 end) {
        if (batch.attempted.size() >= 2) return;
        java.util.function.BiPredicate<Vec3, Vec3> clearRay = (eye, contact) ->
                p.level().clip(new net.minecraft.world.level.ClipContext(eye, contact,
                        net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
        var targets = new ArrayList<ServerPlayer>();
        for (ServerPlayer target : p.serverLevel().players()) {
            if (target != p && GameUtils.isPlayerAliveAndSurvival(target)
                    && !batch.attempted.contains(target.getUUID())
                    && (RienScytheReach.canHit(start, p.getEyeHeight(), target.getBoundingBox(), clearRay)
                        || (start.distanceToSqr(end)>1e-8 && RienScytheReach.canHit(end,
                                p.getEyeHeight(), target.getBoundingBox(), clearRay)))) targets.add(target);
        }
        targets.sort(Comparator.comparingDouble(target -> start.distanceToSqr(target.position())));
        for (ServerPlayer target : targets) {
            if (batch.attempted.size() >= 2 || !validBatch(p, batch)) break;
            hit(p, target, batch);
        }
    }
    private static void hitDashEndpoint(ServerPlayer p, AttackBatch batch, Vec3 end) {
        // Includes a release blocked before its very first movement step; the batch deduplicates contacts.
        hitDashSegment(p, batch, end, end);
    }
}
