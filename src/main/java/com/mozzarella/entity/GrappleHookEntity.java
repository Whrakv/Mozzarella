package com.mozzarella.entity;

import com.mozzarella.item.ModItems;
import com.mozzarella.item.component.GrapplePullComponent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * 钩锁抛射物：直线飞行（无重力），最远 10 格；飞行途中拖拽粒子尾迹模拟索线。
 * 命中后启动持续拉拽（{@link GrapplePullComponent}），实体即时消失。
 */
public class GrappleHookEntity extends ThrowableItemProjectile {

    private static final double MAX_RANGE = 10.0;
    private static final float SHOOT_VELOCITY = 3.0f;

    private final Vec3 spawnPos;

    public GrappleHookEntity(EntityType<? extends GrappleHookEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.spawnPos = position();
    }

    public GrappleHookEntity(Level level, Player shooter) {
        super(ModEntities.GRAPPLE_HOOK, shooter, level);
        this.setNoGravity(true);
        this.spawnPos = position();
    }

    public static void shootFrom(Player shooter) {
        GrappleHookEntity hook = new GrappleHookEntity(shooter.level(), shooter);
        hook.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot(), 0.0f, SHOOT_VELOCITY, 0.0f);
        shooter.level().addFreshEntity(hook);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.GRAPPLE_HOOK;
    }

    @Override
    public void tick() {
        super.tick();
        // 飞行途中拖拽粒子尾迹（模拟索线），服务端发粒子、客户端本地也可见
        if (isAlive() && level() instanceof ServerLevel sl) {
            Vec3 pos = position();
            sl.sendParticles(ParticleTypes.SMALL_GUST, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        }
        if (!level().isClientSide() && isAlive() && spawnPos.distanceToSqr(position()) > MAX_RANGE * MAX_RANGE) {
            discard();
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        pullOwner(result.getLocation());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        pullOwner(result.getLocation());
    }

    private void pullOwner(Vec3 target) {
        if (!level().isClientSide() && getOwner() instanceof Player owner) {
            GrapplePullComponent.KEY.get(owner).startPull(target);
        }
    }
}
