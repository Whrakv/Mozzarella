package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.game.BlockHideAndSeekMode;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import org.agmas.noellesroles.init.ModEffects;

/**
 * 追踪者（Wylder）——【方块躲猫猫】模式的抓捕方。
 *
 * <ul>
 *   <li><b>无限体力</b>（{@code Integer.MAX_VALUE}）；</li>
 *   <li>技能【疾行】：按技能键获得数秒速度 II；</li>
 *   <li><b>无尽第六感</b>：常驻免死（拦死亡判定）；</li>
 *   <li><b>大剑无击杀冷却</b>；</li>
 *   <li>2.8.0.10：<b>开局封锁</b>——开局若干秒内无法移动、致盲、无法使用物品。</li>
 * </ul>
 */
public class WylderRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "wylder");

    public static final int COLOR = 0xB03A3A;

    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "wylder_sprint");

    public static final boolean SIXTH_SENSE_ALWAYS = true;

    /** 开局封锁的截止时刻（level.getGameTime()）；0 表示没在封锁。 */
    private static long lockUntil = 0L;

    public WylderRole() {
        super(ID, COLOR, true, false, MoodType.FAKE, Integer.MAX_VALUE, false);
        setCanSeeCoin(true);
        setVigilanteTeam(true);
        setOccupiedRoleCount(0);
        // 2.8.8：追踪者是方块躲猫猫专属职业，绝不能被普通模式的抽签抽到。
        // maxSpawn = 0 让宿主的随机分配永远不选它；本模式是通过 addRole 直接指定的，不受影响。
        spawnInfo.maxSpawn = 0;
        spawnInfo.enableChance = 0;
        // 2.8.28：轮选/志愿者模式另有一套列表，光挡随机池不够
        setHiddenForRoleRotation(true);
        // 2.8.0.23：追踪者本能透视 + 夜视（能透视到其他追踪者，见 client.mixin.WylderInstinctMixin）
        setCanUseInstinct(true);
        setInstinctNightVision(true);
    }

    public void registerSkills() {
        RoleSkill.register(this, RoleSkill.skill(
                SKILL_ID,
                "skill.mozzarella.wylder.sprint",
                ctx -> useWylderSprint(ctx))
                .cooldownSeconds(Math.max(0, MozzarellaConfig.get().wylderSprintCooldownSeconds))
                .showOnHud(true)
                .build());
    }

    private static boolean useWylderSprint(RoleSkill.RoleSkillContext context) {
        ServerPlayer player = context.player();
        if (player == null) {
            return false;
        }
        int seconds = Math.max(1, MozzarellaConfig.get().wylderSprintSeconds);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20, 1, false, true, true));
        return true;
    }

    public static boolean isWylder(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && ID.equals(game.getRole(player) == null ? null : game.getRole(player).identifier());
    }

    /** 开局封锁开始（由模式在分配完职业后调用）。 */
    public static void beginSpawnLock(ServerPlayer anyPlayer) {
        int seconds = Math.max(0, MozzarellaConfig.get().blockHideSeekSeekerLockSeconds);
        lockUntil = anyPlayer.level().getGameTime() + seconds * 20L;
    }

    public static void reset() {
        lockUntil = 0L;
    }

    public static void registerPassives() {
        // 无尽第六感：追踪者不会被击杀
        io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (!(victim instanceof ServerPlayer sp) || !isWylder(sp)) {
                return true;
            }
            // 2.8.0.31：自然精灵这次的击杀判定成立、但被第六感挡下 → 给他一个奶酪包（用户裁定）。
            if (killer instanceof ServerPlayer attacker
                    && com.mozzarella.game.BlockHideAndSeekMode.isActive(
                            io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(sp.level()))) {
                com.mozzarella.game.NatureSpiritHider.awardBun(attacker);
            }
            sp.displayClientMessage(Component.translatable("message.mozzarella.wylder.sixth_sense"), true);
            return false;
        });

        // 2.8.0.33：被追踪者杀死的自然精灵不真死，就地"复活"并转职成追踪者（用户裁定用原地复活）。
        io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (!(victim instanceof ServerPlayer hider) || !(killer instanceof ServerPlayer hunter)) {
                return true;
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(hider.level());
            if (!BlockHideAndSeekMode.isActive(game) || !isWylder(hunter)) {
                return true;
            }
            var role = game.getRole(hider);
            if (role == null || !org.agmas.noellesroles.role.ModRoles.NATURE_SPIRIT_ID.equals(role.identifier())) {
                return true;
            }
            SRERole wylder = MozzarellaMod.wylderRoleInstance;
            if (wylder == null) {
                return true;
            }
            // 2.8.5（bug2）：先解除自然精灵的方块变身，否则转职后还是变形状态
            try { io.wifi.starrailexpress.disguise.EntityDisguise.clear(hider); } catch (Throwable ignored) { }
            game.addRole(hider, wylder);
            hider.setHealth(hider.getMaxHealth());
            for (net.minecraft.world.item.ItemStack stack : new WylderRole().getDefaultItems()) {
                hider.getInventory().add(stack);
            }
            hider.displayClientMessage(Component
                    .translatable("message.mozzarella.wylder.converted")
                    .withStyle(ChatFormatting.RED), false);
            return false; // 拦下死亡：就地转职
        });
        io.wifi.starrailexpress.event.AllowPlayerDeath.EVENT.register((victim, reason) ->
                !(victim instanceof ServerPlayer sp) || !isWylder(sp));

        // 开局封锁：移动 / 转头 / 用物品 / 致盲
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            boolean locked = lockUntil > 0;
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (!isWylder(sp)) {
                    continue;
                }
                if (locked && sp.level().getGameTime() < lockUntil) {
                    sp.addEffect(new MobEffectInstance(ModEffects.MOVE_BANED, 40, 0, false, false, false));
                    // 2.8.0.14：不锁转头——"不能移动"不等于"不能转视角"（用户裁定）
                    sp.addEffect(new MobEffectInstance(ModEffects.USED_BANED, 40, 0, false, false, false));
                    sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false, false));
                    sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 6, false, false, false));
                    // 倒计时（每 5 tick 刷一次，别每 tick 刷屏）
                    long left = (lockUntil - sp.level().getGameTime() + 19) / 20;
                    if (sp.tickCount % 5 == 0) {
                        sp.displayClientMessage(Component
                                .translatable("message.mozzarella.wylder.lock_countdown", left)
                                .withStyle(ChatFormatting.YELLOW), true);
                    }
                } else if (locked) {
                    sp.removeEffect(ModEffects.MOVE_BANED);
                    sp.removeEffect(ModEffects.TURN_BANED);
                    sp.removeEffect(ModEffects.USED_BANED);
                    sp.removeEffect(MobEffects.BLINDNESS);
                    sp.displayClientMessage(Component
                            .translatable("message.mozzarella.wylder.lock_over")
                            .withStyle(ChatFormatting.GREEN), true);
                }
            }
            if (locked && server.getPlayerList().getPlayers().stream()
                    .noneMatch(sp -> sp.level().getGameTime() < lockUntil)) {
                lockUntil = 0L;
            }
        });

        // 大剑没有击杀冷却
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (!MozzarellaConfig.get().wylderSwordNoCooldown) {
                return;
            }
            for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                if (isWylder(sp)) {
                    sp.getCooldowns().removeCooldown(com.mozzarella.item.ModItems.DARK_MOON_GREATSWORD);
                }
            }
        });

        // 袭击桩柱：右键原地引爆
        net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> {
            net.minecraft.world.item.ItemStack stack = player.getItemInHand(hand);
            if (!isAssaultPillar(stack)) {
                return net.minecraft.world.InteractionResultHolder.pass(stack);
            }
            if (world.isClientSide() || !(player instanceof ServerPlayer sp)) {
                return net.minecraft.world.InteractionResultHolder.success(stack);
            }
            if (detonateAssaultPillar(sp)) {
                stack.shrink(1);
                // 2.8.0.19：袭击桩柱不再进冷却（用户要求 0 秒）
            }
            return net.minecraft.world.InteractionResultHolder.success(stack);
        });
    }

    /** 2.8.0.18：追踪者的初始物品——大剑 + 开锁器 + 撬棍 + 对讲机（队伍语音）。 */
    @Override
    public java.util.List<net.minecraft.world.item.ItemStack> getDefaultItems() {
        java.util.List<net.minecraft.world.item.ItemStack> items = new java.util.ArrayList<>();
        items.add(new net.minecraft.world.item.ItemStack(com.mozzarella.item.ModItems.DARK_MOON_GREATSWORD));
        items.add(new net.minecraft.world.item.ItemStack(io.wifi.starrailexpress.index.TMMItems.LOCKPICK));
        items.add(new net.minecraft.world.item.ItemStack(io.wifi.starrailexpress.index.TMMItems.CROWBAR));
        // 队伍语音：宿主的对讲机——同频道的人可以远程交流，追踪者之间共用一个频道即可。
        items.add(new net.minecraft.world.item.ItemStack(org.agmas.noellesroles.init.ModItems.RADIO));
        // 2.8.7：希罗的钢笔（每 15 秒报最近玩家距离；2.8.0.21 起对任何持用者生效）。
        items.add(com.mozzarella.role.NikaidoHiroLogic.pen());
        return items;
    }

    public java.util.List<io.wifi.starrailexpress.util.ShopEntry> getShopEntries(
            net.minecraft.world.entity.player.Player player) {
        java.util.List<io.wifi.starrailexpress.util.ShopEntry> entries = new java.util.ArrayList<>();
        entries.add(new io.wifi.starrailexpress.util.ShopEntry(
                assaultPillarStack(MozzarellaConfig.get().wylderPillarPrice),
                Math.max(0, MozzarellaConfig.get().wylderPillarPrice),
                dev.doctor4t.wathe.util.ShopEntry.Type.WEAPON) {
            @Override
            public boolean canDisplay(net.minecraft.world.entity.player.Player viewer) {
                return true;
            }
        });
        return entries;
    }

    public static net.minecraft.world.item.ItemStack assaultPillarStack(int price) {
        net.minecraft.world.item.ItemStack stack =
                new net.minecraft.world.item.ItemStack(io.wifi.starrailexpress.index.TMMItems.GRENADE);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                Component.translatable("item.mozzarella.assault_pillar").withStyle(ChatFormatting.AQUA));
        return stack;
    }

    public static boolean isAssaultPillar(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Component name = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return name != null && name.getString().equals(
                Component.translatable("item.mozzarella.assault_pillar").getString());
    }

    public static boolean detonateAssaultPillar(ServerPlayer user) {
        if (!(user.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        double radius = 2.5;
        int slowSeconds = Math.max(0, cfg.wylderPillarSlowSeconds);
        int revealed = 0;
        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, user.getBoundingBox().inflate(radius))) {
            if (target == user || !io.wifi.starrailexpress.disguise.DisguiseQuery.isDisguised(target)) {
                continue;
            }
            io.wifi.starrailexpress.disguise.EntityDisguiseManager.clear(target, true);
            revealed++;
            if (slowSeconds > 0) {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowSeconds * 20, 2, false, true, true));
            }
            target.displayClientMessage(Component.translatable("message.mozzarella.wylder.pillar_hit")
                    .withStyle(ChatFormatting.RED), true);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                user.getX(), user.getY() + 0.5, user.getZ(), 1, 0, 0, 0, 0);
        user.displayClientMessage(Component.translatable("message.mozzarella.wylder.pillar_used", revealed)
                .withStyle(ChatFormatting.AQUA), true);
        return true;
    }

    /** 这个模式判定（供其它类引用）。 */
    public static boolean inThisMode(ServerPlayer player) {
        return BlockHideAndSeekMode.isActive(SREGameWorldComponent.KEY.get(player.level()));
    }
}
