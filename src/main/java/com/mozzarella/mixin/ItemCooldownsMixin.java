package com.mozzarella.mixin;

import java.util.ArrayList;
import java.util.Map;

import com.mozzarella.config.MozzarellaConfig;
import com.mozzarella.role.ClusterCooldownDuck;
import com.mozzarella.role.ClusterTeam;
import com.mozzarella.role.CooldownQueryDuck;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 集群的物品冷却机制（服务端）——都在"集群给某物品加冷却"这一刻触发：
 * <ul>
 *   <li><b>孤立惩罚</b>：集群与最近的其他集群 &gt; 配置半径时，新产生的冷却时长 ×倍率（默认 300%）；</li>
 *   <li><b>抱团重置</b>：集群加冷却时，把其半径内其他集群<b>当前正在冷却的物品全部清零</b>。</li>
 * </ul>
 *
 * <p>owner 由 {@link PlayerCooldownOwnerMixin} 在 Player 构造末尾绑定。仅对服务端、且 owner 当前是集群时生效
 * （客户端本地预测的冷却不改，服务端权威冷却会随包同步过去）。重置链只调 removeCooldown、不再触发 addCooldown，
 * 无重入风险。见 {@code docs/roles/集群.md} 第四节。</p>
 */
@Mixin(ItemCooldowns.class)
public abstract class ItemCooldownsMixin implements ClusterCooldownDuck, CooldownQueryDuck {

    @Shadow public abstract void removeCooldown(Item item);

    @Shadow public abstract void addCooldown(Item item, int duration);

    @Shadow private int tickCount;

    @Shadow @Final private Map<Item, ?> cooldowns;

    @Unique private Player mozzarella$owner;

    @Override
    public void mozzarella$setOwner(Player player) {
        this.mozzarella$owner = player;
    }

    @Override
    public int mozzarella$remainingTicks(Item item) {
        Object inst = cooldowns.get(item);
        if (inst instanceof CooldownInstanceAccessor acc) {
            return Math.max(0, acc.mozzarella$getEndTime() - tickCount);
        }
        return 0;
    }

    @Override
    public void mozzarella$resetAll() {
        for (Item item : new ArrayList<>(cooldowns.keySet())) {
            removeCooldown(item);
        }
    }

    @Override
    public void mozzarella$ensureCooldown(Item item, int ticks) {
        if (ticks <= 0) {
            return;
        }
        Object inst = cooldowns.get(item);
        int remaining = (inst instanceof CooldownInstanceAccessor acc)
                ? acc.mozzarella$getEndTime() - tickCount
                : 0;
        if (ticks > remaining) {
            addCooldown(item, ticks);
        }
    }

    /** owner 是否为服务端、且当前处于集群身份。 */
    @Unique
    private boolean mozzarella$isServerCluster() {
        Player o = this.mozzarella$owner;
        return o instanceof ServerPlayer && !o.level().isClientSide() && ClusterTeam.isCluster(o);
    }

    /** Furioso 仅免除武器冷却；购买、技能与其他职业仍走原有逻辑。 */
    @Inject(method = "addCooldown(Lnet/minecraft/world/item/Item;I)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void mozzarella$rienFuriosoWeaponCooldown(Item item, int duration, CallbackInfo ci) {
        if (com.mozzarella.role.rien.RienLogic.suppressesWeaponCooldown(mozzarella$owner, item)) ci.cancel();
    }

    /** 孤立集群的新冷却时长 ×倍率。 */
    @ModifyVariable(method = "addCooldown(Lnet/minecraft/world/item/Item;I)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int mozzarella$scaleIsolatedCooldown(int duration) {
        if (mozzarella$isServerCluster() && ClusterTeam.isIsolated(mozzarella$owner)) {
            int pct = MozzarellaConfig.get().clusterIsolatedCooldownPct;
            return (int) Math.min(Integer.MAX_VALUE, (long) duration * pct / 100L);
        }
        return duration;
    }

    /** 集群加冷却后，重置半径内其他集群正在冷却的物品。 */
    @Inject(method = "addCooldown(Lnet/minecraft/world/item/Item;I)V", at = @At("TAIL"))
    private void mozzarella$resetNearbyClusters(Item item, int duration, CallbackInfo ci) {
        if (!mozzarella$isServerCluster()) {
            return;
        }
        double radius = MozzarellaConfig.get().clusterProximityBlocks;
        for (Player other : ClusterTeam.otherClustersWithin(mozzarella$owner, radius)) {
            if (other.getCooldowns() instanceof ClusterCooldownDuck duck) {
                duck.mozzarella$resetAll();
            }
        }
    }
}
