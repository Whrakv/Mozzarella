package com.mozzarella.role;

import java.util.UUID;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.PlayerBodyEntityComponent;
import io.wifi.starrailexpress.cca.SREAbilityPlayerComponent;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.agmas.noellesroles.content.entity.DoomedSinnerBodyEntity;
import org.agmas.noellesroles.content.entity.SaltedFishBodyEntity;
import org.agmas.noellesroles.role.ModRoles;

/**
 * 佐伯米莉亚的第二件事：<b>【互换·未完成的心愿】</b>。
 *
 * <p>本局<b>累计死亡</b>（被复活过的人再死也照样计入）达到 {@code saekiMiriaWishDeaths}
 * （默认 6）之后，她可以对着<b>一具尸体</b>按住技能键，把那个人换回场上——代价是她自己倒下。
 * 施法方式与【互换】完全同一条长按流程（见 {@link SaekiMiriaSwap}），只是准心指着的从活人变成尸体。</p>
 *
 * <h3>两种口径</h3>
 * <ul>
 *   <li>{@code saekiMiriaWishInheritIdentity = false}（默认）：照【互换】那套办——
 *       被带回来的人承接米莉亚的<b>职业、修饰符、皮肤与位置</b>（物品与金币另看
 *       {@link MozzarellaConfig#saekiMiriaSwapItems} / {@code saekiMiriaSwapBalance}），
 *       米莉亚本人以对方的身份倒下。两人的脸就此<b>定格</b>（{@link SaekiMiriaSwap#freezeSkins}），
 *       被救者从此顶着米莉亚的样子。</li>
 *   <li>{@code = true}：只是"把人拉回来"——保留原职业、原物品、原金币，在尸体处回到对局，
 *       两边都没有互换。</li>
 * </ul>
 *
 * <p><b>不计入任何人的击杀</b>：米莉亚的死亡 {@code killer} 传 null，死因是
 * {@code mozzarella:unfinished_wish}——没人拿得到这份赏金。</p>
 *
 * <h3>身份屏蔽（第 133 项）</h3>
 * <p>只要"场上还有活着的米莉亚、且她本局还没用过【未完成的心愿】<b>、且她还没被永久锁定</b>"，旁观者（死者）就维持
 * 宿主的<b>死亡惩罚</b>状态——看不到存活玩家的职业/名字、杀手直觉与视野受限，与宿主
 * 阴谋家存活时的表现一致，{@code /nr_free_cam} 随时可以自己解除（宿主的惩罚是"设置一次、
 * 每刻只在 {@code penaltyExpiry != 0} 时维持"，解除后不会被重新加上）。
 * 具体挂钩见 {@code MiriaWishPenaltyMixin} / {@code MiriaWishPenaltyDeathMixin}：
 * 它们只把宿主自己那句"有没有阴谋家存活"的判定改写成"或者有这位米莉亚"。</p>
 */
public final class SaekiMiriaWish {

    /** 米莉亚换命而死的死因（击杀者恒为 null）。 */
    public static final ResourceLocation DEATH_REASON =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "unfinished_wish");

    /** 本局累计死亡人数（单调递增，被复活过的人再死也算）。 */
    private static int deathsThisRound;

    /** 本局是否已经用过【未完成的心愿】。用过后身份屏蔽随之下线。 */
    private static boolean usedThisRound;

    /**
     * 身份屏蔽的闸门：此刻场上有没有"活着的、还没用过【未完成的心愿】的、也还没被永久锁定的"米莉亚
     * （第 256 项补上最后一条——锁定之后心愿也用不了，屏蔽该立刻结束）。
     * 每刻由 {@link #serverTick} 刷新，mixin 只读——不在宿主的判定回调里做全表扫描。
     */
    private static boolean gateOpen;

    /**
     * 此刻场上有没有<b>宿主自己的</b>阴谋家 / 无我 / 无妄存活。
     * 有的话"旁观者看不到身份"本来就该由宿主那条文案负责，我们不该抢着报米莉亚那句
     * （第 161 项的口径：只有确实是米莉亚引起的，才换成她的专属文案）。
     */
    private static boolean hasRealHidingRole;

    private SaekiMiriaWish() {
    }

    // ==================== 状态查询 ====================

    public static int deathsThisRound() {
        return deathsThisRound;
    }

    /** 门槛：本局累计死亡多少人之后才可用。 */
    public static int threshold() {
        return Math.max(0, MozzarellaConfig.get().saekiMiriaWishDeaths);
    }

    public static boolean usedThisRound() {
        return usedThisRound;
    }

    /** 现在能不能用【未完成的心愿】（没用过 + 死亡人数够）。 */
    public static boolean canUse() {
        return !usedThisRound && deathsThisRound >= threshold();
    }

    /** 身份屏蔽的闸门是不是开着（mixin 读它）。 */
    public static boolean gateOpen() {
        return gateOpen;
    }

    /**
     * 第 161 项：现在"旁观者看不到身份"这件事，是不是<b>米莉亚</b>造成的
     * （而不是宿主自己的阴谋家 / 无我 / 无妄）——是的话就该报她的专属文案。
     */
    public static boolean hidingTextIsMiria() {
        return gateOpen && !hasRealHidingRole;
    }

    /** 本局累计死亡 +1（{@code OnPlayerDeath} 上挂一次）。 */
    public static void onDeath(ServerPlayer victim) {
        if (victim == null) {
            return;
        }
        deathsThisRound++;
    }

    // ==================== 每刻 ====================

    public static void serverTick(MinecraftServer server) {
        if (server == null) {
            gateOpen = false;
            hasRealHidingRole = false;
            return;
        }
        gateOpen = computeGate(server);
        hasRealHidingRole = computeRealHidingRole(server);
    }

    /** 宿主自己那几位"让旁观者看不到身份"的角色（阴谋家 / 无我 / 无妄）此刻有没有活的。 */
    private static boolean computeRealHidingRole(MinecraftServer server) {
        try {
            java.util.List<SRERole> roles = new java.util.ArrayList<>();
            if (ModRoles.CONSPIRATOR != null) {
                roles.add(ModRoles.CONSPIRATOR);
            }
            if (ModRoles.ANATMAN != null) {
                roles.add(ModRoles.ANATMAN);
            }
            if (ModRoles.ASATYA != null) {
                roles.add(ModRoles.ASATYA);
            }
            if (roles.isEmpty()) {
                return false;
            }
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!GameUtils.isPlayerAliveAndSurvival(player)) {
                    continue;
                }
                SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
                if (game == null) {
                    continue;
                }
                for (SRERole role : roles) {
                    if (game.isRole(player, role)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            // 宿主换个版本把字段改名也不该崩：判不了就当"不是宿主引起的"（退回米莉亚文案）
        }
        return false;
    }

    /**
     * 闸门 = 没被用过，且此刻还有活人顶着米莉亚这份职业（互换送出去之后就算新米莉亚的），
     * 而且那位米莉亚<b>还没被永久锁定</b>。
     *
     * <p>第 256 项（用户 10/2）：身份锁定（{@code SaekiMiriaSwap#LOCKED_FOREVER}）之后
     * 【互换】与【未完成的心愿】都按不出去，这时再把旁观者罚着就没有任何理由了——
     * 用户实测的症状正是"米莉亚锁定了身份，旁观者却还是用不了杀手直觉"。锁定的一方照样
     * 顶着米莉亚这份职业活在场上，所以光看"有没有活着的米莉亚"是不够的。</p>
     */
    private static boolean computeGate(MinecraftServer server) {
        if (usedThisRound) {
            return false;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (GameUtils.isPlayerAliveAndSurvival(player) && SaekiMiriaRole.isMiria(player)
                    && !SaekiMiriaSwap.isLockedForever(player.getUUID())) {
                return true;
            }
        }
        return false;
    }

    /** 开局 / 结算清零。 */
    public static void reset(MinecraftServer server) {
        deathsThisRound = 0;
        usedThisRound = false;
        gateOpen = false;
        hasRealHidingRole = false;
    }

    // ==================== 给两条 mixin 用 ====================

    /**
     * 宿主死亡惩罚里"有没有阴谋家存活"那一格的替身判定。
     *
     * <p>宿主原文是 {@code isPlayerAliveAndSurvival(p) && gameWorld.isRole(p, ModRoles.CONSPIRATOR)}
     * （{@code DeathPenaltyComponent#check} 与 {@code NRDeathEvents#handleDeathPenalty} 各一份），
     * 我们的 mixin 把 {@code isRole} 那一格重定向到这里——只在"被问的正是阴谋家这一格、
     * 且这个玩家本人就是那位还没用过【未完成的心愿】的米莉亚"时为真，其余一律交还给宿主。</p>
     */
    public static boolean countsAsHidingRole(Player player, SRERole role) {
        if (!gateOpen || player == null || role == null) {
            return false;
        }
        SRERole conspirator = ModRoles.CONSPIRATOR;
        if (conspirator == null || !role.identifier().equals(conspirator.identifier())) {
            return false;
        }
        return GameUtils.isPlayerAliveAndSurvival(player) && SaekiMiriaRole.isMiria(player);
    }

    // ==================== 尸体 ====================

    /**
     * 这具实体是不是"可以用来施展【未完成的心愿】的尸体"。
     *
     * <p>排除宿主那几种"长得像尸体但不是本人"的东西：葬仪的伪造尸体（{@code isFakeBody}）、
     * 末日罪人尸体、咸鱼尸体——前两类宿主自己的通灵师/死灵法师也都先排除掉。</p>
     */
    public static boolean isUsableCorpse(Entity entity) {
        if (!(entity instanceof PlayerBodyEntity body) || body.isRemoved()) {
            return false;
        }
        if (body.getPlayerUuid() == null) {
            return false;
        }
        if (DoomedSinnerBodyEntity.isDoomedSinnerBody(body)
                || body instanceof SaltedFishBodyEntity) {
            return false;
        }
        PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(body);
        return comp == null || !comp.isFakeBody;
    }

    /** 按实体 UUID 找回"还是同一具"的尸体；已经不在了返回 null。 */
    public static PlayerBodyEntity corpseById(ServerPlayer caster, UUID corpseId) {
        if (corpseId == null || caster == null) {
            return null;
        }
        Entity entity = caster.serverLevel().getEntity(corpseId);
        return isUsableCorpse(entity) ? (PlayerBodyEntity) entity : null;
    }

    /** 这具尸体的主人在场吗（只有在线的人才能被拉回来）。 */
    private static ServerPlayer ownerOf(MinecraftServer server, PlayerBodyEntity body) {
        UUID ownerId = body.getPlayerUuid();
        return ownerId == null || server == null ? null
                : server.getPlayerList().getPlayer(ownerId);
    }

    // ==================== 施法 ====================

    /**
     * 蓄满后正式"用命换命"。调用方已完成蓄力与逐刻校验。
     *
     * <p>顺序是有讲究的：先互换身份（默认口径）→ 删掉原尸体 → 把目标拉回对局 →
     * 记下"本局已用过"（身份屏蔽随即结束）→ 最后米莉亚倒下。<b>全部同步做完，不推给下一 tick</b>——
     * 否则同一 tick 末尾的胜负判定可能已经把"平民全灭"判掉了。</p>
     */
    public static void perform(MinecraftServer server, ServerPlayer miria, UUID corpseId) {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        PlayerBodyEntity body = corpseById(miria, corpseId);
        if (body == null) {
            fail(miria, "message.mozzarella.miria.wish_corpse_gone");
            return;
        }
        ServerPlayer owner = ownerOf(server, body);
        if (owner == null || GameUtils.isPlayerAliveAndSurvival(owner)) {
            fail(miria, "message.mozzarella.miria.wish_target_gone");
            return;
        }
        if (!canUse()) {
            // 第 159 项（用户 9/30 口径）：不再报"当前已死几人"，只说明这一次能不能复活。
            fail(miria, usedThisRound ? "message.mozzarella.miria.wish_used"
                    : "message.mozzarella.miria.wish_not_ready");
            return;
        }

        // 花费与【互换】同一套：蓄满这一刻再查一次余额——蓄力期间金币可能已被花掉。
        int cost = Math.max(0, cfg.saekiMiriaSkillCost);
        SREPlayerShopComponent shop = SREPlayerShopComponent.KEY.get(miria);
        if (cost > 0) {
            if (shop.balance < cost) {
                fail(miria, "message.mozzarella.miria.no_money", cost);
                return;
            }
            shop.addToBalance(-cost);
        }

        boolean inherit = cfg.saekiMiriaWishInheritIdentity;
        Vec3 casterAt = miria.position();
        Vec3 corpseAt = body.position();
        if (!inherit) {
            // 默认口径：照【互换】办——被救者承接米莉亚的职业/修饰符/皮肤（物品金币看开关）。
            // movePositions = false：位置由下面"复活点"决定，不跟尸体那具旁观态的位置对调。
            if (!SaekiMiriaSwap.applySwap(miria, owner, cfg.saekiMiriaSwapItems,
                    cfg.saekiMiriaSwapBalance, false)) {
                if (cost > 0) {
                    shop.addToBalance(cost);
                }
                fail(miria, "message.mozzarella.miria.interrupted");
                return;
            }
        }

        // 第 160 项（用户 9/30 实测口径）：默认口径下<b>不删那具尸体、她自己也不留尸体</b>——
        // 于是"她躺在别人倒下的地方、别人顶着她的身份站起来"，看起来正是一次互换。
        // （"保留原身份"那一档是"单纯把人拉回来"，照旧：删掉原来那具、她自己正常留尸。）
        if (inherit) {
            body.discard();
        }
        Vec3 spawn = inherit ? corpseAt : casterAt;
        GameUtils.revivePlayer(owner, spawn.x, spawn.y, spawn.z);
        owner.setHealth(owner.getMaxHealth());
        usedThisRound = true;
        gateOpen = false; // 身份屏蔽到此结束
        if (!inherit) {
            // 两张脸一起定格：被救者从此顶着米莉亚的样子（对应"身份锁定，皮肤也锁定"）
            SaekiMiriaSwap.freezeSkins(miria.getUUID(), owner.getUUID());
        }
        SaekiMiriaSwap.refreshSkillHud(owner);
        SaekiMiriaSwap.broadcastSkinsNow(server);
        if (cost > 0) {
            miria.displayClientMessage(Component.translatable("message.mozzarella.miria.cost_paid", cost)
                    .withStyle(ChatFormatting.GRAY), true);
        }
        miria.displayClientMessage(Component.translatable("message.mozzarella.miria.wish_done_self",
                plainName(owner)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        owner.displayClientMessage(Component.translatable("message.mozzarella.miria.wish_done_target",
                plainName(miria)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        // 米莉亚倒下：不计入任何人的击杀（killer 传 null），死因 mozzarella:unfinished_wish。
        // 第 160 项：默认口径下<b>不留尸体</b>（她"搬进"了对方那具身体里）；
        // "保留原身份"那一档是单纯复活，照旧留尸。
        // 第 187 项（用户 10/1）：必须走**强制死亡**——默认口径下她刚接下对方的职业，
        // 而外卖员（职业操守）、雾影这类职业自带"不会死"，普通的 killPlayer 会被免疫掉，
        // 于是"用命换命"变成白嫖（用户实测：自身被"复活"了）。forceKillPlayer = forceDeath=true。
        GameUtils.forceKillPlayer(miria, inherit, null, DEATH_REASON);
        if (!inherit) {
            // 第 157/158 项（用户 9/30 口径）：默认口径下这次互换等于"对方已经死了"——
            // 新的米莉亚技能名改显「——」、身份永久锁定、【互换】再也不能对别人用
            // （与"蹲下 + 技能键"的永久锁定同一套），而不是还能拿借来的身份去换人。
            SaekiMiriaSwap.lockForeverForWish(server, miria, owner);
        }
    }

    /** 施法没能成立：把 PRESS 那记下的冷却退回去，并报一句。 */
    private static void fail(ServerPlayer miria, String key, Object... args) {
        SREAbilityPlayerComponent.KEY.get(miria).setSkillCooldown(SaekiMiriaSkill.ID, 0);
        miria.displayClientMessage(Component.translatable(key, args).withStyle(ChatFormatting.GRAY), true);
    }

    /**
     * 第 190 项（用户 10/1）：快捷栏提示里只放**原始玩家名**（游戏档案名），
     * 不放带 ID 外观的显示名。
     *
     * <p>用户报的"显示一串乱码"就出在这里：`getDisplayName()` 会带上 ID 前后缀与渐变样式，
     * 而那段文本是我们按字符逐个上色的（见 {@code PlayerIdAppearance#render}）——
     * 前后缀里只要有 emoji 这类代理对字符，就会被切成两半、渲染成乱码。
     * 换人名的提示本来也不需要 ID 装饰，用原始名最稳。</p>
     *
     * <p>第 190 项（用户 10/1）：同包（{@code SaekiMiriaSwap#chargeName}）也走这里——
     * 蓄力提示的两个分支（活人目标 / 尸体）现在都是"原始名"这一套。</p>
     */
    static Component plainName(ServerPlayer player) {
        return Component.literal(player.getGameProfile().getName());
    }

    /**
     * 第 190 项（用户 10/1）：<b>"尸体系提示显示什么名字"的唯一口径</b>。
     *
     * <p>用户口径：用【未完成的心愿】复活尸体时，<b>本来就不该</b>让玩家看见尸体是谁
     * （尸体会腐烂）；显示成"乱码"是<b>预期</b>行为——但必须统一、可控：不能让同一条提示
     * 有时是真名、有时是一串乱码。所以收口到这一个常量：
     * {@code true} = 一律按 MC 的乱码渲染（{@code §k}，长度按真名撑开，看不出是谁）；
     * {@code false} = 显示原始玩家名（在线用 {@link #plainName}，离线退到尸体上记的
     * {@code getOwnerName()}）。改口径只动这一处。</p>
     *
     * <p>第 190 项复核（用户 10/1）：原来这里给的是 {@code "?"}，用户点名要用"MC 自带的乱码渲染"
     * ——即 {@link net.minecraft.ChatFormatting#OBFUSCATED}，所以现在用真名当底、
     * 只把它渲染成乱码：长度对得上（不会一眼看出是占位符），内容每帧重排，认不出是谁。</p>
     *
     * <p>快捷栏那条蓄力提示（{@code message.mozzarella.miria.charging} 的 {@code %1$s}，
     * 见 {@code SaekiMiriaSwap#chargeName}）用的就是 {@link #corpseDisplayName}，
     * 两侧必然一致，不会出现"随机乱码"。</p>
     *
     * <p>另记一笔（本项<b>不动</b>它）：宿主尸体 HUD 自身对"被秃鹫啃过"的尸体有
     * {@code OBFUSCATED} 乱码分支（{@code noellesroles/client/hud/PlayerBodyHud}），
     * 那是宿主自己的行为，与本项无关。</p>
     */
    private static final boolean CORPSE_NAME_HIDDEN = true;

    /** 藏名字时的乱码底色文本（真名拿不到时用等长占位，同样走 {@code §k}）。 */
    private static final String CORPSE_UNKNOWN_NAME = "Corpse";

    /** 蓄力提示里那位"尸体主人"的名字（人在线用名字，离线退到尸体上记的名字）。 */
    public static Component corpseDisplayName(MinecraftServer server, UUID corpseId) {
        // 第 190 项（用户 10/1）：尸体支显示什么，只由上面那个常量说了算。
        if (CORPSE_NAME_HIDDEN) {
            return obfuscated(corpseHiddenBaseline(server, corpseId));
        }
        if (server != null) {
            ServerPlayer owner = server.getPlayerList().getPlayer(corpseId);
            if (owner != null) {
                // 第 190 项（用户 10/1）：这里原本是 {@code owner.getDisplayName()}——服务端那份带着
                // 我们的 ID 前后缀装饰（可能含 emoji），整段塞进 %1$s 就是用户看到的"乱码"。
                // 活人支早就改成原始名了，尸体系漏了，这里补齐。
                return plainName(owner);
            }
        }
        for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(corpseId) instanceof PlayerBodyEntity body) {
                PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(body);
                String name = comp == null ? null : comp.getOwnerName();
                if (name != null && !name.isEmpty()) {
                    return Component.literal(name);
                }
            }
        }
        return Component.literal("?");
    }

    /**
     * 第 190 项（用户 10/1）：藏名字时用来"撑长度"的真名——只取字面、不进提示文本本身
     * （渲染时会被 {@code §k} 打乱），所以在线的用档案名、离线的用尸体上记的名字，
     * 都拿不到才退回 {@link #CORPSE_UNKNOWN_NAME}。
     */
    private static String corpseHiddenBaseline(MinecraftServer server, UUID corpseId) {
        if (server != null) {
            ServerPlayer owner = server.getPlayerList().getPlayer(corpseId);
            if (owner != null) {
                return owner.getGameProfile().getName();
            }
            for (net.minecraft.server.level.ServerLevel level : server.getAllLevels()) {
                if (level.getEntity(corpseId) instanceof PlayerBodyEntity body) {
                    PlayerBodyEntityComponent comp = PlayerBodyEntityComponent.KEY.get(body);
                    String name = comp == null ? null : comp.getOwnerName();
                    if (name != null && !name.isEmpty()) {
                        return name;
                    }
                }
            }
        }
        return CORPSE_UNKNOWN_NAME;
    }

    /** MC 自带的乱码渲染（{@code §k}）：字符内容每帧重排，看不出原本写的是什么。 */
    private static Component obfuscated(String text) {
        return Component.literal(text)
                .withStyle(net.minecraft.ChatFormatting.OBFUSCATED);
    }
}
