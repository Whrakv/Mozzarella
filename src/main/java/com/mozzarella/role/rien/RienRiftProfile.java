package com.mozzarella.role.rien;

/** Impact flash, a stationary held cut, then a separate fade. */
public final class RienRiftProfile {
    public static final int HOLD_TICKS = 14, END_TICKS = 36;
    private RienRiftProfile() {}
    public static float alpha(float age) {
        if (age < 0 || age >= END_TICKS) return 0;
        if (age <= HOLD_TICKS) return 1;
        float t = (age - HOLD_TICKS) / (END_TICKS - HOLD_TICKS);
        return 1 - t * t * (3 - 2 * t);
    }
    public static float flash(float age) { return Math.max(0, 1 - age / 5f); }
    /** One flash at the charge threshold; holding never restarts it. */
    public static float readyFlash(float age) {
        if (age < 0 || age >= 7) return 0;
        return age < 1 ? age : (float)Math.pow(1-(age-1)/6, 2);
    }
    public static float swingProgress(float age) {
        float t=Math.clamp(age/6,0,1);
        return 1-(1-t)*(1-t);
    }
    /** White core fades first, blue edges second, faint halo last. */
    public static float layerAlpha(float age, int layer) {
        float held=alpha(age);
        return layer==0 ? held : (float)Math.pow(held,layer==1 ? 1.35 : 2.4);
    }
    /** Stable per-effect variation: no geometry flicker when the camera or FPS changes. */
    public static double noise(long seed, int index) {
        long n=seed+0x9E3779B97F4A7C15L*(index+1L);
        n=(n^(n>>>30))*0xBF58476D1CE4E5B9L;
        n=(n^(n>>>27))*0x94D049BB133111EBL;
        return ((n^(n>>>31))>>>11)*0x1.0p-53;
    }
    public record Cut(double sx, double sy, double sz, double ex, double ey, double ez) {}
    /** A descending diagonal in the vertical plane containing the actual travelled segment. */
    public static Cut cut(double sx, double sy, double sz, double ex, double ey, double ez) {
        double dx=ex-sx, dy=ey-sy, dz=ez-sz;
        double length=Math.hypot(dx,dz);
        if (length < .05) return null;
        // Both projected endpoints stay inside the traversed path. Short dashes get short cuts.
        double rise=length*.9*.35/2;
        return new Cut(sx+dx*.05,sy+dy*.05+1.9+rise,sz+dz*.05,
                sx+dx*.95,sy+dy*.95+1.9-rise,sz+dz*.95);
    }
}
