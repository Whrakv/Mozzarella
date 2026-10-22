package com.mozzarella.role.rien;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.ArrayList;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

/** Exercises real collision boxes without needing to launch a Minecraft server. */
public final class RienDashCollisionTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static CollisionGetter world(AABB wall, WorldBorder border) {
        return world(wall == null ? List.of() : List.of(wall), border);
    }
    private static CollisionGetter world(List<AABB> blocks, WorldBorder border) {
        return (CollisionGetter) Proxy.newProxyInstance(CollisionGetter.class.getClassLoader(),
                new Class<?>[]{CollisionGetter.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getWorldBorder" -> border;
                    case "getBlockCollisions" -> blocks.stream().filter(block -> block.intersects((AABB) args[1]))
                            .map(Shapes::create).toList();
                    // Entity collision lookup here would reintroduce the player-blocking bug.
                    default -> throw new AssertionError("Unexpected entity/world query: " + method.getName());
                });
    }
    private static Vec3 dash(CollisionGetter world, Vec3 start, double dx) {
        Vec3 position = start;
        for (int step = 0; step < 40; step++) {
            AABB body = new AABB(-.3,0,-.3,.3,1.8,.3).move(position);
            Vec3 movement = RienDashCollision.advance(world,null,body,new Vec3(dx*.25,0,0));
            if (movement.horizontalDistanceSqr() < 1e-8) break;
            position = position.add(movement);
            check(RienDashCollision.canOccupy(world,null,body.move(movement)), "Moved inside solid geometry");
        }
        return position;
    }
    private static void near(double actual, double expected, String message) {
        check(Math.abs(actual-expected)<1e-6, message+": "+actual+" != "+expected);
    }
    public static void main(String[] args) {
        WorldBorder border = new WorldBorder(); border.setCenter(0,0); border.setSize(200);
        CollisionGetter empty = world((AABB)null,border);
        for (int angle = 0; angle < 360; angle += 15) {
            Vec3 direction = Vec3.directionFromRotation(0,angle);
            for (int step = 1; step <= 40; step++) {
                Vec3 position = direction.scale(step*.25);
                check(RienDashCollision.canOccupy(empty,null,
                        new AABB(-.3,0,-.3,.3,1.8,.3).move(position)), "Entity-free dash stopped");
            }
        }
        // A thin wall after a line of players must still stop the entire body before crossing it.
        var wall = new AABB(2,0,-2,2.0625,3,2);
        CollisionGetter blocked = world(wall,border);
        double travelled = 0;
        for (int step = 1; step <= 40; step++) {
            var body = new AABB(step*.25-.3,0,-.3,step*.25+.3,1.8,.3);
            if (!RienDashCollision.canOccupy(blocked,null,body)) break;
            travelled = step*.25;
        }
        check(travelled == 1.5, "Thin wall was crossed or stopped the dash too early: " + travelled);
        var floor = new AABB(-20,-1,-20,20,0,20);
        for (double height : new double[]{.0625,.125,.5,.5625,.6}) {
            var terrain = world(List.of(floor,new AABB(2,0,-2,12,height,2)),border);
            var up = dash(terrain,Vec3.ZERO,1);
            near(up.x,10,"Carpet/slab interrupted forward travel"); near(up.y,height,"Failed to step up");
            var down = dash(terrain,new Vec3(10,height,0),-1);
            near(down.x,0,"Descent interrupted travel"); near(down.y,0,"Failed to follow descending ground");
        }
        List<AABB> stairs = new ArrayList<>(); stairs.add(floor);
        for (int i=0;i<6;i++) stairs.add(new AABB(2+i*.5,0,-2,2.5+i*.5,(i+1)*.5,2));
        stairs.add(new AABB(5,0,-2,12,3,2));
        var stairWorld = world(stairs,border);
        var up = dash(stairWorld,Vec3.ZERO,1);
        near(up.x,10,"Stairs stopped movement"); near(up.y,3,"Failed multiple stair rises");
        var down = dash(stairWorld,new Vec3(10,3,0),-1);
        near(down.x,0,"Downstairs stopped movement"); near(down.y,0,"Floated above descending stairs");
        var lowCeiling = world(List.of(floor,new AABB(2,0,-2,12,.5,2),new AABB(-1,2,-2,4,2.5,2)),border);
        near(dash(lowCeiling,Vec3.ZERO,1).x,1.5,"Passed through low ceiling while stepping");
        var wallWorld = world(List.of(floor,wall),border);
        near(dash(wallWorld,Vec3.ZERO,1).x,1.5,"Climbed a tall thin wall");
        var air = dash(wallWorld,new Vec3(0,.25,0),1);
        near(air.x,1.5,"Climbed a wall while airborne"); near(air.y,.25,"Artificial airborne lift");
        var cliff = world(List.of(floor,new AABB(-2,0,-2,2,3,2)),border);
        near(dash(cliff,new Vec3(0,3,0),1).y,3,"Snapped down a large cliff");
        border.setSize(20);
        check(!RienDashCollision.canOccupy(empty,null,new AABB(9.8,0,-.3,10.4,1.8,.3)),
                "Partial world-border crossing allowed");
        System.out.println("PASS: entities ignored; carpets/slabs/0.6-step/stairs ascend and descend; ceilings/walls/border stop; no air climbing or cliff snapping.");
    }
}
