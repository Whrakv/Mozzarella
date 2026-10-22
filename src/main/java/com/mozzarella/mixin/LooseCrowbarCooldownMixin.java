package com.mozzarella.mixin;

import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import io.wifi.starrailexpress.content.block_entity.SmallDoorBlockEntity;
import io.wifi.starrailexpress.index.TMMItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 亡命模式（loose_ends / loose_soyokokoda / loose_koishi）撬棍冷却统一 10 秒（1.13.0.2）。
 *
 * <p>宿主 {@code CrowbarItem#useOn} 在<b>成功撬门</b>后按身份设置撬棍冷却：亡命徒
 * （{@code TMMRoles.LOOSE_END}）= {@code ITEM_COOLDOWNS}/4，其余角色 = 全量
 * （{@code SREConfig.crowbarCooldown} 秒）。我们的亡命凑so/恋跳恋不是宿主 LOOSE_END 角色，
 * 吃的是全量冷却。本条把<b>亡命模式开局期间</b>的成功撬门冷却统一压到 10 秒（200 ticks），
 * 覆盖该模式下的全部身份（含宿主 LOOSE_END 的 /4 档）。</p>
 *
 * <p>只在 HEAD 预判 + TAIL 收尾两次 {@code @Inject}：HEAD 按宿主同一条件（点击处或其下一格是
 * 未被炸掉的 {@link SmallDoorBlockEntity}）预判"本次会不会真撬门"，TAIL 仅对真撬门的那次覆写
 * 冷却，避免误伤"点到非门/已炸门"等未设冷却的调用。</p>
 */
@Mixin(value = io.wifi.starrailexpress.content.item.CrowbarItem.class, remap = false)
public class LooseCrowbarCooldownMixin {

    /** 亡命模式下撬棍单次撬门后的冷却 = 10 秒（tick）。 */
    private static final int LOOSE_CROWBAR_COOLDOWN_TICKS = 10 * 20;

    /** HEAD 预判结果：本次右键是否真的会撬门（真撬门宿主才会设冷却）。 */
    @Unique
    private boolean mozzarella$pryingThisCall;

    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)"
            + "Lnet/minecraft/world/InteractionResult;",
            at = @At("HEAD"), remap = false)
    private void mozzarella$markPryingUse(UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        this.mozzarella$pryingThisCall = isPryableDoor(context);
    }

    @Inject(method = "useOn(Lnet/minecraft/world/item/context/UseOnContext;)"
            + "Lnet/minecraft/world/InteractionResult;",
            at = @At("TAIL"), remap = false)
    private void mozzarella$shortenLooseCrowbarCooldown(UseOnContext context,
            CallbackInfoReturnable<InteractionResult> cir) {
        try {
            if (!this.mozzarella$pryingThisCall) {
                return; // 没撬门（点非门 / 已炸门），宿主也没设冷却，别动
            }
            Player player = context.getPlayer();
            if (player == null || player.level().isClientSide()) {
                return; // 只改服务端权威冷却，客户端预测的显示会随同步包校正
            }
            SREGameWorldComponent game = SREGameWorldComponent.KEY.get(player.level());
            if (game == null || !game.isRunning() || !isLooseMode(game)) {
                return;
            }
            player.getCooldowns().addCooldown(TMMItems.CROWBAR, LOOSE_CROWBAR_COOLDOWN_TICKS);
        } finally {
            this.mozzarella$pryingThisCall = false;
        }
    }

    /** 当前是否亡命模式之一（三种：宿主 loose_ends + 我们的两个变体）。 */
    @Unique
    private static boolean isLooseMode(SREGameWorldComponent game) {
        io.wifi.starrailexpress.api.GameMode mode = game.getGameMode();
        return mode == io.wifi.starrailexpress.api.SREGameModes.LOOSE_ENDS
                || mode == com.mozzarella.role.LooseSoyokokodaGameMode.instance
                || mode == com.mozzarella.role.LooseKoishiGameMode.instance;
    }

    /**
     * 与宿主 {@code CrowbarItem#useOn} 同一判定：点击位置不是门就往下找一格（门是两格高，
     * 方块实体在下一格），找到未被炸掉的小门才算可撬。
     */
    @Unique
    private static boolean isPryableDoor(UseOnContext context) {
        if (context.getPlayer() == null) {
            return false;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof SmallDoorBlockEntity)) {
            pos = pos.below();
            be = level.getBlockEntity(pos);
        }
        return be instanceof SmallDoorBlockEntity door && !door.isBlasted();
    }
}
