package com.mozzarella.client;

import java.util.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mozzarella.entity.RienGrenadeEntity;
import com.mozzarella.item.RienWeaponItem;
import com.mozzarella.network.RienStatePayload;
import com.mozzarella.network.RienVisualPayload;
import com.mozzarella.network.RienSlashPayload;
import com.mozzarella.role.RienRole;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRules;
import com.mozzarella.role.rien.RienScythePreview;
import io.wifi.starrailexpress.client.SREClient;
import io.wifi.starrailexpress.client.gui.HudMoodRenderer;
import dev.doctor4t.ratatouille.client.util.ambience.AmbienceUtil;
import dev.doctor4t.ratatouille.client.util.ambience.BackgroundAmbience;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Rendering only: authoritative orders and karma arrive from the server. */
public final class RienClient {
    private static final Map<UUID, Integer> SKINS = new HashMap<>();
    private static final Map<UUID, Long> SLASHES = new HashMap<>();
    private static final Map<UUID, ChargeSound> CHARGES = new HashMap<>();
    private static final Map<UUID, SoundInstance> STARTS = new HashMap<>();
    private static RienStatePayload state;
    private static int animationAge = 30, furiosoTicks;
    private static long ticks;
    private static int globalMusicTicks;
    private static final String NOISE = "!#$%&*+-/0123456789<=>?@[]{}";
    private RienClient() {}

    public static void register() {
        RienItemRenderer.register();
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.LAST.register(RienRiftRenderer::render);
        ClientPlayNetworking.registerGlobalReceiver(RienSlashPayload.TYPE, (packet, context) ->
                context.client().execute(() -> RienRiftRenderer.add(packet.start(), packet.end(), packet.contacts())));
        // Same AMBIENT category, relative sound and lifecycle as the host's psycho drone.
        AmbienceUtil.registerBackgroundAmbience(new BackgroundAmbience(RienLogic.SAIKAI,
                player -> globalMusicTicks > 0 && SREClient.gameComponent != null
                        && SREClient.gameComponent.isRunning(), 1) {
            @Override public boolean tryStarting(net.minecraft.client.player.LocalPlayer player,
                    net.minecraft.client.sounds.SoundManager manager) {
                return globalMusicTicks > 0 && super.tryStarting(player, manager);
            }
        });
        ClientPlayNetworking.registerGlobalReceiver(RienStatePayload.TYPE, (packet, context) -> context.client().execute(() -> {
            if (state == null || state.revision() != packet.revision()) animationAge = 0;
            state = packet; furiosoTicks = packet.furiosoTicks();
            if (context.client().player != null) {
                RienLogic.CLIENT_KARMA.put(context.client().player.getUUID(), packet.karma());
                RienLogic.CLIENT_FURIOSO_UNTIL.put(context.client().player.getUUID(),
                        context.client().player.level().getGameTime() + packet.furiosoTicks());
            }
        }));
        ClientPlayNetworking.registerGlobalReceiver(RienVisualPayload.TYPE, (packet, context) -> context.client().execute(() -> {
            if (packet.action() == RienVisualPayload.CLEAR) { clear(); return; }
            if (packet.action() == RienVisualPayload.PREVIEW_ON || packet.action() == RienVisualPayload.PREVIEW_OFF) {
                RienScythePreview.clientState(packet.player(), packet.action() == RienVisualPayload.PREVIEW_ON);
                return;
            }
            if (packet.skin() == 0) SKINS.remove(packet.player()); else SKINS.put(packet.player(), packet.skin());
            if (packet.action() == RienVisualPayload.SLASH) {
                SLASHES.put(packet.player(), ticks);
                if (context.client().level != null) {
                    Player player=context.client().level.getPlayerByUUID(packet.player());
                    if (player != null) RienRiftRenderer.startSwing(player);
                }
            }
            if (packet.action() == RienVisualPayload.MUSIC) {
                globalMusicTicks = 800;
            }
        }));
        EntityRendererRegistry.register(RienGrenadeEntity.TYPE, ThrownItemRenderer::new);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> clear());
        ClientTickEvents.END_CLIENT_TICK.register(RienClient::tick);
        HudRenderCallback.EVENT.register((graphics, counter) -> {
            renderHud(graphics);
            renderCharge(graphics, counter.getGameTimeDeltaPartialTick(false));
        });
    }
    private static void clear() {
        var manager = Minecraft.getInstance().getSoundManager();
        globalMusicTicks = 0;
        manager.stop(RienLogic.SAIKAI.getLocation(), SoundSource.AMBIENT);
        for (ChargeSound sound : CHARGES.values()) manager.stop(sound);
        for (SoundInstance sound : STARTS.values()) manager.stop(sound);
        CHARGES.clear(); STARTS.clear(); SKINS.clear(); SLASHES.clear();
        RienLogic.CLIENT_KARMA.clear(); RienLogic.CLIENT_FURIOSO_UNTIL.clear(); state = null;
        RienScythePreview.clearClient();
        RienRiftRenderer.clear();
    }
    private static void tick(Minecraft client) {
        if (client.level == null) return;
        // Resolve after all host client initializers have registered their charge adapters.
        for (int form : new int[]{RienRules.KNIFE, RienRules.GRENADE, RienRules.SHOTGUN}) {
            var nativeCharge = io.wifi.starrailexpress.api.ChargeableItemRegistry.getChargeable(RienWeaponItem.nativeItem(form));
            if (nativeCharge != null && io.wifi.starrailexpress.api.ChargeableItemRegistry.getChargeable(RienWeaponItem.FORMS[form]) != nativeCharge)
                io.wifi.starrailexpress.api.ChargeableItemRegistry.register(RienWeaponItem.FORMS[form], nativeCharge);
        }
        ticks++; animationAge++; if (furiosoTicks > 0) furiosoTicks--;
        if (globalMusicTicks > 0) globalMusicTicks--;
        SLASHES.entrySet().removeIf(e -> ticks - e.getValue() > 14);
        for (Player p : client.level.players()) {
            boolean charge = isChargingScythe(p);
            ChargeSound old = CHARGES.get(p.getUUID());
            if (charge && old == null) {
                SoundInstance start = new SimpleSoundInstance(RienLogic.WINDUP, SoundSource.PLAYERS,
                        .55f, 1f, RandomSource.create(), p.getX(), p.getY(), p.getZ());
                STARTS.put(p.getUUID(), start);
                client.getSoundManager().play(start);
                ChargeSound loop = new ChargeSound(p);
                CHARGES.put(p.getUUID(), loop);
                client.getSoundManager().playDelayed(loop, 8);
            } else if (!charge && old != null) {
                client.getSoundManager().stop(old); CHARGES.remove(p.getUUID());
                SoundInstance start = STARTS.remove(p.getUUID());
                if (start != null) client.getSoundManager().stop(start);
            }
        }
        CHARGES.entrySet().removeIf(e -> {
            if (client.level.getPlayerByUUID(e.getKey()) != null) return false;
            SoundInstance start = STARTS.remove(e.getKey());
            if (start != null) client.getSoundManager().stop(start);
            client.getSoundManager().stop(e.getValue()); return true;
        });
    }
    public static boolean isChargingScythe(LivingEntity p) {
        return p.isUsingItem() && p.getUseItem().getItem() instanceof RienWeaponItem item && item.form == RienRules.SCYTHE;
    }
    public static float chargeAngle(LivingEntity p, float partial) {
        return ((p.getTicksUsingItem() + partial) * 90f) % 360f;
    }
    private static void renderCharge(GuiGraphics g, float partial) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.options.hideGui || !client.player.isUsingItem()
                || !(client.player.getUseItem().getItem() instanceof RienWeaponItem item)
                || (item.form != RienRules.SCYTHE && item.form != RienRules.SPOON)) return;
        // Reuse the knife's actual bar renderer, at the requested bottom position, including lobby preview.
        int duration = item.form == RienRules.SPOON ? 40 : RienLogic.scytheChargeTicks();
        float progress = Math.min(1f, (client.player.getTicksUsingItem() + partial) / duration);
        boolean ready = client.player.getTicksUsingItem() >= duration;
        int color = ready ? 0xFFFFFFFF : progress < .6f ? 0xFF35BC7A : 0xFFFFD91A;
        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2f, g.guiHeight() - 43f, 0);
        io.wifi.starrailexpress.client.render.hud.stamina.StaminaMCStyleRenderer.view.renderItemCharge(g, color, progress);
        g.pose().popPose();
        String text = item.form == RienRules.SPOON
                ? (ready ? "hud.mozzarella.rien.spoon_ready" : "hud.mozzarella.rien.spoon_charging")
                : (ready ? "hud.mozzarella.rien.charge_ready" : "hud.mozzarella.rien.charging");
        g.drawCenteredString(client.font, Component.translatable(text), g.guiWidth() / 2, g.guiHeight() - 60, color);
    }
    public static ResourceLocation texture(UUID player) {
        int skin = SKINS.getOrDefault(player, 0);
        return skin == 0 ? null : RienLogic.id("textures/entity/rien/rien.png");
    }
    public static int skinPhase(UUID player) { return SKINS.getOrDefault(player, 0); }
    public static boolean target(UUID player) {
        return state != null && furiosoTicks == 0 && state.karma() < 20 && player.equals(state.target());
    }
    public static float slashProgress(UUID player, float partial) {
        Long time = SLASHES.get(player);
        return time == null ? -1 : com.mozzarella.role.rien.RienRiftProfile.swingProgress(ticks-time+partial);
    }
    private static String directive() {
        if (state == null) return "";
        if (state.karma() >= 20) return Component.translatable("directive.mozzarella.rien.spoon", state.targetName()).getString();
        if (furiosoTicks > 0) return Component.translatable("directive.mozzarella.rien.furioso").getString();
        if (state.target().equals(RienStatePayload.NONE)) return Component.translatable("directive.mozzarella.rien.none").getString();
        int form = Math.clamp(state.weapon(), 0, 5);
        return Component.translatable("directive.mozzarella.rien." + RienWeaponItem.NAMES[form], state.targetName()).getString();
    }
    private static void renderHud(GuiGraphics g) {
        Minecraft client = Minecraft.getInstance();
        if (state == null || client.player == null || !RienRole.isRien(client.player) || client.player.isSpectator()
                || SREClient.gameComponent == null || !SREClient.gameComponent.isRunning() || client.options.hideGui) return;
        String text = directive();
        if (animationAge < 20) {
            StringBuilder scrambled = new StringBuilder();
            int reveal = Math.max(0, animationAge - 5) * text.length() / 15;
            Random random = new Random(state.revision() * 37 + animationAge / 2);
            for (int i = 0; i < text.length(); i++) scrambled.append(i < reveal ? text.charAt(i) : NOISE.charAt(random.nextInt(NOISE.length())));
            text = scrambled.toString();
        }
        int width = Math.max(100, Math.min(320, g.guiWidth() / 2 - 28));
        // Follow the animated task stack and the mood bar instead of covering them.
        int x = 22, y = Math.max(28, (int) Math.ceil(HudMoodRenderer.moodOffset * 10) + 26);
        var lines = client.font.split(Component.literal(text), width);
        for (var line : lines) {
            g.drawString(client.font, line, x, y, furiosoTicks > 0 ? 0xFFC7A0 : 0xBBDFFF, true);
            y += 13;
        }
        Component status = Component.translatable("hud.mozzarella.rien.status", state.karma(),
                Component.translatable(state.unlocked() ? "hud.mozzarella.rien.five" : state.completed() >= 2
                        ? "hud.mozzarella.rien.four" : "hud.mozzarella.rien.two"));
        if (furiosoTicks > 0) status = status.copy().append("  Furioso " + (int) Math.ceil(furiosoTicks / 20.0) + "s");
        for (var line : client.font.split(status, width)) {
            g.drawString(client.font, line, x, y + 2, state.karma() >= 15 ? 0xFF6868 : 0xDDDDDD, true);
            y += 13;
        }
    }
    /** First-person pose is applied inside a saved pose; it cannot leak to the other hand. */
    public static void firstPersonPose(LivingEntity p, ItemStack stack, PoseStack pose, float partial) {
        if (!(stack.getItem() instanceof RienWeaponItem item)) return;
        if (RienWeaponItem.nativeItem(item.form) != null) return;
        float slash = slashProgress(p.getUUID(), partial);
        if (item.form == RienRules.SCYTHE && isChargingScythe(p)) {
            pose.translate(-.25, .55, -.25);
            pose.mulPose(Axis.XP.rotationDegrees(-60));
            pose.mulPose(Axis.ZP.rotationDegrees(chargeAngle(p, partial)));
        } else if (item.form == RienRules.SCYTHE && slash >= 0) {
            pose.translate(-.2 + slash * .45, .25 - slash * .5, -.3);
            pose.mulPose(Axis.ZP.rotationDegrees(100 - slash * 210));
            pose.mulPose(Axis.YP.rotationDegrees(-25));
        } else if (p.isUsingItem() && p.getUseItem() == stack) {
            float charge = Math.min(1, (p.getTicksUsingItem() + partial) / (item.form == RienRules.SPOON ? 40f : 8f));
            pose.translate(-.1 * charge, .12 * charge, -.12 * charge);
            pose.mulPose(Axis.XP.rotationDegrees(-18 * charge));
        }
    }
    private static final class ChargeSound extends AbstractTickableSoundInstance {
        private final Player player;
        private ChargeSound(Player player) {
            super(RienLogic.CHARGE_LOOP, SoundSource.PLAYERS, RandomSource.create());
            this.player = player; looping = true; delay = 0; volume = .4f; pitch = 1;
            x = player.getX(); y = player.getY(); z = player.getZ();
        }
        @Override public void tick() {
            if (player.isRemoved() || !isChargingScythe(player)) { stop(); return; }
            x = player.getX(); y = player.getY(); z = player.getZ();
        }
    }
}
