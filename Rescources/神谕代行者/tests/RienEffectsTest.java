package com.mozzarella.client;

import com.google.gson.Gson;
import com.mozzarella.role.rien.RienRiftProfile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;

/** Exercises the actual mesh emitters, including every vertex's collision-limited projection. */
public final class RienEffectsTest {
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    private static final Vec3 CAMERA=new Vec3(0,2,20);
    private static final List<double[]> vertices=new ArrayList<>();
    private static final RienRiftRenderer.Sink SINK=(p,r,g,b,a)-> {
        check(Double.isFinite(p.x+p.y+p.z) && Float.isFinite(a),"Non-finite geometry");
        check(a>=0 && a<=1,"Invalid alpha");
        vertices.add(new double[]{p.x,p.y,p.z,r,g,b,a});
    };
    private static RienRiftRenderer.Rift cut(double length,boolean hit) {
        var c=RienRiftProfile.cut(-length/2,0,0,length/2,0,0);
        Vec3 a=new Vec3(c.sx(),c.sy(),c.sz()),b=new Vec3(c.ex(),c.ey(),c.ez());
        return new RienRiftRenderer.Rift(a.lerp(b,.5),b.subtract(a).scale(.5),new Vec3(1,0,0),
                Math.min(1,length*.9/4),0,42,hit?List.of(new Vec3(0,1.2,0)):List.of());
    }
    private static void export(String name) throws Exception {
        check(vertices.size()%4==0,"Invalid quad count");
        Path dir=Path.of("build/rien-effects-preview");Files.createDirectories(dir);
        Files.writeString(dir.resolve(name+".json"),new Gson().toJson(vertices));vertices.clear();
    }
    public static void main(String[] args) throws Exception {
        var brush=new RienRiftRenderer.Brush(SINK,CAMERA,null);
        for (float age:new float[]{-1,1,4,20,1200}) {
            RienRiftRenderer.drawCharge(brush,new Vec3(0,2.15,0),new Vec3(0,0,1),20+age,age,31);
            check(!vertices.isEmpty(),"Missing charge geometry");export("charge_"+(int)age);
        }
        RienRiftRenderer.drawSwing(brush,new Vec3(0,1.5,0),new Vec3(1,0,0),0);
        check(!vertices.isEmpty(),"Blocked/missed release lost flash");export("swing_0");
        RienRiftRenderer.drawSwing(brush,new Vec3(0,1.5,0),new Vec3(1,0,0),3);export("swing_3");
        for (double length:new double[]{.25,1,10}) for (int age:new int[]{0,2,7,14,24,35,36}) {
            var rift=cut(length,false);
            RienRiftRenderer.drawCut(new RienRiftRenderer.Brush(SINK,CAMERA,rift),rift,age);
            for (double[] v:vertices) check(v[0]>=-length*.45-1e-8 && v[0]<=length*.45+1e-8,
                    "Flash or fragment escaped travelled path");
            check((age==36)==vertices.isEmpty(),"Cut lifetime/miss flash incorrect");
            export("cut_"+length+"_"+age);
        }
        var miss=cut(10,false);RienRiftRenderer.drawCut(new RienRiftRenderer.Brush(SINK,CAMERA,miss),miss,0);
        int missedCount=vertices.size();var missed=new ArrayList<>(vertices);vertices.clear();
        var hit=cut(10,true);RienRiftRenderer.drawCut(new RienRiftRenderer.Brush(SINK,CAMERA,hit),hit,0);
        check(vertices.size()>missedCount && missedCount>0,"Contact should add to the unconditional slash flash");
        int prefix=0,suffix=0;
        while (prefix<missed.size() && Arrays.equals(missed.get(prefix),vertices.get(prefix))) prefix++;
        while (suffix<missed.size()-prefix && Arrays.equals(missed.get(missed.size()-1-suffix),vertices.get(vertices.size()-1-suffix))) suffix++;
        check(prefix+suffix==missed.size(),"Contact changed or duplicated the main slash");
        for (int i=prefix;i<vertices.size()-suffix;i++) {
            double[] v=vertices.get(i);
            check(Math.sqrt(v[0]*v[0]+(v[1]-1.2)*(v[1]-1.2)+v[2]*v[2])<=.421,"Contact glint became a second slash");
        }
        export("contact");
        System.out.println("PASS: ready/held charge, miss/blocked release flash, contact emphasis, all emitted vertices bounded, lifetime and finite geometry.");
    }
}
