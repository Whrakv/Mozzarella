package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 追踪者（Wylder）——【方块躲猫猫】模式的抓捕方（2.8.0.1）。
 *
 * <h3>本模式专属设定（用户口径）</h3>
 * <ul>
 *   <li><b>无限体力</b>：{@code maxSprintTime = Integer.MAX_VALUE}；</li>
 *   <li><b>技能</b>：按技能键获得数秒<b>速度 II</b>，用来追自然精灵（数值可配）；</li>
 *   <li><b>无尽第六感</b>：以 {@code SansiRole} 为模板的"第六感"在这里常驻开启 —— 见
 *       {@link #SIXTH_SENSE_ALWAYS}，躲藏方的击杀对追踪者一律不生效；</li>
 *   <li>商店「袭击桩柱」与队伍语音在后续小版本补齐（{@code PLAN.md} 的 S2/S4）。</li>
 * </ul>
 */
public class WylderRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "wylder");

    /** 职业色：暗红（抓捕方）。 */
    public static final int COLOR = 0xB03A3A;

    /** 技能定义 id。 */
    public static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "wylder_sprint");

    /**
     * 追踪者的第六感是否常驻。
     *
     * <p>用户要求"拥有无尽的第六感避免被躲藏方击杀"。实现上不在本类里拦截伤害，
     * 而是由 {@code SansiRole} 那套第六感判定读这个开关：为 true 时整局视为"随时可用"。</p>
     */
    public static final boolean SIXTH_SENSE_ALWAYS = true;

    public WylderRole() {
        super(
                ID,
                COLOR,
                true,                       // isInnocent = 平民阵营（抓捕方按平民算）
                false,                      // canUseKiller = 无杀手能力
                MoodType.FAKE,          // 假心情（用户 2.8.0.2 修正）
                Integer.MAX_VALUE,          // 无限体力
                false);
        setCanSeeCoin(true);
        setVigilanteTeam(true);     // 警长阵营（用户 2.8.0.2 修正）
        setOccupiedRoleCount(0);        // 只由模式分配，不进普通抽签
    }

    /** 注册技能：按技能键获得数秒速度 II。 */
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
        // 放大器 1 = 速度 II
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20, 1, false, true, true));
        return true;
    }

    /** 这名玩家是不是追踪者。 */
    public static boolean isWylder(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        io.wifi.starrailexpress.cca.SREGameWorldComponent game =
                io.wifi.starrailexpress.cca.SREGameWorldComponent.KEY.get(player.level());
        return game != null && ID.equals(game.getRole(player) == null ? null : game.getRole(player).identifier());
    }

    /**
     * 商店（2.8.0.4）：【袭击桩柱】。
     *
     * <p>用户口径：效果类似手榴弹、爆炸范围更大（5×5）、命中范围内的自然精灵会<b>解除变身</b>
     * 并获得数秒<b>缓慢 III</b>；**材质暂时借用榴弹**。</p>
     *
     * <p>当前实现到"能在商店买到、拿到的是带专属名字的榴弹"这一步——真正把 5×5 范围内的
     * 躲藏方踢出变身还需要拿到服务端的变身状态入口（见 {@code PLAN.md} 第四节第一条），
     * 那条一解开就补上效果。</p>
     */
    @Override
    public java.util.List<io.wifi.starrailexpress.util.ShopEntry> getShopEntries(net.minecraft.world.entity.player.Player player) {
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

    /** 「袭击桩柱」当前用榴弹当载体，只改名字。 */
    public static net.minecraft.world.item.ItemStack assaultPillarStack(int price) {
        net.minecraft.world.item.ItemStack stack =
                new net.minecraft.world.item.ItemStack(io.wifi.starrailexpress.index.TMMItems.GRENADE);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.translatable("item.mozzarella.assault_pillar")
                        .withStyle(net.minecraft.ChatFormatting.AQUA));
        return stack;
    }

    /** 这件物品是不是「袭击桩柱」（靠自定义名字认，因为载体就是榴弹）。 */
    public static boolean isAssaultPillar(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        net.minecraft.network.chat.Component name =
                stack.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        return name != null && name.getString().equals(
                net.minecraft.network.chat.Component.translatable("item.mozzarella.assault_pillar").getString());
    }

    /**
     * 【袭击桩柱】的实际效果（2.8.0.5）：以使用者为中心 5×5（半径 2.5 格）范围内的
     * 躲藏方被<b>强制解除变身</b>并吃数秒<b>缓慢 III</b>。
     *
     * <p>解除变身走宿主的 {@code EntityDisguiseManager#clear(ServerPlayer, boolean)}——
     * 这就是之前卡住整条链的那个入口。</p>
     */
    public static boolean detonateAssaultPillar(ServerPlayer user) {
        if (!(user.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return false;
        }
        MozzarellaConfig cfg = MozzarellaConfig.get();
        double radius = 2.5; // 5×5
        int slowSeconds = Math.max(0, cfg.wylderPillarSlowSeconds);
        int revealed = 0;
        for (ServerPlayer target : level.getEntitiesOfClass(ServerPlayer.class, user.getBoundingBox().inflate(radius))) {
            if (target == user) {
                continue;
            }
            if (!io.wifi.starrailexpress.disguise.DisguiseQuery.isDisguised(target)) {
                continue;
            }
            io.wifi.starrailexpress.disguise.EntityDisguiseManager.clear(target, true);
            revealed++;
            if (slowSeconds > 0) {
                target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, slowSeconds * 20, 2, false, true, true));
            }
            target.displayClientMessage(net.minecraft.network.chat.Component
                    .translatable("message.mozzarella.wylder.pillar_hit")
                    .withStyle(net.minecraft.ChatFormatting.RED), true);
        }
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                user.getX(), user.getY() + 0.5, user.getZ(), 1, 0, 0, 0, 0);
        user.displayClientMessage(net.minecraft.network.chat.Component
                .translatable("message.mozzarella.wylder.pillar_used", revealed)
                .withStyle(net.minecraft.ChatFormatting.AQUA), true);
        return true;
    }

    /**
     * 【无尽第六感】的接线（2.8.0.2）：追踪者<b>永远不会被击杀</b>。
     *
     * <p>用户口径是"拥有无尽的第六感避免被躲藏方击杀"。这里不去复用 {@code SansiRole} 那套
     * "一次性免死 + 进入冷却"的组件（那是三四的专属状态），而是直接在死亡判定上拦：
     * 只要遇害者是追踪者，就拒绝这次死亡，并给他一条 actionbar 提示。</p>
     */
    public static void registerPassives() {
        io.wifi.starrailexpress.event.AllowPlayerDeathWithKiller.EVENT.register((victim, killer, reason) -> {
            if (!(victim instanceof ServerPlayer sp) || !isWylder(sp)) {
                return true;
            }
            sp.displayClientMessage(
                    net.minecraft.network.chat.Component.translatable("message.mozzarella.wylder.sixth_sense"), true);
            return false;
        });
        io.wifi.starrailexpress.event.AllowPlayerDeath.EVENT.register((victim, reason) -> {
            if (!(victim instanceof ServerPlayer sp) || !isWylder(sp)) {
                return true;
            }
            return false;
        });

        // 袭击桩柱：右键使用即原地引爆（不投掷）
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
                sp.getCooldowns().addCooldown(stack.getItem(), 20);
            }
            return net.minecraft.world.InteractionResultHolder.success(stack);
        });

        // 大剑没有击杀冷却（2.8.0.6）：每 tick 把追踪者身上大剑的物品冷却清掉。
        // 宿主/我们在击杀后挂的是 ItemCooldowns 上的物品冷却，直接移除即可。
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
    }

    static {
        // 保证 TMMRoles 已初始化（与其它职业一致）
        @SuppressWarnings("unused")
        Class<?> unused = TMMRoles.class;
    }
}
