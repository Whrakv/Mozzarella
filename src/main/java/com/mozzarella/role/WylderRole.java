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
                MoodType.REAL,
                Integer.MAX_VALUE,          // 无限体力
                false);
        setCanSeeCoin(true);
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

    static {
        // 保证 TMMRoles 已初始化（与其它职业一致）
        @SuppressWarnings("unused")
        Class<?> unused = TMMRoles.class;
    }
}
