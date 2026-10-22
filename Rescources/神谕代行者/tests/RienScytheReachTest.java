package com.mozzarella.role.rien;

import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RienScytheReachTest {
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    private static AABB player(double x,double y,double z) { return new AABB(x-.3,y,z-.3,x+.3,y+1.8,z+.3); }
    private static BiPredicate<Vec3,Vec3> visible(List<AABB> blocks) {
        return (a,b) -> blocks.stream().noneMatch(box -> box.contains(a) || box.contains(b) || box.clip(a,b).isPresent());
    }
    private static boolean hit(Vec3 feet,AABB target,List<AABB> blocks) {
        return RienScytheReach.canHit(feet,1.62,target,visible(blocks));
    }
    public static void main(String[] args) {
        Vec3 stopped=new Vec3(.5,0,.5);
        AABB pillar=new AABB(1,0,0,2,2,1);
        AABB above=player(1.5,2,.5);
        check(hit(stopped,above,List.of(pillar)),"Cannot hit center of two-block pillar after stopping");
        for (double gap : new double[]{.3,.4,.55})
            check(hit(new Vec3(1-gap,0,.5),above,List.of(pillar)),"Stop-step margin broke pillar reach");
        check(!hit(stopped,above,List.of(new AABB(1,0,0,2,4,1))),"Attack passed through full-height wall");
        check(!hit(stopped,player(1.5,0,.5),List.of(new AABB(1,0,0,1.1,2,1))),"Ground target hit through two-high wall");
        check(!hit(stopped,player(4,2,.5),List.of(new AABB(1,0,0,6,2,1))),"Reached center of distant wide platform");
        check(!hit(stopped,player(1.5,3,.5),List.of()),"Hit above vertical reach");
        check(hit(stopped,player(-.2,0,.5),List.of()),"Endpoint reach incorrectly restricted to forward direction");
        check(hit(stopped,player(1.5,0,1.5),List.of()),"Nearby side target missed");
        check(!hit(Vec3.ZERO,player(1.7,0,1.7),List.of()),"Square corner incorrectly counted inside circular range");
        // Low targets under a ceiling remain hittable: no invented overhead ray origin.
        check(hit(stopped,player(1.5,0,.5),List.of(new AABB(-1,2,-2,5,3,3))),"Ceiling blocked a visible ground target");
        // A small slit exposing only the lower body must not require target eye visibility.
        check(hit(stopped,player(1.5,0,.5),List.of(new AABB(1,1.7,0,1.1,3,1))),"Exposed lower body ignored");
        for (int angle=0;angle<360;angle+=15) {
            Vec3 direction=Vec3.directionFromRotation(0,angle),near=direction.scale(1.2),far=direction.scale(2.1);
            check(RienScytheReach.canHit(Vec3.ZERO,1.62,player(near.x,0,near.z),visible(List.of())),
                    "Nearby endpoint target lost at heading " + angle);
            check(!RienScytheReach.canHit(Vec3.ZERO,1.62,player(far.x,0,far.z),visible(List.of())),
                    "Out-of-radius target hit at heading " + angle);
        }
        boolean alongHit=false;
        for (int step=0;step<=40;step++)
            alongHit |= hit(new Vec3(step*.25,0,1.7),above,List.of(pillar));
        check(alongHit,"Missed exposed pillar target beside the travelled path");
        check(!hit(new Vec3(10,0,1.7),above,List.of(pillar)),"Path target should be beyond final endpoint range");
        System.out.println("PASS: two-high pillar center, stop margins, partial exposure, low ceilings, full walls, circular area/height bounds, along-path pillar and 24 directions.");
    }
}
