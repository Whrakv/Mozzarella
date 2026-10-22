package com.mozzarella.role.rien;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.network.RienVisualPayload;
import com.mozzarella.role.RienRole;
import io.wifi.starrailexpress.cca.SREGameWorldComponent;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Opt-in, operator-only lobby animation preview. No kills, economy, or role progression. */
public final class RienScythePreview {
    private static final String ITEM_MARKER = "mozzarella_rien_scythe_preview";
    private static final Set<UUID> SERVER = new HashSet<>(), CLIENT = new HashSet<>();
    private RienScythePreview() {}

    public static boolean enabled(Player p) {
        return p != null && (p.level().isClientSide ? CLIENT : SERVER).contains(p.getUUID())
                && !SREGameWorldComponent.KEY.get(p.level()).isRunning()
                && p.isAlive() && !p.isSpectator() && RienRole.isRien(p);
    }
    public static void clientState(UUID id, boolean enabled) {
        if (enabled) CLIENT.add(id); else CLIENT.remove(id);
    }
    public static void clearClient() { CLIENT.clear(); }
    public static boolean isPreviewItem(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBoolean(ITEM_MARKER);
    }
    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> dispatcher.register(
                Commands.literal("rienScytheTest").requires(source -> source.hasPermission(2))
                        .then(Commands.literal("on").executes(ctx -> enable(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("off").executes(ctx -> {
                            ServerPlayer p = ctx.getSource().getPlayerOrException();
                            if (SERVER.contains(p.getUUID())) RienLogic.remove(p);
                            p.sendSystemMessage(Component.translatable("preview.mozzarella.rien.off"));
                            return 1;
                        }))));
    }
    private static int enable(ServerPlayer p) {
        if (SREGameWorldComponent.KEY.get(p.level()).isRunning() || !p.isAlive() || p.isSpectator())
            return fail(p, "lobby_only");
        if (!RienRole.isRien(p)) return fail(p, "role_required");
        if (enabled(p)) return 1;
        // Leave existing equipment intact. Only the tagged preview item is removed on exit.
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (p.getInventory().getItem(i).getItem() instanceof RienWeaponItem)
                return fail(p, "put_away_staff");
        if (p.getInventory().getFreeSlot() < 0) return fail(p, "inventory_full");
        ItemStack scythe = new ItemStack(RienWeaponItem.FORMS[RienRules.SCYTHE]);
        CompoundTag tag = new CompoundTag(); tag.putBoolean(ITEM_MARKER, true);
        scythe.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        if (!p.getInventory().add(scythe)) return fail(p, "inventory_full");
        SERVER.add(p.getUUID());
        RienLogic.initialize(p);
        RienLogic.state(p).weapon = RienRules.SCYTHE;
        ServerPlayNetworking.send(p, new RienVisualPayload(p.getUUID(), 0, RienVisualPayload.PREVIEW_ON));
        p.sendSystemMessage(Component.translatable("preview.mozzarella.rien.on", RienLogic.scytheChargeTicks() / 20));
        return 1;
    }
    private static int fail(ServerPlayer p, String key) {
        p.sendSystemMessage(Component.translatable("preview.mozzarella.rien." + key)); return 0;
    }
    public static void stop(ServerPlayer p) {
        if (!SERVER.remove(p.getUUID())) return;
        p.stopUsingItem();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++)
            if (isPreviewItem(p.getInventory().getItem(i))) p.getInventory().setItem(i, ItemStack.EMPTY);
        ServerPlayNetworking.send(p, new RienVisualPayload(p.getUUID(), 0, RienVisualPayload.PREVIEW_OFF));
    }
    public static void clear(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) stop(p);
        SERVER.clear();
    }
    public static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers())
            if (SERVER.contains(p.getUUID()) && !enabled(p)) RienLogic.remove(p);
    }
}
