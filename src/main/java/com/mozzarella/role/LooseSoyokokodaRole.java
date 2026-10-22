package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;

import com.mozzarella.MozzarellaMod;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.ModItems;

import io.wifi.starrailexpress.api.SRERole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 亡命凑so（loose_soyokokoda）——亡命徒模式专属职业（1.13 计划第七节）。
 *
 * <p>机制整体照搬凑so（{@link BadSoyokokodaRole}），三处差异（用户裁定）：</p>
 * <ul>
 *   <li><b>无法购买穿墙马格南</b>：商店不含 {@code PIERCING_MAGNUM} 条目，其余马格南/开锁器/撬棍照旧；</li>
 *   <li><b>狙击枪不再有射击冷却</b>：4 秒基础射击冷却与击杀后 1 分钟冷却均不适用
 *       （见 {@link BadSoyokokodaLogic} 里的角色分支），可无限连射；</li>
 *   <li><b>主动技能【隐匿行踪】不同</b>（Bug 172）：平时路径不再是隐身，而是令自身
 *       <b>不被直觉透视 10 秒</b>；持续期间开枪会令免疫立即失效；"正被高亮时使用"的
 *       脱身分支保留原样。</li>
 * </ul>
 *
 * <p>只在亡命徒模式（{@link LooseSoyokokodaGameMode}）开局分配，不参与普通对局的职业池。</p>
 */
public class LooseSoyokokodaRole extends BadSoyokokodaRole {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "loose_soyokokoda");

    public LooseSoyokokodaRole(int maxSprintTime) {
        super(ID, maxSprintTime);
        // Bug 修复 48：亡命徒模式中立化——阵营改中立，但保留杀手直觉，且被直觉照出时显示红色（像杀手）
        setNeutrals(true);
        setCanUseKiller(false);
        setCanUseInstinct(true);
        setBeSeenInstinctType(io.wifi.starrailexpress.api.InstinctType.custom(0xFFFF0000),
                io.wifi.starrailexpress.api.InstinctType.custom(0xFFFF0000));
        // 亡命徒模式职业不进普通职业池、不被其它职业变换
        setDefaultMax(0);
        setCanBeRandomedByOtherRoles(false);
    }

    @Override
    public List<ItemStack> getDefaultItems() {
        // Bug 修复 68：初始物品 = 狙击枪 + 倍镜 + 撬棍 + 贯穿马格南×64（不再给普通马格南）
        // Bug 修复 186：贯穿马格南换成亡命马格南×64（贯穿人数无上限、不能穿墙的亡命凑so 专属弹）
        List<ItemStack> items = new ArrayList<>();
        items.add(TMMItems.SNIPER_RIFLE.getDefaultInstance());
        items.add(TMMItems.SCOPE.getDefaultInstance());
        items.add(TMMItems.CROWBAR.getDefaultInstance());
        items.add(new ItemStack(ModItems.DESPERADO_MAGNUM, 64));
        return items;
    }

    /** Bug 修复 68：亡命凑so 不能使用商店。 */
    @Override
    public List<ShopEntry> getShopEntries() {
        return List.of();
    }

    // ==================== 便捷判定 ====================

    public static boolean isLooseSoyokokoda(SRERole role) {
        return role != null && ID.equals(role.identifier());
    }

    public static boolean isLooseSoyokokoda(Player player) {
        if (player == null) {
            return false;
        }
        SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
        return game != null && isLooseSoyokokoda(game.getRole(player));
    }
}
