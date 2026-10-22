package com.mozzarella.role.rien;

public final class RienRiftProfileTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        // Every heading and collision-shortened distance must stay in the dash's vertical plane.
        for (int degrees = 0; degrees < 360; degrees += 15) {
            double x = Math.sin(Math.toRadians(degrees)), z = Math.cos(Math.toRadians(degrees));
            for (double length : new double[]{.25,1,2.5,5,10}) {
                var cut=RienRiftProfile.cut(31,64,-19,31+x*length,64,-19+z*length);
                check(cut != null,"Valid short dash lost its cut");
                double a=(cut.sx()-31)*x+(cut.sz()+19)*z;
                double b=(cut.ex()-31)*x+(cut.ez()+19)*z;
                check(a>0 && b<length && b>a,"Scar goes behind start or beyond blocked endpoint");
                check(Math.abs((cut.sx()-31)*z-(cut.sz()+19)*x)<1e-9,"Start outside vertical plane");
                check(Math.abs((cut.ex()-31)*z-(cut.ez()+19)*x)<1e-9,"End outside vertical plane");
                check(cut.sy()>cut.ey(),"Missing descending diagonal");
                check(Math.abs((cut.sy()-cut.ey())/(b-a)-.35)<1e-8,"Short dash changes slash slope");
                check(Math.abs((a+b)/2-length/2)<1e-9,"Scar is not centered in actual path");
            }
        }
        check(RienRiftProfile.cut(1,2,3,1,2,3)==null,"Stationary blocked dash emits remote scar");
        check(RienRiftProfile.alpha(0) == 1 && RienRiftProfile.alpha(10) == 1, "Scar fades before hold ends");
        check(RienRiftProfile.alpha(-1) == 0 && RienRiftProfile.alpha(36) == 0, "Scar outside lifetime");
        float previous = 1;
        for (float t = 14; t <= 36; t += .125f) {
            float alpha = RienRiftProfile.alpha(t);
            check(alpha >= 0 && alpha <= previous, "Fade is not monotonic");
            previous = alpha;
        }
        check(RienRiftProfile.alpha(15) > .98f, "Fade has a visible discontinuity");
        check(RienRiftProfile.flash(0) == 1 && RienRiftProfile.flash(5) == 0, "Flash must end before held scar");
        check(RienRiftProfile.readyFlash(-1)==0 && RienRiftProfile.readyFlash(1)==1,"Ready threshold burst");
        for (int age=7;age<1200;age++) check(RienRiftProfile.readyFlash(age)==0,"Holding restarts ready burst");
        for (int age=15;age<36;age++) {
            check(RienRiftProfile.layerAlpha(age,2)<RienRiftProfile.layerAlpha(age,1),"White must fade before blue");
            check(RienRiftProfile.layerAlpha(age,1)<RienRiftProfile.layerAlpha(age,0),"Blue must fade before halo");
        }
        for (int i=0;i<100;i++) {
            double n=RienRiftProfile.noise(31,i);
            check(n>=0 && n<1 && n==RienRiftProfile.noise(31,i),"Unstable particle placement");
        }
        System.out.println("Rien rift orientation and lifetime tests passed.");
    }
}
