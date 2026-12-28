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
        crouching = anim == 1 || anim == 2;
        super.setupAnim(e, limbSwing, amount, age, yaw, pitch);
        if (anim == 1) {
            head.xRot = 0.6F;
            rightArm.xRot = -0.9F + Mth.sin(age * 0.6F) * 0.45F;
            leftArm.xRot = -0.8F;
        } else if (anim == 3) {
            rightArm.xRot = -1.55F;
            rightArm.yRot = -0.3F - Mth.sin(age * 0.12F) * 0.7F;
            head.zRot = 0.2F;
        }
        hat.copyFrom(head);
        rightSleeve.copyFrom(rightArm);
        leftSleeve.copyFrom(leftArm);
    }
}
