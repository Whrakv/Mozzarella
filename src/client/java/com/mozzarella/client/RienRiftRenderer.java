package com.mozzarella.client;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mozzarella.role.rien.RienLogic;
import com.mozzarella.role.rien.RienRiftProfile;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** Charge confirmation, blade sweep, impact sheets and a stationary layered afterimage. */
public final class RienRiftRenderer {
    static final Vec3 UP=new Vec3(0,1,0);
    record Rift(Vec3 center, Vec3 axis, Vec3 forward, double size, long tick, long seed, List<Vec3> contacts) {}
    private record Swing(UUID player, Vec3 origin, Vec3 forward, long tick) {}
    private static final List<Rift> RIFTS=new ArrayList<>();
    private static final List<Swing> SWINGS=new ArrayList<>();
    private RienRiftRenderer() {}
    public static void clear() { RIFTS.clear(); SWINGS.clear(); }
    public static void add(Vec3 start, Vec3 end, List<Vec3> contacts) {
        var level=Minecraft.getInstance().level;
        if (level==null) return;
        Vec3 delta=end.subtract(start);
        double horizontal=Math.hypot(delta.x,delta.z);
        if (horizontal<.01) return;
        if (RIFTS.size()>=32) RIFTS.removeFirst();
        RIFTS.add(new Rift(start.lerp(end,.5),delta.scale(.5),new Vec3(delta.x/horizontal,0,delta.z/horizontal),
                Math.min(1,horizontal/4),level.getGameTime(),
                Double.doubleToLongBits(start.x+start.z*31)^level.getGameTime(),List.copyOf(contacts)));
    }
    public static void startSwing(Player player) {
        if (SWINGS.size()>=32) SWINGS.removeFirst();
        SWINGS.add(new Swing(player.getUUID(),player.position(),
                Vec3.directionFromRotation(0,player.getYRot()),player.level().getGameTime()));
    }
    public static void render(WorldRenderContext ctx) {
        var client=Minecraft.getInstance();
        if (client.level==null || ctx.matrixStack()==null) return;
        long tick=client.level.getGameTime();
        RIFTS.removeIf(r -> tick-r.tick>=RienRiftProfile.END_TICKS || tick<r.tick);
        SWINGS.removeIf(s -> tick-s.tick>=9 || tick<s.tick || client.level.getPlayerByUUID(s.player)==null);
        if (RIFTS.isEmpty() && SWINGS.isEmpty() && client.level.players().stream().noneMatch(RienClient::isChargingScythe)) return;
        float partial=ctx.tickCounter().getGameTimeDeltaPartialTick(false);
        var poses=ctx.matrixStack(); Vec3 camera=ctx.camera().getPosition();
        poses.pushPose(); poses.translate(-camera.x,-camera.y,-camera.z);
        Matrix4f matrix=poses.last().pose();
        var previousShader=RenderSystem.getShader();
        float[] previousColor=RenderSystem.getShaderColor().clone();
        RenderSystem.enableBlend();
        // Emissive, soft additive glow works without a shader-pack bloom setting.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,GlStateManager.DestFactor.ONE);
        RenderSystem.disableCull(); RenderSystem.enableDepthTest(); RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1,1,1,1); RenderSystem.setShader(GameRenderer::getPositionColorShader);
        try {
            var out=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
            Sink sink=(p,r,g,b,a) -> out.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z).setColor(r,g,b,a);
            Brush brush=new Brush(sink,camera,null);
            for (Player player : client.level.players()) {
                if (!RienClient.isChargingScythe(player) || player.position().distanceToSqr(camera)>96*96) continue;
                Vec3 forward=Vec3.directionFromRotation(0,player.yBodyRot);
                Vec3 grip=player.getPosition(partial).add(0,player.isCrouching()?1.9:2.15,0).add(forward.scale(.12));
                float using=player.getTicksUsingItem()+partial;
                drawCharge(brush,grip,forward,using,using-RienLogic.scytheChargeTicks(),player.getUUID().getLeastSignificantBits());
            }
            for (Swing swing : SWINGS) {
                Player player=client.level.getPlayerByUUID(swing.player);
                Vec3 origin=player==null?swing.origin:player.getPosition(partial);
                drawSwing(brush,origin.add(0,1.5,0),swing.forward,tick-swing.tick+partial);
            }
            for (Rift r : RIFTS) drawCut(new Brush(sink,camera,r),r,tick-r.tick+partial);
            var mesh=out.build();
            if (mesh!=null) BufferUploader.drawWithShader(mesh);
        } finally {
            RenderSystem.depthMask(true); RenderSystem.enableCull(); RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(previousColor[0],previousColor[1],previousColor[2],previousColor[3]);
            RenderSystem.setShader(() -> previousShader); poses.popPose();
        }
    }

    static void drawCharge(Brush b, Vec3 grip, Vec3 forward, float using, float readyAge, long seed) {
        double angle=Math.toRadians((using*90)%360);
        // Circular blade trails continue while held; the ready burst is independent of rotation.
        for (int arc=0;arc<2;arc++) for (int i=0;i<26;i++) {
            double a=angle+arc*Math.PI-i*.08, next=a-.08;
            Vec3 p=grip.add(Math.cos(a)*1.65,.20+Math.sin(a*2)*.045,Math.sin(a)*1.65);
            Vec3 q=grip.add(Math.cos(next)*1.65,.20+Math.sin(next*2)*.045,Math.sin(next)*1.65);
            float fade=(1-i/26f)*.5f;
            b.glow(p,q,.065,.012,fade);
        }
        if (readyAge<0) return;
        Vec3 right=forward.cross(UP).normalize();
        float flash=RienRiftProfile.readyFlash(readyAge);
        float held=.38f+.035f*(float)Math.sin(readyAge*.16);
        Vec3 horizontal=right.add(UP.scale(.14)).normalize();
        Vec3 diagonal=right.scale(.34).add(UP).normalize();
        // Unequal rays intersect at the grip, not at the player's feet or a screen-space crosshair.
        crossRay(b,grip,horizontal,2.05,2.65,flash,held);
        crossRay(b,grip,diagonal,1.35,1.85,flash,held);
        b.spot(grip,.12+flash*.28,held+flash*.5f);
        if (readyAge<7) {
            double radius=.18+readyAge*.19;
            for (int i=0;i<48;i++) {
                double a=i*Math.PI/24, a2=(i+1)*Math.PI/24;
                double r=radius*(1+.13*Math.sin(a*7+seed%11)+.065*Math.cos(a*11));
                double r2=radius*(1+.13*Math.sin(a2*7+seed%11)+.065*Math.cos(a2*11));
                Vec3 p=grip.add(right.scale(Math.cos(a)*r)).add(UP.scale(Math.sin(a)*r));
                Vec3 q=grip.add(right.scale(Math.cos(a2)*r2)).add(UP.scale(Math.sin(a2)*r2));
                float ringFade=(float)Math.sin(Math.PI*(readyAge+.3)/7.3)*.65f;
                b.line(p,q,.17*(1-readyAge/9),.06f,.48f,1,ringFade);
            }
            burst(b,grip,right,UP,seed,flash, .65);
        }
        for (int i=0;i<13;i++) {
            double n=RienRiftProfile.noise(seed,i),phase=using*(.017+n*.013)+n*Math.PI*2;
            Vec3 center=grip.add(right.scale(Math.cos(phase)*(.3+n*.9)))
                    .add(UP.scale(Math.sin(phase*1.17)*(.25+n*.8))).add(forward.scale((n-.5)*.5));
            Vec3 direction=right.scale(Math.cos(phase*2)).add(UP.scale(Math.sin(phase*2))).normalize();
            b.shard(center,direction,.045+n*.11,.016+n*.024,.24f+flash*.5f);
        }
    }
    private static void crossRay(Brush b, Vec3 center, Vec3 axis, double back, double front, float flash, float held) {
        double size=.72+flash*.28;
        for (int i=-12;i<12;i++) {
            double t0=i/12.0,t1=(i+1)/12.0;
            Vec3 a=center.add(axis.scale(t0*(t0<0?back:front)*size));
            Vec3 c=center.add(axis.scale(t1*(t1<0?back:front)*size));
            double taper=Math.pow(1-Math.abs((t0+t1)*.5),1.7);
            b.glow(a,c,(.065+flash*.17)*taper,(.016+flash*.035)*taper,held+flash*.7f);
        }
    }
    static void drawSwing(Brush b, Vec3 center, Vec3 forward, float age) {
        if (age<0 || age>=9) return;
        double head=-1.15+RienRiftProfile.swingProgress(age)*3.7;
        float fade=Math.min(1,(9-age)/3);
        // Every release flashes locally, even a miss or a dash blocked before its first step.
        burst(b,center.add(0,.35,0),forward,UP,37,RienRiftProfile.flash(age),.48);
        for (int i=0;i<32;i++) {
            double a=head-i*.043,next=a-.043;
            Vec3 p=center.add(UP.scale(Math.cos(a)*1.9)).add(forward.scale(Math.sin(a)*1.9));
            Vec3 q=center.add(UP.scale(Math.cos(next)*1.9)).add(forward.scale(Math.sin(next)*1.9));
            double taper=1-i/32.0;
            b.glow(p,q,.19*taper,.032*taper,(float)(fade*taper*.7));
            // A second, narrower edge leaves a crescent sheet instead of a plain neon ring.
            b.line(center.lerp(p,.89),center.lerp(q,.89),.06*taper,.06f,.30f,1,(float)(fade*taper*.3));
        }
    }
    static void drawCut(Brush b, Rift r, float age) {
        float halo=RienRiftProfile.layerAlpha(age,0),blue=RienRiftProfile.layerAlpha(age,1);
        float core=RienRiftProfile.layerAlpha(age,2),flash=RienRiftProfile.flash(age);
        if (halo<=0) return;
        Vec3 start=r.center.subtract(r.axis),end=r.center.add(r.axis),axis=r.axis.normalize();
        Vec3 across=r.forward.cross(UP).cross(axis).normalize();
        double contraction=.55+.45*halo;
        for (int i=0;i<40;i++) {
            double t0=i/40.0,t1=(i+1)/40.0;
            double taper=Math.pow(Math.sin((t0+t1)*.5*Math.PI),.7)*r.size;
            Vec3 a=start.lerp(end,t0),c=start.lerp(end,t1);
            b.line(a,c,(.18+flash*.50)*taper*contraction,.035f,.18f,1,halo*.23f);
            b.line(a,c,(.060+flash*.16)*taper*contraction,.15f,.56f,1,blue*.8f);
            b.line(a,c,(.018+flash*.06)*taper*contraction,.86f,.97f,1,core);
        }
        // Asymmetric pointed light sheets distributed along the main cut, never a regular star.
        if (flash>0) for (int i=0;i<11;i++) {
            double n=RienRiftProfile.noise(r.seed,i), t=.35+.3*RienRiftProfile.noise(r.seed,i+40);
            Vec3 c=start.lerp(end,t);
            double sign=(i&1)==0?1:-1;
            Vec3 direction=axis.scale((n-.5)*1.3).add(across.scale(sign)).normalize();
            b.shard(c,direction,(.35+n*1.9)*flash*r.size,(.08+n*.28)*flash*r.size,flash*.9f);
        }
        for (int i=0;i<r.contacts.size();i++) {
            Vec3 contact=b.clip(r.contacts.get(i));
            // Contact accents are round local glints, never another line or a second cut.
            b.spot(contact,.42*flash*r.size,flash);
        }
        for (int i=0;i<19;i++) {
            double n=RienRiftProfile.noise(r.seed,i+80),life=10+n*14;
            if (age>=life) continue;
            double t=.12+.76*RienRiftProfile.noise(r.seed,i+120),sign=(i&1)==0?1:-1;
            Vec3 center=start.lerp(end,t).add(across.scale(sign*(.04+age*(.015+n*.04))*r.size))
                    .add(UP.scale((age*.018-age*age*.0011)*r.size));
            Vec3 direction=axis.scale(n-.3).add(across.scale(sign)).normalize();
            b.shard(center,direction,(.045+n*.17)*r.size,(.012+n*.034)*r.size,(float)((1-age/life)*.7));
        }
    }
    private static void burst(Brush b, Vec3 center, Vec3 a, Vec3 c, long seed, float flash, double scale) {
        if (flash<=0) return;
        for (int i=0;i<9;i++) {
            double n=RienRiftProfile.noise(seed,i+200),angle=i*2.4+n*.8;
            Vec3 dir=a.scale(Math.cos(angle)).add(c.scale(Math.sin(angle))).normalize();
            b.shard(center,dir,(.35+n*.95)*scale*flash,(.065+n*.12)*scale*flash,flash);
        }
    }
    @FunctionalInterface interface Sink { void vertex(Vec3 p,float r,float g,float b,float a); }
    /** CPU geometry emitter, also exercised by the standalone visual/geometry tests. */
    static final class Brush {
        final Sink sink; final Vec3 camera; final Rift bounds;
        Brush(Sink sink,Vec3 camera,Rift bounds) { this.sink=sink;this.camera=camera;this.bounds=bounds; }
        Vec3 clip(Vec3 p) {
            if (bounds==null) return p;
            double half=Math.abs(bounds.axis.dot(bounds.forward));
            double along=p.subtract(bounds.center).dot(bounds.forward);
            return p.add(bounds.forward.scale(Math.clamp(along,-half,half)-along));
        }
        void vertex(Vec3 p,float r,float g,float b,float a) { sink.vertex(clip(p),r,g,b,Math.clamp(a,0,1)); }
        Vec3 widthAxis(Vec3 a,Vec3 c) {
            Vec3 axis=c.subtract(a).normalize(),side=axis.cross(camera.subtract(a.lerp(c,.5))).normalize();
            if (side.lengthSqr()<1e-8) side=axis.cross(UP).normalize();
            if (side.lengthSqr()<1e-8) side=new Vec3(1,0,0);
            return side;
        }
        void glow(Vec3 a,Vec3 c,double width,double core,float alpha) {
            line(a,c,width,.045f,.32f,1,alpha*.55f);
            line(a,c,core,.75f,.95f,1,alpha);
        }
        void line(Vec3 a,Vec3 c,double width,float r,float g,float blue,float alpha) {
            if (alpha<=.001 || width<.00001 || a.distanceToSqr(c)<1e-12) return;
            Vec3 side=widthAxis(a,c).scale(width);
            // Transparent outside edges, bright middle: no hard rectangular ribbon silhouette.
            for (int i=0;i<4;i++) {
                double u=-1+i*.5,v=u+.5;
                float aa=(float)Math.pow(1-Math.abs(u),2)*alpha,ab=(float)Math.pow(1-Math.abs(v),2)*alpha;
                vertex(a.add(side.scale(u)),r,g,blue,aa); vertex(c.add(side.scale(u)),r,g,blue,aa);
                vertex(c.add(side.scale(v)),r,g,blue,ab); vertex(a.add(side.scale(v)),r,g,blue,ab);
            }
        }
        void shard(Vec3 center,Vec3 direction,double length,double width,float alpha) {
            if (alpha<=.001 || length<.00001) return;
            Vec3 tip=center.add(direction.scale(length)),tail=center.subtract(direction.scale(length*.25));
            Vec3 side=widthAxis(tail,tip).scale(width);
            vertex(tail,.12f,.45f,1,0); vertex(center.add(side),.12f,.5f,1,alpha*.55f);
            vertex(tip,.5f,.8f,1,0); vertex(center.subtract(side),.12f,.5f,1,alpha*.55f);
            // Broad white-blue interior gives the burst solid pointed light sheets, not wire spikes.
            vertex(tail,.4f,.8f,1,alpha*.16f); vertex(center.add(side.scale(.6)),.8f,.97f,1,alpha*.8f);
            vertex(tip,.7f,.94f,1,alpha*.08f); vertex(center.subtract(side.scale(.6)),.8f,.97f,1,alpha*.8f);
            line(center,tip,width*.22,.87f,.98f,1,alpha);
        }
        void spot(Vec3 center,double radius,float alpha) {
            if (radius<.00001 || alpha<=.001) return;
            Vec3 normal=camera.subtract(center).normalize();
            if (normal.lengthSqr()<1e-8) normal=new Vec3(0,0,1);
            Vec3 right=normal.cross(UP).normalize();
            if (right.lengthSqr()<1e-8) right=new Vec3(1,0,0);
            Vec3 up=normal.cross(right).normalize();
            for (int ring=0;ring<3;ring++) for (int i=0;i<24;i++) {
                double inner=ring/3.0,outer=(ring+1)/3.0,a=i*Math.PI/12,c=(i+1)*Math.PI/12;
                Vec3 va=right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                Vec3 vc=right.scale(Math.cos(c)).add(up.scale(Math.sin(c)));
                float ia=(float)Math.pow(1-inner,2)*alpha,oa=(float)Math.pow(1-outer,2)*alpha;
                vertex(center.add(va.scale(radius*inner)),.65f,.88f,1,ia);
                vertex(center.add(va.scale(radius*outer)),.12f,.48f,1,oa);
                vertex(center.add(vc.scale(radius*outer)),.12f,.48f,1,oa);
                vertex(center.add(vc.scale(radius*inner)),.65f,.88f,1,ia);
            }
        }
    }
}
