package com.mozzarella.role.rien;

import java.util.function.BiPredicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Shared along-path and endpoint reach, checked against exposed points on the real target body. */
public final class RienScytheReach {
    public static final double RADIUS = 1.0, HEIGHT = 2.8;
    private static final double EPSILON = 1e-5;
    private RienScytheReach() {}

    public static boolean canHit(Vec3 feet, double eyeHeight, AABB target,
            BiPredicate<Vec3, Vec3> clearRay) {
        double low = Math.max(feet.y,target.minY), high = Math.min(feet.y+HEIGHT,target.maxY);
        if (high-low < EPSILON || target.getXsize()<EPSILON || target.getZsize()<EPSILON) return false;
        double x0 = Math.max(target.minX+EPSILON,feet.x-RADIUS);
        double x1 = Math.min(target.maxX-EPSILON,feet.x+RADIUS);
        double z0 = Math.max(target.minZ+EPSILON,feet.z-RADIUS);
        double z1 = Math.min(target.maxZ-EPSILON,feet.z+RADIUS);
        if (x0>x1 || z0>z1) return false;
        double nearestX = Math.clamp(feet.x,x0,x1), nearestZ = Math.clamp(feet.z,z0,z1);
        if (Math.pow(nearestX-feet.x,2)+Math.pow(nearestZ-feet.z,2)>RADIUS*RADIUS) return false;
        Vec3 eye = feet.add(0,eyeHeight,0);
        // No elevated ray origin: a solid wall still occludes a ground-level target.
        // Upper exposed body points allow the center of a two-block-high pillar to be hit.
        for (double y : new double[]{high-EPSILON,(low+high)*.5,low+EPSILON})
            for (double x : new double[]{nearestX,x0,(x0+x1)*.5,x1})
                for (double z : new double[]{nearestZ,z0,(z0+z1)*.5,z1}) {
                    if (Math.pow(x-feet.x,2)+Math.pow(z-feet.z,2)>RADIUS*RADIUS+EPSILON) continue;
                    if (clearRay.test(eye,new Vec3(x,y,z))) return true;
                }
        return false;
    }
}
