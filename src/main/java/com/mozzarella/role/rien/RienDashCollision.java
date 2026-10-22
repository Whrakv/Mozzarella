package com.mozzarella.role.rien;

import net.minecraft.world.entity.Entity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Dash movement passes through entities; world geometry remains solid. */
public final class RienDashCollision {
    public static final double STEP_HEIGHT = .6;
    private static final double EPSILON = 1.0e-7;
    private RienDashCollision() {}
    public static boolean canOccupy(CollisionGetter world, Entity player, AABB box) {
        var border = world.getWorldBorder();
        if (box.minX < border.getMinX() || box.maxX > border.getMaxX()
                || box.minZ < border.getMinZ() || box.maxZ > border.getMaxZ()) return false;
        // Resting on a step can differ from its top by floating-point roundoff.
        for (var shape : world.getBlockCollisions(player, box.deflate(EPSILON)))
            if (!shape.isEmpty()) return false;
        return true;
    }
    private static double vertical(CollisionGetter world, Entity player, AABB box, double distance) {
        return Shapes.collide(Direction.Axis.Y, box,
                world.getBlockCollisions(player, box.expandTowards(0, distance, 0)), distance);
    }
    /** Ground contact is geometric, so the second dash tick does not depend on stale onGround flags. */
    public static boolean grounded(CollisionGetter world, Entity player, AABB box) {
        return vertical(world, player, box, -.05) > -.05 + EPSILON;
    }
    /** One swept horizontal step, with vanilla-sized step-up and short ground following. */
    public static Vec3 advance(CollisionGetter world, Entity player, AABB box, Vec3 horizontal) {
        boolean supported = grounded(world, player, box);
        AABB sweep = box.expandTowards(horizontal);
        double lift = 0;
        if (!canOccupy(world, player, sweep)) {
            if (!supported) return Vec3.ZERO;
            // Check the complete upward sweep too: low ceilings must not be teleported through.
            lift = vertical(world, player, box, STEP_HEIGHT);
            if (lift < EPSILON || !canOccupy(world, player, sweep.move(0, lift, 0))) return Vec3.ZERO;
        }
        AABB next = box.move(horizontal).move(0, lift, 0);
        double dy = lift;
        if (supported) {
            double down = vertical(world, player, next, -(lift + STEP_HEIGHT));
            if (down > -(lift + STEP_HEIGHT) + EPSILON || grounded(world, player, next.move(0, down, 0))) dy += down;
            else if (lift > EPSILON) return Vec3.ZERO; // No landing: do not climb into open air.
            // A large drop keeps normal airborne motion rather than snapping down the cliff.
        }
        Vec3 movement = new Vec3(horizontal.x, dy, horizontal.z);
        return canOccupy(world, player, box.move(movement)) ? movement : Vec3.ZERO;
    }
}
