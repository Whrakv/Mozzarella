package com.mozzarella.client;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** A render-local override; never edits EMF's global animation/pause state. */
public final class RienScythePose {
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();
    private RienScythePose() {}

    public static Scope begin(LivingEntity entity, Object model, float partial) {
        return beginFrame(model instanceof PlayerModel<?> player && RienClient.isChargingScythe(entity) ? player : null,
                entity.getTicksUsingItem() + partial);
    }
    static Scope beginFrame(PlayerModel<?> model, float chargeAge) {
        Frame previous = CURRENT.get();
        Frame frame = model == null ? null : new Frame(model, chargeAge);
        // Non-charging nested renders must not inherit another player's arm override.
        CURRENT.set(frame);
        return new Scope(previous, frame);
    }
    public static boolean active() { return CURRENT.get() != null; }
    public static void beforeBody() {
        Frame frame = CURRENT.get();
        if (frame != null) frame.apply(false);
    }
    public static void afterEmf(Collection<?> rootParts) {
        Frame frame = CURRENT.get();
        // Armour and other entity roots may animate inside this render as well.
        if (frame != null && rootParts.contains(frame.model.rightArm)) frame.apply(true);
    }
    public static final class Scope implements AutoCloseable {
        private final Frame previous, frame;
        private Scope(Frame previous, Frame frame) { this.previous = previous; this.frame = frame; }
        @Override public void close() {
            try { if (frame != null) frame.saved.forEach((part, state) -> state.restore(part)); }
            finally { if (previous == null) CURRENT.remove(); else CURRENT.set(previous); }
        }
    }
    private record PartState(float x, float y, float z, float rx, float ry, float rz, float sx, float sy, float sz) {
        PartState(ModelPart p) { this(p.x,p.y,p.z,p.xRot,p.yRot,p.zRot,p.xScale,p.yScale,p.zScale); }
        void restore(ModelPart p) {
            p.setPos(x,y,z); p.xRot=rx; p.yRot=ry; p.zRot=rz; p.xScale=sx; p.yScale=sy; p.zScale=sz;
        }
    }
    private static final class Frame {
        final PlayerModel<?> model;
        final float blend;
        final Map<ModelPart, PartState> saved = new IdentityHashMap<>();
        final Map<ModelPart, PartState> bases = new IdentityHashMap<>();
        Frame(PlayerModel<?> model, float chargeAge) {
            this.model = model;
            blend = Mth.clamp(chargeAge / 4f, 0, 1);
        }
        void remember(ModelPart p) { saved.computeIfAbsent(p, PartState::new); }
        void arm(ModelPart p, float pitch, float yaw, float roll) {
            remember(p);
            PartState base = bases.computeIfAbsent(p, PartState::new);
            // Repeated EMF passes in one frame must not repeatedly lerp the pose.
            p.xRot=Mth.lerp(blend,base.rx,pitch); p.yRot=Mth.lerp(blend,base.ry,yaw);
            p.zRot=Mth.lerp(blend,base.rz,roll);
        }
        void apply(boolean emfFinished) {
            ModelPart[] branches={model.rightArm,model.leftArm,model.rightSleeve,model.leftSleeve};
            if (emfFinished) for (ModelPart branch : branches) {
                // FA+ puts animated geometry under the vanilla arm. Reset these local
                // transforms, otherwise its custom child can counter-rotate the raised parent.
                branch.getAllParts().filter(p -> p != branch).forEach(p -> { remember(p); p.resetPose(); });
            }
            arm(model.rightArm,-2.70f,-.18f,.62f);
            arm(model.leftArm,-2.90f,.18f,-.62f);
            remember(model.rightSleeve); remember(model.leftSleeve);
            model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
        }
    }
}
