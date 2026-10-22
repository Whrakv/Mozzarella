package com.mozzarella.client;

import java.util.List;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;

/** Real Minecraft ModelParts; simulate a resource pack's late animation writes. */
public final class RienScythePoseTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static void near(float a, float b) { check(Math.abs(a-b)<.0001f,a+" != "+b); }
    public static void main(String[] args) {
        for (boolean slim : new boolean[]{false,true}) {
            var mesh=PlayerModel.createMesh(CubeDeformation.NONE,slim);
            mesh.getRoot().getChild("right_arm").addOrReplaceChild("custom_arm",CubeListBuilder.create(),PartPose.ZERO);
            PlayerModel<?> model=new PlayerModel<>(mesh.getRoot().bake(64,64),slim);
            var child=model.rightArm.getChild("custom_arm");
            model.rightArm.xRot=.4f; model.leftArm.xRot=-.3f; model.head.xRot=.25f;
            float originalSleeve=model.rightSleeve.xRot;
            try (var scope=RienScythePose.beginFrame(model,20)) {
                RienScythePose.beforeBody();
                check(model.rightArm.xRot < -2.5f && model.leftArm.xRot < -2.5f,"Both hands must rise");
                // An ASM resource-pack animation overwrites both the parent and custom geometry.
                model.rightArm.xRot=.8f; child.xRot=1.5f; child.xScale=1.3f;
                RienScythePose.afterEmf(List.of(model.rightArm,model.leftArm));
                near(model.rightArm.xRot,-2.7f); near(child.xRot,0); near(child.xScale,1);
                near(model.rightSleeve.xRot,model.rightArm.xRot); near(model.head.xRot,.25f);
                try (var nested=RienScythePose.beginFrame(null,0)) {
                    check(!RienScythePose.active(),"Nested unrelated render inherited arms");
                }
                check(RienScythePose.active(),"Parent context was lost");
                // Unrelated armour/other roots cannot reset the body pose.
                model.rightArm.xRot=-2.6f;
                RienScythePose.afterEmf(List.of(model.head)); near(model.rightArm.xRot,-2.6f);
            }
            check(!RienScythePose.active(),"Scope leaked");
            near(model.rightArm.xRot,.4f); near(model.leftArm.xRot,-.3f);
            near(model.rightSleeve.xRot,originalSleeve); near(child.xRot,1.5f); near(child.xScale,1.3f);
            try {
                try (var scope=RienScythePose.beginFrame(model,2)) {
                    RienScythePose.beforeBody(); float halfway=model.rightArm.xRot;
                    RienScythePose.beforeBody(); near(model.rightArm.xRot,halfway);
                    check(halfway < .4f && halfway > -2.7f,"Missing raise interpolation");
                    throw new IllegalStateException("simulated render failure");
                }
            } catch (IllegalStateException expected) { }
            near(model.rightArm.xRot,.4f); check(!RienScythePose.active(),"Exception leaked pose");
        }
        System.out.println("PASS: wide/slim models, late animation overwrite, sleeve sync, nested scope, release/exception restoration.");
    }
}
