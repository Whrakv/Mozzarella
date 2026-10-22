package com.mozzarella.role;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.network.BrainwashSelectPayload;
import com.mozzarella.network.ForceUseItemPayload;
import com.mozzarella.network.OpenBrainwashSelectPayload;
import com.mozzarella.skill.SkillCooldowns;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 夏目安安的专属主动技能【洗脑】。基于宿主 {@link RoleSkill} 的多定义 + shifted 机制：
 * <ul>
 *   <li>三个<b>非 shifted 定义</b> = 三态：使用物品(0) / 切换物品(1) / 瞄准(2)。普通技能键激活<b>当前选中</b>那一态；</li>
 *   <li>一个 <b>shifted 定义</b> = 切换器：Shift+技能键循环切换当前作用（{@link RoleSkill#selectSkill}）。</li>
 * </ul>
 *
 * <p><b>选人流程</b>：按下技能键 → 服务端发 {@link OpenBrainwashSelectPayload} 让客户端<b>弹出选人窗口</b>
 * （参考阴谋家）；玩家在窗口里点选目标（切换物品还要选 0-8 的格号；瞄准要先后选两名玩家）→ 客户端回传
 * {@link BrainwashSelectPayload} → 服务端 {@link #execute} 校验金币/冷却并执行、扣钱、置冷却、roll 失控。</p>
 *
 * <p>每次成功花费金币（{@link MozzarellaConfig#natsumeBrainwashCost}）、走可配冷却
 * （{@link MozzarellaConfig#natsumeBrainwashCooldownSeconds}），并按累积概率 roll【魔法失控（洗脑）】：
 * 初始 5%，每次成功 +5%，触发后清零。</p>
 */
public final class NatsumeBrainwash {

    public static final int MODE_USE_ITEM = 0;
    public static final int MODE_SWITCH_ITEM = 1;
    public static final int MODE_AIM = 2;

    public static final ResourceLocation USE_ITEM_ID = id("natsume_use_item");
    public static final ResourceLocation SWITCH_ITEM_ID = id("natsume_switch_item");
    public static final ResourceLocation AIM_ID = id("natsume_aim");
    public static final ResourceLocation CYCLE_ID = id("natsume_cycle");

    /** 魔法失控触发概率（%）：施法者 UUID → 当前概率。初始 5，每次成功 +5，触发后清零。 */
    private static final Map<UUID, Integer> triggerChance = new HashMap<>();

    private NatsumeBrainwash() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, path);
    }

    public static void register(SRERole role) {
        int cd = MozzarellaConfig.get().natsumeBrainwashCooldownSeconds;
        RoleSkill.register(role,
                modeSkill(USE_ITEM_ID, "skill.mozzarella.natsume_anan.use_item", MODE_USE_ITEM, cd),
                modeSkill(SWITCH_ITEM_ID, "skill.mozzarella.natsume_anan.switch_item", MODE_SWITCH_ITEM, cd),
                modeSkill(AIM_ID, "skill.mozzarella.natsume_anan.aim", MODE_AIM, cd),
                RoleSkill.skill(CYCLE_ID, "skill.mozzarella.natsume_anan.cycle", NatsumeBrainwash::onCycle)
                        // 1.14.0.0-alpha.27 第 105 项：宿主其实有一个**技能切换键**
                        // （key.noellesroles.next_ability，默认 Y，见 ClientAbilityHandler#selectNextSkill）。
                        // 这里补上 modeSwitch(true)，让"切换"这件事走那条键；shifted(true) 保留，
                        // 「潜行+技能键」的老习惯照旧可用。两者都指向同一个 onCycle（选中项 +1）。
                        .shifted(true)
                        .modeSwitch(true)
                        .announceToSelf(false)
                        .build());
        registerNetworking();
    }

    private static RoleSkill.Definition modeSkill(ResourceLocation defId, String nameKey, int mode, int cd) {
        return RoleSkill.skill(defId, nameKey, ctx -> requestSelect(ctx.player(), mode))
                .cooldownSeconds(cd)
                .customAnnounce(SkillCooldowns.live(c -> c.natsumeBrainwashCooldownSeconds))
                .showOnHud(true).build();
    }

    private static void registerNetworking() {
        PayloadTypeRegistry.playS2C().register(OpenBrainwashSelectPayload.TYPE, OpenBrainwashSelectPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ForceUseItemPayload.TYPE, ForceUseItemPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BrainwashSelectPayload.TYPE, BrainwashSelectPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BrainwashSelectPayload.TYPE, (payload, context) -> {
            ServerPlayer caster = context.player();
            caster.getServer().execute(() ->
                    execute(caster, payload.mode(), payload.targetA(), payload.targetB(), payload.slot()));
        });
    }

    // ==================== 技能键：请求弹出选人窗口 ====================

    /** 按下某一态技能键：仅弹出选人窗口（真正效果在选完后的 {@link #execute}）。不消耗冷却/金币。 */
    private static boolean requestSelect(ServerPlayer caster, int mode) {
        ServerPlayNetworking.send(caster, new OpenBrainwashSelectPayload(mode));
        return false;
    }

    /** Shift+技能键：循环切换当前作用。 */
    private static boolean onCycle(RoleSkill.RoleSkillContext ctx) {
        ServerPlayer caster = ctx.player();
        int current = SREAbilityPlayerComponent.KEY.get(caster).getSelectedSkill();
        RoleSkill.selectSkill(caster, current + 1);
        return false;
    }

    // ==================== 选完后：执行 ====================

    /** 收到客户端选择后执行：校验 → 效果 → 扣钱 → 置冷却 → roll 失控。 */
    public static void execute(ServerPlayer caster, int mode, UUID aId, UUID bId, int slot) {
        if (!isNatsume(caster)) {
            return;
        }
        ResourceLocation defId = defId(mode);
        if (defId == null) {
            return;
        }
        SREAbilityPlayerComponent ability = SREAbilityPlayerComponent.KEY.get(caster);
        if (!ability.canUseSkill(defId)) {
            return; // 冷却中（防客户端延迟/重放）
        }
        ServerPlayer a = resolve(caster, aId);
        if (a == null) {
            msg(caster, "message.mozzarella.natsume.no_target");
            return;
        }
        if (!canAfford(caster)) {
            msg(caster, "message.mozzarella.natsume.no_coin");
            return;
        }

        boolean ok;
        switch (mode) {
            case MODE_USE_ITEM -> ok = doUseItem(caster, a);
            case MODE_SWITCH_ITEM -> ok = doSwitch(caster, a, slot);
            case MODE_AIM -> {
                ServerPlayer b = resolve(caster, bId);
                if (b == null) {
                    msg(caster, "message.mozzarella.natsume.no_target");
                    return;
                }
                ok = doAim(caster, a, b);
            }
            default -> {
                return;
            }
        }
        if (!ok) {
            return;
        }
        charge(caster);
        int cdTicks = Math.max(0, MozzarellaConfig.get().natsumeBrainwashCooldownSeconds) * 20;
        ability.setSkillCooldown(defId, cdTicks);
        afterSuccess(caster);
    }

    // ==================== 三态效果 ====================

    /**
     * 强制目标右键一次主手物品。
     *
     * <p>命令<b>目标的客户端</b>走一遍原版右键流程，而不是在服务端调 {@code gameMode.useItem}——
     * 枪械的命中判定整个在 {@code Item#use} 的客户端分支里（客户端射线检测后发
     * {@code GunShootPayload}），服务端那半边只做校验不开枪。理由详见 {@link ForceUseItemPayload}。</p>
     */
    private static boolean doUseItem(ServerPlayer caster, ServerPlayer target) {
        // 先打标记再动手：击杀可能在下一个网络往返内就结算，归因要赶在它之前就位。
        NatsumeMindControl.mark(caster, target);
        target.swing(InteractionHand.MAIN_HAND, true);
        ServerPlayNetworking.send(target, ForceUseItemPayload.INSTANCE);
        msg(caster, "message.mozzarella.natsume.use_done", target.getDisplayName());
        return true;
    }

    private static boolean doSwitch(ServerPlayer caster, ServerPlayer target, int slot) {
        int s = Math.max(0, Math.min(8, slot));
        target.getInventory().selected = s;
        target.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(s));
        msg(caster, "message.mozzarella.natsume.switch_done", target.getDisplayName(), s);
        return true;
    }

    private static boolean doAim(ServerPlayer caster, ServerPlayer actor, ServerPlayer target) {
        Vec3 d = target.getEyePosition().subtract(actor.getEyePosition());
        double horiz = Math.sqrt(d.x * d.x + d.z * d.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, horiz));
        actor.connection.teleport(actor.getX(), actor.getY(), actor.getZ(), yaw, pitch);
        msg(caster, "message.mozzarella.natsume.aim_done", actor.getDisplayName(), target.getDisplayName());
        return true;
    }

    // ==================== 魔法失控触发（概率累积） ====================

    private static void afterSuccess(ServerPlayer caster) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        int base = Math.max(0, cfg.natsumeMagicBaseChance);
        int step = Math.max(0, cfg.natsumeMagicPityStep);
        int chance = triggerChance.getOrDefault(caster.getUUID(), base);
        if (chance > 0 && caster.getRandom().nextInt(100) < chance) {
            triggerChance.put(caster.getUUID(), base);
            NatsumeMagicOutOfControl.activate(caster);
            msg(caster, "message.mozzarella.natsume.magic_out_of_control");
        } else {
            triggerChance.put(caster.getUUID(), chance + step);
        }
    }

    // ==================== 工具 ====================

    private static ResourceLocation defId(int mode) {
        return switch (mode) {
            case MODE_USE_ITEM -> USE_ITEM_ID;
            case MODE_SWITCH_ITEM -> SWITCH_ITEM_ID;
            case MODE_AIM -> AIM_ID;
            default -> null;
        };
    }

    private static boolean isNatsume(ServerPlayer p) {
        return p.level() instanceof ServerLevel level
                && SREGameWorldComponent.KEY.get(level).getRole(p) instanceof SRERole role
                && role.identifier().equals(NatsumeRole.ID);
    }

    /** 解析目标 UUID → 存活非旁观玩家（非自己）。 */
    private static ServerPlayer resolve(ServerPlayer caster, UUID uuid) {
        if (uuid == null) {
            return null;
        }
        ServerPlayer p = caster.getServer().getPlayerList().getPlayer(uuid);
        if (p == null || p == caster || !p.isAlive() || p.isSpectator()) {
            return null;
        }
        return p;
    }

    private static boolean canAfford(ServerPlayer p) {
        // 局内游戏币 = 商店用的 Currency.MONEY = SREPlayerShopComponent.balance。
        // 注意：PlayerEconomyManager 是网站端皮肤经济币（兑换码/抽奖），并非局内币。
        return SREPlayerShopComponent.KEY.get(p).balance >= MozzarellaConfig.get().natsumeBrainwashCost;
    }

    private static void charge(ServerPlayer p) {
        SREPlayerShopComponent.KEY.get(p).addToBalance(-MozzarellaConfig.get().natsumeBrainwashCost);
    }

    private static void msg(ServerPlayer p, String key, Object... args) {
        p.displayClientMessage(Component.translatable(key, args), true);
    }
}
