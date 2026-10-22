package com.mozzarella.role;

import java.util.ArrayList;
import java.util.List;
import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.role.rien.RienLogic;
import io.wifi.starrailexpress.SREConfig;
import io.wifi.starrailexpress.api.NormalRole;
import io.wifi.starrailexpress.api.TMMRoles;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.index.TMMItems;
import io.wifi.starrailexpress.util.ShopEntry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** 食指·神谕代行者. All mutable state belongs to the individual player. */
public final class RienRole extends NormalRole {
    public static final ResourceLocation ID = RienLogic.id("rien");
    public RienRole() {
        super(ID, 0x8B1E2D, false, true, MoodType.FAKE, Integer.MAX_VALUE, true);
        setInitialCoinCount(100);
        setCanSeeCoin(true);
        setCanUseInstinct(true);
        setAbleToPickUpRevolver(false);
        // 用户 2026/10/2："检查一下里恩有没有常规杀手的初始 100 金币和每 30 秒 5 金币等正常的杀手收入"。
        // 结论：初始金币本来就是 100（宿主 startingMoney 也是 100），**但被动收入被这行关掉了**——
        // 并入外部职业包时写了 setCanAutoAddMoney(false)，于是宿主的杀手被动（SREMurderGameMode 里按
        // passiveMoneyInterval/passiveMoneyAmount 发的那笔）不发给里恩，只剩 RienLogic 自己那套每 60 秒 +5。
        // 现在恢复成常规杀手：走宿主的被动收入（跟着宿主配置走），RienLogic 里那笔自家收入已删。
        // 任务驱动收入（killerTaskIncome）与击杀奖励（moneyPerKill）本来就有，见宿主 RoleMethodDispatcher。
        // 用户 2026/10/4：业达到 10 层后失去无限体力，但"体力上限与普通平民不一致"是个真 bug ——
        // 原来这里写的是裸的 10，那是 **10 刻（0.5 秒）**；而平民用的是宿主常量
        // TMMRoles.CIVILIAN_MAX_SPRINT_TICKS = GameConstants.getInTicks(0, 10) = **10 秒**，
        // 差 20 倍，表现就是"业满 10 之后几乎跑不动"。现在直接取宿主那个常量：
        // 与平民完全一致，宿主以后调平民体力我们跟着走（无限体力仍用 Integer.MAX_VALUE，
        // 宿主自己也以这个值判"无限"，见 ZiplineBlock 里对 getMaxSprintTime 的比较）。
        setMaxSprintTime(p -> RienLogic.karma(p) >= 10 ? TMMRoles.CIVILIAN_MAX_SPRINT_TICKS : Integer.MAX_VALUE);
        setOccupiedRoleCount(1);
        spawnInfo.maxSpawn = 1;
    }
    public static boolean isRien(Player p) {
        return p != null && SREGameWorldComponent.KEY.get(p.level()).getRole(p) instanceof RienRole;
    }
    @Override public void onInit(MinecraftServer server, ServerPlayer player) {
        super.onInit(server, player);
        RienLogic.initialize(player);
    }
    @Override public void onRemove(ServerPlayer player) { RienLogic.remove(player); }
    @Override public List<ItemStack> getDefaultItems() { return List.of(); }
    @Override public boolean onUseKnife(Player p) { return RienLogic.karma(p) < 20; }
    @Override public boolean onUseGun(Player p) { return RienLogic.karma(p) < 20; }
    @Override public boolean onUseDerringer(Player p) { return RienLogic.karma(p) < 20; }
    @Override public InteractionResultHolder<ItemStack> onItemUse(Player p, Level level, InteractionHand hand) {
        if (RienLogic.karma(p) >= 20 && RienLogic.isAttackItem(p.getItemInHand(hand))
                && !(p.getItemInHand(hand).getItem() instanceof RienWeaponItem))
            return InteractionResultHolder.fail(p.getItemInHand(hand));
        return super.onItemUse(p, level, hand);
    }
    @Override public InteractionResult onDropItem(Player p, ItemStack stack) {
        if (stack.getItem() instanceof RienWeaponItem
                && (RienLogic.karma(p) >= 20 || RienLogic.hasPendingAttack(p))) return InteractionResult.FAIL;
        return InteractionResult.PASS;
    }
    @Override public List<ShopEntry> getShopEntries() {
        var c = MozzarellaConfig.get();
        var host = SREConfig.instance();
        List<ShopEntry> entries = new ArrayList<>();
        entries.add(ModShopEntries.instantAction(new ItemStack(RienWeaponItem.STAFF), Math.max(0, c.rienStaffPrice),
                ShopEntry.Type.WEAPON, RienLogic::buyStaff, 0));
        ItemStack icon = new ItemStack(com.mozzarella.item.RienFuriosoItem.INSTANCE);
        entries.add(ModShopEntries.instantAction(icon, Math.max(0, c.rienFuriosoPrice), ShopEntry.Type.WEAPON,
                RienLogic::startFurioso, 0));
        entries.add(new ShopEntry(new ItemStack(TMMItems.FIRECRACKER), host.firecrackerPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(new ItemStack(TMMItems.LOCKPICK), host.lockpickPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(new ItemStack(TMMItems.CROWBAR), host.crowbarPrice, ShopEntry.Type.TOOL));
        entries.add(new ShopEntry(new ItemStack(TMMItems.BODY_BAG), host.bodyBagPrice, ShopEntry.Type.TOOL));
        entries.add(ModShopEntries.blackout(host.blackoutPrice));
        entries.add(new ShopEntry(new ItemStack(TMMItems.NOTE), host.notePrice, ShopEntry.Type.TOOL));
        return entries;
    }
}
