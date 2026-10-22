package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;

import io.wifi.starrailexpress.api.InstinctType;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 雾影·改（fog_shadow_v2）——投稿「雾影（修改方案A+B）」，作者三四。
 *
 * <p><b>与既有的 {@link FogShadowRole}（fog_shadow）是两个独立职业</b>，按用户裁定并存，
 * 便于对照着玩。旧那位靠"隐匿 + 被人注视"攒恐惧，这一位<b>平时就是个普通玩家</b>，
 * 只在按下【显形】的那几秒对<b>一个人</b>露出本相。</p>
 *
 * <ul>
 *   <li><b>【显形】</b>（{@code 100}）：右键锁定一名玩家，让他<b>只身</b>看见你的本相——
 *       被钉在原地、转不动头、动不了、用不了任何东西，理智以数十倍的速度往下掉。
 *       代价是这几秒<b>你自己也动不了</b>。别人眼里你还是那个普通玩家。</li>
 *   <li><b>【蔓延】</b>（{@code 75}）：对一具凉透了的尸体右键，把人从死人堆里捞回来，
 *       变成只有你看得见的【雾影残像】。一局至多两次。</li>
 *   <li><b>【替换】</b>（{@code 50}）：和上一个伤到你的人换位置，过几秒再换回来。</li>
 *   <li><b>【散形】</b>（被动）：显形之后的十几秒里你带着一层临时护盾；护盾一碎，
 *       显形当场中止、你隐身遁走，并把常态皮肤换成<b>打你那个人</b>的。</li>
 * </ul>
 *
 * <p>胜利只看<b>恐惧值</b>：在显形期间被你把理智打到 0 的人，每人给你 1 点（同一个人只算一次）。
 * 攒够「开局人数 ÷ N」即独立获胜。</p>
 *
 * <p>状态机与全部被动见 {@link FogShadow2Logic}，三个主动见 {@link FogShadow2Skills}，
 * 残像见 {@link FogShadowAfterimageRole}。设计与裁定见 {@code docs/roles/雾影改.md}。</p>
 */
public class FogShadow2Role extends NormalRole {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID,
            "fog_shadow_v2");

    /** 投稿表 C 列 070707——与旧雾影同色。 */
    public static final int COLOR = 0x070707;

    public FogShadow2Role() {
        super(
                ID,
                COLOR,
                false,             // isInnocent = 非乘客阵营
                false,             // canUseKiller = 没有杀手能力
                MoodType.FAKE,     // 假心情（投稿表 H 列）
                Integer.MAX_VALUE, // 体力 0 = 无限；宿主里 0 反而是跑不动
                true
        );
        setNeutrals(true);
        setCanSeeCoin(true);
        setAbleToPickUpRevolver(false);
        // 「你无法被杀手透视看到」——但残像那份「只照得见雾影」的透视得放行。
        //
        // 宿主 InstinctManager 的判定顺序是「先问目标的 BeSeen、再问观察者的 Instinct」，
        // 目标这一步只要返回 NONE 就当场 return，观察者那一半根本轮不到。原来两态写死 NONE，
        // 残像的透视于是永远照不见雾影——得在这里按观察者是谁分开答。
        setBeSeenInstinctType(InstinctType.NONE,
                InstinctType.customWithFunction((self, target, selfRole, targetRole) -> {
                    if (FogShadowAfterimageRole.isAfterimage(selfRole)) {
                        return InstinctType.custom(
                                0xFF000000 | (MozzarellaConfig.get().fog2InstinctColor & 0xFFFFFF));
                    }
                    return InstinctType.NONE;
                }));
        // 「你拥有雾影透视，能够看到全图范围的玩家」：不限距离、统一一个颜色，
        // 不泄露职业。用 customWithFunction 是为了改完配置即时生效（见旧雾影踩过的坑）。
        setCanUseInstinctAndNightVision(true);
        setToggledOnInstinctType(InstinctType.customWithFunction((self, target, selfRole, targetRole) -> {
            // 第 137 项（用户 9/30）：目标若是<b>残像</b>（自己人），画深灰色，与其余的纯黑区分开
            // ——雾影一眼就能认出"那是我的残像"，而不是又一张认不出的黑影。
            if (targetRole != null && FogShadowAfterimageRole.isAfterimage(targetRole)) {
                return InstinctType.custom(
                        0xFF000000 | (MozzarellaConfig.get().fog2AfterimageInstinctColor & 0xFFFFFF));
            }
            return InstinctType.custom(0xFF000000 | (MozzarellaConfig.get().fog2InstinctColor & 0xFFFFFF));
        }));
        setCanBeRandomedByOtherRoles(true); // 投稿表 Q 列填"启用"
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    /**
     * 商店：开锁器（投稿表 L 列）+【替形】。
     *
     * <p>【替形】<b>1.11.14.0 起从技能挪到了商店</b>（用户裁定）：买下当场生效、什么也不到手，
     * 走 {@link ModShopEntries#instantAction}。没人打过你的盾时购买不成立、钱不扣。
     * 价钱与冷却仍是原来那两个配置项（{@code fog2SwapCost} / {@code fog2SwapCooldownSeconds}），
     * 后者变成<b>两次购买之间的间隔</b>——宿主 {@code tryBuy} 自己会查物品冷却。</p>
     */
    @Override
    public List<ShopEntry> getShopEntries() {
        MozzarellaConfig cfg = MozzarellaConfig.get();
        List<ShopEntry> entries = new ArrayList<>(2);
        if (cfg.fog2LockpickPrice > 0) {
            entries.add(new ShopEntry(TMMItems.LOCKPICK.getDefaultInstance(),
                    cfg.fog2LockpickPrice, ShopEntry.Type.TOOL));
        }
        entries.add(ModShopEntries.instantAction(swapIcon(), cfg.fog2SwapCost, ShopEntry.Type.TOOL,
                player -> player instanceof net.minecraft.server.level.ServerPlayer shadow
                        && FogShadow2Logic.swapWithAttacker(shadow),
                cfg.fog2SwapCooldownSeconds));
        return entries;
    }

    /** 商店里那一格的样子。末影珍珠当图标，名字改成【替形】。 */
    private static ItemStack swapIcon() {
        ItemStack icon = new ItemStack(Items.ENDER_PEARL);
        // Bug 修复 123：custom_name 组件默认渲染成斜体，商店名关掉斜体
        icon.set(DataComponents.CUSTOM_NAME,
                Component.translatable("shop.mozzarella.fog2.swap")
                        .withStyle(s -> s.withItalic(false))
                        .withStyle(net.minecraft.ChatFormatting.DARK_PURPLE));
        return icon;
    }

    // ==================== 便捷判定 ====================

    public static boolean isFogShadow2(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isFogShadow2(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isFogShadow2(game.getRole(player));
    }
}
