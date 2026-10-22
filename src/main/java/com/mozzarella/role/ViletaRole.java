package com.mozzarella.role;

import java.util.List;
import java.util.Set;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.item.ModItems;
import com.mozzarella.role.vileta.ViletaLogic;

import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.agmas.harpymodloader.modifiers.SREModifier;

/**
 * 维蕾塔（vileta）· 迷魇之主。颜色 {@code 0x7633CD}，平民阵营、跟随平民获胜（用户 2026/10/10 口径）。
 *
 * <p>「其余同普通平民」= 心情类型 REAL、体力 {@link TMMRoles#CIVILIAN_MAX_SPRINT_TICKS}、
 * 初始金币不覆盖（走宿主的 {@code startingMoney}）、无被动收入、不可见局内时间；
 * 初始物品另给一把<b>假刀</b>（宿主 {@code ModItems.FAKE_KNIFE}，只是看着像刀、捅不出伤害），
 * 商店只有「迷魇水晶」（400 金币）。</p>
 *
 * <p><b>职业限制</b>（用户口径：同阴谋家等不可被其他职业变换，但可被米莉亚交换）：
 * <ul>
 *   <li>{@code setCanBeRandomedByOtherRoles(false)} 挡掉所有走 {@code StupidExpress.getEnableRoles}
 *       的随机池（赌徒 / 失忆者 / 初学者 / 职业变换模式 / 傀儡师 / 秃鹫 / 领袖联动）与教父招募
 *       （{@code MafiaManager.isRecruitable} 读的是 {@code canBeRandomedDefination()}）。</li>
 *   <li>{@code RoleUtils.changeRole} 不读那个标记，所以还要靠
 *       {@code ViletaConversionImmuneMixin}（照命运少女那套）拦 5 参与 7 参两版。</li>
 *   <li>米莉亚【互换】走 {@code SREGameWorldComponent#addRole}，天然不受上面两条影响 —— 所以
 *       <b>绝不能</b>去拦 {@code addRole}。</li>
 *   <li>不会获得难民 / 双重人格 / 双生之子：见 {@link ViletaLogic#stripExcludedModifiers(Set)} 兜底，
 *       另在 {@code ViletaLogic#register} 里往这三个修饰符的 {@code cannotBeAppliedTo} 加本职业。</li>
 * </ul></p>
 */
public class ViletaRole extends NormalRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "vileta");

    /** 职业颜色：深紫（用户给的值；文中所有"深紫"都指它）。 */
    public static final int COLOR = 0x7633CD;

    public ViletaRole() {
        super(ID, COLOR,
                true,                                  // isInnocent = 平民阵营
                false,                                 // canUseKiller = 无杀手能力
                MoodType.REAL,                         // 真心情（同平民）
                TMMRoles.CIVILIAN_MAX_SPRINT_TICKS,    // 体力同平民（10 秒）
                false);                                // 不可见局内时间（同平民）
        setCanSeeCoin(true);
        setCanBeRandomedByOtherRoles(false);           // 不可被其他职业变换（可被米莉亚交换，见类注释）
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }

    public static boolean isVileta(Player p) {
        return p != null && SREGameWorldComponent.KEY.get(p.level()).getRole(p) instanceof ViletaRole;
    }

    /** 初始物品：假刀（宿主 noellesroles 的那把，`releaseUsing` 是空的）。 */
    @Override
    public List<ItemStack> getDefaultItems() {
        return List.of(org.agmas.noellesroles.init.ModItems.FAKE_KNIFE.getDefaultInstance());
    }

    /** 商店：只有「迷魇水晶」（400 金币）。 */
    @Override
    public List<io.wifi.starrailexpress.util.ShopEntry> getShopEntries() {
        return List.of(new io.wifi.starrailexpress.util.ShopEntry(
                new ItemStack(ViletaLogic.CRYSTAL), ViletaLogic.CRYSTAL_PRICE(),
                io.wifi.starrailexpress.util.ShopEntry.Type.TOOL));
    }

    /**
     * 【迷魇之主】第一条：场上好人阵营存活人数 > 2 时不能<b>使用</b>左轮。
     * （"不能捡起"那半在 {@code ViletaGunPickupMixin} 里拦拾取。）
     */
    @Override
    public boolean onUseGun(Player p) {
        return ViletaLogic.canUseRevolver(p);
    }

    /** 不会获得难民 / 双重人格 / 双生之子（强制修饰符会绕过黑名单，所以这里兜底剔除）。 */
    @Override
    public void onAssignedModifiers(ServerPlayer player, Set<SREModifier> modifiers) {
        ViletaLogic.stripExcludedModifiers(modifiers);
    }
}
