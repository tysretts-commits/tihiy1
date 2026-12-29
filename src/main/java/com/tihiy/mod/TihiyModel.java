package com.tihiy.mod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class TihiyModel extends PlayerModel<TihiyEntity> {
    public TihiyModel(ModelPart root) {
        super(root, false);
    }

    private static float ease(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    @Override
    public void setupAnim(TihiyEntity e, float limbSwing, float amount, float age, float yaw, float pitch) {
        int anim = e.getAnim();
        float t = Math.max(0, age - e.animStart);
        crouching = anim == 1 || (anim == 4 && t > 14);
        super.setupAnim(e, limbSwing, amount, age, yaw, pitch);
        if (anim == 1) {            // режет: медленный замах, резкий удар
            float p = (t % 24) / 24F;
            float lift = p < 0.7F ? p / 0.7F : 1 - (p - 0.7F) / 0.3F;
            head.xRot = 0.65F;
            rightArm.xRot = -0.5F - 1.7F * lift;
            leftArm.xRot = -0.9F;
            leftArm.zRot = 0.2F;
            body.yRot = 0.15F * lift;
        } else if (anim == 2) {     // замер и медленно поворачивает голову
            head.zRot = Mth.sin(Math.min(t, 20) / 20F * 3.1416F) * 0.45F;
        } else if (anim == 3) {     // показывает топором по своему горлу
            float p = (t % 80) / 80F;
            float raise = ease(p / 0.25F);
            float slide = ease((p - 0.4F) / 0.25F);
            rightArm.xRot = -1.5F * raise;
            rightArm.yRot = (0.5F - 1.8F * slide) * raise;
            leftArm.xRot = 0.1F;
            body.yRot = 0.2F - 0.4F * slide;
            head.xRot = -0.35F * slide;
            head.zRot = 0.6F * ease((p - 0.65F) / 0.15F);
        } else if (anim == 4) {     // вбивает нож в пол
            float up = ease(t / 12F);
            float down = ease((t - 14) / 4F);
            rightArm.xRot = -3.0F * up + 2.3F * down;
            body.xRot = 0.3F * down;
            head.xRot = 0.5F * down;
        } else if (anim == 6) {     // долгий замах и удар
            float up = ease(t / 60F);
            float down = ease((t - 75) / 4F);
            float tremble = Mth.sin(age * 2.2F) * 0.04F * up * (1 - down);
            rightArm.xRot = -3.1F * up + 2.6F * down + tremble;
            leftArm.xRot = -2.9F * up + 2.4F * down - tremble;
            rightArm.zRot = -0.25F * up;
            leftArm.zRot = 0.25F * up;
            body.xRot = -0.15F * up + 0.55F * down;
            head.xRot = 0.55F;
            head.zRot = Mth.sin(t * 0.08F) * 0.3F * (1 - down);
        } else if (anim == 5) {     // бежит с поднятым топором
            rightArm.xRot = -2.5F + Mth.sin(age * 0.7F) * 0.35F;
            leftArm.xRot = Mth.sin(age * 0.7F) * 1.3F;
            rightLeg.xRot = Mth.sin(age * 0.7F) * 1.1F;
            leftLeg.xRot = -rightLeg.xRot;
            body.xRot = 0.25F;
        }
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightPants.copyFrom(rightLeg);
        leftPants.copyFrom(leftLeg);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
