package com.mozzarella.role;

import com.mozzarella.ModSounds;
import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.entity.FakerDummyEntity;
import com.mozzarella.item.GreatswordItem;
import com.mozzarella.item.ModItems;
import com.mozzarella.network.DarkMoonNamelessPayload;
import com.mozzarella.particle.ModParticles;
import com.mozzarella.role.component.SansiPlayerComponent;
import com.mozzarella.skill.SkillCooldowns;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.game.GameUtils;
import io.wifi.starrailexpress.index.TMMSounds;
import io.wifi.starrailexpress.util.ShopEntry;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.agmas.noellesroles.init.ModEffects;
import org.agmas.noellesroles.utils.RoleUtils;

/**
 * 小骑士三四的【黑月大剑】（用户 2026/10/24）。
 *
 * <ul>
 *   <li>商店购买，替换背包里的「大剑」（{@link #shopEntry()}）；</li>
 *   <li>技能【附着黑夜气息】：手持黑月大剑时按技能键，下一次攻击蓄力加快
 *       （{@code DarkMoonGreatswordItem#chargeTicksFor}），附着期间剑身周围冒星光；</li>
 *   <li>那一下蓄满时放出剑气（{@link #launchWave}）：一面竖着向前推进的星光与紫雾，
 *       击杀碰到的第一名玩家，撞墙即散；击杀同样让黑月大剑进入击杀冷却；</li>
 *   <li>彩蛋：买下后三四的职业名显示为「不得其名」（{@link #isNameless()}，只改显示，
 *       职业本身不变，查阅/猜测职业的界面里仍显示原名，见 {@code SansiRole#getName}）。</li>
 * </ul>
 *
 * <p>剑气不是实体：服务端每刻把一段"竖着的薄片"往前推，扫过的线段与玩家碰撞箱求交，
 * 外观全靠粒子（{@link ModParticles}）。这样不用同步实体，也不受区块追踪影响。</p>
 */
public final class DarkMoon {

    public static final ResourceLocation INFUSE_ID = ResourceLocation.fromNamespaceAndPath(
            MozzarellaMod.MOD_ID, "sansi_dark_moon_infuse");

    /** 剑气薄片的半宽 / 半高（格）。 */
    private static final double HALF_WIDTH = 1.2;
    private static final double HALF_HEIGHT = 1.3;
    /** 碰撞箱外扩：薄片边缘擦到人也算。 */
    private static final double HIT_INFLATE_H = 1.0;
    private static final double HIT_INFLATE_V = 0.9;

    private static final List<Wave> WAVES = new ArrayList<>();
    private static boolean nameless;

    private DarkMoon() {
    }

    // ==================== 注册 ====================

    public static void register(SRERole sansi) {
        RoleSkill.register(sansi,
                RoleSkill.skill(INFUSE_ID, "skill.mozzarella.sansi.dark_moon_infuse",
                        ctx -> tryInfuse(ctx.player()))
                        .cooldownSeconds(MozzarellaConfig.get().sansiDarkMoonInfuseCooldownSeconds)
                        .customAnnounce(SkillCooldowns.live(c -> c.sansiDarkMoonInfuseCooldownSeconds))
                        .showOnHud(true)
                        .build());

        PayloadTypeRegistry.playS2C().register(DarkMoonNamelessPayload.TYPE, DarkMoonNamelessPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                ServerPlayNetworking.send(handler.getPlayer(), new DarkMoonNamelessPayload(nameless)));
        ServerTickEvents.END_SERVER_TICK.register(DarkMoon::tick);
        io.wifi.starrailexpress.event.OnGameStarted.EVENT.register(level -> reset(level.getServer()));
        io.wifi.starrailexpress.event.OnGameEnd.EVENT.register((level, game) -> reset(level.getServer()));
    }

    private static void reset(MinecraftServer server) {
        WAVES.clear();
        setNameless(server, false);
    }

    // ==================== 彩蛋：不得其名 ====================

    /** 本局三四是否已买下黑月大剑（且彩蛋开着）。客户端读的是同步过去的那份。 */
    public static boolean isNameless() {
        return nameless && MozzarellaConfig.get().sansiDarkMoonNameless;
    }

    /** 客户端收包时调用。 */
    public static void setNamelessClient(boolean value) {
        nameless = value;
    }

    private static void setNameless(MinecraftServer server, boolean value) {
        if (nameless == value || server == null) {
            nameless = value;
            return;
        }
        nameless = value;
        DarkMoonNamelessPayload payload = new DarkMoonNamelessPayload(value);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    // ==================== 商店 ====================

    /** 三四商店里的黑月大剑：买下即替换背包里的大剑（没有大剑就放进空格子）。已经有一把就不能再买。 */
    public static ShopEntry shopEntry() {
        int price = Math.max(0, MozzarellaConfig.get().sansiDarkMoonPrice);
        return new ShopEntry(new ItemStack(ModItems.DARK_MOON_GREATSWORD), price, ShopEntry.Type.WEAPON) {
            @Override
            public boolean canBuy(Player player) {
                return super.canBuy(player) && !hasItem(player.getInventory(), ModItems.DARK_MOON_GREATSWORD);
            }

            @Override
            public boolean onBuy(Player player) {
                Inventory inv = player.getInventory();
                if (hasItem(inv, ModItems.DARK_MOON_GREATSWORD)) {
                    return false;
                }
                boolean placed = false;
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    if (inv.getItem(i).is(ModItems.GREATSWORD)) {
                        ItemStack sword = new ItemStack(ModItems.DARK_MOON_GREATSWORD);
                        inv.setItem(i, sword);
                        placed = true;
                        break;
                    }
                }
                if (!placed && !RoleUtils.insertStackInFreeSlot(player, new ItemStack(ModItems.DARK_MOON_GREATSWORD))) {
                    return false;
                }
                // 大剑的击杀冷却原样带到新剑上
                if (player.getCooldowns() instanceof CooldownQueryDuck duck) {
                    int remaining = duck.mozzarella$remainingTicks(ModItems.GREATSWORD);
                    if (remaining > 0) {
                        player.getCooldowns().addCooldown(ModItems.DARK_MOON_GREATSWORD, remaining);
                    }
                }
                if (player instanceof ServerPlayer sp) {
                    setNameless(sp.getServer(), true);
                }
                return true;
            }
        };
    }

    private static boolean hasItem(Inventory inv, net.minecraft.world.item.Item item) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i).is(item)) {
                return true;
            }
        }
        return false;
    }

    // ==================== 技能：附着黑夜气息 ====================

    private static boolean tryInfuse(ServerPlayer player) {
        if (!player.getMainHandItem().is(ModItems.DARK_MOON_GREATSWORD)) {
            fail(player, "message.mozzarella.sansi.dark_moon_need_sword");
            return false;
        }
        SansiPlayerComponent comp = SansiPlayerComponent.KEY.get(player);
        if (comp.nightInfused) {
            fail(player, "message.mozzarella.sansi.dark_moon_already");
            return false;
        }
        if (player.isUsingItem()) {
            // 蓄力途中改蓄满时长会让蓄力进度跳变，先松手再附着
            fail(player, "message.mozzarella.sansi.dark_moon_charging");
            return false;
        }
        ServerLevel level = player.serverLevel();
        int duration = Math.max(0, MozzarellaConfig.get().sansiDarkMoonInfuseDurationSeconds);
        comp.nightInfused = true;
        comp.nightInfusedUntil = duration > 0 ? level.getGameTime() + duration * 20L : 0;
        comp.sync();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.7f);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.7f, 1.2f);
        Vec3 c = bladeCenter(player);
        level.sendParticles(ModParticles.DARK_MOON_STAR, c.x, c.y, c.z, 40, 0.6, 0.6, 0.6, 0.02);
        level.sendParticles(ModParticles.DARK_MOON_MIST, c.x, c.y, c.z, 10, 0.4, 0.3, 0.4, 0.01);
        return true;
    }

    private static void fail(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GRAY), true);
    }

    /** 黑夜气息用掉了（那一下够杀人的攻击已经挥出）。 */
    public static void consumeInfusion(ServerPlayer player) {
        SansiPlayerComponent comp = SansiPlayerComponent.KEY.get(player);
        if (comp.nightInfused) {
            comp.nightInfused = false;
            comp.nightInfusedUntil = 0;
            comp.sync();
        }
    }

    /** 大致的剑身中点：手在身前偏右，剑朝视线方向伸出。 */
    private static Vec3 bladeCenter(Player player) {
        Vec3 look = player.getLookAngle();
        Vec3 right = horizontalRight(look);
        return player.getEyePosition().add(look.scale(0.9)).add(right.scale(0.35)).add(0, -0.45, 0);
    }

    private static Vec3 horizontalRight(Vec3 dir) {
        Vec3 r = new Vec3(-dir.z, 0, dir.x);
        return r.lengthSqr() < 1.0E-6 ? new Vec3(1, 0, 0) : r.normalize();
    }

    // ==================== 剑气 ====================

    private static final class Wave {
        final UUID owner;
        final ServerLevel level;
        final Vec3 dir;
        final Vec3 right;
        final Vec3 up;
        Vec3 pos;
        double traveled;
        final double range;
        final double step;

        Wave(ServerPlayer owner, Vec3 start, Vec3 dir) {
            this.owner = owner.getUUID();
            this.level = owner.serverLevel();
            this.dir = dir;
            this.right = horizontalRight(dir);
            Vec3 u = right.cross(dir);
            this.up = u.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : u.normalize().scale(u.y < 0 ? -1 : 1);
            this.pos = start;
            this.range = Math.max(2, MozzarellaConfig.get().sansiDarkMoonWaveRange);
            this.step = Math.max(5, MozzarellaConfig.get().sansiDarkMoonWaveSpeed) / 20.0;
        }
    }

    /** 满蓄挥出时调用：从胸前沿视线方向放出剑气。 */
    public static void launchWave(ServerPlayer player) {
        Vec3 dir = player.getLookAngle().normalize();
        Vec3 start = player.getEyePosition().add(0, -0.4, 0).add(dir.scale(0.6));
        WAVES.add(new Wave(player, start, dir));
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.DARK_MOON_WAVE, SoundSource.PLAYERS, 1.5f, 1.0f);
    }

    private static void tick(MinecraftServer server) {
        if (!WAVES.isEmpty()) {
            Iterator<Wave> it = WAVES.iterator();
            while (it.hasNext()) {
                if (!advance(server, it.next())) {
                    it.remove();
                }
            }
        }
        if (server.getTickCount() % 2 == 0) {
            expireInfusions(server);
            sparkleInfused(server);
        }
    }

    /** 黑夜气息到时没用掉就消散（时长见配置 sansiDarkMoonInfuseDurationSeconds）。 */
    private static void expireInfusions(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            SansiPlayerComponent comp = SansiPlayerComponent.KEY.getNullable(p);
            if (comp == null || !comp.nightInfused || comp.nightInfusedUntil <= 0
                    || p.serverLevel().getGameTime() < comp.nightInfusedUntil) {
                continue;
            }
            consumeInfusion(p);
            fail(p, "message.mozzarella.sansi.dark_moon_faded");
            Vec3 c = bladeCenter(p);
            p.serverLevel().sendParticles(ModParticles.DARK_MOON_MIST, c.x, c.y, c.z, 6, 0.3, 0.3, 0.3, 0.01);
            p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(),
                    SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.6f, 0.6f);
        }
    }

    /** 附着期间、手里拿着黑月大剑：剑身周围持续冒星光。 */
    private static void sparkleInfused(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!p.getMainHandItem().is(ModItems.DARK_MOON_GREATSWORD)) {
                continue;
            }
            SansiPlayerComponent comp = SansiPlayerComponent.KEY.getNullable(p);
            if (comp == null || !comp.nightInfused || !GameUtils.isPlayerAliveAndSurvival(p)) {
                continue;
            }
            Vec3 c = bladeCenter(p);
            p.serverLevel().sendParticles(ModParticles.DARK_MOON_STAR, c.x, c.y, c.z, 3, 0.35, 0.35, 0.35, 0.0);
        }
    }

    /** 推进一刻；返回 false 表示这道剑气结束了。 */
    private static boolean advance(MinecraftServer server, Wave w) {
        ServerPlayer owner = server.getPlayerList().getPlayer(w.owner);
        if (owner == null || owner.serverLevel() != w.level) {
            return false;
        }
        double move = Math.min(w.step, w.range - w.traveled);
        if (move <= 0) {
            // 飞满射程：直接消失，不放爆散（用户 2026/10/24：末端那团爆散看着像剑气停在那里）
            return false;
        }
        Vec3 from = w.pos;
        Vec3 to = from.add(w.dir.scale(move));

        // 撞墙：以薄片中线为准
        BlockHitResult block = w.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        Vec3 end = block.getType() == HitResult.Type.MISS ? to : block.getLocation();

        Entity victim = firstVictim(w, owner, from, end);
        if (victim != null) {
            Vec3 at = victim.getBoundingBox().getCenter();
            drawSlab(w, from, at);
            strike(owner, victim);
            burst(w, at);
            return false;
        }
        drawSlab(w, from, end);
        w.pos = end;
        w.traveled += from.distanceTo(end);
        if (block.getType() != HitResult.Type.MISS) {
            burst(w, end);
            return false;
        }
        return true;
    }

    private static Entity firstVictim(Wave w, ServerPlayer owner, Vec3 from, Vec3 to) {
        AABB sweep = new AABB(from, to).inflate(HALF_WIDTH + 1, HALF_HEIGHT + 1, HALF_WIDTH + 1);
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : w.level.getEntities((Entity) null, sweep, e -> isTarget(e, owner))) {
            AABB box = e.getBoundingBox().inflate(HIT_INFLATE_H, HIT_INFLATE_V, HIT_INFLATE_H);
            double d;
            if (box.contains(from)) {
                d = 0;
            } else {
                var hit = box.clip(from, to);
                if (hit.isEmpty()) {
                    continue;
                }
                d = from.distanceToSqr(hit.get());
            }
            if (d < bestDist) {
                bestDist = d;
                best = e;
            }
        }
        return best;
    }

    private static boolean isTarget(Entity e, ServerPlayer owner) {
        if (e instanceof FakerDummyEntity) {
            return true;
        }
        return e instanceof Player target && target != owner
                && GameUtils.isPlayerAliveAndSurvival(target)
                && !FogShadowLogic.isHidden(target);
    }

    private static void strike(ServerPlayer owner, Entity victim) {
        if (owner.hasEffect(ModEffects.SAFE_TIME)) {
            return;
        }
        // 假玩家：与大剑一致，只戳破、不算击杀、不进冷却
        if (victim instanceof FakerDummyEntity dummy) {
            dummy.markHit(owner);
            return;
        }
        if (!(victim instanceof Player target)) {
            return;
        }
        GameUtils.killPlayer(target, true, owner, GreatswordItem.deathReason());
        target.playSound(TMMSounds.ITEM_KNIFE_STAB, 1.0f, 1.0f);
        owner.getCooldowns().addCooldown(ModItems.DARK_MOON_GREATSWORD, GreatswordItem.killCooldown());
    }

    /** 这一刻扫过的一段：竖着的薄片里撒星光，偶尔夹紫雾。 */
    private static void drawSlab(Wave w, Vec3 from, Vec3 to) {
        RandomSource rnd = w.level.getRandom();
        double len = from.distanceTo(to);
        int stars = 26 + (int) (len * 18);
        for (int i = 0; i < stars; i++) {
            Vec3 p = point(w, from, to, rnd, 1.0);
            // count = 0：后面三个数是速度；星光随剑气方向稍稍漂移
            w.level.sendParticles(ModParticles.DARK_MOON_STAR, p.x, p.y, p.z, 0,
                    w.dir.x, w.dir.y, w.dir.z, 0.03 + rnd.nextDouble() * 0.05);
        }
        int mist = 5 + (int) (len * 3);
        for (int i = 0; i < mist; i++) {
            Vec3 p = point(w, from, to, rnd, 0.8);
            w.level.sendParticles(ModParticles.DARK_MOON_MIST, p.x, p.y, p.z, 0, 0, 1, 0, 0.02);
        }
    }

    private static Vec3 point(Wave w, Vec3 from, Vec3 to, RandomSource rnd, double spread) {
        double t = rnd.nextDouble();
        double a = (rnd.nextDouble() * 2 - 1) * HALF_WIDTH * spread;
        double b = (rnd.nextDouble() * 2 - 1) * HALF_HEIGHT * spread;
        return from.lerp(to, t).add(w.right.scale(a)).add(w.up.scale(b));
    }

    private static void burst(Wave w, Vec3 at) {
        w.level.sendParticles(ModParticles.DARK_MOON_STAR, at.x, at.y, at.z, 70, 0.9, 0.9, 0.9, 0.06);
        w.level.sendParticles(ModParticles.DARK_MOON_MIST, at.x, at.y, at.z, 20, 0.7, 0.6, 0.7, 0.02);
        w.level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1.0f, 0.6f);
    }
}
