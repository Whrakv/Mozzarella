package com.mozzarella.role;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.RoleSkill;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * 凑so 的主动技能【隐匿行踪】。
 *
 * <p>两副面孔，取决于<b>按下去的那一刻自己在不在高亮</b>：</p>
 * <ul>
 *   <li><b>平时</b>：隐身十秒（可配）。原版隐身<b>本来就不藏手持物</b>，
 *       所以投稿那句"隐身期间不会隐藏手持物品"不需要额外做什么——
 *       一把浮在半空的狙击枪反而是这技能最好的破绽。</li>
 *   <li><b>刚开完枪、正被高亮照着</b>：高亮当场抹掉，转进<b>五秒</b>的短隐身，
 *       外加三秒加速。这是他唯一的脱身窗口——开枪暴露之后立刻按，才有可能在别人赶到之前挪窝。</li>
 * </ul>
 *
 * <p>隐身期间开枪会立刻现形（在 {@link BadSoyokokodaLogic} 的开火流程里处理），
 * 所以这技能不能拿来"隐身狙击"，只能拿来走位。</p>
 *
 * <p><b>亡命凑so 变体</b>：技能注册在普通凑so 与亡命凑so 两个角色上，按按下者的角色分流——</p>
 * <ul>
 *   <li><b>平时</b>（Bug 172）：不再是隐身，改为令自身<b>不被直觉透视</b>
 *       {@code looseSoyokokodaVanishSeconds} 秒（Bug 187 起读亡命凑so 独立配置，
 *       不再读凑so 的 {@code badSoyokokodaVanishSeconds}）；免疫期间开枪令其立即失效
 *       （见 {@link BadSoyokokodaLogic#onShot}）。</li>
 *   <li><b>急行窗口</b>（Bug 187）：射击后 {@code looseSoyokokodaHasteWindowSeconds} 秒内
 *       技能文本变【隐匿行踪·急行】（客户端换键），此时按技能 = 直接获得
 *       {@code looseSoyokokodaHasteSpeedSeconds} 秒加速（等级
 *       {@code looseSoyokokodaHasteSpeedLevel}），并照常进冷却。</li>
 *   <li>"正被高亮时使用"的脱身分支两模式<b>原样保留</b>（那是"开火后使用的附加效果"）。</li>
 * </ul>
 *
 * <p>冷却走 SkillCooldowns 实时覆盖那套：凑so 读 {@code badSoyokokodaSkillCooldownSeconds}，
 * 亡命凑so 读独立的 {@code looseSoyokokodaSkillCooldownSeconds}（Bug 187，独立配置原则）。</p>
 */
public final class BadSoyokokodaSkill {

    private static final ResourceLocation SKILL_ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "bad_soyokokoda_vanish");

    private BadSoyokokodaSkill() {
    }

    public static void register(SRERole role) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        // Bug 187（独立配置原则）：亡命凑so 的冷却读独立字段，不被凑so 配置影响
        boolean looseRole = LooseSoyokokodaRole.isLooseSoyokokoda(role);
        RoleSkill.Definition vanish = RoleSkill.skill(SKILL_ID,
                "skill.mozzarella.bad_soyokokoda.vanish", ctx -> {
                    ServerPlayer player = ctx.player();
                    MozzarellaConfig live = MozzarellaConfig.get();
                    if (!looseRole && BadSoyokokodaLogic.isCompensationArmed(player)) {
                        // 第 134 项【隐匿行踪·代偿】：上一次射击没打死人 → 这一次按代偿办。
                        // 优先级高于"高亮脱身"那一支：口径里代偿本身就带着"抹掉高亮 2.5 秒、
                        // 之后按剩余时间恢复"，指着同一个高亮做的两件事不该叠着走。
                        BadSoyokokodaLogic.consumeCompensation(player);
                        int bullets = Math.max(0, live.badSoyokokodaCompensationBullets);
                        BadSoyokokodaLogic.giveMagnum(player, bullets);
                        int ticks = Math.max(0, live.badSoyokokodaCompensationVanishTicks);
                        if (ticks > 0) {
                            player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,
                                    ticks, 0, false, false, true));
                        }
                        BadSoyokokodaLogic.suppressHighlight(player, ticks);
                        // 代偿<b>不给加速</b>（口径点名），所以这里不挂 MOVEMENT_SPEED。
                        player.displayClientMessage(
                                Component.translatable("message.mozzarella.bad_soyokokoda.compensation",
                                        bullets, ticks / 20.0f).withStyle(ChatFormatting.DARK_GRAY),
                                true);
                    } else if (BadSoyokokodaLogic.isHighlighted(player)) {
                        // 脱身窗口：抹掉高亮 + 短隐身 + 加速
                        BadSoyokokodaLogic.clearHighlight(player);
                        vanish(player, live.badSoyokokodaShortVanishSeconds);
                        int speedSeconds = Math.max(0, live.badSoyokokodaEscapeSpeedSeconds);
                        int speedLevel = Math.max(1, live.badSoyokokodaEscapeSpeedLevel);
                        if (speedSeconds > 0) {
                            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                                    speedSeconds * 20, speedLevel - 1, false, false, true));
                        }
                        // 第 270 项（用户 2026/10/2）：【隐匿行踪·急行】脱身时**返还击杀冷却**——
                        // 刚杀完人那 60 秒冷却里按技能，除了脱身还把剩余冷却按配置抹掉一截。
                        refundKillCooldown(player, live.badSoyokokodaHasteKillCooldownReturnPct);
                        player.displayClientMessage(
                                Component.translatable("message.mozzarella.bad_soyokokoda.escaped",
                                        live.badSoyokokodaShortVanishSeconds).withStyle(ChatFormatting.DARK_GRAY),
                                true);
                    } else if (LooseSoyokokodaRole.isLooseSoyokokoda(player)
                            && BadSoyokokodaLogic.isLooseHasteWindow(player)) {
                        // Bug 187：射击后急行窗口内按技能 = 【隐匿行踪·急行】——加速（不走免疫）。
                        // 时长/等级走亡命凑so 独立配置；与普通使用一样 consume、进技能冷却。
                        int speedSeconds = Math.max(0, live.looseSoyokokodaHasteSpeedSeconds);
                        int speedLevel = Math.max(1, live.looseSoyokokodaHasteSpeedLevel);
                        if (speedSeconds > 0) {
                            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                                    speedSeconds * 20, speedLevel - 1, false, false, true));
                        }
                        player.displayClientMessage(
                                Component.translatable("message.mozzarella.loose_soyokokoda.haste",
                                        live.looseSoyokokodaHasteSpeedSeconds)
                                        .withStyle(ChatFormatting.DARK_GRAY),
                                true);
                    } else if (LooseSoyokokodaRole.isLooseSoyokokoda(player)) {
                        // Bug 172：亡命凑so 平时路径 = 十秒"不被直觉透视"（不再隐身）。
                        // 免疫期间开枪会令其立刻失效（见 BadSoyokokodaLogic#onShot），
                        // 所以它同样不能拿来"隐身狙击"，只能拿来卡直觉视野走位。
                        // Bug 187：时长改读亡命凑so 独立配置 looseSoyokokodaVanishSeconds。
                        int seconds = Math.max(0, live.looseSoyokokodaVanishSeconds);
                        BadSoyokokodaLogic.applyInstinctImmunity(player, seconds);
                        player.displayClientMessage(
                                Component.translatable(
                                        "message.mozzarella.loose_soyokokoda.instinct_immune",
                                        live.looseSoyokokodaVanishSeconds)
                                        .withStyle(ChatFormatting.DARK_GRAY),
                                true);
                    } else {
                        vanish(player, live.badSoyokokodaVanishSeconds);
                        player.displayClientMessage(
                                Component.translatable("message.mozzarella.bad_soyokokoda.vanished",
                                        live.badSoyokokodaVanishSeconds).withStyle(ChatFormatting.DARK_GRAY),
                                true);
                    }
                    return true;
                })
                .cooldownSeconds(looseRole ? cfg.looseSoyokokodaSkillCooldownSeconds
                        : cfg.badSoyokokodaSkillCooldownSeconds)
                // 冷却分档：亡命凑so 读自己那份；凑so 走了【代偿】就读代偿那档（默认 60 秒，
                // 常规 120 秒）。宿主的 markSkillUsed 会先按注册时的固定值写一次，
                // 所以这里在 announce 里覆盖——判定记号由 consumeCompensation 留下、读到即清。
                .customAnnounce(ctx -> {
                    MozzarellaConfig live = MozzarellaConfig.get();
                    int seconds = looseRole ? live.looseSoyokokodaSkillCooldownSeconds
                            : BadSoyokokodaLogic.takeCompensationUse(ctx.player())
                                    ? live.badSoyokokodaCompensationCooldownSeconds
                                    : live.badSoyokokodaSkillCooldownSeconds;
                    SREAbilityPlayerComponent.KEY.get(ctx.player())
                            .setSkillCooldown(ctx.definition().id(), Math.max(0, seconds) * 20);
                })
                .showOnHud(true)
                .build();
        RoleSkill.register(role, vanish);
    }

    private static void vanish(ServerPlayer player, int seconds) {
        if (seconds <= 0) {
            return;
        }
        player.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, seconds * 20, 0, false, false, true));
    }

    /**
     * 第 270 项（用户 2026/10/2）：把狙击枪那管<b>击杀冷却</b>的剩余时间按百分比抹掉。
     *
     * <p>口径："击杀后的【隐匿行踪·急行】新增效果，返还击杀冷却的 50%，可配置。"
     * 写法照搬本模组已有的两条同类功能（{@code PigBoAttack#queueCooldownReturn}、
     * {@code SansiRole#tickReturns}）：读<b>剩余刻数</b>再 {@code addCooldown} 一个更小的值
     * （原版那个方法在这里等价于"把剩余冷却重置成这个刻数"）。</p>
     *
     * @return 实际抹掉的秒数（0 = 当时没有击杀冷却／配置为 0，调用方可据此决定要不要提示）
     */
    private static int refundKillCooldown(ServerPlayer player, int pct) {
        int clamped = Math.max(0, Math.min(100, pct));
        if (clamped <= 0 || !(player.getCooldowns() instanceof CooldownQueryDuck duck)) {
            return 0;
        }
        int remaining = duck.mozzarella$remainingTicks(TMMItems.SNIPER_RIFLE);
        if (remaining <= 0) {
            return 0; // 没在击杀冷却里（比如这一枪没打死人）：这条效果不生效
        }
        int back = Math.max(1, remaining * clamped / 100);
        int left = Math.max(1, remaining - back);
        player.getCooldowns().addCooldown(TMMItems.SNIPER_RIFLE, left);
        return back / 20;
    }
}
