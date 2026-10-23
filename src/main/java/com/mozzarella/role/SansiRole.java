package com.mozzarella.role;

import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;
import com.mozzarella.role.component.SansiPlayerComponent;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.content.entity.PlayerBodyEntity;
import io.wifi.starrailexpress.game.GameConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * 三四（小骑士形态）：警方阵营。开局带钩锁和大剑，被动「第六感」——受到致命攻击（非 forceKillPlayer 的
 * "保底必杀"）时免疫这次伤害，一局只能触发一次（见 {@link SansiPlayerComponent}），触发时把自己从攻击者
 * 方向反向弹开（水平 4 格 + 垂直 1 格），同时转身面向攻击者。挂在 {@link #allowDeath} 上，宿主
 * GameMode.killPlayer 只在 forceDeath=false 时才尊重返回值，所以这个被动挡不住 forceKillPlayer 那类保底击杀
 * （宿主自己的设计边界）。整合自 Whrakv's Extra Roles，效果不变。
 */
public class SansiRole extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "sansi");

    private static final double KNOCKBACK_HORIZONTAL = 4.0;
    private static final double KNOCKBACK_VERTICAL = 1.0;

    /** 颜色渐变的 4 个色标：蓝 -> 深蓝 -> 蓝绿 -> 蓝紫，循环流动。 */
    private static final int[] COLOR_STOPS = {
            0x2244FF, // 蓝
            0x000080, // 深蓝
            0x0099AA, // 蓝绿
            0x5522CC, // 蓝紫
    };
    private static final float CYCLE_MS = 2000f;

    public SansiRole(ResourceLocation identifier, int color, MoodType moodType, int maxSprintTime) {
        super(identifier, color, true, false, moodType, maxSprintTime, false);
    }

    @Override
    public int color() {
        return cycleColor();
    }

    @Override
    public int getColor() {
        return cycleColor();
    }

    private static int cycleColor() {
        int stops = COLOR_STOPS.length;
        float t = (System.currentTimeMillis() % (long) CYCLE_MS) / CYCLE_MS * stops;
        int i0 = (int) t;
        int i1 = (i0 + 1) % stops;
        float frac = t - i0;
        return lerpColor(COLOR_STOPS[i0], COLOR_STOPS[i1], frac);
    }

    private static int lerpColor(int from, int to, float frac) {
        int r = (int) (((from >> 16) & 0xFF) + frac * (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)));
        int g = (int) (((from >> 8) & 0xFF) + frac * (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)));
        int b = (int) ((from & 0xFF) + frac * ((to & 0xFF) - (from & 0xFF)));
        return (r << 16) | (g << 8) | b;
    }

    /**
     * 【黑月大剑】彩蛋：本局三四买下黑月大剑后，职业名显示为「不得其名」。
     *
     * <p>宿主所有显示职业名的地方都走 {@code getName()}；三四每局最多一人，所以按全局开关改即可。
     * 查阅/猜测职业的界面（阴谋书页、猜职业、独裁者之书、推理者罗盘、职业介绍）里仍显示原名，
     * 好让人照常搜到并选中小骑士三四——判定本来就只认职业 id，不受名字影响。
     * 那几个界面由客户端通过 {@link #namelessSuppressed} 告诉这里。</p>
     */
    @Override
    public net.minecraft.network.chat.Component getName() {
        if (DarkMoon.isNameless() && !namelessSuppressed.getAsBoolean()) {
            return net.minecraft.network.chat.Component.translatable("announcement.star.role.sansi.nameless");
        }
        return super.getName();
    }

    /** 客户端在"查阅职业"类界面打开时返回 true（见 {@code DarkMoonClient}）。服务端恒为 false。 */
    public static java.util.function.BooleanSupplier namelessSuppressed = () -> false;

    /** 三四的商店：黑月大剑。 */
    @Override
    public List<io.wifi.starrailexpress.util.ShopEntry> getShopEntries() {
        return List.of(DarkMoon.shopEntry());
    }

    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(
                ModItems.GRAPPLE_HOOK.getDefaultInstance(),
                ModItems.GREATSWORD.getDefaultInstance());
    }

    @Override
    public void onDeathWithBody(Player victim, boolean spawnBody, Player killer, ResourceLocation deathReason,
            PlayerBodyEntity playerBodyEntity) {
        super.onDeathWithBody(victim, spawnBody, killer, deathReason, playerBodyEntity);
        // 活着时物品栏没有左轮，只在死亡时掉一把——和其他警一样
        PoliceCorpseUtils.dropRevolverAtDeath(victim);
    }

    /**
     * 这个死因能不能<b>烧穿</b>【第六感】。
     *
     * <p>目前只有纵火犯的点燃（{@code stupid_express:ignited}）：它连酒保的盾都能烧穿，
     * 第六感这种"一局一次的免死"自然更不该挡下来。</p>
     *
     * <p>写法照宿主肉汁（{@code MEATBALL}）的独处保护——那份也是把 {@code ignited}
     * 单独放行的（{@code NRDeathEvents} 里那条 {@code AllowPlayerDeathWithKiller}）。
     * 死因常量取宿主的 {@link GameConstants.DeathReasons#IGNITED}，不自己拼字符串。</p>
     */
    private static boolean piercesSixthSense(ResourceLocation deathReason) {
        return deathReason != null && deathReason.equals(GameConstants.DeathReasons.IGNITED);
    }

    @Override
    public boolean allowDeath(Player victim, Player killer, ResourceLocation deathReason, boolean spawnBody) {
        if (killer == null) {
            // 没有真正的攻击者（如宿主对误杀好人的自尽惩罚），第六感不该保命，也不消耗次数
            return true;
        }
        if (piercesSixthSense(deathReason)) {
            // 烧穿：同样不消耗次数——这一下本来就挡不住，再把一局一次的保命额度扣掉是双重惩罚，
            // 而且玩家看不到任何提示，只会以为第六感凭空没了。
            return true;
        }
        SansiPlayerComponent comp = SansiPlayerComponent.KEY.get(victim);
        if (comp.usedSixthSense) {
            return true; // 这局已经用过第六感了，这次正常死
        }
        comp.usedSixthSense = true;
        comp.sync();

        // Bug 修复 31/32：【第六感】触发免死时，返还攻击者武器冷却的配置百分比。
        // 不能当场返：宿主 killPlayer 在 allowDeath 之后才给武器加冷却，此刻剩余冷却恒为 0。
        // 改为记入延迟队列，下一 tick（宿主冷却已就位）再按剩余冷却返还。
        if (killer instanceof net.minecraft.server.level.ServerPlayer attacker) {
            // 第 163 项（用户 9/30）：攻击者也要被告知"这一下被闪开了"——
            // 否则只看到"打中了却没死"，会以为是判定出错。红色走快捷栏标题（actionbar）。
            attacker.displayClientMessage(
                    net.minecraft.network.chat.Component
                            .translatable("message.mozzarella.sansi.dodged")
                            .withStyle(net.minecraft.ChatFormatting.RED),
                    true);
            net.minecraft.world.item.ItemStack weapon = attacker.getMainHandItem();
            if (!weapon.isEmpty() && MozzarellaConfig.get().sansiSixthSenseCooldownReturnPct > 0) {
                PENDING_RETURN.put(attacker.getUUID(),
                        new PendingReturn(weapon.getItem(), attacker.serverLevel().getGameTime() + 2));
            }
        }

        // 触发免死时播放女巫投掷（喷溅药水）音效，服务端广播给附近所有客户端
        victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(),
                SoundEvents.WITCH_THROW, SoundSource.PLAYERS, 1.0f, 1.0f);

        Vec3 away = victim.position().subtract(killer.position());
        Vec3 horizontalAway = new Vec3(away.x, 0.0, away.z);
        horizontalAway = horizontalAway.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : horizontalAway.normalize();
        Vec3 displacement = horizontalAway.scale(KNOCKBACK_HORIZONTAL).add(0.0, KNOCKBACK_VERTICAL, 0.0);
        victim.move(MoverType.SELF, displacement);

        // 转身面向攻击者（可配）：move() 只处理位置，朝向要强制同步给客户端才会真的转身。
        // 同级世界 teleportTo 走 connection.teleport 发绝对朝向包。
        // 面向 (dx,dz) 的原版偏航公式是 atan2(dz,dx)*deg - 90（1.6.15.1 修复：此前误写 +90，
        // 差 180° 正好背对杀手——而偷袭几乎都来自背后，目标朝向≈当前朝向，表现为"完全没转头"）
        if (MozzarellaConfig.get().sansiSixthSenseTurnHead
                && victim instanceof ServerPlayer serverVictim && victim.level() instanceof ServerLevel level) {
            Vec3 towardKiller = killer.position().subtract(victim.position());
            if (towardKiller.horizontalDistanceSqr() > 1.0E-4) {
                float yaw = (float) (Mth.atan2(towardKiller.z, towardKiller.x) * (180.0 / Math.PI)) - 90.0f;
                Vec3 pos = victim.position();
                serverVictim.teleportTo(level, pos.x, pos.y, pos.z, yaw, victim.getXRot());
            }
        }
        return false;
    }

    // ==================== 延迟返还冷却（Bug 修复 31） ====================

    /** 待返还：攻击者 UUID → (武器, 可执行游戏刻)。 */
    private static final java.util.Map<java.util.UUID, PendingReturn> PENDING_RETURN = new java.util.HashMap<>();

    private record PendingReturn(net.minecraft.world.item.Item item, long dueGameTime) {
    }

    /** 每 tick 消费到期项：宿主此刻已给武器加上冷却，按剩余冷却返还配置百分比。 */
    public static void tickReturns(net.minecraft.server.MinecraftServer server) {
        if (PENDING_RETURN.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        var it = PENDING_RETURN.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            PendingReturn pending = e.getValue();
            if (now < pending.dueGameTime()) {
                continue;
            }
            it.remove();
            ServerPlayer attacker = server.getPlayerList().getPlayer(e.getKey());
            if (attacker == null || !(attacker.getCooldowns() instanceof CooldownQueryDuck duck)) {
                continue;
            }
            int remaining = duck.mozzarella$remainingTicks(pending.item());
            if (remaining <= 0) {
                continue;
            }
            int pct = Math.max(0, MozzarellaConfig.get().sansiSixthSenseCooldownReturnPct);
            int back = Math.max(1, remaining * pct / 100);
            int ticks = Math.max(1, remaining - back);
            attacker.getCooldowns().addCooldown(pending.item(), ticks);
            // Bug 修复 33（用户 2026/10/3："食指用枪打小骑士三四后，枪冷却好了也无法使用"）：
            // 里恩双蛇杖的每个形态在宿主那边都有一件**配对的**物品（左轮／短管霰弹枪／手榴弹／刀），
            // 宿主加冷却时 RienLogic.nativeCooldown 会把同一份冷却同时挂到两边，
            // 而 RienLogic.canUse 只要有一边没到期就算"冷却中"。上面这行只缩了**手上那件**
            // （快捷栏冷却条读的正是它），配对那件还留着原时长 —— 于是条子早早转完、枪却开不了火。
            // 现在返还走同一个口径：两边一起缩（只缩短、不延长）。
            com.mozzarella.role.rien.RienLogic.mirrorRefund(attacker, pending.item(), ticks);
        }
    }
}
