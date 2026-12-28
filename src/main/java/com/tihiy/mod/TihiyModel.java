package com.tihiy.mod;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

public class TihiyModel extends PlayerModel<TihiyEntity> {
    public TihiyModel(ModelPart root) {
        super(root, false);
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
        } else if (anim == 3) {     // топором по своему горлу
            float p = (t % 70) / 70F;
            float c = Mth.clamp((p - 0.3F) / 0.35F, 0, 1);
            rightArm.xRot = -1.55F;
            rightArm.yRot = 0.35F - 1.6F * c;
            leftArm.xRot = 0;
            head.xRot = -0.3F * c;
            head.zRot = 0.5F * Mth.clamp((p - 0.65F) / 0.15F, 0, 1);
        } else if (anim == 4) {     // вбивает нож в пол
            float up = Mth.clamp(t / 12F, 0, 1);
            float down = Mth.clamp((t - 14) / 4F, 0, 1);
            rightArm.xRot = -3.0F * up + 2.3F * down;
            head.xRot = 0.5F * down;
        } else if (anim == 6) {     // долгий замах и удар
            float up = Mth.clamp(t / 60F, 0, 1);
            float down = Mth.clamp((t - 75) / 4F, 0, 1);
            rightArm.xRot = -3.1F * up + 2.5F * down;
            leftArm.xRot = -2.9F * up + 2.3F * down;
            head.xRot = 0.6F;
            body.xRot = 0.35F * down;
        } else if (anim == 5) {     // бежит с поднятым топором
            rightArm.xRot = -2.6F + Mth.sin(age * 0.7F) * 0.3F;
            leftArm.xRot = -1.2F - Mth.sin(age * 0.7F) * 0.5F;
            body.xRot = 0.15F;
        }
        hat.copyFrom(head);
        jacket.copyFrom(body);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
