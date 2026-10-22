package com.mozzarella.util;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import io.wifi.starrailexpress.cca.SREPlayerShopComponent;
import io.wifi.starrailexpress.event.OnPlayerDeathWithKiller;
import io.wifi.starrailexpress.game.GameUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/** Shared bridge for role mechanics that need the result of one particular death request. */
public final class KillSettlement {
    private static final DeferredKillTracker<UUID> TRACKER = new DeferredKillTracker<>();

    private KillSettlement() {}

    public static void register() {
        OnPlayerDeathWithKiller.FINAL_EVENT.register((victim, killer, reason) -> TRACKER.confirm(victim.getUUID()));
    }

    public static void request(Player victim, boolean body, Player killer, ResourceLocation reason,
            boolean force, Consumer<DeferredKillTracker.Outcome> completion) {
        request(victim, body, killer, reason, force, UnaryOperator.identity(), completion);
    }

    public static void request(Player victim, boolean body, Player killer, ResourceLocation reason,
            boolean force, UnaryOperator<Runnable> scope, Consumer<DeferredKillTracker.Outcome> completion) {
        TRACKER.submit(victim.getUUID(), () -> GameUtils.killPlayer(victim, body, killer, reason, force),
                scope, completion);
    }

    /** Native proxy hits (for example a puppeteer's body) may issue their owner's death internally. */
    public static void requestUsing(Player victim, Runnable dispatch,
            Consumer<DeferredKillTracker.Outcome> completion) {
        TRACKER.submit(victim.getUUID(), dispatch, UnaryOperator.identity(), completion);
    }

    /** Called at the same single host scheduling site as Rien's attack-context bridge. */
    public static Runnable bind(Player victim, Player killer, Runnable task) {
        return TRACKER.bind(victim.getUUID(), task,
                () -> killer == null ? 0 : SREPlayerShopComponent.KEY.get(killer).balance);
    }
}
