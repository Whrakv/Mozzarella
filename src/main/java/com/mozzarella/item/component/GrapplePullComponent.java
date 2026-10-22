package com.mozzarella.item.component;

import com.mozzarella.MozzarellaMod;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.ladysnake.cca.api.v3.component.Component;
import org.ladysnake.cca.api.v3.component.ComponentKey;
import org.ladysnake.cca.api.v3.component.ComponentRegistry;
import org.ladysnake.cca.api.v3.component.tick.ServerTickingComponent;

/**
 * 钩锁拉人组件：命中后逐 tick 往目标点方向推，只改 X/Z 不动 Y。
 * 粒子尾迹由 GrappleHookEntity 飞行途中拖出，此处不做视觉。
 */
public class GrapplePullComponent implements Component, ServerTickingComponent {

    public static final ComponentKey<GrapplePullComponent> KEY = ComponentRegistry.getOrCreate(
            ResourceLocation.fromNamespaceAndPath(MozzarellaMod.MOD_ID, "grapple_pull"),
            GrapplePullComponent.class);

    private static final double STOP_DISTANCE_SQ = 2.0 * 2.0;
    private static final double PULL_SPEED = 1.6;
    private static final int MAX_PULL_TICKS = 60;
    private static final double JUMP_VELOCITY_THRESHOLD = 0.1;

    private final Player player;
    private Vec3 target;
    private int ticksRemaining;

    public GrapplePullComponent(Player player) {
        this.player = player;
    }

    public void startPull(Vec3 target) {
        this.target = target;
        this.ticksRemaining = MAX_PULL_TICKS;
    }

    @Override
    public void serverTick() {
        if (target == null) return;
        if (!(player instanceof ServerPlayer) || --ticksRemaining <= 0) {
            target = null;
            return;
        }
        if (player.getDeltaMovement().y > JUMP_VELOCITY_THRESHOLD) {
            target = null;
            return;
        }
        Vec3 toTarget = target.subtract(player.position());
        Vec3 horizontalToTarget = new Vec3(toTarget.x, 0.0, toTarget.z);
        if (horizontalToTarget.lengthSqr() <= STOP_DISTANCE_SQ) {
            target = null;
            return;
        }
        Vec3 pull = horizontalToTarget.normalize().scale(PULL_SPEED);
        player.setDeltaMovement(pull.x, player.getDeltaMovement().y, pull.z);
        player.hurtMarked = true;
    }

    @Override
    public void writeToNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
    }

    @Override
    public void readFromNbt(CompoundTag tag, HolderLookup.Provider registryLookup) {
    }
}
