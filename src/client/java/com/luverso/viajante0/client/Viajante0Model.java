package com.luverso.viajante0.client;

import com.luverso.viajante0.entity.Viajante0Entity;
import net.minecraft.client.model.*;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;

/** Humanoide alto e esguio (~2,25 blocos). Textura 64x64 em textures/entity/viajante0.png. */
public class Viajante0Model extends EntityModel<Viajante0Entity> {
    private final ModelPart root, head, leftArm, rightArm, leftLeg, rightLeg;

    public Viajante0Model(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.leftArm = root.getChild("left_arm");
        this.rightArm = root.getChild("right_arm");
        this.leftLeg = root.getChild("left_leg");
        this.rightLeg = root.getChild("right_leg");
    }

    public static TexturedModelData getTexturedModelData() {
        ModelData md = new ModelData();
        ModelPartData r = md.getRoot();
        r.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-4, -8, -4, 8, 8, 8), ModelTransform.pivot(0, -4, 0));
        r.addChild("body", ModelPartBuilder.create().uv(0, 16).cuboid(-4, 0, -2, 8, 12, 4), ModelTransform.pivot(0, -4, 0));
        r.addChild("right_arm", ModelPartBuilder.create().uv(0, 32).cuboid(-2, -2, -1, 2, 20, 2), ModelTransform.pivot(-4, -2, 0));
        r.addChild("left_arm", ModelPartBuilder.create().uv(16, 32).cuboid(0, -2, -1, 2, 20, 2), ModelTransform.pivot(4, -2, 0));
        r.addChild("right_leg", ModelPartBuilder.create().uv(32, 16).cuboid(-1.5f, 0, -1.5f, 3, 16, 3), ModelTransform.pivot(-2, 8, 0));
        r.addChild("left_leg", ModelPartBuilder.create().uv(48, 16).cuboid(-1.5f, 0, -1.5f, 3, 16, 3), ModelTransform.pivot(2, 8, 0));
        return TexturedModelData.of(md, 64, 64);
    }

    @Override
    public void setAngles(Viajante0Entity e, float limbAngle, float limbDistance, float animationProgress, float headYaw, float headPitch) {
        head.yaw = headYaw * ((float) Math.PI / 180f);
        head.pitch = headPitch * ((float) Math.PI / 180f);
        float s = MathHelper.cos(limbAngle * 0.6662f) * 1.2f * limbDistance;
        rightLeg.pitch = s;
        leftLeg.pitch = -s;
        float sway = MathHelper.sin(animationProgress * 0.05f) * 0.03f;
        boolean chasing = e.getState() == Viajante0Entity.State.PERSEGUINDO;
        rightArm.pitch = chasing ? -1.2f + sway : -s * 0.4f + sway;
        leftArm.pitch = chasing ? -1.2f - sway : s * 0.4f - sway;
        head.roll = e.getState() == Viajante0Entity.State.OBSERVANDO ? 0.4f : 0f;
        rightArm.roll = 0.05f;
        leftArm.roll = -0.05f;
    }

    @Override
    public void render(MatrixStack m, VertexConsumer v, int light, int overlay, float r, float g, float b, float a) {
        root.render(m, v, light, overlay, r, g, b, a);
    }
}
